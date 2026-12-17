package com.engineerharish.pocketlm.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.engineerharish.pocketlm.PocketLmApp
import com.engineerharish.pocketlm.data.CrashLog
import com.engineerharish.pocketlm.data.UpdateCheck
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.BuildConfig
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.theme.Neo

private const val REPO = "https://github.com/engineerharish05/Pocket-LM"

@Composable
fun AboutScreen(onBack: () -> Unit, onHelp: () -> Unit, onShowWelcome: () -> Unit) {
    val ctx = LocalContext.current
    fun open(url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun share() = runCatching {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Pocket LM: private AI that runs on your phone, free and open source. $REPO")
        ctx.startActivity(Intent.createChooser(send, "Share Pocket LM").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("About", onBack = onBack, subtitle = "Pocket LM ${BuildConfig.VERSION_NAME}")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                Text("AI on your phone", style = MaterialTheme.typography.headlineSmall)
                Text("Pocket LM runs open AI models on your device with llama.cpp. It is free and open source.", style = MaterialTheme.typography.bodyMedium)
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("What this app can use, in simple words", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Internet: yes. Only to download models and for web features you switch on. Offline only in Settings turns it off.\n\n" +
                    "Microphone: when you tap the mic, your phone's own voice typing screen opens, and that screen listens, not this app. Only if your phone has no such screen does Pocket LM ask for the microphone itself, when you tap Record. You can say no, and it never listens in the background.\n\n" +
                    "Files and storage: by default the app cannot look through your phone. When you import a model or choose a photo, Android's picker opens and the app gets only the one item you pick. If you want a model used where it sits, with no copy, you can turn on \"All files access\" for Pocket LM in Android settings. It is off until you do, the app still only opens files you pick, and you can turn it off any time.\n\n" +
                    "Camera, contacts, location: never used.\n\n" +
                    "So Android shows a permission pop-up only for the microphone, and only in the rare case above. Storage access is switched on by you in Android settings, never by a pop-up.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp),
                )
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Help", style = MaterialTheme.typography.titleMedium)
                Text("Answers to common questions: models, pictures, speed and more.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeoButton("Open help", onClick = onHelp, small = true)
                    NeoButton("Welcome tour", onClick = onShowWelcome, color = Neo.Card, small = true)
                }
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Updates", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Checks GitHub for a newer version, only when you tap the button. Nothing runs in the background.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp),
                )
                var updateText by remember { mutableStateOf<String?>(null) }
                var updateUrl by remember { mutableStateOf<String?>(null) }
                var checking by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                updateText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeoButton(if (checking) "Checking…" else "Check for updates", onClick = {
                        scope.launch {
                            checking = true
                            updateUrl = null
                            val offline = (ctx.applicationContext as PocketLmApp).container.settings.app.first().offlineOnly
                            if (offline) {
                                updateText = "Offline only is on. Turn it off in Settings to check."
                            } else {
                                when (val r = UpdateCheck.check(BuildConfig.VERSION_NAME)) {
                                    is UpdateCheck.Outcome.Newer -> { updateText = "Version ${r.version.removePrefix("v")} is available."; updateUrl = r.url }
                                    UpdateCheck.Outcome.UpToDate -> updateText = "You have the latest version."
                                    UpdateCheck.Outcome.NoRelease -> updateText = "No release has been published yet."
                                    UpdateCheck.Outcome.Failed -> updateText = "Couldn't check. Check your internet and try again."
                                }
                            }
                            checking = false
                        }
                    }, enabled = !checking, small = true)
                    updateUrl?.let { u -> NeoButton("Open download page", onClick = { open(u) }, color = Neo.Card, small = true) }
                }
            }

            var crash by remember { mutableStateOf(CrashLog.read(ctx.filesDir)) }
            crash?.let { trace ->
                NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                    Text("The app closed unexpectedly last time", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "The error is saved only on this phone. If you tap Report it, a GitHub issue opens with the error filled in. Nothing is sent until you press Submit there, and you can edit it first.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeoButton("Report it", onClick = {
                            val body = "**What were you doing when it closed?**\n\n\n**Error**\n```\n${trace.take(1500)}\n```\n\n---\nApp: Pocket LM ${BuildConfig.VERSION_NAME}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nPhone: ${Build.MANUFACTURER} ${Build.MODEL}"
                            open("$REPO/issues/new?title=" + Uri.encode("Crash: ") + "&body=" + Uri.encode(body))
                        }, small = true)
                        NeoButton("Dismiss", onClick = { CrashLog.clear(ctx.filesDir); crash = null }, color = Neo.Card, small = true)
                    }
                }
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Report a bug", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Opens a GitHub issue with your app version, Android version and phone model filled in. Nothing is sent until you press Submit on GitHub, and you can edit or delete the text first. You need a free GitHub account.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp),
                )
                NeoButton("Report a bug", onClick = {
                    val body = "**What happened?**\n\n\n**What did you expect?**\n\n\n**Steps to repeat it**\n1. \n\n---\nApp: Pocket LM ${BuildConfig.VERSION_NAME}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nPhone: ${Build.MANUFACTURER} ${Build.MODEL}\nModel used: "
                    open("$REPO/issues/new?title=" + Uri.encode("Bug: ") + "&body=" + Uri.encode(body))
                }, modifier = Modifier.fillMaxWidth())
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Enjoying Pocket LM?", style = MaterialTheme.typography.titleMedium)
                Text("Tell a friend, or star the project on GitHub. It helps a lot.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeoButton("Share app", onClick = { share() }, small = true)
                    NeoButton("Star on GitHub", onClick = { open(REPO) }, color = Neo.Card, small = true)
                }
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Privacy policy", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• Your chats, pictures, characters, settings and benchmark scores stay on this phone. We have no servers and no account.\n" +
                    "• Chat history is saved only in the app's private storage on this phone. Turn it off with Save chat history in Settings, or delete chats any time from Chat history.\n" +
                    "• No analytics, ads, tracking or automatic crash reports.\n" +
                    "• The app uses the internet only when you ask it to: downloading models, searching Hugging Face, and the optional web search, Wikipedia and skill-from-link features. Those requests go to those sites, which see your IP address and the text you searched. Turn on Offline only in Settings to block all of it.\n" +
                    "• Permissions: internet only, plus an optional \"All files access\" that you turn on yourself to avoid copying models. Files and photos are chosen by you through Android's pickers. Voice typing, calls, timers and maps open your phone's own apps.\n" +
                    "• Deleting a model, or uninstalling the app, removes the data from your phone.\n" +
                    "• Bug reports are sent only if you submit them yourself on GitHub.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp),
                )
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Terms of use", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pocket LM is free software, provided as it is, with no warranty. You are responsible for how you use it and for following the licence of each model you download. Do not use it for anything unlawful or harmful. The AI's answers are not professional advice.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(top = 6.dp),
                )
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("AI can be wrong", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Small models on a phone make mistakes and can invent facts. Check anything important, especially health, legal, money or safety advice. Models you download come from other people and have their own rules.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(top = 6.dp),
                )
            }

            NeoCard(Modifier.fillMaxWidth()) {
                Text("Licences and credits", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• llama.cpp (MIT licence) runs the models, including its multimodal image support.\n" +
                    "• Jetpack Compose, AndroidX and Kotlin libraries (Apache 2.0).\n" +
                    "• Starter models: Qwen (Alibaba), Gemma (Google, Gemma terms of use), Llama 3.2 (Meta, Llama community licence), SmolVLM (Hugging Face). Each model has its own licence on its Hugging Face page; you are responsible for following it.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp),
                )
                NeoButton("Source code on GitHub", onClick = { open(REPO) }, color = Neo.Card, small = true, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
