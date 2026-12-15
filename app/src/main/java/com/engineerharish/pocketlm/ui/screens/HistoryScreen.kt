package com.engineerharish.pocketlm.ui.screens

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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engineerharish.pocketlm.data.ChatSummary
import com.engineerharish.pocketlm.ui.HistoryViewModel
import com.engineerharish.pocketlm.ui.components.ChatMenuDialog
import com.engineerharish.pocketlm.ui.components.DeleteChatDialog
import com.engineerharish.pocketlm.ui.components.RenameChatDialog
import com.engineerharish.pocketlm.ui.components.shareChatText
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoIconButton
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.theme.Neo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun whenText(ts: Long): String = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(ts))

@Composable
fun HistoryScreen(vm: HistoryViewModel, onBack: () -> Unit, onOpen: () -> Unit) {
    val chats by vm.chats.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var menuFor by remember { mutableStateOf<ChatSummary?>(null) }
    var renameFor by remember { mutableStateOf<ChatSummary?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var deleteAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refresh() }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar(
            "Chat history",
            onBack = onBack,
            subtitle = "${chats.size} saved on this phone",
            actions = {
                if (chats.isNotEmpty()) NeoButton("Delete all", onClick = { deleteAll = true }, color = Neo.Card, small = true)
            },
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!saving) {
                item {
                    NeoCard(Modifier.fillMaxWidth(), color = Neo.Yellow) {
                        Text("Saving is off", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "New chats are not being saved. Turn on Save chat history in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            if (chats.isEmpty()) {
                item {
                    NeoCard(Modifier.fillMaxWidth()) {
                        Text("No saved chats yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Your chats appear here after you send a message. They stay on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Neo.InkSoft,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            items(chats, key = { it.id }) { ch ->
                NeoCard(Modifier.fillMaxWidth(), onClick = { vm.open(ch.id); onOpen() }, onLongClick = { menuFor = ch }, radius = 22.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(ch.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text("${whenText(ch.updated)} · ${ch.count} messages", style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft)
                        }
                        NeoIconButton(Icons.Outlined.Delete, "Delete chat", { deleteId = ch.id })
                    }
                }
            }
        }
    }

    menuFor?.let { ch ->
        ChatMenuDialog(ch.title, onRename = { renameFor = ch; menuFor = null }, onExport = { vm.export(ch.id, ch.title) { t -> shareChatText(ctx, ch.title, t) }; menuFor = null }, onDelete = { deleteId = ch.id; menuFor = null }, onDismiss = { menuFor = null })
    }
    renameFor?.let { ch ->
        RenameChatDialog(ch.title, onSave = { vm.rename(ch.id, it); renameFor = null }, onDismiss = { renameFor = null })
    }
    deleteId?.let { id ->
        DeleteChatDialog(onConfirm = { vm.delete(id); deleteId = null }, onDismiss = { deleteId = null })
    }
    if (deleteAll) {
        AlertDialog(
            onDismissRequest = { deleteAll = false },
            containerColor = Neo.Card,
            title = { Text("Delete all chats?") },
            text = { Text("Every saved chat is removed from this phone and can't be brought back.") },
            confirmButton = { TextButton(onClick = { vm.deleteAll(); deleteAll = false }) { Text("Delete all") } },
            dismissButton = { TextButton(onClick = { deleteAll = false }) { Text("Cancel") } },
        )
    }
}
