package com.engineerharish.pocketlm.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import java.util.Locale

/** A .gguf file stored on the phone. */
class LocalModel(val file: File) {
    /** True when the model stays where the person keeps it and [file] is only a small link to it. */
    val isLinked: Boolean get() = file.name.endsWith(LINK_SUFFIX)
    private val link: org.json.JSONObject? by lazy {
        if (isLinked) runCatching { org.json.JSONObject(file.readText()) }.getOrNull() else null
    }
    val linkUri: String? get() = link?.optString("uri")?.takeIf { it.isNotBlank() }
    /** Real location of the file, when Android's "All files access" was used to link it. */
    val linkPath: String? get() = link?.optString("path")?.takeIf { it.isNotBlank() }

    /** Image projector file that lets this model see pictures, if one is installed. */
    val mmproj: File? get() = File(file.parentFile, MMPROJ_PREFIX + fileName).takeIf { it.isFile }
        ?: File(file.parentFile, MMPROJ_PREFIX + fileName + LINK_SUFFIX).takeIf { it.isFile }
    /** True when the image file also stays where the person keeps it. */
    val mmprojIsLinked: Boolean get() = mmproj?.name?.endsWith(LINK_SUFFIX) == true
    val mmprojLinkUri: String? get() = mmprojLinkField("uri")
    val mmprojLinkPath: String? get() = mmprojLinkField("path")
    private fun mmprojLinkField(key: String): String? = mmproj?.takeIf { it.name.endsWith(LINK_SUFFIX) }?.let { f ->
        runCatching { org.json.JSONObject(f.readText()).optString(key) }.getOrNull()?.takeIf { it.isNotBlank() }
    }
    val canSeeImages: Boolean get() = mmproj != null
    val fileName: String get() = file.name.removeSuffix(LINK_SUFFIX)
    val displayName: String get() = fileName.removeSuffix(".gguf").removeSuffix(".GGUF")
    val sizeBytes: Long get() = if (isLinked) (link?.optLong("size") ?: 0L) else file.length()
}

/** A model kept in place is stored as "name.gguf.link": a tiny file that remembers where the real file is. */
const val LINK_SUFFIX = ".link"

const val MMPROJ_PREFIX = "mmproj-"

/** A model the app suggests downloading from Hugging Face. */
data class CatalogModel(
    val id: String,
    val name: String,
    val maker: String,
    val repo: String,
    val fileName: String,
    val sizeBytes: Long,
    val blurb: String,
    val mmprojFile: String? = null,   // projector file name in the same repo (vision models)
    val mmprojBytes: Long = 0,
) {
    val url: String get() = "https://huggingface.co/$repo/resolve/main/$fileName?download=true"
    val mmprojUrl: String? get() = mmprojFile?.let { "https://huggingface.co/$repo/resolve/main/$it?download=true" }
    val isVision: Boolean get() = mmprojFile != null
    val totalBytes: Long get() = sizeBytes + mmprojBytes
}

val CATALOG = listOf(
    CatalogModel(
        id = "smolvlm-500m",
        name = "SmolVLM 500M",
        maker = "Hugging Face",
        repo = "ggml-org/SmolVLM-500M-Instruct-GGUF",
        fileName = "SmolVLM-500M-Instruct-Q8_0.gguf",
        sizeBytes = 436_800_000L,
        blurb = "Sees images. Tiny, so it's fast. Great for trying image chat.",
        mmprojFile = "mmproj-SmolVLM-500M-Instruct-Q8_0.gguf",
        mmprojBytes = 108_800_000L,
    ),
    CatalogModel(
        id = "smolvlm2-2.2b",
        name = "SmolVLM2 2.2B",
        maker = "Hugging Face",
        repo = "ggml-org/SmolVLM2-2.2B-Instruct-GGUF",
        fileName = "SmolVLM2-2.2B-Instruct-Q4_K_M.gguf",
        sizeBytes = 1_100_000_000L,
        blurb = "Sees images and reads text in them. Better answers, needs more memory.",
        mmprojFile = "mmproj-SmolVLM2-2.2B-Instruct-Q8_0.gguf",
        mmprojBytes = 592_500_000L,
    ),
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
    CatalogModel(
        id = "qwen2.5-1.5b",
        name = "Qwen 2.5 1.5B",
        maker = "Qwen",
        repo = "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
        fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        sizeBytes = 1_120_000_000L,
        blurb = "A clear step up from 0.5B. Good answers and still quick on most phones.",
    ),
    CatalogModel(
        id = "qwen2.5-3b",
        name = "Qwen 2.5 3B",
        maker = "Qwen",
        repo = "Qwen/Qwen2.5-3B-Instruct-GGUF",
        fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
        sizeBytes = 2_100_000_000L,
        blurb = "Strong all-rounder for chat, writing and study. Needs a phone with 6 GB+ memory.",
    ),
    CatalogModel(
        id = "qwen3-4b",
        name = "Qwen 3 4B",
        maker = "Qwen",
        repo = "unsloth/Qwen3-4B-GGUF",
        fileName = "Qwen3-4B-Q4_K_M.gguf",
        sizeBytes = 2_500_000_000L,
        blurb = "Thinks before it answers. Best quality here for maths, code and reasoning. Needs 8 GB memory.",
    ),
    CatalogModel(
        id = "llama-3.2-3b",
        name = "Llama 3.2 3B",
        maker = "Meta",
        repo = "bartowski/Llama-3.2-3B-Instruct-GGUF",
        fileName = "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
        sizeBytes = 2_000_000_000L,
        blurb = "Much better than the 1B Llama for everyday chat and summaries.",
    ),
    CatalogModel(
        id = "phi-3.5-mini",
        name = "Phi 3.5 mini",
        maker = "Microsoft",
        repo = "bartowski/Phi-3.5-mini-instruct-GGUF",
        fileName = "Phi-3.5-mini-instruct-Q4_K_M.gguf",
        sizeBytes = 2_400_000_000L,
        blurb = "Small but sharp at reasoning and study questions. Needs 6 GB+ memory.",
    ),
    CatalogModel(
        id = "qwen2.5-coder-1.5b",
        name = "Qwen 2.5 Coder 1.5B",
        maker = "Qwen",
        repo = "Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF",
        fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
        sizeBytes = 1_120_000_000L,
        blurb = "Made for writing and explaining code.",
    ),
    CatalogModel(
        id = "gemma-3-4b",
        name = "Gemma 3 4B",
        maker = "Google",
        repo = "ggml-org/gemma-3-4b-it-GGUF",
        fileName = "gemma-3-4b-it-Q4_K_M.gguf",
        sizeBytes = 2_500_000_000L,
        blurb = "Good writing, and it sees images. Needs 8 GB memory.",
        mmprojFile = "mmproj-model-f16.gguf",
        mmprojBytes = 851_300_000L,
    ),
)

data class DownloadInfo(
    val id: Long,
    val fileName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val failed: Boolean,
    /** The file is fully downloaded and is being checked against Hugging Face's checksum. */
    val checking: Boolean = false,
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
