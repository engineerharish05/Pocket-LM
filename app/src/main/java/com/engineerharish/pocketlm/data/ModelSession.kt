package com.engineerharish.pocketlm.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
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
    private val context: Context,
) {
    private val _state = MutableStateFlow<LoadState>(LoadState.Idle)
    val state: StateFlow<LoadState> = _state.asStateFlow()
    private val mutex = Mutex()
    @Volatile private var cancelRequested = false
    /** True when the last load ended because the person tapped Cancel (so no error message is needed). */
    @Volatile var lastWasCancelled = false
        private set

    /** For a model that stays where the person keeps it, this holds the open file while the model is in memory. */
    private var heldFd: ParcelFileDescriptor? = null
    private var heldMmprojFd: ParcelFileDescriptor? = null

    /** A plainer reason when the model is clearly bigger than the phone's memory. */
    private fun failureMessage(model: LocalModel): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val gb = 1024.0 * 1024 * 1024
        val total = info.totalMem
        val size = model.sizeBytes
        return if (total > 0 && size > total * 0.55) {
            String.format(java.util.Locale.US, "This model is %.1f GB and this phone has about %.1f GB of memory, so it is too big to run. Pick a smaller model (or a smaller quantized version).", size / gb, total / gb)
        } else {
            "Couldn't open this model. Try the Short memory length, close other apps, or check that it is a valid GGUF file."
        }
    }

    private val unreachable = "Pocket LM can't read this file any more. If you moved or deleted it, or turned off All files access, fix that or remove this model here and add it again."

    /** Stops a model that is still loading. */
    fun cancelLoad() {
        if (_state.value is LoadState.Loading) {
            cancelRequested = true
            engine.cancelLoad()
        }
    }

    /** Loads [model], or keeps it if it's already loaded with the same memory settings. */
    suspend fun load(model: LocalModel): Boolean = mutex.withLock {
        val ms = settings.modelSettings(model.fileName).first()
        val current = _state.value

        val loras = ms.loras.filter { it.enabled }.map { File(File(model.file.parentFile, "lora/" + model.fileName), it.name) to it.strength }.filter { it.first.isFile }
        val loraKey = loras.joinToString { it.first.name + it.second }
        if (current is LoadState.Ready && current.model.file == model.file && current.contextLength == ms.contextLength &&
            current.threads == ms.threads && current.loraKey == loraKey && current.mmprojPath == model.mmproj?.absolutePath) return@withLock true
        cancelRequested = false
        lastWasCancelled = false
        _state.value = LoadState.Loading(model.displayName)

        // A model kept in place is opened through Android's file picker permission.
        var newFd: ParcelFileDescriptor? = null
        val path: String
        if (model.isLinked && model.linkPath != null) {
            if (!File(model.linkPath!!).canRead()) {
                engine.unload(); closeHeld()
                _state.value = LoadState.Failed(model.displayName, unreachable)
                return@withLock false
            }
            path = model.linkPath!!
        } else if (model.isLinked) {
            newFd = runCatching { context.contentResolver.openFileDescriptor(Uri.parse(model.linkUri), "r") }.getOrNull()
            if (newFd == null) {
                engine.unload(); closeHeld()
                _state.value = LoadState.Failed(
                    model.displayName,
                    "Pocket LM can't reach this file any more. If you moved or deleted it, remove this model here and add it again.",
                )
                return@withLock false
            }
            path = "/proc/self/fd/${newFd.fd}"
        } else {
            path = model.file.absolutePath
        }

        // The same for an image file that stays in place.
        var newMmFd: ParcelFileDescriptor? = null
        var mmprojPath: String? = model.mmproj?.absolutePath
        if (model.mmprojIsLinked && model.mmprojLinkPath != null) {
            if (!File(model.mmprojLinkPath!!).canRead()) {
                runCatching { newFd?.close() }
                engine.unload(); closeHeld()
                _state.value = LoadState.Failed(model.displayName, "Pocket LM can't read this model's image file any more. Add the image file again from the model's page.")
                return@withLock false
            }
            mmprojPath = model.mmprojLinkPath
        } else if (model.mmprojIsLinked) {
            newMmFd = runCatching { context.contentResolver.openFileDescriptor(Uri.parse(model.mmprojLinkUri), "r") }.getOrNull()
            if (newMmFd == null) {
                runCatching { newFd?.close() }
                engine.unload(); closeHeld()
                _state.value = LoadState.Failed(
                    model.displayName,
                    "Pocket LM can't reach this model's image file any more. Add the image file again from the model's page.",
                )
                return@withLock false
            }
            mmprojPath = "/proc/self/fd/${newMmFd.fd}"
        }

        val ok = engine.load(path, ms.contextLength, ms.threads, mmprojPath, loras.map { it.first.absolutePath to it.second }) { p -> _state.value = LoadState.Loading(model.displayName, p) }
        if (cancelRequested) {
            // Cancelled: free whatever was loaded and go back to "no model".
            engine.unload()
            closeHeld()
            runCatching { newFd?.close() }
            runCatching { newMmFd?.close() }
            lastWasCancelled = true
            cancelRequested = false
            _state.value = LoadState.Idle
            return@withLock false
        }
        // The previous model (if any) was freed inside engine.load, so its file can be closed now.
        closeHeld()
        if (ok) { heldFd = newFd; heldMmprojFd = newMmFd } else { runCatching { newFd?.close() }; runCatching { newMmFd?.close() } }
        _state.value = if (ok) {
            LoadState.Ready(model, ms.contextLength, ms.threads, engine.hasVision, loraKey, model.mmproj?.absolutePath)
        } else {
            LoadState.Failed(model.displayName, failureMessage(model))
        }
        if (ok) settings.set(SettingsRepository.Keys.LAST_MODEL, model.fileName)
        ok
    }

    suspend fun unload() = mutex.withLock {
        engine.unload()
        closeHeld()
        _state.value = LoadState.Idle
    }

    private fun closeHeld() {
        runCatching { heldFd?.close() }
        runCatching { heldMmprojFd?.close() }
        heldFd = null
        heldMmprojFd = null
    }

    fun isLoaded(model: LocalModel): Boolean =
        (state.value as? LoadState.Ready)?.model?.file == model.file
}
