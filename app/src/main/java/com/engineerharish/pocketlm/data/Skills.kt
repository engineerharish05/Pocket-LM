package com.engineerharish.pocketlm.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small helpers the app can give the model. Each one only adds facts to the prompt. */
data class Skill(val id: String, val name: String, val description: String, val needsWeb: Boolean)

val SKILLS = listOf(
    Skill("datetime", "Date and time", "Tells the model today's date and the time.", false),
    Skill("phone", "Phone actions in chat", "Say \"set a timer for 10 minutes\", \"call 98...\" or \"navigate to ...\" and Chat offers a confirm button.", false),
    Skill("calculator", "Calculator", "Does the maths for sums like 12*(3+4), so answers are exact.", false),
    Skill("websearch", "Web search", "Searches the web (Google, or DuckDuckGo if Google blocks it) and gives the model the top results.", true),
    Skill("wikipedia", "Wikipedia", "Looks up a short summary online to ground answers.", true),
)

object Skills {
    fun dateTimeLine(): String =
        "Current date and time: " + SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", Locale.ENGLISH).format(Date())

    private val exprRegex = Regex("""(?<![\w.])[\d(][\d\s+\-*/().^%]*[+\-*/^%][\d\s+\-*/().^%]*[\d)](?![\w.])""")
    // Dates (2024-12-13), phone numbers (98-765-4321) and ranges (pages 2-3) are not sums.
    private val notASum = Regex("""\d+(?:-\d+)+|\d{1,2}/\d{1,2}/\d{2,4}""")

    /** Finds a sum in [text] and works it out. Returns "expr = result" or null. */
    fun calculate(text: String): String? {
        val m = exprRegex.find(text) ?: return null
        val expr = m.value.trim()
        if (notASum.matches(expr)) return null
        val v = runCatching { Parser(expr.replace("^", "**").replace(" ", "")).parse() }.getOrNull() ?: return null
        if (v.isNaN() || v.isInfinite()) return null
        val shown = if (v == Math.floor(v) && Math.abs(v) < 1e15) v.toLong().toString() else String.format(Locale.US, "%.6g", v)
        return "$expr = $shown"
    }

    /** Top web results as short "title: snippet" lines, or null. */
    /** Google first. Google often blocks apps, so if it gives nothing usable, DuckDuckGo is used instead. */
    suspend fun webSearch(query: String): String? = googleSearch(query) ?: duckSearch(query)

    private suspend fun googleSearch(query: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val html = SafeHttp.get("https://www.google.com/search?hl=en&num=5&q=" + URLEncoder.encode(query.take(120), "UTF-8"), maxChars = 1_000_000, requireOk = true, browserLike = true)
            if (html.contains("enablejs", true) || html.contains("unusual traffic", true)) return@runCatching null
            val titles = Regex("<h3[^>]*>(.*?)</h3>", RegexOption.DOT_MATCHES_ALL).findAll(html).map { clean(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
            val snippets = Regex("""class="VwiC3b[^"]*"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL).findAll(html).map { clean(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
            if (titles.isEmpty() || snippets.isEmpty()) null
            else titles.zip(snippets).take(4).joinToString("\n") { (t, s) -> "- $t: $s" }.ifBlank { null }
        }.getOrNull()
    }

    private suspend fun duckSearch(query: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val html = fetch("https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(query.take(120), "UTF-8"))
            val titles = Regex("""class="result__a"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL).findAll(html).map { clean(it.groupValues[1]) }.toList()
            val snippets = Regex("""class="result__snippet"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL).findAll(html).map { clean(it.groupValues[1]) }.toList()
            titles.zip(snippets).take(4).joinToString("\n") { (t, s) -> "- $t: $s" }.ifBlank { null }
        }.getOrNull()
    }

    private fun clean(s: String) = s.replace(Regex("<[^>]+>"), "").replace("&amp;", "&").replace("&quot;", "\"").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">").trim()

    /** Downloads a web page or text file and returns plain text (max ~3000 characters). */
    suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://"))
            val body = fetch(url)
            val text = if (body.trimStart().startsWith("<")) clean(body.replace(Regex("(?s)<(script|style)[^>]*>.*?</\\1>"), " ")).replace(Regex("\\s+"), " ") else body.trim()
            text.take(3000).ifBlank { null }
        }.getOrNull()
    }

    suspend fun wikipedia(query: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(query.take(100), "UTF-8")
            val search = JSONObject(fetch("https://en.wikipedia.org/w/api.php?action=query&list=search&srlimit=1&format=json&srsearch=$q"))
            val hits = search.getJSONObject("query").getJSONArray("search")
            if (hits.length() == 0) return@runCatching null
            val title = hits.getJSONObject(0).getString("title")
            val sum = JSONObject(fetch("https://en.wikipedia.org/api/rest_v1/page/summary/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8")))
            "$title: " + sum.optString("extract").take(700)
        }.getOrNull()
    }

    private fun fetch(url: String): String = SafeHttp.get(url, maxChars = 1_000_000)

    /** Minimal + - * / ** % and brackets parser. */
    private class Parser(val s: String) {
        var i = 0
        fun parse(): Double { val v = expr(); require(i == s.length); return v }
        fun expr(): Double { var v = term(); while (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = term(); v = if (op == '+') v + r else v - r }; return v }
        fun term(): Double {
            var v = power()
            while (i < s.length && (s[i] == '*' && !s.startsWith("**", i) || s[i] == '/' || s[i] == '%')) {
                val op = s[i++]; val r = power()
                v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r }
            }
            return v
        }
        fun power(): Double { val b = unary(); if (s.startsWith("**", i)) { i += 2; return Math.pow(b, power()) }; return b }
        fun unary(): Double { if (i < s.length && s[i] == '-') { i++; return -unary() }; return atom() }
        fun atom(): Double {
            if (s[i] == '(') { i++; val v = expr(); require(s[i++] == ')'); return v }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(st, i).toDouble()
        }
    }
}
