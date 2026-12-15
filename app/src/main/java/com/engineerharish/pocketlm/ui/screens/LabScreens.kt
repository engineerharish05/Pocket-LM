package com.engineerharish.pocketlm.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.ui.LabViewModel
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoProgress
import com.engineerharish.pocketlm.ui.components.NeoSliderRow
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.theme.Neo
import java.util.Locale
import kotlin.math.roundToInt

private val TASKS = listOf(
    "Summarize" to "Summarize the following text in 3 short bullet points.",
    "Rewrite" to "Rewrite the following text so it is clearer and friendlier.",
    "Explain" to "Explain the following in simple words for a beginner.",
    "Translate to Tamil" to "Translate the following text into Tamil.",
    "Fix grammar" to "Fix the grammar and spelling of the following text. Return only the corrected text.",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptLabScreen(onBack: () -> Unit, vm: LabViewModel = viewModel()) {
    val context = LocalContext.current
    val out by vm.output.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    var task by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var temp by remember { mutableFloatStateOf(0.5f) }
    var maxTokens by remember { mutableIntStateOf(256) }
    LaunchedEffect(Unit) { vm.notice.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Prompt Lab", onBack = onBack, subtitle = "One task, one answer. No chat history.")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Task")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TASKS.forEachIndexed { i, (label, _) ->
                    Box(
                        Modifier.neo(if (i == task) Neo.Yellow else Neo.Card, radius = 20.dp, shadow = 3.dp)
                            .clickable { task = i }.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) { Text(label, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            SectionLabel("Your text")
            NeoTextField(text, { text = it }, "Paste or type here", Modifier.fillMaxWidth(), minLines = 5, maxLines = 12)
            NeoCard(Modifier.fillMaxWidth()) {
                NeoSliderRow("Creativity", String.format(Locale.US, "%.1f", temp), temp, 0f..1.5f, 14, { temp = (it * 10).roundToInt() / 10f })
                NeoSliderRow("Max length", maxTokens.toString(), maxTokens.toFloat(), 64f..1024f, 14, { maxTokens = (it / 64).roundToInt() * 64 })
            }
            if (running) NeoButton("Stop", onClick = vm::stopLab, color = Neo.Red, modifier = Modifier.fillMaxWidth())
            else NeoButton("Run", onClick = { vm.runLab(TASKS[task].second, text, temp, maxTokens) }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth())
            if (out.isNotEmpty() || running) {
                SectionLabel("Result")
                NeoCard(Modifier.fillMaxWidth()) { Text(out.ifEmpty { "…" }, style = MaterialTheme.typography.bodyLarge) }
                if (!running && out.isNotEmpty()) {
                    NeoButton("Share", onClick = {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, out), "Share result"))
                    }, color = Neo.Card, small = true)
                }
            }
        }
    }
}

@Composable
fun BenchmarkScreen(onBack: () -> Unit, vm: LabViewModel = viewModel()) {
    val context = LocalContext.current
    val history by vm.history.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val load by vm.loadState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.notice.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }
    // Leaderboard: best score for each model, fastest first.
    val board = history.groupBy { it.model }.map { (m, runs) -> m to runs.maxOf { it.tokensPerSecond } }.sortedByDescending { it.second }
    val best = board.firstOrNull()
    val fmt = java.text.SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH)

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Benchmark", onBack = onBack, subtitle = "How fast is your phone?")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                Text(best?.let { String.format(Locale.US, "%.1f tokens/s", it.second) } ?: "No score yet", style = MaterialTheme.typography.headlineLarge)
                Text(
                    best?.let { "Best: ${it.first}" } ?: "Times one short answer with the loaded model. Around 5 tokens per second feels like fast typing.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val name = (load as? LoadState.Ready)?.model?.displayName
            NeoButton(
                if (running) "Testing…" else "Run test" + (name?.let { " on $it" } ?: ""),
                onClick = vm::runBenchmark, enabled = !running, modifier = Modifier.fillMaxWidth(),
            )
            if (board.isNotEmpty()) {
                SectionLabel("Leaderboard (best per model)")
                board.forEachIndexed { i, (model, tps) ->
                    NeoCard(Modifier.fillMaxWidth()) {
                        Row {
                            Text("${i + 1}.", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleMedium)
                            Text(model, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(String.format(Locale.US, "%.1f t/s", tps), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
                        }
                        NeoProgress((tps / (best?.second ?: 1.0)).toFloat(), Modifier.padding(top = 8.dp))
                    }
                }
                SectionLabel("Recent tests")
                history.takeLast(8).reversed().forEach { r ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${r.model} · ${fmt.format(java.util.Date(r.time))}", Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(String.format(Locale.US, "%.1f", r.tokensPerSecond), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoButton("Share score", onClick = {
                        val t = "My phone runs ${best?.first} at ${String.format(Locale.US, "%.1f", best?.second ?: 0.0)} tokens/s with Pocket LM"
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Share score"))
                    }, color = Neo.Card, small = true)
                    NeoButton("Clear history", onClick = vm::clearHistory, color = Neo.Card, small = true)
                }
            }
            Text("Scores are saved on this phone. To compare models, switch the model in Chat and run the test again.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        }
    }
}
