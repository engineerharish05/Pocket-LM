package com.engineerharish.pocketlm.ui

import android.app.Activity
import android.net.Uri
import com.engineerharish.pocketlm.ui.screens.HistoryScreen
import com.engineerharish.pocketlm.ui.components.SectionLabel
import com.engineerharish.pocketlm.ui.components.NeoButton
import com.engineerharish.pocketlm.data.ChatSummary
import com.engineerharish.pocketlm.data.ChatRequest
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import com.engineerharish.pocketlm.ui.components.neo
import com.engineerharish.pocketlm.ui.components.LocalOpenDrawer
import com.engineerharish.pocketlm.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.DrawerValue
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.combinedClickable
import com.engineerharish.pocketlm.ui.components.ChatMenuDialog
import com.engineerharish.pocketlm.ui.components.DeleteChatDialog
import com.engineerharish.pocketlm.ui.components.RenameChatDialog
import com.engineerharish.pocketlm.ui.components.shareChatText
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engineerharish.pocketlm.PocketLmApp
import com.engineerharish.pocketlm.data.SettingsRepository
import com.engineerharish.pocketlm.ui.screens.HelpScreen
import com.engineerharish.pocketlm.ui.screens.OnboardingScreen
import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.engineerharish.pocketlm.ui.screens.BenchmarkScreen
import com.engineerharish.pocketlm.ui.screens.AboutScreen
import com.engineerharish.pocketlm.ui.screens.AudioScribeScreen
import com.engineerharish.pocketlm.ui.screens.SkillsScreen
import com.engineerharish.pocketlm.ui.screens.PhoneActionsScreen
import com.engineerharish.pocketlm.ui.screens.PromptLabScreen
import com.engineerharish.pocketlm.ui.screens.ChatScreen
import com.engineerharish.pocketlm.ui.screens.CharactersScreen
import com.engineerharish.pocketlm.ui.screens.ModelDetailScreen
import com.engineerharish.pocketlm.ui.screens.ModelSettingsScreen
import com.engineerharish.pocketlm.ui.screens.ModelsScreen
import com.engineerharish.pocketlm.ui.screens.SearchModelsScreen
import com.engineerharish.pocketlm.ui.screens.SettingsScreen
import com.engineerharish.pocketlm.ui.screens.ToolsScreen
import com.engineerharish.pocketlm.ui.theme.Neo

object Routes {
    const val CHAT = "chat"
    const val TOOLS = "tools"
    const val MODELS = "models"
    const val SETTINGS = "settings"
    const val CHARACTERS = "characters"
    const val PROMPT_LAB = "promptlab"
    const val BENCHMARK = "benchmark"
    const val SCRIBE = "scribe"
    const val SKILLS = "skills"
    const val PHONE = "phone"
    const val ABOUT = "about"
    const val HELP = "help"
    const val HISTORY = "history"
    const val SEARCH = "search/{query}"
    fun search(query: String) = "search/${Uri.encode(query)}"
    const val MODEL = "model/{name}"
    const val MODEL_SETTINGS = "model/{name}/settings"
    fun model(fileName: String) = "model/${Uri.encode(fileName)}"
    fun modelSettings(fileName: String) = "model/${Uri.encode(fileName)}/settings"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.CHAT, "Chat", Icons.Outlined.ChatBubbleOutline),
    Tab(Routes.TOOLS, "Tools", Icons.Outlined.GridView),
    Tab(Routes.MODELS, "Models", Icons.Outlined.Memory),
    Tab(Routes.SETTINGS, "Settings", Icons.Outlined.Settings),
)

