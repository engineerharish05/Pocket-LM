package com.engineerharish.pocketlm.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.fitFor
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.ModelsViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.theme.Neo

/** Full-screen page that lists Hugging Face models for a search, and the files inside one model. */
@Composable
fun SearchModelsScreen(initialQuery: String, onBack: () -> Unit, vm: ModelsViewModel = viewModel()) {
    val results by vm.hfResults.collectAsStateWithLifecycle()
    val opened by vm.hfFiles.collectAsStateWithLifecycle()
    val busy by vm.hfBusy.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.searchHf(initialQuery) }
    LaunchedEffect(Unit) {
        vm.notices.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    // Back from a model's file list returns to the results first.
    BackHandler(enabled = opened != null) { vm.closeHfRepo() }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar(
            if (opened != null) "Pick a file" else "Search results",
            onBack = { if (opened != null) vm.closeHfRepo() else onBack() },
            subtitle = if (opened != null) opened!!.first else "Hugging Face · GGUF models",
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoTextField(query, { query = it }, "e.g. qwen, llama, gemma", Modifier.weight(1f), maxLines = 1)
            NeoButton(if (busy) "…" else "Search", onClick = { vm.searchHf(query.trim()) }, small = true, enabled = !busy)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val files = opened
            if (files != null) {
                item {
                    Text(
                        "Q4_K_M is a good balance of size and quality.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Neo.InkSoft,
                    )
                }
                items(files.second, key = { "f" + it.name }) { f ->
                    val fit = fitFor(f.sizeBytes, vm.ramBytes)
                    val busy = downloads.any { it.fileName == f.name && !it.failed }
                    val state = when {
                        busy -> "Downloading…"
                        models.any { it.fileName == f.name } -> "Downloaded"
                        else -> null
                    }
                    NeoCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(f.name.removeSuffix(".gguf"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            NeoBadge(fit.label, fit.color())
                        }
                        Text(formatBytes(f.sizeBytes), style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
                        combinedDownload(downloads, f.name)?.let { InlineDownloadProgress(it) }
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            NeoButton(
                                state ?: "Download",
                                onClick = { vm.downloadHf(files.first, f) },
                                enabled = state == null,
                                small = true,
                                icon = if (state == null) Icons.Outlined.Download else null,
                            )
                            if (busy) NeoButton("Cancel", onClick = { vm.cancelDownloadsFor(f.name) }, color = Neo.Red, small = true)
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Anyone can upload models here. Download only from makers you trust.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Neo.InkSoft,
                    )
                }
                if (busy && results.isEmpty()) {
                    item { Text("Searching…", style = MaterialTheme.typography.bodyLarge, color = Neo.InkSoft) }
                }
                items(results, key = { "r" + it.id }) { r ->
                    NeoCard(Modifier.fillMaxWidth(), onClick = { vm.openHfRepo(r.id) }) {
                        Text(r.id, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text("${r.downloads} downloads · ${r.likes} likes", style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
                    }
                }
            }
        }
    }
}
