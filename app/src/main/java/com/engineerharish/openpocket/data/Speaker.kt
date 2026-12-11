package com.engineerharish.openpocket.data

import android.content.Context
import android.speech.tts.TextToSpeech

/** Reads replies aloud using the phone's built-in text-to-speech (works offline). */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private var ready = false
    private val tts = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return
        tts.speak(text.take(TextToSpeech.getMaxSpeechInputLength() - 1), TextToSpeech.QUEUE_FLUSH, null, "reply")
    }

    fun stop() {
        if (ready) tts.stop()
    }
}
