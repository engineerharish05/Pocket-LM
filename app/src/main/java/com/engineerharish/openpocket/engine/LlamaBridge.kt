package com.engineerharish.openpocket.engine

/** Thin JNI wrapper around llama.cpp. Use [LlamaEngine] instead of calling this directly. */
object LlamaBridge {
    init {
        System.loadLibrary("openpocket")
    }

    const val ERR_TOKENIZE = -2
    const val ERR_TOO_LONG = -3
    const val ERR_DECODE = -4

    fun interface TokenCallback {
        /** Called with UTF-8 bytes of the next piece of text. Return false to stop. */
        fun onToken(bytes: ByteArray): Boolean
    }

    external fun nativeLoad(path: String, nCtx: Int, nThreads: Int, nGpuLayers: Int): Long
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
        callback: TokenCallback,
    ): Int
}
