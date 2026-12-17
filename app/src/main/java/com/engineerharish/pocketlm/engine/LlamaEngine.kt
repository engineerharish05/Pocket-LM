package com.engineerharish.pocketlm.engine

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.random.Random

data class ChatTurn(val role: String, val content: String, val image: ByteArray? = null)

data class SamplingParams(
    val temperature: Float,
    val topP: Float,
    val topK: Int,
    val repeatPenalty: Float,
    val maxTokens: Int,
)

sealed interface GenEvent {
    data class Token(val text: String) : GenEvent
    data class Done(val tokens: Int, val tokensPerSecond: Double) : GenEvent
    data class Error(val message: String) : GenEvent
}

/**
 * Runs llama.cpp on one dedicated background thread, so the UI never freezes
 * and native calls never overlap.
 */
class LlamaEngine {
    private val dispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "llama-engine")
    }.asCoroutineDispatcher()

    private var handle = 0L

    @Volatile
    private var stopRequested = false

    var description: String? = null
        private set

    var hasVision = false
        private set

    suspend fun load(path: String, contextLength: Int, threads: Int, mmprojPath: String? = null, loras: List<Pair<String, Float>> = emptyList(), onProgress: (Float) -> Unit = {}): Boolean = withContext(dispatcher) {
        freeInternal()
        val h = LlamaBridge.nativeLoad(path, contextLength, threads, 0) { p -> onProgress(p) }
        if (h == 0L) return@withContext false
        handle = h
        loras.forEach { (p, scale) -> LlamaBridge.nativeAddLora(h, p, scale) }
        hasVision = mmprojPath != null && LlamaBridge.nativeLoadVision(h, mmprojPath, threads)
        description = LlamaBridge.nativeDescribe(h)?.toString(Charsets.UTF_8)
        true
    }

    /** Asks a model that is still loading to stop. Safe to call from any thread. */
    fun cancelLoad() = LlamaBridge.nativeCancelLoad()

    suspend fun unload() = withContext(dispatcher) { freeInternal() }

    private fun freeInternal() {
        if (handle != 0L) {
            LlamaBridge.nativeFree(handle)
            handle = 0L
            description = null
            hasVision = false
        }
    }

    fun stop() {
        stopRequested = true
    }

    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Only one reply can run at a time (Chat, Prompt Lab or Benchmark). Returns false if another one is running. */
    fun tryBegin(): Boolean = busy.compareAndSet(false, true)
    fun end() { busy.set(false) }

    fun generate(turns: List<ChatTurn>, params: SamplingParams): Flow<GenEvent> = channelFlow {
        withContext(dispatcher) {
            if (handle == 0L) {
                send(GenEvent.Error("No model loaded."))
                return@withContext
            }
            stopRequested = false
            val prompt = LlamaBridge.nativeFormatChat(
                handle,
                turns.map { it.role }.toTypedArray(),
                turns.map { it.content.toByteArray(Charsets.UTF_8) }.toTypedArray(),
            )
            if (prompt == null) {
                send(GenEvent.Error("This model's chat format isn't supported yet."))
                return@withContext
            }
            val start = System.nanoTime()
            val n = LlamaBridge.nativeGenerate(
                handle, prompt,
                params.temperature, params.topP, params.topK, params.repeatPenalty,
                params.maxTokens, Random.nextInt(),
                turns.lastOrNull { it.image != null }?.takeIf { hasVision }?.image,
            ) { bytes ->
                trySend(GenEvent.Token(String(bytes, Charsets.UTF_8)))
                !stopRequested && isActive
            }
            when (n) {
                LlamaBridge.ERR_TOO_LONG -> send(GenEvent.Error("This chat is longer than the model's memory. Start a new chat or pick a longer memory length."))
                LlamaBridge.ERR_TOKENIZE -> send(GenEvent.Error("Couldn't read the message."))
                LlamaBridge.ERR_DECODE -> send(GenEvent.Error("The model stopped unexpectedly. Try a shorter memory length."))
                else -> {
                    val seconds = (System.nanoTime() - start) / 1e9
                    send(GenEvent.Done(n, if (seconds > 0) n / seconds else 0.0))
                }
            }
        }
    }.buffer(Channel.UNLIMITED)
}
