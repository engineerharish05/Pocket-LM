package com.engineerharish.pocketlm.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keeps track of model files on the phone. Downloads go through Android's
 * DownloadManager, so they keep running when the app is closed.
 */
class ModelRepository(private val context: Context) {

    val dir: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "models").apply { mkdirs() }

    private val downloadManager = context.getSystemService(DownloadManager::class.java)

    private val _models = MutableStateFlow<List<LocalModel>>(emptyList())
    val models: StateFlow<List<LocalModel>> = _models.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadInfo>>(emptyList())
    val downloads: StateFlow<List<DownloadInfo>> = _downloads.asStateFlow()

    /** Things the person should hear about (for example a download that failed its checksum). */
    val problems = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    private val verifying = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** Rescans the models folder and download progress. Safe to call often. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        pollDownloads()
        _models.value = dir.listFiles { f -> f.isFile && f.name.endsWith(".gguf", ignoreCase = true) && !f.name.startsWith(MMPROJ_PREFIX) }
            ?.sortedBy { it.name.lowercase() }
            ?.map { LocalModel(it) }
            ?: emptyList()
    }

    fun find(fileName: String): LocalModel? =
        File(dir, fileName).takeIf { it.isFile }?.let { LocalModel(it) }

    fun totalBytes(): Long = _models.value.sumOf { it.sizeBytes }

    fun startDownload(model: CatalogModel, wifiOnly: Boolean): Long {
        val id = enqueue(model.url, model.fileName, wifiOnly)
        // Vision models come with a second file (the image projector), saved next to the model.
        model.mmprojUrl?.let { enqueue(it, MMPROJ_PREFIX + model.fileName, wifiOnly) }
        return id
    }

    private fun enqueue(url: String, name: String, wifiOnly: Boolean): Long {
        require(url.startsWith("https://")) { "Downloads must use https." }
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setDescription("Model download")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, "models", name + PART_SUFFIX)
            .setAllowedOverMetered(!wifiOnly)
            .setAllowedOverRoaming(false)
        return downloadManager.enqueue(request)
    }

    /** Adds an image projector file the user picked, linking it to [model]. */
    suspend fun importProjector(model: LocalModel, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(dir, MMPROJ_PREFIX + model.fileName)
            val input = context.contentResolver.openInputStream(uri) ?: error("Couldn't open that file.")
            input.use { inp ->
                val magic = ByteArray(4)
                require(inp.read(magic) == 4 && String(magic, Charsets.US_ASCII) == "GGUF") { "That file isn't a GGUF file." }
                target.outputStream().use { out -> out.write(magic); inp.copyTo(out, 1 shl 20) }
            }
            Unit
        }
    }

    /**
     * Checks a finished download and moves it into place. It must start with "GGUF", and when it came from
     * Hugging Face its SHA-256 must match the checksum Hugging Face publishes. A bad file is deleted.
     */
    private fun finishDownload(part: File, target: File, title: String, url: String?) {
        val isGguf = runCatching {
            part.inputStream().use { i -> ByteArray(4).also { b -> i.read(b) }.toString(Charsets.US_ASCII) == "GGUF" }
        }.getOrDefault(false)
        if (!isGguf) {
            part.delete()
            problems.tryEmit("$title wasn't a valid model file, so it was deleted. Please try the download again.")
            return
        }
        val expected = url?.let { expectedSha256(it) }
        if (expected != null) {
            val actual = runCatching { sha256Of(part) }.getOrNull()
            if (actual != null && actual != expected) {
                part.delete()
                problems.tryEmit("$title didn't match Hugging Face's checksum (the download was damaged), so it was deleted. Please download it again.")
                return
            }
        }
        if (target.exists()) target.delete()
        part.renameTo(target)
    }

    /** Hugging Face puts the file's SHA-256 in the X-Linked-Etag header of its first reply. Null when unavailable. */
    private fun expectedSha256(url: String): String? = runCatching {
        val u = java.net.URL(url)
        if (u.protocol != "https" || u.host != "huggingface.co") return@runCatching null
        val c = u.openConnection() as java.net.HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.requestMethod = "HEAD"
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.setRequestProperty("User-Agent", "PocketLM-Android")
            val tag = c.getHeaderField("X-Linked-Etag") ?: c.getHeaderField("x-linked-etag")
            tag?.trim()?.removePrefix("W/")?.trim('"')?.lowercase()?.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    private fun sha256Of(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { inp ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                val n = inp.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun cancelDownload(id: Long) {
        downloadManager.remove(id)
    }

    private fun pollDownloads() {
        val active = mutableListOf<DownloadInfo>()
        downloadManager.query(DownloadManager.Query())?.use { c ->
            val idCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val titleCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
            val statusCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val doneCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val uriCol = c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val title = c.getString(titleCol) ?: continue
                if (!title.endsWith(".gguf", ignoreCase = true)) continue
                when (c.getInt(statusCol)) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        // Move the finished file into place, then forget the download entry.
                        val part = File(dir, title + PART_SUFFIX)
                        if (!part.exists()) {
                            downloadManager.remove(id)
                        } else if (verifying.add(title)) {
                            active += DownloadInfo(id, title, c.getLong(totalCol), c.getLong(totalCol), failed = false, checking = true)
                            try {
                                finishDownload(part, File(dir, title), title, c.getString(uriCol))
                            } finally {
                                verifying.remove(title)
                                downloadManager.remove(id)
                            }
                            active.removeAll { it.id == id }
                        } else {
                            // Another refresh is already checking this file.
                            active += DownloadInfo(id, title, c.getLong(totalCol), c.getLong(totalCol), failed = false, checking = true)
                        }
                    }
                    DownloadManager.STATUS_FAILED ->
                        active += DownloadInfo(id, title, c.getLong(doneCol), c.getLong(totalCol), failed = true)
                    else ->
                        active += DownloadInfo(id, title, c.getLong(doneCol), c.getLong(totalCol), failed = false)
                }
            }
        }
        _downloads.value = active
    }

    /** Copies a .gguf file the user picked (from Downloads, a USB drive, etc.) into the app. */
    suspend fun importModel(uri: Uri): Result<LocalModel> = withContext(Dispatchers.IO) {
        runCatching {
            val name = displayName(uri) ?: "imported-${System.currentTimeMillis()}.gguf"
            require(name.endsWith(".gguf", ignoreCase = true)) { "Please pick a .gguf file." }
            require(!name.startsWith(MMPROJ_PREFIX, ignoreCase = true)) { "That is an image file (mmproj). Open its model, then use Add image file." }
            val target = File(dir, name)
            val tmp = File(dir, "$name.importing")
            val size = sizeOf(uri)
            if (size > 0) {
                val free = dir.usableSpace
                require(free > size + (50L shl 20)) {
                    "Not enough free space. This file needs about ${formatBytes(size)} and only ${formatBytes(free)} is free."
                }
            }
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Couldn't open that file.")
            input.use { inp ->
                val magic = ByteArray(4)
                require(inp.read(magic) == 4 && String(magic, Charsets.US_ASCII) == "GGUF") {
                    "That file isn't a GGUF model."
                }
                tmp.outputStream().use { out ->
                    out.write(magic)
                    inp.copyTo(out, 1 shl 20)
                }
            }
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Couldn't save the model." }
            refresh()
            LocalModel(target)
        }.onFailure {
            dir.listFiles { f -> f.name.endsWith(".importing") }?.forEach { it.delete() }
        }
    }

    private fun sizeOf(uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    fun loraDir(model: LocalModel): File = File(dir, "lora/" + model.fileName).apply { mkdirs() }

    /** Copies a LoRA fine-tune file (.gguf) the user picked and returns its name. */
    suspend fun importLora(model: LocalModel, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val name = displayName(uri) ?: "adapter-${System.currentTimeMillis()}.gguf"
            require(name.endsWith(".gguf", true)) { "Please pick a LoRA .gguf file." }
            val target = File(loraDir(model), name)
            val input = context.contentResolver.openInputStream(uri) ?: error("Couldn't open that file.")
            input.use { inp ->
                val magic = ByteArray(4)
                require(inp.read(magic) == 4 && String(magic, Charsets.US_ASCII) == "GGUF") { "That file isn't a GGUF file." }
                target.outputStream().use { out -> out.write(magic); inp.copyTo(out, 1 shl 20) }
            }
            name
        }
    }

    suspend fun delete(model: LocalModel) = withContext(Dispatchers.IO) {
        model.file.delete()
        model.mmproj?.delete()
        File(dir, "lora/" + model.fileName).deleteRecursively()
        refresh()
    }

    /** The picked file's name, cleaned so it can never point outside the models folder. */
    private fun displayName(uri: Uri): String? {
        val raw = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        return raw
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.filter { !it.isISOControl() }
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "." && it != ".." }
    }

    companion object {
        const val PART_SUFFIX = ".download"
    }
}
