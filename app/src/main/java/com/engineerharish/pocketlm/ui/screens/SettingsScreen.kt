package com.engineerharish.pocketlm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.BuildConfig
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.SettingsViewModel
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoDivider
import com.engineerharish.pocketlm.ui.components.NeoToggleRow
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.theme.Neo

@Composable
fun SettingsScreen(onOpenModels: () -> Unit, onOpenAbout: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    var pickerOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Settings")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("Privacy")
            NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                NeoToggleRow(
                    "Offline only",
                    "Blocks all internet use, including model downloads.",
                    s.offlineOnly,
                    vm::setOffline,
                )
            }

            SectionLabel("Chat")
            NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                NeoToggleRow("Read replies aloud", "Speaks each answer when it's done.", s.readAloud, vm::setReadAloud)
                NeoDivider()
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { pickerOpen = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Default model", style = MaterialTheme.typography.titleMedium)
                            Text(
                                s.defaultModel?.removeSuffix(".gguf") ?: "Last one you used",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Neo.InkSoft,
                            )
                        }
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Last one you used") },
                            onClick = { vm.setDefaultModel(null); pickerOpen = false },
                        )
                        models.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.displayName) },
                                onClick = { vm.setDefaultModel(m.fileName); pickerOpen = false },
                            )
                        }
                    }
                }
            }

            SectionLabel("Downloads")
            NeoCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                NeoToggleRow("Wi-Fi only", "Big model files wait for Wi-Fi.", s.wifiOnlyDownloads, vm::setWifiOnly)
                NeoDivider()
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Storage", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${models.size} models · ${formatBytes(vm.storageBytes())}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Neo.InkSoft,
                        )
                    }
                    NeoButton("Manage", onClick = onOpenModels, color = Neo.Card, small = true)
                }
            }

            SectionLabel("Permissions")
            NeoCard(Modifier.fillMaxWidth()) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Text("What this app can access", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Internet: only to download models and for web skills.\nMicrophone: not needed. The mic button opens your phone's own voice typing screen, which has its own permission.\nStorage: not needed. Import opens Android's file picker, and the app gets only the file you pick. It never scans your phone.\nCamera, contacts, location: never used.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp),
                )
                NeoButton("Open app permissions", onClick = {
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }, color = Neo.Card, small = true)
            }

            SectionLabel("Reset")
            NeoCard(Modifier.fillMaxWidth()) {
                var confirmReset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                Text("Reset app settings", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Puts settings, characters, saved scores and web skills back to how they were on day one. Your downloaded models are kept.",
                    style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, modifier = Modifier.padding(vertical = 6.dp),
                )
                NeoButton("Reset settings", onClick = { confirmReset = true }, color = Neo.Card, small = true)
                if (confirmReset) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { confirmReset = false },
                        containerColor = Neo.Card,
                        title = { Text("Reset settings?") },
                        text = { Text("This can't be undone. The welcome screens will show again.") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { confirmReset = false; vm.resetSettings() }) { Text("Reset") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
                        },
                    )
                }
            }

            SectionLabel("About")
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                Text("Pocket LM ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Runs open models on your phone with llama.cpp. Your chats never leave the device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                NeoButton("Privacy, licences, report a bug", onClick = onOpenAbout, color = Neo.Card, small = true, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
