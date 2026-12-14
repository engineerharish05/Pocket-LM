package com.engineerharish.pocketlm.data

import com.engineerharish.pocketlm.engine.LlamaEngine
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface LoadState {
    data object Idle : LoadState
    data class Loading(val name: String, val progress: Float = 0f) : LoadState
    data class Ready(val model: LocalModel, val contextLength: Int, val threads: Int, val vision: Boolean = false, val loraKey: String = "", val mmprojPath: String? = null) : LoadState
    data class Failed(val name: String, val message: String) : LoadState
}

/** Which model is in memory right now. Shared by every screen. */
class ModelSession(
    private val engine: LlamaEngine,
    private val settings: SettingsRepository,
) {
    private val _state = MutableStateFlow<LoadState>(LoadState.Idle)
    val state: StateFlow<LoadState> = _state.asStateFlow()
    private val mutex = Mutex()

    /** Loads [model], or keeps it if it's already loaded with the same memory settings. */
    suspend fun load(model: LocalModel): Boolean = mutex.withLock {
        val ms = settings.modelSettings(model.fileName).first()
        val current = _state.value

        val loras = ms.loras.filter { it.enabled }.map { File(File(model.file.parentFile, "lora/" + model.fileName), it.name) to it.strength }.filter { it.first.isFile }
        val loraKey = loras.joinToString { it.first.name + it.second }
        if (current is LoadState.Ready && current.model.file == model.file && current.contextLength == ms.contextLength &&
            current.threads == ms.threads && current.loraKey == loraKey && current.mmprojPath == model.mmproj?.absolutePath) return@withLock true
        _state.value = LoadState.Loading(model.displayName)
        val ok = engine.load(model.file.absolutePath, ms.contextLength, ms.threads, model.mmproj?.absolutePath, loras.map { it.first.absolutePath to it.second }) { p -> _state.value = LoadState.Loading(model.displayName, p) }
        _state.value = if (ok) {
            LoadState.Ready(model, ms.contextLength, ms.threads, engine.hasVision, loraKey, model.mmproj?.absolutePath)
        } else {
            LoadState.Failed(
                model.displayName,
                "Couldn't open this model. It may be too big for this phone's memory, or not a valid GGUF file.",
            )
        }
        if (ok) settings.set(SettingsRepository.Keys.LAST_MODEL, model.fileName)
        ok
    }

    suspend fun unload() = mutex.withLock {
        engine.unload()
        _state.value = LoadState.Idle
    }

    fun isLoaded(model: LocalModel): Boolean =
        (state.value as? LoadState.Ready)?.model?.file == model.file
}
