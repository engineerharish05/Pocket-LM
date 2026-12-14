package com.engineerharish.pocketlm.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class HfModel(val id: String, val downloads: Long, val likes: Long)
data class HfFile(val name: String, val sizeBytes: Long)

/** Tiny client for the public Hugging Face model search. */
object HuggingFace {
    /** Big models are split into parts ("-00001-of-00003"); one part alone can't be loaded. */
    private val SHARD = Regex("""-\d{5}-of-\d{5}""")

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        SafeHttp.get(url, maxChars = 8_000_000, connectMs = 15_000, readMs = 20_000, requireOk = true)
    }

    suspend fun search(query: String): Result<List<HfModel>> = runCatching {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val body = get("https://huggingface.co/api/models?search=$q&filter=gguf&sort=downloads&direction=-1&limit=25")
        val a = JSONArray(body)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            HfModel(o.getString("id"), o.optLong("downloads"), o.optLong("likes"))
        }
    }

    /** The .gguf files in a repo (without image projector files), smallest first. */
    suspend fun files(repo: String): Result<List<HfFile>> = runCatching {
        val body = get("https://huggingface.co/api/models/$repo?blobs=true")
        val s = JSONObject(body).optJSONArray("siblings") ?: JSONArray()
        (0 until s.length()).map { s.getJSONObject(it) }
            .filter { it.getString("rfilename").endsWith(".gguf") && !it.getString("rfilename").contains("mmproj", true) && !it.getString("rfilename").contains("/") && !SHARD.containsMatchIn(it.getString("rfilename")) }
            .map { HfFile(it.getString("rfilename"), it.optLong("size")) }
            .sortedBy { it.sizeBytes }
    }
}
