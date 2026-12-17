package com.engineerharish.pocketlm.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.engineerharish.pocketlm.container
import com.engineerharish.pocketlm.data.AppSettings
import com.engineerharish.pocketlm.data.CatalogModel
import com.engineerharish.pocketlm.data.NeedsCopyChoice
import com.engineerharish.pocketlm.data.Character
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.LocalModel
import com.engineerharish.pocketlm.data.MMPROJ_PREFIX
import com.engineerharish.pocketlm.data.LoraRef
import com.engineerharish.pocketlm.data.ModelSettings
import com.engineerharish.pocketlm.data.SettingsRepository
import com.engineerharish.pocketlm.data.deviceRamBytes
import com.engineerharish.pocketlm.engine.ChatTurn
import com.engineerharish.pocketlm.engine.GenEvent
import com.engineerharish.pocketlm.engine.LlamaBridge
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
import kotlinx.coroutines.flow.map
import com.engineerharish.pocketlm.data.ChatRequest
import com.engineerharish.pocketlm.data.ChatSummary
import com.engineerharish.pocketlm.data.StoredMessage

// ---------------------------------------------------------------- Chat

enum class Role { User, Assistant }

data class UiMessage(
    val id: Long,
    val role: Role,
    val text: String,
    val stats: String? = null,
    val streaming: Boolean = false,
    val image: ByteArray? = null,   // small JPEG of an attached picture
    val action: com.engineerharish.pocketlm.data.PhoneAction? = null,
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    val loadState: StateFlow<LoadState> = c.session.state
    val homeSeed: StateFlow<Int> = c.homeSeed
    val models: StateFlow<List<LocalModel>> = c.models.models
    val character: StateFlow<Character?> = kotlinx.coroutines.flow.combine(c.settings.characters, c.settings.activeCharacterId) { list, id ->
        list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
    private var chatId = java.util.UUID.randomUUID().toString()

    /** The message being edited. It stays on screen until the new text is sent. */
    private val _editingId = MutableStateFlow<Long?>(null)
    val editing: StateFlow<Boolean> = _editingId.map { it != null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _pendingImage = MutableStateFlow<ByteArray?>(null)
    val pendingImage: StateFlow<ByteArray?> = _pendingImage.asStateFlow()

    /** Reads a picture the user chose, shrinks it so the phone can handle it, and attaches it to the next message. */
    fun attachImage(uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val bytes = runCatching { shrinkImage(getApplication(), uri) }.getOrNull()
            if (bytes == null) _notices.tryEmit("Couldn't open that picture.") else _pendingImage.value = bytes
        }
    }

    fun clearImage() {
        _pendingImage.value = null
    }

    /** Pick a vision model (or tell the user how to get one) when they tap the image button. */
    fun canUseImages(): Boolean = (c.session.state.value as? LoadState.Ready)?.vision == true

    init {
        viewModelScope.launch { c.models.refresh() }
        viewModelScope.launch {
            c.draftInbox.collect { t -> if (t != null) { _draft.value = t; c.draftInbox.value = null } }
        }
        viewModelScope.launch {
            c.chatRequest.collect { r ->
                if (r == null) return@collect
                c.chatRequest.value = null
                when (r) {
                    ChatRequest.New -> newChat()
                    is ChatRequest.Open -> openChat(r.id)
                    is ChatRequest.Deleted -> if (r.id == chatId) newChat()
                }
            }
        }
    }

    /** Saves the current chat (if saving is on). Runs on its own so a stopped reply is still saved. */
    private fun persist() {
        val snapshot = _messages.value.filter { !it.streaming && it.action == null }
        val id = chatId
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (snapshot.none { it.role == Role.User }) {
                c.chats.delete(id)
                return@launch
            }
            if (!c.settings.app.first().saveHistory) return@launch
            c.chats.save(id, snapshot.map { StoredMessage(it.id, if (it.role == Role.User) "user" else "assistant", it.text, it.stats, it.image) })
        }
    }

    private fun openChat(id: String) {
        stop()
        c.speaker.stop()
        viewModelScope.launch {
            val loaded = c.chats.load(id)
            if (loaded == null) {
                _notices.tryEmit("Couldn't open that chat.")
                return@launch
            }
            chatId = id
            _messages.value = loaded.map {
                UiMessage(it.id, if (it.role == "user") Role.User else Role.Assistant, it.text, stats = it.stats, image = it.image)
            }
            nextId = (loaded.maxOfOrNull { it.id } ?: 0L) + 1
            _pendingImage.value = null
            _editingId.value = null
            _draft.value = ""
        }
    }

    /** Load a different model from the chat header. The chat stays. */
    fun cancelLoad() = c.session.cancelLoad()

    fun switchModel(model: LocalModel) {
        if (_generating.value) {
            _notices.tryEmit("Wait for the reply to finish, or tap stop.")
            return
        }
        viewModelScope.launch {
            if (!c.session.load(model) && !c.session.lastWasCancelled) _notices.tryEmit("Couldn't load ${model.displayName}.")
        }
    }

    fun refreshModels() {
        viewModelScope.launch { c.models.refresh() }
    }

    fun setDraft(text: String) {
        _draft.value = text
    }

    fun send() {
        val image = _pendingImage.value
        val text = _draft.value.trim().ifEmpty { if (image != null) "Describe this picture." else "" }
        if (text.isEmpty() || _generating.value) return
        // When editing, the old message and everything after it are replaced by the new one.
        _editingId.value?.let { eid -> _messages.update { list -> list.takeWhile { it.id != eid } } }
        _editingId.value = null
        _messages.update { it + UiMessage(nextId++, Role.User, text, image = image) }
        persist()
        _draft.value = ""
        _pendingImage.value = null
        _generating.value = true  // busy right away, before the phone-action check below
        viewModelScope.launch {
            val action = if ("phone" in c.settings.skills.first() && image == null) com.engineerharish.pocketlm.data.PhoneActions.detect(text) else null
            if (action != null) {
                _messages.update { it + UiMessage(nextId++, Role.Assistant, "I can do that. Tap the button to confirm; your phone may ask once more.", action = action) }
                _generating.value = false
            } else {
                generate()
            }
        }
    }

    fun stop() {
        c.engine.stop()
        job?.cancel()
    }

    fun newChat() {
        stop()
        c.speaker.stop()
        _editingId.value = null
        chatId = java.util.UUID.randomUUID().toString()
        _messages.value = emptyList()
        character.value?.greeting?.takeIf { it.isNotBlank() }?.let {
            _messages.value = listOf(UiMessage(nextId++, Role.Assistant, it))
        }
        _pendingImage.value = null
    }

    /** Ask again: drop this reply (and anything after it) and generate a new one. */
    fun retry(id: Long) {
        if (_generating.value) return
        cancelEdit()
        _messages.update { list -> list.takeWhile { it.id != id } }
        persist()
        generate()
    }

    /** Edit a sent message: its text (and picture) go back in the box. The chat stays as it is until you send. */
    fun edit(id: Long) {
        if (_generating.value) return
        val msg = _messages.value.firstOrNull { it.id == id && it.role == Role.User } ?: return
        _draft.value = msg.text
        _pendingImage.value = if (canUseImages()) msg.image else null
        _editingId.value = id
    }

    fun cancelEdit() {
        if (_editingId.value == null) return
        _editingId.value = null
        _draft.value = ""
        _pendingImage.value = null
    }

    fun speak(text: String) = c.speaker.speak(splitThinking(text).answer)

    private fun generate() {
        // Marked busy right away, so a second message can't start while the model is still loading.
        _generating.value = true
        if (!c.engine.tryBegin()) {
            _generating.value = false
            _notices.tryEmit("Another reply is still running (Prompt Lab or Benchmark). Stop it there first.")
            return
        }
        job = viewModelScope.launch {
            try {
                runGeneration()
            } finally {
                c.engine.end()
                _generating.value = false
            }
        }
    }

    private suspend fun runGeneration() {
        run {
            val ready = ensureModel() ?: return
            val ms = c.settings.modelSettings(ready.model.fileName).first()
            val skills = c.settings.skills.first()
            var system = character.value?.instructions ?: ms.systemPrompt
            if ("datetime" in skills) system = (system + "\n" + com.engineerharish.pocketlm.data.Skills.dateTimeLine()).trim()
            c.settings.customSkills.first().filter { "custom:" + it.id in skills }.forEach {
                system = (system + "\n\nSkill \"" + it.name + "\":\n" + it.content).trim()
            }
            val turns = buildTurns(ms.copy(systemPrompt = system), ready.model).toMutableList()
            val lastUser = turns.indexOfLast { it.role == "user" }
            if (lastUser >= 0) {
                val raw = _messages.value.lastOrNull { it.role == Role.User }?.text.orEmpty()
                val extras = mutableListOf<String>()
                if ("calculator" in skills) com.engineerharish.pocketlm.data.Skills.calculate(raw)?.let { extras += "Calculator result (exact): $it" }
                if ("websearch" in skills && !c.settings.app.first().offlineOnly && raw.length > 3)
                    com.engineerharish.pocketlm.data.Skills.webSearch(raw)?.let { extras += "Web results:\n$it" }
                if ("wikipedia" in skills && !c.settings.app.first().offlineOnly && raw.length > 3)
                    com.engineerharish.pocketlm.data.Skills.wikipedia(raw)?.let { extras += "Wikipedia says: $it" }
                if (extras.isNotEmpty()) turns[lastUser] = turns[lastUser].copy(content = turns[lastUser].content + "\n\n[" + extras.joinToString(" ") + "]")
            }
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
                persist()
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
            if (!c.session.lastWasCancelled) _notices.tryEmit("Couldn't load ${pick.displayName}.")
            return null
        }
        return c.session.state.value as? LoadState.Ready
    }

    /** System prompt + as much recent chat as fits in the model's memory. */
    private fun buildTurns(ms: ModelSettings, model: LocalModel): List<ChatTurn> {
        val budgetChars = (ms.contextLength - ms.maxTokens).coerceAtLeast(256) * 3
        val history = _messages.value.filter { !it.streaming && it.action == null }
        val vision = (c.session.state.value as? LoadState.Ready)?.vision == true
        val lastImageId = if (vision) history.lastOrNull { it.image != null }?.id else null
        val picked = ArrayDeque<ChatTurn>()
        var used = ms.systemPrompt.length
        for (m in history.asReversed()) {
            val text = if (m.role == Role.Assistant) splitThinking(m.text).answer else m.text
            if (picked.isNotEmpty() && used + text.length > budgetChars) break
            used += text.length
            val withImage = m.id == lastImageId
            picked.addFirst(
                ChatTurn(
                    if (m.role == Role.User) "user" else "assistant",
                    if (withImage) "${LlamaBridge.MEDIA_MARKER}\n$text" else text,
                    if (withImage) m.image else null,
                ),
            )
        }
        // Qwen 3 has a built-in switch to skip thinking.
        if (!ms.thinking && model.fileName.contains("qwen3", ignoreCase = true) && picked.isNotEmpty()) {
            val last = picked.removeLast()
            picked.addLast(last.copy(content = last.content + " /no_think"))
        }
        while (picked.firstOrNull()?.role == "assistant") picked.removeFirst()  // a greeting alone can't start the prompt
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
        viewModelScope.launch { c.models.problems.collect { _notices.tryEmit(it) } }
        viewModelScope.launch {
            while (isActive) {
                c.models.refresh()
                delay(if (c.models.downloads.value.any { !it.failed }) 1_000 else 5_000)
            }
        }
    }

    // ---- Hugging Face search
    val hfResults = MutableStateFlow<List<com.engineerharish.pocketlm.data.HfModel>>(emptyList())
    val hfFiles = MutableStateFlow<Pair<String, List<com.engineerharish.pocketlm.data.HfFile>>?>(null)
    val hfBusy = MutableStateFlow(false)

    private suspend fun online(): Boolean {
        if (c.settings.app.first().offlineOnly) {
            _notices.tryEmit("Offline only is on. Turn it off in Settings to search or download.")
            return false
        }
        return true
    }

    fun searchHf(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            if (!online()) return@launch
            hfBusy.value = true
            hfFiles.value = null
            com.engineerharish.pocketlm.data.HuggingFace.search(query)
                .onSuccess { hfResults.value = it; if (it.isEmpty()) _notices.tryEmit("Nothing found.") }
                .onFailure { _notices.tryEmit("Couldn't reach Hugging Face. Check your internet.") }
            hfBusy.value = false
        }
    }

    fun openHfRepo(repo: String) {
        viewModelScope.launch {
            if (!online()) return@launch
            hfBusy.value = true
            com.engineerharish.pocketlm.data.HuggingFace.files(repo)
                .onSuccess { hfFiles.value = repo to it; if (it.isEmpty()) _notices.tryEmit("No GGUF files in that repo.") }
                .onFailure { _notices.tryEmit("Couldn't load that model's files.") }
            hfBusy.value = false
        }
    }

    fun closeHfRepo() { hfFiles.value = null }

    fun downloadHf(repo: String, file: com.engineerharish.pocketlm.data.HfFile) {
        download(CatalogModel(repo + file.name, file.name, repo.substringBefore('/'), repo, file.name, file.sizeBytes, ""))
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

    /** Cancels a model download by file name, including its image (mmproj) file if it has one. */
    fun cancelDownloadsFor(fileName: String) {
        viewModelScope.launch {
            downloads.value
                .filter { it.fileName == fileName || it.fileName == MMPROJ_PREFIX + fileName }
                .forEach { c.models.cancelDownload(it.id) }
            c.models.refresh()
        }
    }

    /** A file that can't be used where it is: waits for the person to choose between allowing access and copying. */
    private val _copyOffer = MutableStateFlow<Uri?>(null)
    val copyOffer: StateFlow<Uri?> = _copyOffer.asStateFlow()
    fun dismissCopyOffer() { _copyOffer.value = null }

    fun importModel(uri: Uri, allowCopy: Boolean = false) {
        _copyOffer.value = null
        viewModelScope.launch {
            _importing.value = true
            c.models.importModel(uri, allowCopy)
                .onSuccess { _notices.tryEmit("Added ${it.displayName}.") }
                .onFailure { if (it is NeedsCopyChoice) _copyOffer.value = uri else _notices.tryEmit(it.message ?: "Import failed.") }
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
    fun cancelLoad() = c.session.cancelLoad()
    /** True while a character is chosen: its instructions replace this model's Personality text. */
    val characterActive: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(c.settings.characters, c.settings.activeCharacterId) { list, id ->
        id != null && list.any { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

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
            else if (!c.session.lastWasCancelled) _notices.tryEmit("Couldn't load this model. Try the Short memory length or a smaller model.")
        }
    }

    fun addLora(uri: Uri) {
        val m = model ?: return
        viewModelScope.launch {
            c.models.importLora(m, uri)
                .onSuccess { name ->
                    update { it.copy(loras = it.loras.filter { l -> l.name != name } + LoraRef(name)) }
                    _notices.tryEmit("Added. It applies the next time the model loads.")
                }
                .onFailure { _notices.tryEmit(it.message ?: "Couldn't add that file.") }
        }
    }

    fun removeLora(name: String) {
        val m = model ?: return
        java.io.File(c.models.loraDir(m), name).delete()
        update { it.copy(loras = it.loras.filter { l -> l.name != name }) }
    }

    private val _copyOffer = MutableStateFlow<Uri?>(null)
    val copyOffer: StateFlow<Uri?> = _copyOffer.asStateFlow()
    fun dismissCopyOffer() { _copyOffer.value = null }

    fun importProjector(uri: Uri, allowCopy: Boolean = false, onDone: () -> Unit) {
        val m = model ?: return
        _copyOffer.value = null
        viewModelScope.launch {
            c.models.importProjector(m, uri, allowCopy)
                .onSuccess {
                    _notices.tryEmit("Image support added. It turns on next time the model loads.")
                    if (c.session.isLoaded(m)) c.session.unload()
                    onDone()
                }
                .onFailure { if (it is NeedsCopyChoice) _copyOffer.value = uri else _notices.tryEmit(it.message ?: "Couldn't add that file.") }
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

// ---------------------------------------------------------------- Benchmark and Prompt Lab

data class BenchResult(val model: String, val tokensPerSecond: Double)

class LabViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val loadState = c.session.state
    val models = c.models.models

    // Prompt Lab
    val output = MutableStateFlow("")
    val running = MutableStateFlow(false)
    // Benchmark
    val history = c.settings.bench.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun clearHistory() { viewModelScope.launch { c.settings.clearBench() } }
    val notice = MutableSharedFlow<String>(extraBufferCapacity = 4)
    private var job: Job? = null

    init { viewModelScope.launch { c.models.refresh() } }

    private suspend fun ensure(): LoadState.Ready? {
        (c.session.state.value as? LoadState.Ready)?.let { return it }
        val s = c.settings.app.first()
        val pick = listOfNotNull(s.defaultModel, s.lastModel).firstNotNullOfOrNull { c.models.find(it) }
            ?: c.models.models.value.firstOrNull()
        if (pick == null) { notice.tryEmit("Download a model first (Models tab)."); return null }
        if (!c.session.load(pick)) { if (!c.session.lastWasCancelled) notice.tryEmit("Couldn't load ${pick.displayName}."); return null }
        return c.session.state.value as? LoadState.Ready
    }

    fun runLab(instruction: String, text: String, temperature: Float, maxTokens: Int) {
        if (running.value || text.isBlank()) return
        if (!c.engine.tryBegin()) { notice.tryEmit("A chat reply is still running. Wait for it or stop it first."); return }
        running.value = true
        job = viewModelScope.launch {
            val ready = ensure()
            if (ready == null) { running.value = false; c.engine.end(); return@launch }
            output.value = ""
            val sb = StringBuilder()
            val params = ready.model.let { c.settings.modelSettings(it.fileName).first() }.sampling().copy(temperature = temperature, maxTokens = maxTokens)
            try {
                c.engine.generate(listOf(ChatTurn("user", "$instruction\n\n$text")), params).collect { ev ->
                    when (ev) {
                        is GenEvent.Token -> { sb.append(ev.text); output.value = splitThinking(sb.toString()).answer }
                        is GenEvent.Error -> output.value = ev.message
                        else -> {}
                    }
                }
            } finally { running.value = false; c.engine.end() }
        }
    }

    fun stopLab() { c.engine.stop(); job?.cancel() }

    fun runBenchmark() {
        if (running.value) return
        if (!c.engine.tryBegin()) { notice.tryEmit("A chat reply is still running. Wait for it or stop it first."); return }
        running.value = true
        job = viewModelScope.launch {
            val ready = ensure()
            if (ready == null) { running.value = false; c.engine.end(); return@launch }
            var tps = 0.0
            try {
                val params = com.engineerharish.pocketlm.engine.SamplingParams(0f, 0.9f, 40, 1.0f, 96)
                c.engine.generate(listOf(ChatTurn("user", "Write a short paragraph about how a transistor works.")), params).collect { ev ->
                    if (ev is GenEvent.Done) tps = ev.tokensPerSecond
                    if (ev is GenEvent.Error) notice.tryEmit(ev.message)
                }
            } finally { running.value = false; c.engine.end() }
            if (tps > 0) c.settings.addBench(com.engineerharish.pocketlm.data.BenchRun(ready.model.displayName, tps, System.currentTimeMillis()))
        }
    }
}

class ToolsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val skills = c.settings.skills.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val offline = c.settings.app.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    fun setSkill(id: String, on: Boolean) { viewModelScope.launch { c.settings.setSkill(id, on) } }
    val custom = c.settings.customSkills.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val message = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val loading = MutableStateFlow(false)

    fun addFromUrl(url: String) {
        val u = url.trim()
        viewModelScope.launch {
            if (c.settings.app.first().offlineOnly) { message.tryEmit("Offline only is on. Turn it off in Settings first."); return@launch }
            if (!u.startsWith("https://")) { message.tryEmit("The link must start with https://"); return@launch }
            if (custom.value.any { it.url == u }) { message.tryEmit("That skill is already added."); return@launch }
            loading.value = true
            val text = com.engineerharish.pocketlm.data.Skills.fetchText(u)
            loading.value = false
            if (text == null) { message.tryEmit("Couldn't read that link."); return@launch }
            val name = u.removePrefix("https://").substringBefore('?').trimEnd('/').substringAfterLast('/').substringBeforeLast('.').ifBlank { "Skill" }.take(30)
            val id = System.currentTimeMillis().toString()
            c.settings.saveCustomSkills(custom.value + com.engineerharish.pocketlm.data.CustomSkill(id, name, u, text))
            c.settings.setSkill("custom:$id", true)
        }
    }

    fun removeCustom(id: String) {
        viewModelScope.launch { c.settings.saveCustomSkills(custom.value.filter { it.id != id }); c.settings.setSkill("custom:$id", false) }
    }
    fun sendToChat(text: String) { c.draftInbox.value = text }
}

// ---------------------------------------------------------------- Characters

class CharactersViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val characters = c.settings.characters.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activeId = c.settings.activeCharacterId.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun use(id: String?) {
        viewModelScope.launch { c.settings.set(SettingsRepository.Keys.ACTIVE_CHARACTER, id ?: "") }
    }

    fun addFromStore(ch: Character) {
        viewModelScope.launch {
            val list = characters.value
            if (list.none { it.id == ch.id }) c.settings.saveCharacters(list + ch)
        }
    }

    fun save(ch: Character) {
        viewModelScope.launch {
            val list = characters.value
            c.settings.saveCharacters(if (list.any { it.id == ch.id }) list.map { if (it.id == ch.id) ch else it } else list + ch)
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            c.settings.saveCharacters(characters.value.filter { it.id != id })
            if (activeId.value == id) c.settings.set(SettingsRepository.Keys.ACTIVE_CHARACTER, "")
        }
    }
}

// ---------------------------------------------------------------- App settings

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val _chats = MutableStateFlow<List<ChatSummary>>(emptyList())
    val chats: StateFlow<List<ChatSummary>> = _chats.asStateFlow()
    val saving: StateFlow<Boolean> = c.settings.app.map { it.saveHistory }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    init { refresh() }

    fun refresh() { viewModelScope.launch { _chats.value = c.chats.list() } }
    fun delete(id: String) { viewModelScope.launch { c.chats.delete(id); c.chatRequest.value = ChatRequest.Deleted(id); refresh() } }
    fun rename(id: String, title: String) { viewModelScope.launch { c.chats.rename(id, title); refresh() } }
    fun deleteAll() { viewModelScope.launch { c.chats.deleteAll(); c.chatRequest.value = ChatRequest.New; refresh() } }
    fun open(id: String) { c.chatRequest.value = ChatRequest.Open(id) }

    /** Builds a plain-text copy of a chat (pictures are not included) and hands it to [onText]. */
    fun export(id: String, title: String, onText: (String) -> Unit) {
        viewModelScope.launch {
            val msgs = c.chats.load(id) ?: return@launch
            val text = buildString {
                append(title).append("\n")
                append("Exported from Pocket LM\n\n")
                for (m in msgs) {
                    if (m.role == "user") append("You: ").append(m.text)
                    else append("AI: ").append(splitThinking(m.text).answer)
                    append("\n\n")
                }
            }.trim()
            onText(text)
        }
    }
}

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
    fun setSaveHistory(v: Boolean) = save { c.settings.set(SettingsRepository.Keys.SAVE_HISTORY, v) }
    fun setDefaultModel(fileName: String?) = save { c.settings.set(SettingsRepository.Keys.DEFAULT_MODEL, fileName ?: "") }
    fun resetSettings() = save { c.settings.clearAll() }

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

/** Loads a picture, scales it so the longest side is at most 768 px, and returns it as JPEG bytes. */
fun shrinkImage(context: android.content.Context, uri: Uri, maxSide: Int = 768): ByteArray? {
    val resolver = context.contentResolver
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
    val out = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
    val stream = java.io.ByteArrayOutputStream()
    out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, stream)
    return stream.toByteArray()
}
