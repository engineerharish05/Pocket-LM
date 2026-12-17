package com.engineerharish.pocketlm.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.R
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.theme.Neo

private data class WelcomePage(val title: String, val lead: String, val points: List<String>, val color: Color)

private val PAGES = listOf(
    WelcomePage(
        "Welcome to Pocket LM",
        "Open AI models that run on your phone. No account, no cloud.",
        listOf(
            "Chat with text, or send a photo to a model that can see",
            "Choose from small models made for phones",
            "Works in airplane mode once a model is downloaded",
        ),
        Neo.Yellow,
    ),
    WelcomePage(
        "Private by design",
        "What you type stays on this phone.",
        listOf(
            "No sign-up, no ads, no tracking",
            "The internet is used only when you ask: downloading models, or web skills you switch on",
            "Turn on Offline only in Settings to block it completely",
        ),
        Neo.Blue,
    ),
    WelcomePage(
        "You stay in control",
        "Pocket LM asks for very little.",
        listOf(
            "Internet is the only permission it uses by default. Storage access is optional and off until you turn it on. The microphone is asked for only if you use voice typing and your phone has no voice typing screen. No camera or contacts permission",
            "You pick each file or photo yourself, and the app sees only that one",
            "Small models can be wrong. Double-check anything important",
        ),
        Neo.Green,
    ),
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val p = PAGES[page]
    val last = page == PAGES.lastIndex
    BackHandler(enabled = page > 0) { page -= 1 }

    Column(
        Modifier
            .fillMaxSize()
            .background(Neo.Page)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) NeoButton("Skip", onClick = onDone, color = Neo.Card, small = true)
            else Spacer(Modifier.height(44.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.size(104.dp).neo(color = Neo.Card, radius = 24.dp, shadow = 4.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_logo), contentDescription = "Pocket LM logo", modifier = Modifier.size(68.dp))
            }
            Text(p.title, style = MaterialTheme.typography.headlineLarge)
            Text(p.lead, style = MaterialTheme.typography.bodyLarge, color = Neo.InkSoft)
            NeoCard(Modifier.fillMaxWidth(), color = p.color) {
                p.points.forEachIndexed { i, t ->
                    Text(
                        "•  $t",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = if (i == 0) 0.dp else 10.dp),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PAGES.indices.forEach { i ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (i == page) 14.dp else 10.dp)
                        .clip(CircleShape)
                        .background(if (i == page) Neo.Ink else Neo.Line)
                        .border(2.dp, Neo.Ink, CircleShape),
                )
            }
        }
        NeoButton(
            if (last) "Get started" else "Next",
            onClick = { if (last) onDone() else page += 1 },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
