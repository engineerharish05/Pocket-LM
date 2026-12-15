package com.engineerharish.pocketlm.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.engineerharish.pocketlm.R
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engineerharish.pocketlm.data.LoadState
import com.engineerharish.pocketlm.data.LocalModel
import com.engineerharish.pocketlm.data.formatBytes
import com.engineerharish.pocketlm.ui.ChatViewModel
import com.engineerharish.pocketlm.ui.Role
import com.engineerharish.pocketlm.ui.UiMessage
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.ui.components.NeoCard
import com.engineerharish.pocketlm.ui.components.NeoIconButton
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.splitThinking
import com.engineerharish.pocketlm.ui.theme.Neo

/** A different greeting each time the app is opened. */
private val HOME_MESSAGES = listOf(
    "Hi! Ask me anything." to "The AI runs fully on your phone, and your chats stay on it.",
    "What shall we figure out today?" to "Small questions, big ones, all welcome. It all stays on this phone.",
    "Hello there!" to "Your own AI, no account and no cloud. Just ask.",
    "Ready when you are." to "Ask, write, learn or brainstorm. Nothing leaves your phone.",
    "Got something on your mind?" to "Type it below. Your chats are saved only on this phone.",
    "Let's make something." to "An email, a plan, a poem or a quick answer. Just say what you need.",
    "Curious about something?" to "Ask me to explain it like you're five, or like an expert.",
    "Good to see you!" to "Pick a model, ask a question, and let's get going.",
)

private val SUGGESTIONS = listOf(
    "Explain how rainbows form",
    "Help me write a polite email",
    "Quiz me on a topic",
    "Give me a simple dinner idea",
)

