package com.engineerharish.pocketlm.data

import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings

/** Something the phone can do for you. The app only prepares it; you tap to confirm, and your phone asks again. */
data class PhoneAction(val label: String, val kind: String, val text: String = "", val n1: Int = 0, val n2: Int = 0)

object PhoneActions {
    // Only commands count ("set a timer for 10 minutes"), not chat that merely mentions timers or alarms.
    private const val LEAD = """(?:^|[.?!]\s*|\b(?:please|pls|can you|could you|will you|i want to|i need to|i'd like to|let's|lets)\s+)"""
    private const val UNIT = """(seconds?|secs?|minutes?|mins?|hours?|hrs?)"""
    private val timer = Regex("(?i)" + LEAD + """(?:set|start|create|make|begin)\b[^.?!]*?\btimer\b[^.?!]*?(\d+)\s*""" + UNIT)
    private val timerAlt = Regex("(?i)" + LEAD + """(?:set|start|create|make|begin)\b[^.?!]*?(\d+)[\s-]*""" + UNIT + """\s*timer""")
    private val timerShort = Regex("""(?i)^\s*timer\s+(?:for\s+)?(\d+)\s*""" + UNIT)
    private val alarm = Regex("(?i)" + LEAD + """(?:set|create|make|add)\b[^.?!]*?\balarm\b[^.?!]*?\b(?:at|for)\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
    private val wake = Regex("""(?i)\bwake me(?: up)?\s+at\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
    private val call = Regex("""(?i)\b(?:call|dial)\s+(\+?[\d][\d\s-]{5,14})""")
    private val nav = Regex("""(?i)\b(?:navigate to|directions to)\s+(.+)""")
    private val onMap = Regex("""(?i)^(?:show|find|where is)\s+(.+?)\s+on (?:the )?map""")
    private val near = Regex("""(?i)\bfind\s+(.+?)\s+near me""")

    fun detect(raw: String): PhoneAction? {
        val t = raw.trim()
        (timer.find(t) ?: timerAlt.find(t) ?: timerShort.find(t))?.let {
            val n = it.groupValues[1].toIntOrNull() ?: return@let
            val unit = it.groupValues[2].lowercase()
            val secs = when { unit.startsWith("h") -> n * 3600; unit.startsWith("m") -> n * 60; else -> n }
            if (secs in 1..86400) return PhoneAction("Start ${pretty(secs)} timer", "timer", n1 = secs)
        }
        (alarm.find(t) ?: wake.find(t))?.let {
            var h = it.groupValues[1].toInt()
            val m = it.groupValues[2].ifEmpty { "0" }.toInt()
            val ap = it.groupValues[3].lowercase()
            if (ap == "pm" && h < 12) h += 12
            if (ap == "am" && h == 12) h = 0
            if (h in 0..23 && m in 0..59) return PhoneAction("Set alarm for %d:%02d".format(h, m), "alarm", n1 = h, n2 = m)
        }
        call.find(t)?.let { return PhoneAction("Open dialer for ${it.groupValues[1].trim()}", "call", it.groupValues[1].filter { c -> c.isDigit() || c == '+' }) }
        (nav.find(t) ?: onMap.find(t) ?: near.find(t))?.let {
            val q = it.groupValues[1].trim().trimEnd('.', '?', '!')
            if (q.isNotEmpty()) return PhoneAction("Search maps for \"$q\"", "maps", q)
        }
        val low = t.lowercase()
        return when {
            "wifi settings" in low || "wi-fi settings" in low -> PhoneAction("Open Wi-Fi settings", "wifi")
            "bluetooth settings" in low -> PhoneAction("Open Bluetooth settings", "bluetooth")
            "display settings" in low -> PhoneAction("Open display settings", "display")
            else -> null
        }
    }

    private fun pretty(s: Int) = when {
        s % 3600 == 0 -> "${s / 3600} hour"
        s % 60 == 0 -> "${s / 60} minute"
        else -> "$s second"
    }

    fun intent(a: PhoneAction): Intent = when (a.kind) {
        "timer" -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.n1)
        "alarm" -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.n1).putExtra(AlarmClock.EXTRA_MINUTES, a.n2)
        "call" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + a.text))
        "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(a.text)))
        "wifi" -> Intent(Settings.ACTION_WIFI_SETTINGS)
        "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        else -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
