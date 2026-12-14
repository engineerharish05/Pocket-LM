package com.engineerharish.pocketlm.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class StoredMessage(val id: Long, val role: String, val text: String, val stats: String?, val image: ByteArray?)

data class ChatSummary(val id: String, val title: String, val updated: Long, val count: Int)

/** Something another screen asks the chat page to do. */
sealed interface ChatRequest {
    data object New : ChatRequest
    data class Open(val id: String) : ChatRequest
    /** A chat was deleted from the history; if it is open, start a fresh one. */
    data class Deleted(val id: String) : ChatRequest
}

/**
 * Saves chats on the phone, in the app's private storage (not shared storage, not backed up).
 * One small .json file per chat, and one .jpg per attached picture.
 */
class ChatStore(context: Context) {
    private val dir = File(context.filesDir, "chats").apply { mkdirs() }
    private val lock = Mutex()

    private fun jsonFile(id: String) = File(dir, "$id.json")
    private fun safe(id: String) = id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '-' }

    suspend fun list(): List<ChatSummary> = withContext(Dispatchers.IO) {
        (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray()).mapNotNull { f ->
            runCatching {
                val o = JSONObject(f.readText())
                ChatSummary(o.getString("id"), o.getString("title"), o.getLong("updated"), o.getJSONArray("messages").length())
            }.getOrNull()
        }.sortedByDescending { it.updated }
    }

    suspend fun load(id: String): List<StoredMessage>? = withContext(Dispatchers.IO) {
        if (!safe(id)) return@withContext null
        runCatching {
            val a = JSONObject(jsonFile(id).readText()).getJSONArray("messages")
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val mid = o.getLong("id")
                val img = if (o.optBoolean("img")) File(dir, "$id-$mid.jpg").takeIf { it.isFile }?.readBytes() else null
                StoredMessage(mid, o.getString("role"), o.getString("text"), o.optString("stats").ifBlank { null }, img)
            }
        }.getOrNull()
    }

    suspend fun save(id: String, messages: List<StoredMessage>) = withContext(Dispatchers.IO) {
        if (!safe(id) || messages.isEmpty()) return@withContext
        lock.withLock {
            runCatching {
                val first = messages.firstOrNull { it.role == "user" }
                // A name the user chose is kept; otherwise the title comes from the first message.
                val old = runCatching { JSONObject(jsonFile(id).readText()) }.getOrNull()
                val custom = old?.optBoolean("customTitle") == true
                val title = if (custom) old!!.getString("title") else first?.text?.replace(Regex("\\s+"), " ")?.trim()?.take(40)?.ifBlank { null }
                    ?: if (first?.image != null) "Picture chat" else "New chat"
                val arr = JSONArray()
                val keep = HashSet<String>()
                messages.forEach { m ->
                    val hasImg = m.image != null
                    if (hasImg) {
                        val f = File(dir, "$id-${m.id}.jpg")
                        keep += f.name
                        if (!f.exists()) f.writeBytes(m.image!!)
                    }
                    arr.put(
                        JSONObject().put("id", m.id).put("role", m.role).put("text", m.text)
                            .put("stats", m.stats ?: "").put("img", hasImg),
                    )
                }
                val doc = JSONObject().put("id", id).put("title", title).put("updated", System.currentTimeMillis()).put("customTitle", custom).put("messages", arr)
                val tmp = File(dir, "$id.json.tmp")
                tmp.writeText(doc.toString())
                tmp.renameTo(jsonFile(id))
                // Drop pictures of messages that were edited away.
                dir.listFiles { f -> f.name.startsWith("$id-") && f.name.endsWith(".jpg") && f.name !in keep }?.forEach { it.delete() }
            }
        }
        Unit
    }

    /** Gives a chat a name chosen by the user. The "last changed" time stays the same. */
    suspend fun rename(id: String, title: String) = withContext(Dispatchers.IO) {
        val clean = title.replace(Regex("\\s+"), " ").trim().take(60)
        if (!safe(id) || clean.isEmpty()) return@withContext
        lock.withLock {
            runCatching {
                val o = JSONObject(jsonFile(id).readText())
                o.put("title", clean).put("customTitle", true)
                val tmp = File(dir, "$id.json.tmp")
                tmp.writeText(o.toString())
                tmp.renameTo(jsonFile(id))
            }
        }
        Unit
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        if (!safe(id)) return@withContext
        lock.withLock {
            jsonFile(id).delete()
            dir.listFiles { f -> f.name.startsWith("$id-") || f.name.startsWith("$id.") }?.forEach { it.delete() }
        }
        Unit
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        lock.withLock { dir.listFiles()?.forEach { it.delete() } }
        Unit
    }
}
