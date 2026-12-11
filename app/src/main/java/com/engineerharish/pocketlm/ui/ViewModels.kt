package com.engineerharish.pocketlm.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.engineerharish.pocketlm.container
import com.engineerharish.pocketlm.data.AppSettings
import com.engineerharish.pocketlm.data.CatalogModel
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.LocalModel
import com.engineerharish.pocketlm.data.ModelSettings
import com.engineerharish.pocketlm.data.SettingsRepository
import com.engineerharish.pocketlm.data.deviceRamBytes
import com.engineerharish.pocketlm.engine.ChatTurn
import com.engineerharish.pocketlm.engine.GenEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

// ---------------------------------------------------------------- Chat

enum class Role { User, Assistant }

data class UiMessage(
    val id: Long,
    val role: Role,
    val text: String,
    val stats: String? = null,
    val streaming: Boolean = false,
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    val loadState: StateFlow<LoadState> = c.session.state
    val models: StateFlow<List<LocalModel>> = c.models.models

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices

    private var job: Job? = null
    private var nextId = 1L

    init {
        viewModelScope.launch { c.models.refresh() }
    }

    /** Load a different model from the chat header. The chat stays. */
    fun switchModel(model: LocalModel) {
        if (_generating.value) {
            _notices.tryEmit("Wait for the reply to finish, or tap stop.")
            return
        }
        viewModelScope.launch {
            if (!c.session.load(model)) _notices.tryEmit("Couldn't load ${model.displayName}.")
        }
    }

    fun refreshModels() {
        viewModelScope.launch { c.models.refresh() }
    }

    fun setDraft(text: String) {
        _draft.value = text
    }

    fun send() {
        val text = _draft.value.trim()
        if (text.isEmpty() || _generating.value) return
        _messages.update { it + UiMessage(nextId++, Role.User, text) }
        _draft.value = ""
        generate()
    }

    fun stop() {
        c.engine.stop()
        job?.cancel()
    }

    fun newChat() {
        stop()
        c.speaker.stop()
        _messages.value = emptyList()
    }

    /** Ask again: drop this reply (and anything after it) and generate a new one. */
    fun retry(id: Long) {
        if (_generating.value) return
        _messages.update { list -> list.takeWhile { it.id != id } }
        generate()
    }

    /** Edit a sent message: put it back in the box and remove it and everything after it. */
    fun edit(id: Long) {
        if (_generating.value) return
        val msg = _messages.value.firstOrNull { it.id == id } ?: return
        _draft.value = msg.text
        _messages.update { list -> list.takeWhile { it.id != id } }
    }

    fun speak(text: String) = c.speaker.speak(splitThinking(text).answer)

    private fun generate() {
        job = viewModelScope.launch {
            val ready = ensureModel() ?: return@launch
            val ms = c.settings.modelSettings(ready.model.fileName).first()
            val turns = buildTurns(ms, ready.model)
            val id = nextId++
            _messages.update { it + UiMessage(id, Role.Assistant, "", streaming = true) }
            _generating.value = true
            val reply = StringBuilder()
            try {
                c.engine.generate(turns, ms.sampling()).collect { ev ->
                    when (ev) {
                        is GenEvent.Token -> {
                            reply.append(ev.text)
                            updateMessage(id) { it.copy(text = reply.toString()) }
                        }
                        is GenEvent.Done -> updateMessage(id) {
                            it.copy(stats = String.format(Locale.US, "%.1f tok/s · %d tokens", ev.tokensPerSecond, ev.tokens))
                        }
                        is GenEvent.Error -> updateMessage(id) {
                            it.copy(text = (reply.toString() + "\n\n⚠ " + ev.message).trim())
                        }
                    }
                }
            } finally {
                updateMessage(id) { it.copy(streaming = false) }
                _generating.value = false
            }
            if (c.settings.app.first().readAloud) c.speaker.speak(splitThinking(reply.toString()).answer)
        }
    }

    private fun updateMessage(id: Long, f: (UiMessage) -> UiMessage) {
        _messages.update { list -> list.map { if (it.id == id) f(it) else it } }
    }

    private suspend fun ensureModel(): LoadState.Ready? {
        c.models.refresh()
        // Keep the current model if there is one; load() reloads it only if its memory settings changed.
        val current = (c.session.state.value as? LoadState.Ready)?.model?.let { c.models.find(it.fileName) }
        val s = c.settings.app.first()
        val pick = current
            ?: listOfNotNull(s.defaultModel, s.lastModel).firstNotNullOfOrNull { c.models.find(it) }
            ?: c.models.models.value.firstOrNull()
        if (pick == null) {
            _notices.tryEmit("No model yet. Get one from the Models tab first.")
            return null
        }
        if (!c.session.load(pick)) {
            _notices.tryEmit("Couldn't load ${pick.displayName}.")
            return null
        }
        return c.session.state.value as? LoadState.Ready
    }

    /** System prompt + as much recent chat as fits in the model's memory. */
    private fun buildTurns(ms: ModelSettings, model: LocalModel): List<ChatTurn> {
        val budgetChars = (ms.contextLength - ms.maxTokens).coerceAtLeast(256) * 3
        val history = _messages.value.filter { !it.streaming }
        val picked = ArrayDeque<ChatTurn>()
        var used = ms.systemPrompt.length
        for (m in history.asReversed()) {
            val text = if (m.role == Role.Assistant) splitThinking(m.text).answer else m.text
            if (picked.isNotEmpty() && used + text.length > budgetChars) break
            used += text.length
            picked.addFirst(ChatTurn(if (m.role == Role.User) "user" else "assistant", text))
        }
        // Qwen 3 has a built-in switch to skip thinking.
        if (!ms.thinking && model.fileName.contains("qwen3", ignoreCase = true) && picked.isNotEmpty()) {
            val last = picked.removeLast()
            picked.addLast(last.copy(content = last.content + " /no_think"))
        }
        return buildList {
            if (ms.systemPrompt.isNotBlank()) add(ChatTurn("system", ms.systemPrompt))
            addAll(picked)
        }
    }
}

