package com.engineerharish.pocketlm.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.CATALOG
import com.engineerharish.pocketlm.data.CatalogModel
import com.engineerharish.pocketlm.data.DownloadInfo
import com.engineerharish.pocketlm.data.Fit
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.LocalModel
import com.engineerharish.pocketlm.data.fitFor
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.ModelsViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoProgress
import com.engineerharish.pocketlm.ui.components.NeoSegmented
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.theme.Neo

fun Fit.color(): Color = when (this) {
    Fit.Good -> Neo.Green
    Fit.Tight -> Neo.Yellow
    Fit.TooBig -> Neo.Red
}

@Composable
fun ModelsScreen(onOpenModel: (String) -> Unit, vm: ModelsViewModel = viewModel()) {
    val models by vm.models.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val load by vm.loadState.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val hfResults by vm.hfResults.collectAsStateWithLifecycle()
    val hfFiles by vm.hfFiles.collectAsStateWithLifecycle()
    val hfBusy by vm.hfBusy.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }
    LaunchedEffect(Unit) {
        vm.notices.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Models", subtitle = "${models.size} on this phone")
        NeoSegmented(
            listOf("My models", "Get more"),
            tab,
            { tab = it },
            Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tab == 0) {
                if (downloads.isNotEmpty()) {
                    item { SectionLabel("Downloading") }
                    items(downloads, key = { "d${it.id}" }) { d ->
                        DownloadCard(d, onCancel = { vm.cancelDownload(d.id) })
                    }
                }
                if (models.isEmpty() && downloads.isEmpty()) {
                    item {
                        NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                            Text("No models yet", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Download one from the list, or import a .gguf file you already have.",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                            NeoButton("See models", onClick = { tab = 1 }, color = Neo.Card)
                        }
                    }
                }
                if (models.isNotEmpty()) item { SectionLabel("On this phone") }
                items(models, key = { it.fileName }) { m ->
                    LocalModelCard(
                        m,
                        loaded = (load as? LoadState.Ready)?.model?.file == m.file,
                        onClick = { onOpenModel(m.fileName) },
                    )
                }
                item {
                    NeoButton(
                        if (importing) "Importing…" else "Import .gguf file",
                        onClick = { picker.launch(arrayOf("*/*")) },
                        color = Neo.Card,
                        icon = Icons.Outlined.UploadFile,
                        enabled = !importing,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            } else {
                item {
                    Text(
                        "Picked for phones. Labels show how well each one fits your phone's memory.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Neo.InkSoft,
                    )
                }
                items(CATALOG, key = { it.id }) { cm ->
                    val state = when {
                        models.any { it.fileName == cm.fileName } -> "Downloaded"
                        downloads.any { it.fileName == cm.fileName && !it.failed } -> "Downloading…"
                        else -> null
                    }
                    CatalogCard(cm, fitFor(cm.totalBytes, vm.ramBytes), state, onDownload = { vm.download(cm) })
                }
                item {
                    SectionLabel("Search Hugging Face")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NeoTextField(query, { query = it }, "e.g. qwen, llama, gemma", Modifier.weight(1f), maxLines = 1)
                        NeoButton(if (hfBusy) "…" else "Search", onClick = { vm.searchHf(query) }, small = true, enabled = !hfBusy)
                    }
                }
                val opened = hfFiles
                if (opened != null) {
                    item {
                        NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                            Text(opened.first, style = MaterialTheme.typography.titleMedium)
                            Text("Pick a file. Q4_K_M is a good balance of size and quality.", style = MaterialTheme.typography.bodyMedium)
                            NeoButton("Back to results", onClick = vm::closeHfRepo, small = true, color = Neo.Card, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    items(opened.second, key = { "f" + it.name }) { f ->
                        val fit = fitFor(f.sizeBytes, vm.ramBytes)
                        NeoCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(f.name.removeSuffix(".gguf"), style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.weight(1f))
                                NeoBadge(fit.label, fit.color())
                            }
                            Text(formatBytes(f.sizeBytes), style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
                            NeoButton("Download", onClick = { vm.downloadHf(opened.first, f) }, small = true, icon = Icons.Outlined.Download, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                } else {
                    items(hfResults, key = { "r" + it.id }) { r ->
                        NeoCard(Modifier.fillMaxWidth(), onClick = { vm.openHfRepo(r.id) }) {
                            Text(r.id, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text("${r.downloads} downloads · ${r.likes} likes", style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalModelCard(m: LocalModel, loaded: Boolean, onClick: () -> Unit) {
    NeoCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(m.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text("${formatBytes(m.sizeBytes)} · GGUF", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
            }
            if (m.canSeeImages) NeoBadge("Sees images", Neo.Blue)
            if (loaded) NeoBadge("Loaded", Neo.Green)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun DownloadCard(d: DownloadInfo, onCancel: () -> Unit) {
    NeoCard(Modifier.fillMaxWidth()) {
        Text(d.fileName.removeSuffix(".gguf"), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        if (d.failed) {
            Text("Download failed. Check your internet and try again.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft)
        } else {
            NeoProgress(d.progress, Modifier.padding(vertical = 8.dp))
            Text(
                if (d.totalBytes > 0) "${formatBytes(d.downloadedBytes)} of ${formatBytes(d.totalBytes)}" else "Waiting to start…",
                style = MaterialTheme.typography.bodyMedium,
                color = Neo.InkSoft,
            )
        }
        NeoButton(
            if (d.failed) "Remove" else "Cancel",
            onClick = onCancel,
            color = Neo.Card,
            small = true,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun CatalogCard(cm: CatalogModel, fit: Fit, state: String?, onDownload: () -> Unit) {
    NeoCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(cm.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            NeoBadge(fit.label, fit.color())
        }
        Text("${cm.maker} · ${formatBytes(cm.totalBytes)}${if (cm.isVision) " · sees images" else ""}", style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
        Text(cm.blurb, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        NeoButton(
            state ?: "Download",
            onClick = onDownload,
            enabled = state == null,
            icon = if (state == null) Icons.Outlined.Download else null,
            small = true,
        )
    }
}
