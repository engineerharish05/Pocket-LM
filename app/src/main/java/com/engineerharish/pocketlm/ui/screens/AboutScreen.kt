package com.engineerharish.pocketlm.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    fun open(url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("About", onBack = onBack, subtitle = "Pocket LM ${BuildConfig.VERSION_NAME}")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                Text("AI on your phone", style = MaterialTheme.typography.headlineSmall)
                Text("Pocket LM runs open AI models on your device with llama.cpp. It is free and open source.", style = MaterialTheme.typography.bodyMedium)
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