// ---------------------------------------------------------------- Models list

class ModelsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val models = c.models.models
    val downloads = c.models.downloads
    val loadState = c.session.state
    val ramBytes: Long = deviceRamBytes(app)

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices

    init {
        viewModelScope.launch {
            while (isActive) {
                c.models.refresh()
                delay(if (c.models.downloads.value.any { !it.failed }) 1_000 else 5_000)
            }
        }
    }

    fun download(model: CatalogModel) {
        viewModelScope.launch {
            val app = c.settings.app.first()
            if (app.offlineOnly) {
                _notices.tryEmit("Offline only is on. Turn it off in Settings to download models.")
                return@launch
            }
            val wifiOnly = app.wifiOnlyDownloads
            runCatching { c.models.startDownload(model, wifiOnly) }
                .onSuccess { _notices.tryEmit("Downloading ${model.name}. You can leave the app.") }
                .onFailure { _notices.tryEmit("Couldn't start the download.") }
            c.models.refresh()
        }
    }

    fun cancelDownload(id: Long) {
        viewModelScope.launch {
            c.models.cancelDownload(id)
            c.models.refresh()
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _importing.value = true
            c.models.importModel(uri)
                .onSuccess { _notices.tryEmit("Added ${it.displayName}.") }
                .onFailure { _notices.tryEmit(it.message ?: "Import failed.") }
            _importing.value = false
        }
    }
}

// ---------------------------------------------------------------- One model (detail + settings)

class ModelConfigViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val c = app.container
    val fileName: String = checkNotNull(handle.get<String>("name"))
    val model: LocalModel? = c.models.find(fileName)
    val loadState = c.session.state
    val ramBytes: Long = deviceRamBytes(app)

    private val _settings = MutableStateFlow<ModelSettings?>(null)
    val settings: StateFlow<ModelSettings?> = _settings.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices

    init {
        viewModelScope.launch { _settings.value = c.settings.modelSettings(fileName).first() }
    }

    fun update(f: (ModelSettings) -> ModelSettings) {
        val current = _settings.value ?: return
        val next = f(current)
        _settings.value = next
        viewModelScope.launch { c.settings.saveModelSettings(fileName, next) }
    }

    fun reset() {
        _settings.value = ModelSettings()
        viewModelScope.launch { c.settings.clearModelSettings(fileName) }
    }

    fun startChat(onReady: () -> Unit) {
        val m = model ?: return
        viewModelScope.launch {
            if (c.session.load(m)) onReady()
            else _notices.tryEmit("Couldn't load this model. Try the Short memory length or a smaller model.")
        }
    }

    fun delete(onDone: () -> Unit) {
        val m = model ?: return
        viewModelScope.launch {
            if (c.session.isLoaded(m)) c.session.unload()
            c.models.delete(m)
            c.settings.clearModelSettings(fileName)
            onDone()
        }
    }
}

// ---------------------------------------------------------------- App settings

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val settings: StateFlow<AppSettings> = c.settings.app.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val models = c.models.models

    init {
        viewModelScope.launch { c.models.refresh() }
    }

    fun storageBytes(): Long = c.models.totalBytes()

    fun setOffline(v: Boolean) = save { c.settings.set(SettingsRepository.Keys.OFFLINE, v) }
    fun setReadAloud(v: Boolean) = save { c.settings.set(SettingsRepository.Keys.READ_ALOUD, v) }
    fun setWifiOnly(v: Boolean) = save { c.settings.set(SettingsRepository.Keys.WIFI_ONLY, v) }
    fun setDefaultModel(fileName: String?) = save { c.settings.set(SettingsRepository.Keys.DEFAULT_MODEL, fileName ?: "") }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

// ---------------------------------------------------------------- Text helpers

data class Thinking(val thoughts: String?, val done: Boolean, val answer: String)

/** Splits `<think>…</think>` (used by Qwen 3, DeepSeek R1 and others) from the answer. */
fun splitThinking(text: String): Thinking {
    val start = text.indexOf("<think>")
    if (start < 0) return Thinking(null, true, text.trim())
    val end = text.indexOf("</think>", start)
    return if (end < 0) {
        Thinking(text.substring(start + 7).trim(), false, text.substring(0, start).trim())
    } else {
        Thinking(
            text.substring(start + 7, end).trim().ifBlank { null },
            true,
            (text.substring(0, start) + text.substring(end + 8)).trim(),
        )
    }
}
