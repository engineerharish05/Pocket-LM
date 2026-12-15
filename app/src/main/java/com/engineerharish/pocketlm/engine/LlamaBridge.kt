package com.engineerharish.pocketlm.engine

/** Thin JNI wrapper around llama.cpp. Use [LlamaEngine] instead of calling this directly. */
object LlamaBridge {
    init {
        System.loadLibrary("pocketlm")
    }

    /** Placeholder the vision library replaces with the picture. */
    const val MEDIA_MARKER = "<__media__>"

    const val ERR_TOKENIZE = -2
    const val ERR_TOO_LONG = -3
    const val ERR_DECODE = -4

    fun interface TokenCallback {
        /** Called with UTF-8 bytes of the next piece of text. Return false to stop. */
        fun onToken(bytes: ByteArray): Boolean
    }

    fun interface ProgressCallback {
        /** Model loading progress, 0.0 to 1.0. */
        fun onProgress(fraction: Float)
    }

    external fun nativeCancelLoad()

    external fun nativeLoad(path: String, nCtx: Int, nThreads: Int, nGpuLayers: Int, progress: ProgressCallback?): Long
    external fun nativeLoadVision(handle: Long, mmprojPath: String, nThreads: Int): Boolean
    external fun nativeAddLora(handle: Long, path: String, scale: Float): Boolean
    external fun nativeFree(handle: Long)
    external fun nativeDescribe(handle: Long): ByteArray?
    external fun nativeFormatChat(handle: Long, roles: Array<String>, contents: Array<ByteArray>): ByteArray?
    external fun nativeGenerate(
        handle: Long,
        prompt: ByteArray,
        temperature: Float,
        topP: Float,
        topK: Int,
        repeatPenalty: Float,
        maxTokens: Int,
        seed: Int,
        image: ByteArray?,
        callback: TokenCallback,
    ): Int
}
