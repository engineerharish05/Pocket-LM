package com.engineerharish.pocketlm.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.SKILLS
import com.engineerharish.pocketlm.ui.LabViewModel
import com.engineerharish.pocketlm.ui.ToolsViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoToggleRow
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.theme.Neo

// ------------------------------------------------------------ Audio Scribe
@Composable
fun AudioScribeScreen(onBack: () -> Unit, onSendToChat: () -> Unit, vm: LabViewModel = viewModel(), tools: ToolsViewModel = viewModel()) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val out by vm.output.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    var lang by remember { mutableIntStateOf(0) }
    val langs = listOf("en-IN" to "English", "ta-IN" to "Tamil", "hi-IN" to "Hindi")

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val heard = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!heard.isNullOrBlank()) text = (text + " " + heard).trim()
    }
    LaunchedEffect(Unit) { vm.notice.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Audio Scribe", onBack = onBack, subtitle = "Speak, then clean up or translate")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Language you will speak")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                langs.forEachIndexed { i, (_, name) ->
                    Box(
                        Modifier.neo(if (i == lang) Neo.Yellow else Neo.Card, radius = 20.dp, shadow = 3.dp)
                            .clickable { lang = i }.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) { Text(name, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            NeoButton("Record", onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, langs[lang].first)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                try { speech.launch(intent) } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, "Voice typing isn't available on this phone.", Toast.LENGTH_LONG).show()
                }
            }, modifier = Modifier.fillMaxWidth())
            Text("Uses your phone's own speech recogniser. For fully offline use, download the language in your phone's voice typing settings.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
            SectionLabel("Transcript")
            NeoTextField(text, { text = it }, "Your words appear here. You can edit them.", Modifier.fillMaxWidth(), minLines = 5, maxLines = 12)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeoButton("Copy", onClick = { clipboard.setText(AnnotatedString(text)) }, small = true, color = Neo.Card, enabled = text.isNotBlank())
                NeoButton("To Tamil", onClick = { vm.runLab("Translate the following text into Tamil. Return only the translation.", text, 0.2f, 512) }, small = true, color = Neo.Card, enabled = text.isNotBlank() && !running)
                NeoButton("To English", onClick = { vm.runLab("Translate the following text into English. Return only the translation.", text, 0.2f, 512) }, small = true, color = Neo.Card, enabled = text.isNotBlank() && !running)
            }
            if (out.isNotEmpty() || running) {
                SectionLabel("Translation")
                NeoCard(Modifier.fillMaxWidth()) { Text(out.ifEmpty { "…" }, style = MaterialTheme.typography.bodyLarge) }
            }
            NeoButton("Send to chat", onClick = { tools.sendToChat(text); onSendToChat() }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth())
        }
    }
}

// ------------------------------------------------------------ Skills
@Composable
fun SkillsScreen(onBack: () -> Unit, vm: ToolsViewModel = viewModel()) {
    val on by vm.skills.collectAsStateWithLifecycle()
    val offline by vm.offline.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Skills", onBack = onBack, subtitle = "Extra facts for the model")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SKILLS.forEach { s ->
                NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    val blocked = s.needsWeb && offline.offlineOnly
                    NeoToggleRow(s.name, if (blocked) "Turn off Offline only in Settings to use this." else s.description,
                        checked = s.id in on && !blocked, onCheckedChange = { vm.setSkill(s.id, it) }, enabled = !blocked)
                    if (s.needsWeb) Box(Modifier.padding(bottom = 4.dp)) { NeoBadge("Needs internet", Neo.Blue) }
                }
            }
            SectionLabel("Skills from a web link")
            var url by remember { mutableStateOf("") }
            val loading by vm.loading.collectAsStateWithLifecycle()
            val custom by vm.custom.collectAsStateWithLifecycle()
            val ctx = LocalContext.current
            LaunchedEffect(Unit) { vm.message.collect { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() } }
            Text("Paste a link to a web page or text file with instructions. Its text is added to the model's instructions while the skill is on.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
            NeoTextField(url, { url = it }, "https://example.com/skill.txt", Modifier.fillMaxWidth(), maxLines = 2)
            NeoButton(if (loading) "Loading…" else "Add skill", onClick = { vm.addFromUrl(url); url = "" }, enabled = url.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth())
            custom.forEach { s ->
                NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    NeoToggleRow(s.name, s.url, checked = "custom:" + s.id in on, onCheckedChange = { vm.setSkill("custom:" + s.id, it) })
                    NeoButton("Remove", onClick = { vm.removeCustom(s.id) }, small = true, color = Neo.Card)
                }
            }
            Text("Skills add short notes to your message before the model answers. They apply in Chat.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
    }
}

