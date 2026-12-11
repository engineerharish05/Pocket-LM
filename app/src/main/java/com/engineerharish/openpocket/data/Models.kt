package com.engineerharish.openpocket.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import java.util.Locale

/** A .gguf file stored on the phone. */
class LocalModel(val file: File) {
    val fileName: String get() = file.name
    val displayName: String get() = file.name.removeSuffix(".gguf").removeSuffix(".GGUF")
    val sizeBytes: Long get() = file.length()
}

/** A model the app suggests downloading from Hugging Face. */
data class CatalogModel(
    val id: String,
    val name: String,
    val maker: String,
    val repo: String,
    val fileName: String,
    val sizeBytes: Long,
    val blurb: String,
) {
    val url: String get() = "https://huggingface.co/$repo/resolve/main/$fileName?download=true"
}

val CATALOG = listOf(
    CatalogModel(
        id = "qwen2.5-0.5b",
        name = "Qwen 2.5 0.5B",
        maker = "Qwen",
        repo = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
        fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
        sizeBytes = 491_400_000L,
        blurb = "Tiny and very fast. Good for quick questions on any phone.",
    ),
    CatalogModel(
        id = "gemma-3-1b",
        name = "Gemma 3 1B",
        maker = "Google",
        repo = "ggml-org/gemma-3-1b-it-GGUF",
        fileName = "gemma-3-1b-it-Q4_K_M.gguf",
        sizeBytes = 806_100_000L,
        blurb = "Friendly all-rounder with good writing.",
    ),
    CatalogModel(
        id = "llama-3.2-1b",
        name = "Llama 3.2 1B",
        maker = "Meta",
        repo = "bartowski/Llama-3.2-1B-Instruct-GGUF",
        fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
        sizeBytes = 807_700_000L,
        blurb = "Solid everyday chat and summaries.",
    ),
    CatalogModel(
        id = "qwen3-1.7b",
        name = "Qwen 3 1.7B",
        maker = "Qwen",
        repo = "unsloth/Qwen3-1.7B-GGUF",
        fileName = "Qwen3-1.7B-Q4_K_M.gguf",
        sizeBytes = 1_100_000_000L,
        blurb = "Thinks before it answers. Best for maths, code and study help.",
    ),
)

data class DownloadInfo(
    val id: Long,
    val fileName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val failed: Boolean,
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

enum class Fit(val label: String) { Good("Runs well"), Tight("Might be slow"), TooBig("Too big") }

fun deviceRamBytes(context: Context): Long {
    val am = context.getSystemService(ActivityManager::class.java)
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return info.totalMem
}

/** Rough RAM needed to run a model: the weights plus room for the chat memory. */
fun estimateRamBytes(fileBytes: Long, contextLength: Int = 2048): Long =
    (fileBytes * 1.1).toLong() + contextLength * 120_000L

fun fitFor(fileBytes: Long, ramBytes: Long, contextLength: Int = 2048): Fit {
    if (ramBytes <= 0) return Fit.Tight
    val ratio = estimateRamBytes(fileBytes, contextLength).toDouble() / ramBytes
    return when {
        ratio < 0.35 -> Fit.Good
        ratio < 0.6 -> Fit.Tight
        else -> Fit.TooBig
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000L -> String.format(Locale.US, "%d MB", bytes / 1_000_000L)
    else -> String.format(Locale.US, "%d KB", bytes / 1_000L)
}
