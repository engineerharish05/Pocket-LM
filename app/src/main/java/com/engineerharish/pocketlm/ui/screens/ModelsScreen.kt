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
import com.engineerharish.pocketlm.data.MMPROJ_PREFIX
import com.engineerharish.pocketlm.data.Fit
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.LocalModel
import com.engineerharish.pocketlm.data.fitFor
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.ModelsViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoPixelProgressLabeled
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
fun ModelsScreen(onOpenModel: (String) -> Unit, onSearch: (String) -> Unit, vm: ModelsViewModel = viewModel()) {
    val models by vm.models.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val load by vm.loadState.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(com.engineerharish.pocketlm.ui.components.OpenPersistableDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }
    val copyOffer by vm.copyOffer.collectAsStateWithLifecycle()
    copyOffer?.let { u ->
        com.engineerharish.pocketlm.ui.components.CopyChoiceDialog(
            onAllow = { vm.dismissCopyOffer(); com.engineerharish.pocketlm.ui.components.openAllFilesAccessSettings(context) },
            onCopy = { vm.importModel(u, allowCopy = true) },
            onDismiss = { vm.dismissCopyOffer() },
        )
    }
    LaunchedEffect(Unit) {
        vm.notices.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Models", subtitle = "${models.size} on this phone")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoTextField(query, { query = it }, "Search Hugging Face: qwen, llama…", Modifier.weight(1f), maxLines = 1)
            NeoButton("Search", onClick = { if (query.isNotBlank()) onSearch(query.trim()) }, small = true)
        }
        NeoSegmented(
            listOf("My models", "Get more"),
            tab,
            { tab = it },
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
                                "Search above, open the Get more tab, or import a .gguf file you already have.",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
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
                    val busy = downloads.any { (it.fileName == cm.fileName || it.fileName == MMPROJ_PREFIX + cm.fileName) && !it.failed }
                    val state = when {
                        busy -> "Downloading…"
                        models.any { it.fileName == cm.fileName } -> "Downloaded"
                        else -> null
                    }
                    CatalogCard(
                        cm, fitFor(cm.totalBytes, vm.ramBytes), state,
                        progress = combinedDownload(downloads, cm.fileName, MMPROJ_PREFIX + cm.fileName),
                        onDownload = { vm.download(cm) },
                        onCancel = if (busy) ({ vm.cancelDownloadsFor(cm.fileName) }) else null,
                    )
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
            NeoPixelProgressLabeled(if (d.checking) "Checking file" else "Downloading", d.progress, Modifier.padding(vertical = 8.dp), waiting = d.totalBytes <= 0 && !d.checking)
            Text(
                if (d.checking) "Making sure the file is not damaged…" else if (d.totalBytes > 0) "${formatBytes(d.downloadedBytes)} of ${formatBytes(d.totalBytes)}" else "Waiting to start…",
                style = MaterialTheme.typography.bodyMedium,
                color = Neo.InkSoft,
            )
        }
        if (!d.checking) NeoButton(
            if (d.failed) "Remove" else "Cancel",
            onClick = onCancel,
            color = Neo.Card,
            small = true,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun CatalogCard(cm: CatalogModel, fit: Fit, state: String?, onDownload: () -> Unit, onCancel: (() -> Unit)? = null, progress: DownloadInfo? = null) {
    NeoCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(cm.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            NeoBadge(fit.label, fit.color())
        }
        Text("${cm.maker} · ${formatBytes(cm.totalBytes)}${if (cm.isVision) " · sees images" else ""}", style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
        Text(cm.blurb, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        if (progress != null) InlineDownloadProgress(progress)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NeoButton(
                state ?: "Download",
                onClick = onDownload,
                enabled = state == null,
                icon = if (state == null) Icons.Outlined.Download else null,
                small = true,
            )
            if (onCancel != null) NeoButton("Cancel", onClick = onCancel, color = Neo.Red, small = true)
        }
    }
}

/** One progress figure for a model and its image file together (null when none is downloading). */
internal fun combinedDownload(downloads: List<DownloadInfo>, vararg names: String): DownloadInfo? {
    val parts = downloads.filter { it.fileName in names && !it.failed }
    if (parts.isEmpty()) return null
    return DownloadInfo(
        id = parts.first().id,
        fileName = parts.first().fileName,
        downloadedBytes = parts.sumOf { it.downloadedBytes },
        totalBytes = if (parts.all { it.totalBytes > 0 }) parts.sumOf { it.totalBytes } else 0L,
        failed = false,
        checking = parts.any { it.checking },
    )
}

/** Percentage, pixel bar and "X of Y" for a download that is running, shown right on the model's card. */
@Composable
internal fun InlineDownloadProgress(d: DownloadInfo) {
    NeoPixelProgressLabeled(if (d.checking) "Checking file" else "Downloading", d.progress, Modifier.padding(bottom = 4.dp), waiting = d.totalBytes <= 0 && !d.checking)
    Text(
        if (d.checking) "Making sure the file is not damaged…" else if (d.totalBytes > 0) "${formatBytes(d.downloadedBytes)} of ${formatBytes(d.totalBytes)}" else "Waiting to start…",
        style = MaterialTheme.typography.bodyMedium,
        color = Neo.InkSoft,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}