// ------------------------------------------------------------ Phone actions
@Composable
fun PhoneActionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var minutes by remember { mutableStateOf("5") }
    var number by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    fun go(i: Intent) {
        try { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { Toast.makeText(context, "This phone can't do that.", Toast.LENGTH_SHORT).show() }
    }
    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Phone actions", onBack = onBack, subtitle = "Quick controls. Your phone asks before it acts.")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Timer")
            NeoTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, "Minutes", Modifier.fillMaxWidth(), maxLines = 1)
            NeoButton("Start timer", onClick = {
                val m = minutes.toIntOrNull() ?: 0
                if (m > 0) go(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, m * 60).putExtra(AlarmClock.EXTRA_SKIP_UI, false))
            }, modifier = Modifier.fillMaxWidth())
            SectionLabel("Alarm")
            NeoButton("Open new alarm", onClick = { go(Intent(AlarmClock.ACTION_SET_ALARM)) }, color = Neo.Card, modifier = Modifier.fillMaxWidth())
            SectionLabel("Call")
            NeoTextField(number, { number = it.filter { c -> c.isDigit() || c == '+' }.take(15) }, "Phone number", Modifier.fillMaxWidth(), maxLines = 1)
            NeoButton("Open dialer", onClick = { go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) }, color = Neo.Card, enabled = number.isNotBlank(), modifier = Modifier.fillMaxWidth())
            SectionLabel("Maps")
            NeoTextField(place, { place = it }, "Place to find", Modifier.fillMaxWidth(), maxLines = 1)
            NeoButton("Search maps", onClick = { go(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))) }, color = Neo.Card, enabled = place.isNotBlank(), modifier = Modifier.fillMaxWidth())
            SectionLabel("Settings shortcuts")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeoButton("Wi-Fi", onClick = { go(Intent(Settings.ACTION_WIFI_SETTINGS)) }, small = true, color = Neo.Card, modifier = Modifier.weight(1f))
                NeoButton("Bluetooth", onClick = { go(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }, small = true, color = Neo.Card, modifier = Modifier.weight(1f))
                NeoButton("Display", onClick = { go(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }, small = true, color = Neo.Card, modifier = Modifier.weight(1f))
            }
            Text("Letting the AI trigger these by itself comes later.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
    }
}

// ------------------------------------------------------------ Garden game
@Composable
fun GardenScreen(onBack: () -> Unit) {
    // 0 = empty soil, 1 = seed, 2 = sprout, 3 = flower
    val plots = remember { mutableStateListOf(*Array(9) { 0 }) }
    var coins by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Tiny Garden", onBack = onBack, subtitle = "Tap a plot to plant, water and pick")
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) { Text("Coins: $coins", style = MaterialTheme.typography.headlineSmall) }
            for (r in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in 0 until 3) {
                        val i = r * 3 + c
                        val (emoji, color) = when (plots[i]) {
                            0 -> "" to Neo.Line
                            1 -> "•" to Neo.Card
                            2 -> "Y" to Neo.Green
                            else -> "✿" to Neo.Pink
                        }
                        Box(
                            Modifier.weight(1f).height(96.dp).neo(color, radius = 14.dp, shadow = 3.dp)
                                .clickable {
                                    if (plots[i] == 3) { coins += 5; plots[i] = 0 } else plots[i] = plots[i] + 1
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, fontSize = 36.sp, textAlign = TextAlign.Center) }
                    }
                }
            }
            Text("Empty → seed → sprout → flower. Pick a flower for 5 coins.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
    }
}
