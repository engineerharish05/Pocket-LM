package com.engineerharish.pocketlm.ui.screens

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.theme.Neo

private val FAQ = listOf(
    "Does it work without internet?" to
        "Yes. Internet is only needed to download a model, or for web features such as web search, Wikipedia and skills from a link. Once a model is on your phone, chat works in airplane mode.",
    "Which model should I start with?" to
        "Open Models, then Get more. Pick one marked Runs well. Smaller models answer faster, bigger ones answer better but need more memory. Models marked Too big may not load.",
    "How do I send a picture?" to
        "Load a model that shows Sees images, such as SmolVLM. Tap the picture button next to the message box and choose a photo. The app only sees the photo you choose.",
    "How do I add my own model?" to
        "In Models, tap Import .gguf file and choose the file. The file (and a vision model's image file) stays where it is, so it uses no extra space (if Android does not allow that for a file, the app asks you to turn on the optional All files access, or to copy it). You can also search Hugging Face from the search bar at the top of Models.",
    "How do I start a new chat?" to
        "Open the menu with the button at the top left, then tap New chat.",
    "Where are my old chats?" to
        "Open the menu. Your recent chats are listed there, and All chats shows the full list. You can delete one chat or all of them. Turn off Save chat history in Settings if you don't want chats kept.",
    "Why is it slow, or why does my phone get warm?" to
        "Models run on your phone's own processor, so bigger models are slower and use more battery. Try a smaller model, or lower Memory length on the model's page. Graphics-chip speed-up is not available yet.",
    "Why was an answer wrong?" to
        "Small models can make things up. Check anything important, especially health, legal, money or safety advice.",
    "How do I free up space?" to
        "Open Models, tap a model, then Delete. Its image file and any add-ons are removed too.",
)

@Composable
fun HelpScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Help", onBack = onBack, subtitle = "Common questions")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FAQ.forEachIndexed { i, (q, a) ->
                NeoCard(Modifier.fillMaxWidth(), color = if (open == i) Neo.Yellow else Neo.Card, onClick = { open = if (open == i) -1 else i }) {
                    Text(q, style = MaterialTheme.typography.titleMedium)
                    if (open == i) {
                        Text(a, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}
