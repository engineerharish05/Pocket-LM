package com.engineerharish.pocketlm.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.ui.components.NeoBadge
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoTopBar
import com.engineerharish.pocketlm.ui.theme.Neo

private data class ToolTile(
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val color: Color,
    val open: (() -> Unit)? = null,
)

@Composable
fun ToolsScreen(onOpenModels: () -> Unit, onOpenCharacters: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val tiles = listOf(
        ToolTile("Characters", "Chat personas", Icons.Outlined.Face, Neo.Pink, onOpenCharacters),
        ToolTile("Audio Scribe", "Speech to text", Icons.Outlined.GraphicEq, Neo.Blue) { onOpen("scribe") },
        ToolTile("Prompt Lab", "Try one prompt", Icons.Outlined.Science, Neo.Yellow) { onOpen("promptlab") },
        ToolTile("Skills", "Date, maths, wiki", Icons.Outlined.Extension, Neo.Green) { onOpen("skills") },
        ToolTile("Phone actions", "Timer, call, maps", Icons.Outlined.PhoneAndroid, Neo.Card) { onOpen("phone") },
        ToolTile("Benchmark", "Test phone speed", Icons.Outlined.Speed, Neo.Card) { onOpen("benchmark") },
        ToolTile("Get models", "Download & import", Icons.Outlined.Download, Neo.Yellow, onOpenModels),
        ToolTile("Garden game", "Labs mini-game", Icons.Outlined.LocalFlorist, Neo.Green) { onOpen("garden") },
    )

    Column(Modifier.fillMaxSize()) {
        NeoTopBar("Tools", subtitle = "Extra things the AI can do")
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(tiles, key = { it.title }) { t ->
                NeoCard(
                    Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    color = t.color,
                    onClick = {
                        val open = t.open
                        if (open != null) open()
                        else Toast.makeText(context, "${t.title} is coming in a later update.", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Row {
                        Icon(t.icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = Neo.Ink)
                        Spacer(Modifier.weight(1f))
                        if (t.open == null) NeoBadge("Soon", Neo.Card)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                    Text(t.desc, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
    }
}
