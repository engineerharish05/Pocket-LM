package com.engineerharish.pocketlm.data

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Looks for a newer release on GitHub. Only runs when the person taps the button. */
object UpdateCheck {
    sealed interface Outcome {
        data class Newer(val version: String, val url: String) : Outcome
        data object UpToDate : Outcome
        data object NoRelease : Outcome
        data object Failed : Outcome
    }

    private const val API = "https://api.github.com/repos/engineerharish05/Pocket-LM/releases/latest"

    /** True when [latest] (like "v0.4.0") is a higher version than [current] (like "0.3.0"). */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V").split('.', '-')
            .map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun check(current: String): Outcome = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject(SafeHttp.get(API, maxChars = 200_000, requireOk = true))
            val tag = json.optString("tag_name")
            if (tag.isBlank()) return@withContext Outcome.NoRelease
            if (isNewer(tag, current)) Outcome.Newer(tag, json.optString("html_url").ifBlank { "https://github.com/engineerharish05/Pocket-LM/releases" })
            else Outcome.UpToDate
        } catch (e: Exception) {
            if (e.message?.contains("404") == true) Outcome.NoRelease else Outcome.Failed
        }
    }
}

/** Saves the last crash on the phone only. It is sent nowhere unless the person chooses to report it. */
object CrashLog {
    private fun file(dir: File) = File(dir, "last_crash.txt")

    fun install(filesDir: File) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file(filesDir).writeText(android.util.Log.getStackTraceString(error).take(3500)) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(filesDir: File): String? = runCatching { file(filesDir).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()

    fun clear(filesDir: File) { runCatching { file(filesDir).delete() } }
}
