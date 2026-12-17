package com.engineerharish.pocketlm.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.ModelSettings
import com.engineerharish.pocketlm.data.estimateRamBytes
import com.engineerharish.pocketlm.data.fitFor
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.ModelConfigViewModel
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoSegmented
import com.engineerharish.pocketlm.ui.components.NeoToggleRow
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.theme.Neo

@Composable
fun ModelDetailScreen(
    onBack: () -> Unit,
    onMoreSettings: (String) -> Unit,
    onStartChat: () -> Unit,
    vm: ModelConfigViewModel = viewModel(),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val load by vm.loadState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    val model = vm.model

    LaunchedEffect(Unit) {
        vm.notices.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar(model?.displayName ?: "Model", onBack = onBack, subtitle = "Model setup")
        val s = settings
        if (model == null) {
            Text("This model file is no longer on the phone.", modifier = Modifier.padding(16.dp))
            return@Column
        }
        if (s == null) return@Column

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val fit = fitFor(model.sizeBytes, vm.ramBytes, s.contextLength)
            NeoCard(Modifier.fillMaxWidth(), color = fit.color()) {
                Text(fit.label, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${formatBytes(model.sizeBytes)} file · needs about ${formatBytes(estimateRamBytes(model.sizeBytes, s.contextLength))} " +
                        "of your ${formatBytes(vm.ramBytes)} memory",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SectionLabel("Memory length")
            Text(
                "How much of the chat the model remembers. Longer uses more memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = Neo.InkSoft,
            )
            NeoSegmented(
                listOf("Short", "Normal", "Long"),
                ModelSettings.CONTEXT_OPTIONS.indexOf(s.contextLength).coerceAtLeast(0),
                { i -> vm.update { it.copy(contextLength = ModelSettings.CONTEXT_OPTIONS[i]) } },
            )

            SectionLabel("Image chat")
            val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                com.engineerharish.pocketlm.ui.components.OpenPersistableDocument(),
            ) { uri -> if (uri != null) vm.importProjector(uri) { refresh++ } }
            val copyOffer by vm.copyOffer.collectAsStateWithLifecycle()
            val ctx = androidx.compose.ui.platform.LocalContext.current
            copyOffer?.let { u ->
                com.engineerharish.pocketlm.ui.components.CopyChoiceDialog(
                    onAllow = { vm.dismissCopyOffer(); com.engineerharish.pocketlm.ui.components.openAllFilesAccessSettings(ctx) },
                    onCopy = { vm.importProjector(u, allowCopy = true) { refresh++ } },
                    onDismiss = { vm.dismissCopyOffer() },
                )
            }
            NeoCard(Modifier.fillMaxWidth()) {
                key(refresh) {
                    if (model.canSeeImages) {
                        Text("Can see pictures", style = MaterialTheme.typography.titleMedium)
                        Text("Use the picture button in Chat.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
                    } else {
                        Text("Text only", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "To chat about pictures, pick a vision model from Get more, or add this model's image file (its mmproj .gguf).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Neo.InkSoft,
                        )
                        NeoButton(
                            "Add image file",
                            onClick = { picker.launch(arrayOf("*/*")) },
                            color = Neo.Card,
                            small = true,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            SectionLabel("Speed")
            NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                NeoToggleRow(
                    "Use GPU",
                    "Coming in a later update. Runs on the CPU for now.",
                    checked = false,
                    onCheckedChange = {},
                    enabled = false,
                )
            }

            NeoCard(Modifier.fillMaxWidth(), onClick = { onMoreSettings(model.fileName) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("More settings", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Personality, creativity, advanced and fine-tune",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Neo.InkSoft,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }

            (load as? LoadState.Loading)?.let { l ->
                com.engineerharish.pocketlm.ui.components.NeoPixelProgressLabeled("Loading model", l.progress, Modifier.padding(top = 8.dp), waiting = l.progress <= 0f, onCancel = vm::cancelLoad)
            }
            NeoButton(
                if (load is LoadState.Loading) "Loading…" else "Start chatting",
                onClick = { vm.startChat(onStartChat) },
                enabled = load !is LoadState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
            NeoButton(
                "Delete model",
                onClick = { confirmDelete = true },
                color = Neo.Card,
                icon = Icons.Outlined.Delete,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirmDelete && model != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Neo.Card,
            title = { Text("Delete ${model.displayName}?", fontWeight = FontWeight.Black) },
            text = {
                Text(
                    if (model.isLinked) "This only removes it from Pocket LM. Your original file stays where it is and is not touched."
                    else "This frees ${formatBytes(model.sizeBytes)}. You can download it again later.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onBack)
                }) { Text("Delete", color = Neo.Ink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep", color = Neo.Ink) }
            },
        )
    }
}
