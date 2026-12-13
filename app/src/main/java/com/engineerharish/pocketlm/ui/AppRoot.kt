package com.engineerharish.pocketlm.ui

import android.net.Uri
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val currentTab = when {
        route == null -> Routes.CHAT
        route == Routes.ABOUT -> Routes.SETTINGS
        route.startsWith("model") || route.startsWith("search") -> Routes.MODELS
        route in listOf(Routes.CHARACTERS, Routes.PROMPT_LAB, Routes.BENCHMARK, Routes.SCRIBE, Routes.SKILLS, Routes.PHONE) -> Routes.TOOLS
        else -> route
    }
    val nameArg = listOf(navArgument("name") { type = NavType.StringType })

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
            composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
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
        // Hide the tab bar while typing so the keyboard has room.
        if (!WindowInsets.isImeVisible) {
            BottomBar(currentTab) { tab ->
                // Tapping the tab you're already on takes you back to its first page.
                if (tab == currentTab) nav.popBackStack(tab, inclusive = false) else nav.openTab(tab)
            }
        }
    }
}

@Composable
private fun BottomBar(current: String, onSelect: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Neo.Card)
            .drawBehind { drawLine(Neo.Ink, Offset(0f, 0f), Offset(size.width, 0f), 3.dp.toPx()) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tabs.forEach { tab ->
            val selected = current == tab.route
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier
                    .width(80.dp)
                    .clip(shape)
                    .then(if (selected) Modifier.background(Neo.Yellow).border(2.dp, Neo.Ink, shape) else Modifier)
                    .clickable(role = Role.Tab) { onSelect(tab.route) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, contentDescription = null, tint = Neo.Ink)
                Text(tab.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold)
            }
        }
    }
}
