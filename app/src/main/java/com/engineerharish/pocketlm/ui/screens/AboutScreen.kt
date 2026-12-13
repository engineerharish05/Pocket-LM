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
    fun open(url: String, settings: Boolean = false) = runCatching {
        val i = if (settings) Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse(url))
        else Intent(Intent.ACTION_VIEW, Uri.parse(url))
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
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
                    "Microphone: the app has no microphone permission. When you tap the mic, your phone's own voice typing screen opens. That screen listens, not this app.\n\n" +
                    "Files and storage: the app has no storage permission, so it cannot look through your phone. When you import a model or choose a photo, Android's picker opens and the app gets only the one item you pick.\n\n" +
                    "Camera, contacts, location: never used.\n\n" +
                    "This is why Android never shows a permission pop-up for Pocket LM.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp),
                )
                NeoButton("Open app permissions", onClick = {
                    open("package:" + ctx.packageName, settings = true)
                }, color = Neo.Card, small = true)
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
                    "• No analytics, ads, tracking or automatic crash reports.\n" +
                    "• The app uses the internet only when you ask it to: downloading models, searching Hugging Face, and the optional web search, Wikipedia and skill-from-link features. Those requests go to those sites, which see your IP address and the text you searched. Turn on Offline only in Settings to block all of it.\n" +
                    "• Permissions: internet only. Files and photos are chosen by you through Android's pickers. Voice typing, calls, timers and maps open your phone's own apps.\n" +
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
                    "• Starter models: Qwen (Alibaba), Gemma (Google, Gemma terms of use), Llama 3.2 (Meta, Llama community licence), SmolVLM (Hugging Face). Each model has its own licence on its Hugging Face page; you are responsible for following it.\n" +
                    "• Inspired by PocketPal AI and Google AI Edge Gallery.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp),
                )
                NeoButton("Source code on GitHub", onClick = { open(REPO) }, color = Neo.Card, small = true, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
