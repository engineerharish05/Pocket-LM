package com.engineerharish.pocketlm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.CHARACTER_STORE
import com.engineerharish.pocketlm.data.Character
import com.engineerharish.pocketlm.ui.CharactersViewModel
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoSegmented
import com.engineerharish.pocketlm.ui.components.NeoTextField
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.theme.Neo

private val ACCENTS = listOf(Neo.Pink, Neo.Blue, Neo.Green, Neo.Yellow, Neo.Red)
fun characterColor(i: Int): Color = ACCENTS[i.mod(ACCENTS.size)]

@Composable
fun CharactersScreen(onBack: () -> Unit, onUsed: () -> Unit, vm: CharactersViewModel = viewModel()) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val list by vm.characters.collectAsStateWithLifecycle()
    val activeId by vm.activeId.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Character?>(null) }

    val e = editing
    if (e != null) {
        EditCharacter(e, onCancel = { editing = null }, onSave = { vm.save(it); editing = null })
        return
    }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Characters", onBack = onBack, subtitle = "Pick who you are talking to")
        NeoSegmented(listOf("My characters", "Character store"), tab, { tab = it }, Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) {
                item {
                    CharacterCard(
                        Character("none", "Normal assistant", "", color = 4),
                        active = activeId == null,
                        subtitle = "Uses the model's own personality setting",
                        actionLabel = if (activeId == null) "In use" else "Use",
                        onAction = { vm.use(null); android.widget.Toast.makeText(ctx, "Using the normal assistant. Start a new chat.", android.widget.Toast.LENGTH_SHORT).show(); onUsed() },
                    )
                }
                items(list, key = { it.id }) { ch ->
                    CharacterCard(
                        ch, active = activeId == ch.id,
                        subtitle = ch.instructions,
                        actionLabel = if (activeId == ch.id) "In use" else "Use",
                        onAction = { vm.use(ch.id); android.widget.Toast.makeText(ctx, "Now chatting as ${ch.name}. Tap New in Chat to start fresh.", android.widget.Toast.LENGTH_LONG).show(); onUsed() },
                        onEdit = { editing = ch },
                        onDelete = { vm.delete(ch.id) },
                    )
                }
                item {
                    NeoButton("Create a character", onClick = {
                        editing = Character(System.currentTimeMillis().toString(), "", "", color = list.size)
                    }, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth())
                }
            } else {
                item { Text("Tap Add to copy one into My characters. You can edit it afterwards.", style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft) }
                items(CHARACTER_STORE, key = { it.id }) { ch ->
                    val has = list.any { it.id == ch.id }
                    CharacterCard(ch, active = false, subtitle = ch.instructions,
                        actionLabel = if (has) "Added" else "Add", actionEnabled = !has, onAction = { vm.addFromStore(ch) })
                }
            }
        }
    }
}

@Composable
private fun CharacterCard(
    ch: Character, active: Boolean, subtitle: String, actionLabel: String,
    onAction: () -> Unit, actionEnabled: Boolean = !active,
    onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null,
) {
    NeoCard(Modifier.fillMaxWidth(), color = if (active) Neo.Yellow else Neo.Card) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).neo(characterColor(ch.color), radius = 24.dp, shadow = 2.dp), contentAlignment = Alignment.Center) {
                Text(ch.initials, fontWeight = FontWeight.Black)
            }
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ch.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (ch.roleplay) NeoBadge("Roleplay", Neo.Card)
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Neo.InkSoft, maxLines = 2)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeoButton(actionLabel, onClick = onAction, small = true, enabled = actionEnabled, color = if (active) Neo.Card else Neo.Yellow)
            if (onEdit != null) NeoButton("Edit", onClick = onEdit, small = true, color = Neo.Card)
            if (onDelete != null) NeoButton("Delete", onClick = onDelete, small = true, color = Neo.Card)
        }
    }
}

@Composable
private fun EditCharacter(start: Character, onCancel: () -> Unit, onSave: (Character) -> Unit) {
    var name by remember { mutableStateOf(start.name) }
    var instructions by remember { mutableStateOf(start.instructions) }
    var greeting by remember { mutableStateOf(start.greeting) }
    var kind by remember { mutableIntStateOf(if (start.roleplay) 1 else 0) }

    Column(Modifier.fillMaxSize()) {
        NeoTopBar(if (start.name.isEmpty()) "New character" else "Edit character", onBack = onCancel)
        Column(
            Modifier.weight(1f).verticalScrollCompat().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionLabel("Type")
            NeoSegmented(listOf("Assistant", "Roleplay"), kind, { kind = it })
            SectionLabel("Name")
            NeoTextField(name, { name = it.take(30) }, "e.g. Physics Tutor", Modifier.fillMaxWidth())
            SectionLabel("How should it behave?")
            NeoTextField(instructions, { instructions = it }, "Describe the personality and rules.", Modifier.fillMaxWidth(), minLines = 5, maxLines = 12)
            SectionLabel("First message (optional)")
            NeoTextField(greeting, { greeting = it }, "What it says when a chat starts.", Modifier.fillMaxWidth(), minLines = 2)
            NeoButton("Save", onClick = {
                onSave(start.copy(name = name.trim(), instructions = instructions.trim(), greeting = greeting.trim(), roleplay = kind == 1))
            }, enabled = name.isNotBlank() && instructions.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier =
    this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))
