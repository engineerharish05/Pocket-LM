package com.engineerharish.pocketlm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.ModelSettings
import com.engineerharish.pocketlm.ui.ModelConfigViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoSegmented
import com.engineerharish.pocketlm.ui.components.NeoSliderRow
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoToggleRow
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.theme.Neo
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CREATIVITY = listOf(0.3f, 0.7f, 1.1f)
private val REPLY_LENGTH = listOf(256, 512, 1024)

private fun nearestIndex(options: List<Float>, value: Float): Int =
    options.indices.minBy { abs(options[it] - value) }

private fun f2(v: Float) = String.format(Locale.US, "%.2f", v)

@Composable
fun ModelSettingsScreen(onBack: () -> Unit, vm: ModelConfigViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val characterActive by vm.characterActive.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Model settings", onBack = onBack, subtitle = vm.model?.displayName)
        NeoSegmented(listOf("Basic", "Advanced", "Fine-tune"), tab, { tab = it }, Modifier.padding(horizontal = 16.dp))
        val s = settings ?: return@Column
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                0 -> BasicTab(s, vm::update, characterActive)
                1 -> AdvancedTab(s, vm::update, vm::reset)
                else -> FineTuneTab(s, vm::update, vm::addLora, vm::removeLora)
            }
        }
    }
}

@Composable
private fun BasicTab(s: ModelSettings, update: ((ModelSettings) -> ModelSettings) -> Unit, characterActive: Boolean) {
    SectionLabel("Personality")
    Text("Tell the model how to behave in every chat.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
    if (characterActive) {
        Text(
            "A character is chosen in Tools, so its instructions are used instead of this text. Choose Normal assistant in Characters to use this text again.",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
    NeoTextField(
        value = s.systemPrompt,
        onValueChange = { v -> update { it.copy(systemPrompt = v) } },
        placeholder = "e.g. You are a patient teacher who explains things simply.",
        modifier = Modifier.fillMaxWidth(),
        minLines = 4,
        maxLines = 10,
    )

    SectionLabel("Creativity")
    NeoSegmented(
        listOf("Focused", "Balanced", "Creative"),
        nearestIndex(CREATIVITY, s.temperature),
        { i -> update { it.copy(temperature = CREATIVITY[i]) } },
    )

    SectionLabel("Reply length")
    NeoSegmented(
        listOf("Short", "Medium", "Long"),
        nearestIndex(REPLY_LENGTH.map { it.toFloat() }, s.maxTokens.toFloat()),
        { i -> update { it.copy(maxTokens = REPLY_LENGTH[i]) } },
    )

    NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        NeoToggleRow(
            "Think before answering",
            "For models that can think, like Qwen 3. Turn off for faster replies.",
            checked = s.thinking,
            onCheckedChange = { v -> update { it.copy(thinking = v) } },
        )
    }
}

@Composable
private fun AdvancedTab(
    s: ModelSettings,
    update: ((ModelSettings) -> ModelSettings) -> Unit,
    reset: () -> Unit,
) {
    val maxThreads = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
    NeoCard(Modifier.fillMaxWidth()) {
        NeoSliderRow(
            "Temperature", f2(s.temperature), s.temperature, 0f..2f, 39,
            { v -> update { it.copy(temperature = (v * 20).roundToInt() / 20f) } },
            help = "Higher = more random.",
        )
        NeoSliderRow(
            "Top-P", f2(s.topP), s.topP, 0.05f..1f, 18,
            { v -> update { it.copy(topP = (v * 20).roundToInt() / 20f) } },
        )
        NeoSliderRow(
            "Top-K", s.topK.toString(), s.topK.toFloat(), 1f..100f, 98,
            { v -> update { it.copy(topK = v.roundToInt()) } },
        )
        NeoSliderRow(
            "Repeat penalty", f2(s.repeatPenalty), s.repeatPenalty, 1f..1.5f, 9,
            { v -> update { it.copy(repeatPenalty = (v * 20).roundToInt() / 20f) } },
            help = "Stops the model repeating itself.",
        )
    }
    NeoCard(Modifier.fillMaxWidth()) {
        NeoSliderRow(
            "Max reply tokens", s.maxTokens.toString(), s.maxTokens.toFloat(), 64f..2048f, 30,
            { v -> update { it.copy(maxTokens = ((v / 64).roundToInt() * 64).coerceIn(64, 2048)) } },
        )
        NeoSliderRow(
            "CPU threads", s.threads.toString(), s.threads.toFloat(), 1f..maxThreads.toFloat(), (maxThreads - 2).coerceAtLeast(0),
            { v -> update { it.copy(threads = v.roundToInt()) } },
            help = "4 is usually fastest. Applies next time the model loads.",
        )
    }
    NeoCard(Modifier.fillMaxWidth(), color = Neo.Line) {
        Text("Chat template", style = MaterialTheme.typography.titleMedium)
        Text("Read automatically from the model file.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
    }
    NeoButton("Reset to defaults", onClick = reset, color = Neo.Card, icon = Icons.Outlined.Refresh, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FineTuneTab(
    s: ModelSettings,
    update: ((ModelSettings) -> ModelSettings) -> Unit,
    onAdd: (android.net.Uri) -> Unit,
    onRemove: (String) -> Unit,
) {
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onAdd(uri) }
    NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
        Text("Fine-tune adapters", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Add small LoRA files (.gguf) that teach this model a new skill, like a school subject or Tamil chat. They must be made for this exact model. Train one on Colab, copy it to your phone, then add it here.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    s.loras.forEach { l ->
        NeoCard(Modifier.fillMaxWidth()) {
            NeoToggleRow(l.name.removeSuffix(".gguf"), "Applies next time the model loads", l.enabled,
                { v -> update { it.copy(loras = it.loras.map { x -> if (x.name == l.name) x.copy(enabled = v) else x }) } })
            NeoSliderRow("Strength", f2(l.strength), l.strength, 0.1f..2f, 18,
                { v -> update { it.copy(loras = it.loras.map { x -> if (x.name == l.name) x.copy(strength = (v * 10).roundToInt() / 10f) else x }) } })
            NeoButton("Remove", onClick = { onRemove(l.name) }, color = Neo.Card, small = true)
        }
    }
    NeoButton("Add fine-tune file", onClick = { picker.launch(arrayOf("*/*")) }, icon = Icons.Outlined.UploadFile, modifier = Modifier.fillMaxWidth())
}
