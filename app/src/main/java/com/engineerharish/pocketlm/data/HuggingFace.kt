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
    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "PocketLM-Android")
        try {
            check(c.responseCode == 200) { "Hugging Face said ${c.responseCode}" }
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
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
            .filter { it.getString("rfilename").endsWith(".gguf") && !it.getString("rfilename").contains("mmproj", true) && !it.getString("rfilename").contains("/") }
            .map { HfFile(it.getString("rfilename"), it.optLong("size")) }
            .sortedBy { it.sizeBytes }
    }
}
