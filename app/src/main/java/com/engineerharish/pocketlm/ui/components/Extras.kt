package com.engineerharish.pocketlm.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engineerharish.pocketlm.ui.theme.Neo
import kotlinx.coroutines.delay

/**
 * A progress bar made of square "pixels". The pixel that is filling in blinks when
 * nothing has moved for a moment (slow connection or still waiting), or when [waiting] is set.
 */
@Composable
fun NeoPixelProgress(fraction: Float, modifier: Modifier = Modifier, waiting: Boolean = false, stallMs: Long = 2500) {
    val f = fraction.coerceIn(0f, 1f)
    var stalled by remember { mutableStateOf(false) }
    LaunchedEffect(f) {
        stalled = false
        delay(stallMs)
        stalled = true
    }
    val blink = (waiting || stalled) && f < 1f
    val t = rememberInfiniteTransition(label = "pixel")
    val alpha by t.animateFloat(
        initialValue = 1f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "pixelAlpha",
    )
    val count = 20
    val filled = (f * count).toInt().coerceAtMost(count)
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Neo.Line)
            .border(2.dp, Neo.Ink, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(count) { i ->
            val on = i < filled
            val active = blink && i == filled
            val px = RoundedCornerShape(2.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(16.dp)
                    .then(
                        when {
                            on -> Modifier.background(Neo.Yellow, px).border(1.dp, Neo.Ink, px)
                            active -> Modifier.graphicsLayer { this.alpha = alpha }.background(Neo.Yellow, px).border(1.dp, Neo.Ink, px)
                            else -> Modifier
                        },
                    ),
            )
        }
    }
}

/** A percentage number with its pixel bar. */
@Composable
fun NeoPixelProgressLabeled(label: String, fraction: Float, modifier: Modifier = Modifier, waiting: Boolean = false, onCancel: (() -> Unit)? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(fraction.coerceIn(0f, 1f) * 100).toInt()}%", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        }
        NeoPixelProgress(fraction, waiting = waiting)
        if (onCancel != null) NeoButton("Cancel", onClick = onCancel, color = Neo.Red, small = true)
    }
}

/** Three dots that wave up and down one after another. */
@Composable
fun ThinkingDots(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "dots")
    Row(
        modifier.padding(vertical = 8.dp).semantics { contentDescription = "Thinking" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val y by t.animateFloat(
                initialValue = 0f,
                targetValue = -1f,
                animationSpec = infiniteRepeatable(
                    tween(380, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 130),
                ),
                label = "dot$i",
            )
            Box(
                Modifier
                    .size(10.dp)
                    .graphicsLayer { translationY = y * 6.dp.toPx() }
                    .background(Neo.Yellow, CircleShape)
                    .border(2.dp, Neo.Ink, CircleShape),
            )
        }
    }
}

/** Shown when a saved chat is long-pressed: rename or delete. */
@Composable
fun ChatMenuDialog(title: String, onRename: () -> Unit, onExport: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neo.Card,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeoButton("Rename", onClick = onRename, modifier = Modifier.fillMaxWidth(), icon = Icons.Outlined.Edit)
                NeoButton("Export as text", onClick = onExport, modifier = Modifier.fillMaxWidth(), color = Neo.Card, icon = Icons.Outlined.Share)
                NeoButton("Delete", onClick = onDelete, modifier = Modifier.fillMaxWidth(), color = Neo.Red, icon = Icons.Outlined.Delete)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun RenameChatDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neo.Card,
        title = { Text("Rename chat") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DeleteChatDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neo.Card,
        title = { Text("Delete this chat?") },
        text = { Text("It is removed from this phone and can't be brought back.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Shown when a file can't be used where it is: allow All files access in Android settings, or copy it. */
@Composable
fun CopyChoiceDialog(onAllow: () -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neo.Card,
        title = { Text("Use it without copying?") },
        text = {
            Text(
                "Android doesn't let Pocket LM use this file where it is. To avoid a copy, turn on \"All files access\" for Pocket LM in the " +
                    "screen that opens, come back, and pick the file again. Pocket LM only opens files you pick, and you can turn this off any time.\n\n" +
                    "Or copy it into the app (this uses extra space).",
            )
        },
        confirmButton = { TextButton(onClick = onAllow) { Text("Allow access") } },
        dismissButton = {
            Row {
                TextButton(onClick = onCopy) { Text("Copy instead") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Opens Android's "All files access" page for this app. */
fun openAllFilesAccessSettings(context: android.content.Context) {
    val pkg = android.net.Uri.parse("package:" + context.packageName)
    val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** File picker that also lets the app keep reading the chosen file later (needed to use a model where it sits). */
class OpenPersistableDocument : androidx.activity.result.contract.ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: android.content.Context, input: Array<String>): android.content.Intent =
        super.createIntent(context, input).addFlags(
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
}

/** Opens Android's share sheet with a chat as plain text, so the person picks where it goes. */
fun shareChatText(context: android.content.Context, title: String, text: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_SUBJECT, title)
        .putExtra(android.content.Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(android.content.Intent.createChooser(send, "Export chat").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