@Composable
fun ChatScreen(onOpenModels: () -> Unit, vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val homeSeed by vm.homeSeed.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val generating by vm.generating.collectAsStateWithLifecycle()
    val load by vm.loadState.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    val character by vm.character.collectAsStateWithLifecycle()
    val pendingImage by vm.pendingImage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        vm.notices.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    // Follow the reply as it streams in, unless you've scrolled up to read something.
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isEmpty()) return@LaunchedEffect
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        // lastVisible < 0 means the list was just opened (for example a saved chat): start at the newest message.
        if (lastVisible < 0 || lastVisible >= messages.lastIndex - 1) listState.scrollToItem(messages.lastIndex, 100_000)
    }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!heard.isNullOrBlank()) vm.setDraft((vm.draft.value + " " + heard).trim())
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }

    Column(Modifier.fillMaxSize()) {
        ChatHeader(
            load = load,
            models = models,
            onPick = vm::switchModel,
            onOpenMenu = vm::refreshModels,
            onManage = onOpenModels,
            onNew = vm::newChat,
            onCancelLoad = vm::cancelLoad,
            hasMessages = messages.isNotEmpty(),
        )

        if (messages.isEmpty()) {
            EmptyChat(
                load = load,
                hasModels = models.isNotEmpty(),
                characterName = character?.name,
                greeting = HOME_MESSAGES[homeSeed % HOME_MESSAGES.size],
                onOpenModels = onOpenModels,
                onSuggestion = vm::setDraft,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(messages, key = { it.id }) { m ->
                    if (m.role == Role.User) {
                        UserBubble(m, canEdit = !generating, onEdit = { vm.edit(m.id) })
                    } else {
                        AssistantBubble(
                            m,
                            onAction = { a ->
                                try { context.startActivity(com.engineerharish.pocketlm.data.PhoneActions.intent(a)) }
                                catch (e: Exception) { Toast.makeText(context, "This phone can't do that.", Toast.LENGTH_SHORT).show() }
                            },
                            busy = generating,
                            onSpeak = { vm.speak(m.text) },
                            onRetry = { vm.retry(m.id) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(splitThinking(m.text).answer))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            }
        }

        if (editing) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).neo(color = Neo.Yellow, radius = 14.dp, shadow = 3.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Editing your message. Sending replaces it and what came after.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                NeoButton("Cancel", onClick = vm::cancelEdit, color = Neo.Card, small = true)
            }
        }
        pendingImage?.let { PendingImage(it, onRemove = vm::clearImage) }
        Composer(
            value = draft,
            imageReady = pendingImage != null,
            onValueChange = vm::setDraft,
            generating = generating,
            onSend = vm::send,
            onStop = vm::stop,
            onMic = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your message")
                try {
                    speech.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, "Voice typing isn't available on this phone.", Toast.LENGTH_LONG).show()
                }
            },
            onImage = {
                if (vm.canUseImages()) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else {
                    Toast.makeText(
                        context,
                        "Load a vision model first (like SmolVLM) from the Models tab.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
}

@Composable
private fun ChatHeader(
    load: LoadState,
    models: List<LocalModel>,
    onPick: (LocalModel) -> Unit,
    onOpenMenu: () -> Unit,
    onManage: () -> Unit,
    onNew: () -> Unit,
    onCancelLoad: () -> Unit,
    hasMessages: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val (label, dot) = when (load) {
        LoadState.Idle -> "Pick a model" to Neo.Line
        is LoadState.Loading -> "Loading ${load.name}…" to Neo.Yellow
        is LoadState.Ready -> load.model.displayName to Neo.Green
        is LoadState.Failed -> "Couldn't load ${load.name}" to Neo.Red
    }
    Column {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val openDrawer = com.engineerharish.pocketlm.ui.components.LocalOpenDrawer.current
        Box(
            Modifier
                .size(54.dp)
                .neo(color = Neo.Card, radius = 16.dp, shadow = 3.dp)
                .clickable(role = SemanticsRole.Button) { openDrawer?.invoke() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = Neo.Ink, modifier = Modifier.size(30.dp))
        }
        Box(
            Modifier.size(54.dp).neo(color = Neo.Card, radius = 16.dp, shadow = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_logo), contentDescription = "Pocket LM", modifier = Modifier.size(36.dp))
        }
        Box(Modifier.weight(1f)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .neo(radius = 12.dp, shadow = 3.dp)
                .clickable(role = SemanticsRole.Button) {
                    onOpenMenu()
                    menuOpen = true
                }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dot)
                    .border(2.dp, Neo.Ink, CircleShape),
            )
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Neo.Ink)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = Neo.Card) {
            DropdownMenuItem(
                text = { Text("New chat", fontWeight = FontWeight.Bold) },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                enabled = hasMessages,
                onClick = {
                    menuOpen = false
                    onNew()
                },
            )
            if (models.isEmpty()) {
                DropdownMenuItem(text = { Text("No models on this phone yet") }, onClick = {}, enabled = false)
            }
            models.forEach { m ->
                val current = (load as? LoadState.Ready)?.model?.file == m.file
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(m.displayName, fontWeight = if (current) FontWeight.Black else FontWeight.SemiBold)
                            Text(
                                if (current) "In use" else formatBytes(m.sizeBytes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Neo.InkSoft,
                            )
                        }
                    },
                    onClick = {
                        menuOpen = false
                        if (!current) onPick(m)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Get or manage models…", fontWeight = FontWeight.Bold) },
                onClick = {
                    menuOpen = false
                    onManage()
                },
            )
        }
        }
    }
    if (load is LoadState.Loading) {
        com.engineerharish.pocketlm.ui.components.NeoPixelProgressLabeled(
            "Loading model",
            load.progress,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            waiting = load.progress <= 0f,
            onCancel = onCancelLoad,
        )
    }
    Box(Modifier.fillMaxWidth().height(3.dp).background(Neo.Ink))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChat(
    load: LoadState,
    hasModels: Boolean,
    characterName: String?,
    greeting: Pair<String, String>,
    onOpenModels: () -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        NeoCard(color = Neo.Yellow, modifier = Modifier.fillMaxWidth()) {
            Text(greeting.first, style = MaterialTheme.typography.headlineLarge)
            Text(
                greeting.second,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (characterName != null) {
                Text("Chatting as $characterName", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            }
            if (load !is LoadState.Ready && hasModels) {
                Text(
                    "Your model loads when you send your first message. Tap the model name above to switch.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (!hasModels) {
                NeoButton(
                    "Get a model",
                    onClick = onOpenModels,
                    color = Neo.Card,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SUGGESTIONS.forEach { s ->
                Box(
                    Modifier
                        .neo(radius = 20.dp, shadow = 3.dp)
                        .clickable { onSuggestion(s) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(s, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun UserBubble(m: UiMessage, canEdit: Boolean, onEdit: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        m.image?.let { Thumb(it, 160.dp) }
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .neo(Neo.Blue, shadow = 3.dp)
                .padding(12.dp),
        ) {
            Text(m.text, style = MaterialTheme.typography.bodyLarge)
        }
        if (canEdit) SmallAction("Edit", Icons.Outlined.Edit, onEdit)
    }
}

@Composable
private fun AssistantBubble(
    m: UiMessage,
    onAction: (com.engineerharish.pocketlm.data.PhoneAction) -> Unit,
    busy: Boolean,
    onSpeak: () -> Unit,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
) {
    val parsed = remember(m.text) { splitThinking(m.text) }
    Column(Modifier.fillMaxWidth(0.94f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (parsed.thoughts != null) ThoughtChip(parsed.thoughts, parsed.done)
        NeoCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            if (parsed.answer.isBlank() && m.streaming) {
                com.engineerharish.pocketlm.ui.components.ThinkingDots()
            } else {
                RichText(parsed.answer)
            }
        }
        m.action?.let { NeoButton(it.label, onClick = { onAction(it) }, modifier = Modifier.fillMaxWidth()) }
        if (!m.streaming && m.action == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallAction("Read aloud", Icons.AutoMirrored.Outlined.VolumeUp, onSpeak)
                if (!busy) SmallAction("Retry", Icons.Outlined.Refresh, onRetry)
                SmallAction("Copy", Icons.Outlined.ContentCopy, onCopy)
            }
            m.stats?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Neo.InkSoft) }
        }
    }
}

@Composable
private fun ThoughtChip(thoughts: String, done: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .neo(Neo.Line, radius = 20.dp, shadow = 2.dp)
                .clickable { open = !open }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (done) "Thought it through" else "Thinking", style = MaterialTheme.typography.labelLarge)
            if (!done) com.engineerharish.pocketlm.ui.components.ThinkingDots()
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        if (open) {
            Text(
                thoughts,
                style = MaterialTheme.typography.bodyMedium,
                color = Neo.InkSoft,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
        }
    }
}

@Composable
private fun Thumb(bytes: ByteArray, size: androidx.compose.ui.unit.Dp) {
    val bmp = remember(bytes) { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
    if (bmp != null) {
        Image(
            bmp,
            contentDescription = "Attached picture",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).neo(Neo.Card, radius = 12.dp, shadow = 3.dp),
        )
    }
}

@Composable
private fun PendingImage(bytes: ByteArray, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Thumb(bytes, 64.dp)
        Text("Picture attached", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        NeoButton("Remove", onClick = onRemove, color = Neo.Card, small = true)
    }
}

@Composable
private fun SmallAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = SemanticsRole.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = Neo.Ink)
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Composer(
    imageReady: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    generating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMic: () -> Unit,
    onImage: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NeoIconButton(Icons.Outlined.Image, "Add image", onImage, color = if (imageReady) Neo.Yellow else Neo.Card)
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .neo(radius = 14.dp, shadow = 3.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Neo.Ink),
                cursorBrush = SolidColor(Neo.Ink),
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) Text("Message…", style = MaterialTheme.typography.bodyLarge, color = Neo.InkSoft)
                    inner()
                },
            )
        }
        when {
            generating -> NeoIconButton(Icons.Filled.Stop, "Stop", onStop, color = Neo.Red)
            value.isBlank() && !imageReady -> NeoIconButton(Icons.Outlined.Mic, "Speak", onMic)
            else -> NeoIconButton(Icons.Filled.ArrowUpward, "Send", onSend, color = Neo.Yellow)
        }
    }
}

