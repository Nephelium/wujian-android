package com.jingjing.xinyu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.ui.components.LocalWallpaperPreferences
import com.jingjing.xinyu.ui.components.WallpaperCanvas
import com.jingjing.xinyu.ui.settings.WallpaperScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jingjing.xinyu.ui.calendar.FunctionalCalendarScreen
import com.jingjing.xinyu.ui.companion.CompanionHubScreen
import com.jingjing.xinyu.ui.companion.ConversationScreen
import com.jingjing.xinyu.ui.companion.AgentMemoryScreen
import com.jingjing.xinyu.ui.entries.FunctionalEntriesScreen
import com.jingjing.xinyu.ui.entries.FunctionalEntryEditorScreen
import com.jingjing.xinyu.ui.home.FunctionalHomeScreen
import com.jingjing.xinyu.ui.navigation.AppDestination
import com.jingjing.xinyu.ui.navigation.bottomDestinations
import com.jingjing.xinyu.ui.settings.FunctionalSettingsScreen
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun XinyuApp(
    viewModel: AppViewModel,
    launchTarget: String? = null,
    onLaunchTargetConsumed: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val wallpapers = androidx.compose.runtime.remember(settings.wallpaperPreferencesJson) { WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson) }
    val navController = rememberNavController()
    val snackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.Home.route
    val showBottomBar = bottomDestinations.any { it.route == currentRoute }
    val showBottomBarWithoutIme = showBottomBar && !WindowInsets.isImeVisible

    LaunchedEffect(viewModel) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(launchTarget) {
        val targetConversation = launchTarget?.takeIf {
            it.startsWith(com.jingjing.xinyu.worker.ProactiveChatNotifier.CONVERSATION_TARGET_PREFIX)
        }?.removePrefix(com.jingjing.xinyu.worker.ProactiveChatNotifier.CONVERSATION_TARGET_PREFIX)
        if (!targetConversation.isNullOrBlank()) {
            navController.navigate(AppDestination.Conversation.createRoute(targetConversation)) { launchSingleTop = true }
            onLaunchTargetConsumed()
            return@LaunchedEffect
        }
        if (launchTarget == com.jingjing.xinyu.widget.WujianWidgetProvider.TARGET_COMPANION) {
            navController.navigate(AppDestination.Conversation.createRoute(PRIMARY_CONVERSATION_ID)) {
                launchSingleTop = true
            }
            onLaunchTargetConsumed()
            return@LaunchedEffect
        }
        val destination = when (launchTarget) {
            com.jingjing.xinyu.widget.WujianWidgetProvider.TARGET_HOME -> AppDestination.Home
            com.jingjing.xinyu.widget.WujianWidgetProvider.TARGET_CALENDAR -> AppDestination.Calendar
            else -> null
        }
        if (destination != null) {
            if (destination == AppDestination.Home) {
                val returned = navController.popBackStack(AppDestination.Home.route, inclusive = false)
                if (!returned && currentRoute != AppDestination.Home.route) {
                    navController.navigate(AppDestination.Home.route) {
                        popUpTo(navController.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                }
            } else if (currentRoute != destination.route) {
                navController.navigate(destination.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            onLaunchTargetConsumed()
        }
    }

    CompositionLocalProvider(LocalWallpaperPreferences provides wallpapers) {
    WallpaperCanvas(veil = .90f, modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBarWithoutIme) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            bottomDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            if (destination == AppDestination.Home) {
                                                if (currentRoute != AppDestination.Home.route) {
                                                    val returned = navController.popBackStack(AppDestination.Home.route, inclusive = false)
                                                    if (!returned) navController.navigate(AppDestination.Home.route) {
                                                        popUpTo(navController.graph.findStartDestination().id)
                                                        launchSingleTop = true
                                                    }
                                                }
                                            } else {
                                                navController.navigate(destination.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        }
                                        .padding(vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    destination.icon?.let { icon ->
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = destination.label,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        NavHost(
            navController = navController,
            startDestination = AppDestination.Home.route,
            modifier = Modifier.padding(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = if (WindowInsets.isImeVisible) 0.dp else innerPadding.calculateBottomPadding(),
            ),
        ) {
            composable(AppDestination.Home.route) {
                FunctionalHomeScreen(
                    viewModel = viewModel,
                    onOpenSettings = { navController.navigate(AppDestination.Settings.route) },
                    onOpenCompanion = { navController.navigate(AppDestination.Conversation.createRoute(PRIMARY_CONVERSATION_ID)) },
                    onWriteJournal = { navController.navigate(AppDestination.JournalEditor.createRoute(null, EntryKind.JOURNAL.name)) },
                    onOpenEntry = { entryId, kind ->
                        navController.navigate(AppDestination.JournalEditor.createRoute(entryId, kind.name))
                    },
                )
            }
            composable(AppDestination.Entries.route) {
                FunctionalEntriesScreen(
                    viewModel = viewModel,
                    onOpenEditor = { entryId, kind -> navController.navigate(AppDestination.JournalEditor.createRoute(entryId, kind?.name)) },
                )
            }
            composable(AppDestination.Calendar.route) {
                FunctionalCalendarScreen(viewModel)
            }
            composable(AppDestination.AiCompanion.route) {
                CompanionHubScreen(
                    viewModel = viewModel,
                    onOpenConversation = { navController.navigate(AppDestination.Conversation.createRoute(it)) },
                    onOpenSettings = { navController.navigate(AppDestination.Settings.route) },
                    onOpenMemories = { agentId -> navController.navigate(AppDestination.AgentMemory.createRoute(agentId)) },
                )
            }
            composable(
                route = AppDestination.Conversation.route,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
            ) { entry ->
                ConversationScreen(
                    conversationId = requireNotNull(entry.arguments?.getString("conversationId")),
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWallpapers = { navController.navigate("wallpapers?conversationId=${entry.arguments?.getString("conversationId")}") },
                )
            }
            composable(
                route = AppDestination.JournalEditor.route,
                arguments = listOf(
                    navArgument("entryId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("kind") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                FunctionalEntryEditorScreen(
                    entryId = entry.arguments?.getString("entryId"),
                    initialKind = entry.arguments?.getString("kind")
                        ?.let { runCatching { EntryKind.valueOf(it) }.getOrNull() }
                        ?: EntryKind.JOURNAL,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("wallpapers?conversationId={conversationId}", arguments = listOf(navArgument("conversationId") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
                WallpaperScreen(viewModel, entry.arguments?.getString("conversationId")) { navController.popBackStack() }
            }
            composable(AppDestination.Settings.route) {
                FunctionalSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() }, onOpenWallpapers = { navController.navigate("wallpapers") })
            }
            composable(
                route = AppDestination.AgentMemory.route,
                arguments = listOf(navArgument("agentId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AgentMemoryScreen(
                    viewModel = viewModel,
                    initialAgentId = entry.arguments?.getString("agentId"),
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
    }
    }
}
