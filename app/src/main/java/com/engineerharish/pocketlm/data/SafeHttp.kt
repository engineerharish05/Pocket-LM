package com.engineerharish.pocketlm.data

import java.net.HttpURLConnection
import java.net.URL

/** One place for web requests: https only, timeouts, and a size limit so a huge reply can't crash the app. */
object SafeHttp {
    fun get(url: String, maxChars: Int, connectMs: Int = 8_000, readMs: Int = 8_000, requireOk: Boolean = false, browserLike: Boolean = false): String {
        require(url.startsWith("https://")) { "Only https links are allowed." }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = connectMs
        c.readTimeout = readMs
        c.setRequestProperty("User-Agent", if (browserLike) "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36" else "PocketLM-Android")
        if (browserLike) c.setRequestProperty("Accept-Language", "en")
        return try {
            if (requireOk) check(c.responseCode == 200) { "Server said ${c.responseCode}" }
            c.inputStream.bufferedReader().use { r ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                while (sb.length < maxChars) {
                    val n = r.read(buf, 0, minOf(buf.size, maxChars - sb.length))
                    if (n < 0) break
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
        } finally {
            c.disconnect()
        }
    }
}