fun NavController.openTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val settings = (ctx.applicationContext as PocketLmApp).container.settings
    val onboarded by settings.onboarded.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    when (onboarded) {
        null -> Box(Modifier.fillMaxSize().background(Neo.Page))
        false -> OnboardingScreen(
            onDone = { scope.launch { settings.set(SettingsRepository.Keys.ONBOARDED, true) } },
        )
        else -> MainShell(onShowWelcome = { scope.launch { settings.set(SettingsRepository.Keys.ONBOARDED, false) } })
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MainShell(onShowWelcome: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val currentTab = when {
        route == null -> Routes.CHAT
        route == Routes.ABOUT || route == Routes.HELP -> Routes.SETTINGS
        route == Routes.HISTORY -> Routes.CHAT
        route.startsWith("model") || route.startsWith("search") -> Routes.MODELS
        route in listOf(Routes.CHARACTERS, Routes.PROMPT_LAB, Routes.BENCHMARK, Routes.SCRIBE, Routes.SKILLS, Routes.PHONE) -> Routes.TOOLS
        else -> route
    }
    val nameArg = listOf(navArgument("name") { type = NavType.StringType })

    // On the first page, ask for back twice so the app isn't closed by accident.
    val context = LocalContext.current
    var lastBack by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = route == Routes.CHAT) {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000) {
            (context as? Activity)?.finish()
        } else {
            lastBack = now
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }

    val container = (context.applicationContext as PocketLmApp).container
    val historyVm: HistoryViewModel = viewModel()
    val recents by historyVm.chats.collectAsStateWithLifecycle()
    var menuChat by remember { mutableStateOf<ChatSummary?>(null) }
    var renameChat by remember { mutableStateOf<ChatSummary?>(null) }
    var deleteChat by remember { mutableStateOf<ChatSummary?>(null) }
    menuChat?.let { ch ->
        ChatMenuDialog(ch.title, onRename = { renameChat = ch; menuChat = null }, onExport = { historyVm.export(ch.id, ch.title) { t -> shareChatText(context, ch.title, t) }; menuChat = null }, onDelete = { deleteChat = ch; menuChat = null }, onDismiss = { menuChat = null })
    }
    renameChat?.let { ch -> RenameChatDialog(ch.title, onSave = { historyVm.rename(ch.id, it); renameChat = null }, onDismiss = { renameChat = null }) }
    deleteChat?.let { ch -> DeleteChatDialog(onConfirm = { historyVm.delete(ch.id); deleteChat = null }, onDismiss = { deleteChat = null }) }
    val goChat: () -> Unit = {
        if (route != Routes.CHAT && !nav.popBackStack(Routes.CHAT, inclusive = false)) nav.openTab(Routes.CHAT)
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { drawerScope.launch { drawerState.close() } }
    LaunchedEffect(drawerState.isOpen) { if (drawerState.isOpen) historyVm.refresh() }
    val isRoot = route in listOf(Routes.CHAT, Routes.TOOLS, Routes.MODELS, Routes.SETTINGS)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isRoot || drawerState.isOpen,
        drawerContent = {
            DrawerContent(
                current = if (route == Routes.HISTORY || route == Routes.HELP || route == Routes.ABOUT) route else currentTab,
                recents = recents,
                onNewChat = {
                    drawerScope.launch { drawerState.close() }
                    container.chatRequest.value = ChatRequest.New
                    goChat()
                },
                onOpenChat = { id ->
                    drawerScope.launch { drawerState.close() }
                    container.chatRequest.value = ChatRequest.Open(id)
                    goChat()
                },
                onChatMenu = { menuChat = it },
                onSelect = { dest ->
                    drawerScope.launch { drawerState.close() }
                    when {
                        dest == Routes.HELP || dest == Routes.ABOUT || dest == Routes.HISTORY -> nav.navigate(dest) { launchSingleTop = true }
                        dest == currentTab && route != dest -> nav.popBackStack(dest, inclusive = false)
                        dest == currentTab -> Unit
                        else -> nav.openTab(dest)
                    }
                },
            )
        },
    ) {
    CompositionLocalProvider(LocalOpenDrawer provides { drawerScope.launch { drawerState.open() } }) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Neo.Page)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
        NavHost(nav, startDestination = Routes.CHAT, modifier = Modifier.weight(1f)) {
            composable(Routes.CHAT) {
                ChatScreen(onOpenModels = { nav.openTab(Routes.MODELS) })
            }
            composable(Routes.TOOLS) {
                ToolsScreen(onOpenCharacters = { nav.navigate(Routes.CHARACTERS) }, onOpen = { nav.navigate(it) })
            }
            composable(Routes.MODELS) {
                ModelsScreen(
                    onOpenModel = { nav.navigate(Routes.model(it)) },
                    onSearch = { nav.navigate(Routes.search(it)) },
                )
            }
            composable(Routes.SEARCH, arguments = listOf(navArgument("query") { type = NavType.StringType })) { e ->
                SearchModelsScreen(
                    initialQuery = e.arguments?.getString("query").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.CHARACTERS) {
                CharactersScreen(onBack = { nav.popBackStack() }, onUsed = { nav.popBackStack() })
            }
            composable(Routes.PROMPT_LAB) { PromptLabScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SCRIBE) { AudioScribeScreen(onBack = { nav.popBackStack() }, onSendToChat = { nav.openTab(Routes.CHAT) }) }
            composable(Routes.SKILLS) { SkillsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.PHONE) { PhoneActionsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BENCHMARK) { BenchmarkScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) {
                AboutScreen(
                    onBack = { nav.popBackStack() },
                    onHelp = { nav.navigate(Routes.HELP) },
                    onShowWelcome = onShowWelcome,
                )
            }
            composable(Routes.HELP) { HelpScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.HISTORY) { HistoryScreen(vm = historyVm, onBack = { nav.popBackStack() }, onOpen = { goChat() }) }
            composable(Routes.SETTINGS) {
                SettingsScreen(onOpenModels = { nav.openTab(Routes.MODELS) }, onOpenAbout = { nav.navigate(Routes.ABOUT) })
            }
            composable(Routes.MODEL, arguments = nameArg) {
                ModelDetailScreen(
                    onBack = { nav.popBackStack() },
                    onMoreSettings = { nav.navigate(Routes.modelSettings(it)) },
                    onStartChat = {
                        // Leave the model pages so the Models tab opens on its list next time.
                        nav.popBackStack(Routes.MODELS, inclusive = false)
                        nav.openTab(Routes.CHAT)
                    },
                )
            }
            composable(Routes.MODEL_SETTINGS, arguments = nameArg) {
                ModelSettingsScreen(onBack = { nav.popBackStack() })
            }
        }
    }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DrawerContent(
    current: String,
    recents: List<ChatSummary>,
    onNewChat: () -> Unit,
    onOpenChat: (String) -> Unit,
    onChatMenu: (ChatSummary) -> Unit,
    onSelect: (String) -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = Neo.Page,
        drawerShape = RectangleShape,
        modifier = Modifier.width(300.dp).drawBehind {
            drawLine(Neo.Ink, Offset(size.width, 0f), Offset(size.width, size.height), 3.dp.toPx())
        },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(54.dp).neo(color = Neo.Card, radius = 16.dp, shadow = 3.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_logo), contentDescription = "Pocket LM", modifier = Modifier.size(34.dp))
                }
                Text("Pocket LM", fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            NeoButton("New chat", onClick = onNewChat, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(3.dp).background(Neo.Ink))
            SectionLabel("Recent chats")
            if (recents.isEmpty()) {
                Text("Your chats will show up here.", fontSize = 14.sp, color = Neo.InkSoft, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
            }
            recents.take(6).forEach { ch ->
                val box = RoundedCornerShape(16.dp)
                Text(
                    ch.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .clip(box)
                        .background(Neo.Card)
                        .border(2.dp, Neo.Ink, box)
                        .combinedClickable(onClick = { onOpenChat(ch.id) }, onLongClick = { onChatMenu(ch) })
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
            DrawerItem("All chats", Icons.Outlined.History, current == Routes.HISTORY) { onSelect(Routes.HISTORY) }
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(3.dp).background(Neo.Ink))
            tabs.filter { it.route != Routes.CHAT }.forEach { tab -> DrawerItem(tab.label, tab.icon, current == tab.route) { onSelect(tab.route) } }
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(3.dp).background(Neo.Ink))
            DrawerItem("Help", Icons.AutoMirrored.Outlined.HelpOutline, current == Routes.HELP) { onSelect(Routes.HELP) }
            DrawerItem("About", Icons.Outlined.Info, current == Routes.ABOUT) { onSelect(Routes.ABOUT) }
        }
    }
}

@Composable
private fun DrawerItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.background(Neo.Yellow).border(2.dp, Neo.Ink, shape) else Modifier)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Neo.Ink)
        Text(label, fontSize = 17.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold)
    }
}
