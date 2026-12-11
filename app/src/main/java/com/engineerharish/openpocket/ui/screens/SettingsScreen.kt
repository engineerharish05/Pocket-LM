package com.engineerharish.openpocket.ui.screens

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
import com.engineerharish.openpocket.BuildConfig
import com.engineerharish.openpocket.data.formatBytes
import com.engineerharish.openpocket.ui.SettingsViewModel
import com.engineerharish.openpocket.ui.components.NeoButton
import com.engineerharish.openpocket.ui.components.NeoCard
import com.engineerharish.openpocket.ui.components.NeoDivider
import com.engineerharish.openpocket.ui.components.NeoToggleRow
import com.engineerharish.openpocket.ui.components.NeoTopBar
import com.engineerharish.openpocket.ui.components.SectionLabel
import com.engineerharish.openpocket.ui.theme.Neo

@Composable
fun SettingsScreen(onOpenModels: () -> Unit, vm: SettingsViewModel = viewModel()) {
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
                    "Turns off web features. Downloads you start still work.",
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

            SectionLabel("About")
            NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                Text("OpenPocket ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Runs open models on your phone with llama.cpp. Your chats never leave the device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