// ---------------------------------------------------------------- Simple markdown

private data class Part(val code: Boolean, val text: String)

private fun splitCode(text: String): List<Part> {
    val out = mutableListOf<Part>()
    var i = 0
    var code = false
    while (true) {
        val j = text.indexOf("```", i)
        val chunk = if (j < 0) text.substring(i) else text.substring(i, j)
        out += Part(code, if (code) stripLanguage(chunk) else chunk.trim())
        if (j < 0) break
        code = !code
        i = j + 3
    }
    return out.filter { it.text.isNotEmpty() }
}

private fun stripLanguage(s: String): String {
    val nl = s.indexOf('\n')
    val first = if (nl >= 0) s.substring(0, nl).trim() else ""
    return (if (nl >= 0 && first.matches(Regex("[A-Za-z0-9_+#.-]*"))) s.substring(nl + 1) else s).trimEnd()
}

private fun inlineMarkdown(s: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < s.length) {
        when {
            s.startsWith("**", i) -> {
                val e = s.indexOf("**", i + 2)
                if (e > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.substring(i + 2, e)) }
                    i = e + 2
                } else {
                    append("**"); i += 2
                }
            }
            s[i] == '`' -> {
                val e = s.indexOf('`', i + 1)
                if (e > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Neo.Line)) {
                        append(s.substring(i + 1, e))
                    }
                    i = e + 1
                } else {
                    append('`'); i++
                }
            }
            s.startsWith("### ", i) && (i == 0 || s[i - 1] == '\n') -> i += 4
            s.startsWith("## ", i) && (i == 0 || s[i - 1] == '\n') -> i += 3
            s.startsWith("# ", i) && (i == 0 || s[i - 1] == '\n') -> i += 2
            else -> {
                append(s[i]); i++
            }
        }
    }
}

@Composable
private fun RichText(text: String) {
    val parts = remember(text) { splitCode(text) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        parts.forEach { p ->
            if (p.code) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Neo.Ink)
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(p.text, color = Neo.Card, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
                }
            } else {
                Text(inlineMarkdown(p.text), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
