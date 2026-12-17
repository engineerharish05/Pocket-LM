package com.engineerharish.pocketlm.ui.components

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Voice typing. It first asks the phone's own voice-typing screen (no permission needed). If the phone has no such screen,
 * it listens inside the app instead, and only then asks for the microphone, which the person can refuse.
 */
class VoiceInput internal constructor(
    private val context: Context,
    private val launchIntent: (Intent) -> Unit,
    private val askMic: () -> Unit,
    private val onHeard: (String) -> Unit,
) {
    /** True while the app itself is listening (the in-app route). */
    var listening by mutableStateOf(false)
        private set
    private var recognizer: SpeechRecognizer? = null
    private var language: String? = null

    fun start(languageTag: String? = null) {
        if (listening) { stop(); return }
        language = languageTag
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
        languageTag?.let { intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        try { launchIntent(intent) } catch (e: ActivityNotFoundException) { inApp() }
    }

    private fun inApp() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            toast("This phone has no speech recogniser. Install or turn on Google voice typing (Android Settings, Languages, Voice input), or type instead.")
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            askMic()
            return
        }
        listen()
    }

    internal fun onMicAnswer(granted: Boolean) {
        if (granted) listen() else toast("Without the microphone permission Pocket LM can't listen. It only listens after you tap Record.")
    }

    private fun listen() {
        release()
        val r = try { SpeechRecognizer.createSpeechRecognizer(context) } catch (e: Exception) { null }
        if (r == null) { toast("Couldn't start the speech recogniser on this phone."); return }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                listening = false
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }?.let(onHeard) ?: toast("Didn't catch that. Try again, a little closer to the microphone.")
                release()
            }
            override fun onError(error: Int) {
                listening = false
                toast(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't hear anything. Tap Record and speak."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, 11, 12, 13 ->
                            "This language needs an offline voice pack or an internet connection. Download it in your phone's voice typing settings."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is off for Pocket LM."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech recogniser is busy. Try again in a moment."
                        else -> "Voice typing failed (code $error)."
                    },
                )
                release()
            }
            override fun onReadyForSpeech(params: Bundle?) { toast("Listening… speak now. Tap Record again to stop.") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        language?.let { intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        listening = true
        try { r.startListening(intent) } catch (e: Exception) { listening = false; release(); toast("Couldn't start listening.") }
    }

    fun stop() { recognizer?.stopListening() }

    fun release() {
        recognizer?.let { runCatching { it.destroy() } }
        recognizer = null
        listening = false
    }

    private fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
}

@Composable
fun rememberVoiceInput(onHeard: (String) -> Unit): VoiceInput {
    val context = LocalContext.current
    val heard by rememberUpdatedState(onHeard)
    val holder = remember { arrayOfNulls<VoiceInput>(1) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { heard(it) }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { holder[0]?.onMicAnswer(it) }
    val v = remember { VoiceInput(context, { speech.launch(it) }, { mic.launch(Manifest.permission.RECORD_AUDIO) }) { heard(it) } }
    holder[0] = v
    DisposableEffect(Unit) { onDispose { v.release() } }
    return v
}
