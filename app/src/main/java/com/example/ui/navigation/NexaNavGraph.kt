package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.StudioContainer
import com.example.ui.components.CommandAction
import com.example.ui.components.CommandPaletteDialog
import com.example.ui.components.CreateProjectDialog
import com.example.ui.components.NexaLogoMark
import com.example.ui.components.ReleaseApkSheet
import com.example.ui.components.StudioIntroOverlay
import com.example.ui.screens.ApkBuilderScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.GitHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MotionPreference
import com.example.ui.theme.NexaMotion
import com.example.ui.viewmodel.ApkBuilderViewModel
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.GitHubViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

object NexaRoutes {
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val APK_BUILDER = "apk_builder"
    const val GITHUB = "github"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{projectId}"

    fun editorRoute(projectId: String) = "editor/$projectId"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    NavDestinationItem(NexaRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavDestinationItem(NexaRoutes.PROJECTS, "Projects", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen),
    NavDestinationItem(NexaRoutes.APK_BUILDER, "APK", Icons.Filled.Android, Icons.Outlined.Android),
    NavDestinationItem(NexaRoutes.GITHUB, "GitHub", Icons.Filled.Sync, Icons.Outlined.Sync),
    NavDestinationItem(NexaRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun NexaStudioApp(
    container: StudioContainer,
    mainViewModel: MainViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NexaRoutes.HOME
    val isInEditor = currentRoute.startsWith("editor/")

    val projects by mainViewModel.projects.collectAsStateWithLifecycle()
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by mainViewModel.settingsLoaded.collectAsStateWithLifecycle()
    val forceShowIntro by mainViewModel.forceShowIntro.collectAsStateWithLifecycle()
    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val storageStats by mainViewModel.storageStats.collectAsStateWithLifecycle()
    val reducedMotion = LocalReducedMotion.current

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var commandPaletteVisible by remember { mutableStateOf(false) }
    var releaseSheetVisible by remember { mutableStateOf(false) }
    var paletteExtraCommands by remember { mutableStateOf<List<CommandAction>>(emptyList()) }
    val showIntro = forceShowIntro || (settingsLoaded && !settings.hasSeenIntro)

    val showFeedback: (String, String?, (() -> Unit)?) -> Unit = { msg, actionLabel, onAction ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = actionLabel,
                withDismissAction = actionLabel == null,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onAction?.invoke()
            }
        }
    }

    LaunchedEffect(Unit) {
        mainViewModel.toastEvent.collect { event ->
            showFeedback(event.message, event.actionLabel, event.onAction)
        }
    }

    val navigateTop: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(NexaRoutes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openQuickCode: () -> Unit = {
        mainViewModel.createProject("Quick Workspace", emptyList()) { newId ->
            navController.navigate(NexaRoutes.editorRoute(newId))
        }
    }

    val openGlobalCommandPalette: (List<CommandAction>) -> Unit = { extra ->
        paletteExtraCommands = extra
        commandPaletteVisible = true
    }

    val globalCommands = remember(projects, settings.themeMode, settings.motionPreference) {
        buildList {
            add(CommandAction("nav_quick_code", "Quick Code (Auto-Detect)", "Start typing or pasting immediately", "Action", Icons.Outlined.Code) { openQuickCode() })
            add(CommandAction("nav_new_project", "Create New Project", "Choose name & optional languages", "Action", Icons.Outlined.Add) { showCreateProjectDialog = true })
            add(CommandAction("nav_home", "Go to Home", "Studio overview", "Navigate", Icons.Outlined.Home) { navigateTop(NexaRoutes.HOME) })
            add(CommandAction("nav_projects", "Go to Projects", "${projects.size} saved locally", "Navigate", Icons.Outlined.FolderOpen) { navigateTop(NexaRoutes.PROJECTS) })
            add(CommandAction("nav_apk", "Go to APK Builder", "Export Gradle/Actions APK project", "Navigate", Icons.Outlined.Android) { navigateTop(NexaRoutes.APK_BUILDER) })
            add(CommandAction("nav_release_sheet", "Release / GitHub APK", "Signing secrets, checksums & release commands", "Release", Icons.Outlined.RocketLaunch) { releaseSheetVisible = true })
            add(CommandAction("nav_github", "Go to GitHub Sync", "Import or push repositories", "Navigate", Icons.Outlined.Sync) { navigateTop(NexaRoutes.GITHUB) })
            add(CommandAction("nav_settings", "Go to Settings", "Editor, motion, theme & servers", "Navigate", Icons.Outlined.Settings) { navigateTop(NexaRoutes.SETTINGS) })
            add(CommandAction("pref_replay_intro", "Replay Visual Intro", "Show first-launch intro overlay again", "Pref", Icons.Outlined.AutoAwesome) { mainViewModel.replayIntro() })
            add(CommandAction("pref_theme_cycle", "Cycle Theme", "Currently: ${settings.themeMode.label}", "Pref", Icons.Outlined.Brightness6) {
                val modes = AppThemeMode.entries
                val next = modes[(modes.indexOf(settings.themeMode) + 1) % modes.size]
                mainViewModel.setThemeMode(next)
            })
            add(CommandAction("pref_motion_toggle", "Toggle Reduced Motion", "Currently: ${settings.motionPreference.label}", "Pref", Icons.Outlined.Speed) {
                val next = if (settings.motionPreference == MotionPreference.REDUCED) MotionPreference.SYSTEM else MotionPreference.REDUCED
                mainViewModel.setMotionPreference(next)
            })
            projects.take(15).forEach { p ->
                add(
                    CommandAction(
                        id = "proj_${p.id}",
                        title = p.name,
                        subtitle = if (p.languages.isEmpty()) "Auto-detect workspace" else p.languages.joinToString(", ") { it.shortCode },
                        category = "Project",
                        icon = Icons.Outlined.FolderOpen,
                        keywords = p.name
                    ) { navController.navigate(NexaRoutes.editorRoute(p.id)) }
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val mod = event.isCtrlPressed || event.isMetaPressed
                if (event.type == KeyEventType.KeyDown && mod && event.key == Key.K && !isInEditor) {
                    openGlobalCommandPalette(emptyList())
                    true
                } else false
            }
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isInEditor) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    val showCount = dest.route == NexaRoutes.PROJECTS && projects.isNotEmpty()
                                    if (showCount) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text("${projects.size.coerceAtMost(99)}") }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isInEditor) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            NexaLogoMark(size = 36.dp, modifier = Modifier.padding(top = 12.dp, bottom = 10.dp))
                            FloatingActionButton(
                                onClick = openQuickCode,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Quick Code")
                            }
                        }
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    val showCount = dest.route == NexaRoutes.PROJECTS && projects.isNotEmpty()
                                    if (showCount) {
                                        BadgedBox(
                                            badge = { Badge { Text("${projects.size.coerceAtMost(99)}") } }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = NexaRoutes.HOME,
                        enterTransition = { NexaMotion.routeEnter(reducedMotion) },
                        exitTransition = { NexaMotion.routeExit(reducedMotion) },
                        popEnterTransition = { NexaMotion.routePopEnter(reducedMotion) },
                        popExitTransition = { NexaMotion.routePopExit(reducedMotion) }
                    ) {
                        composable(NexaRoutes.HOME) {
                            HomeScreen(
                                recentProjects = projects,
                                storageStats = storageStats,
                                isOnline = isOnline,
                                onCreateProject = { showCreateProjectDialog = true },
                                onQuickCode = openQuickCode,
                                onOpenProjects = { navigateTop(NexaRoutes.PROJECTS) },
                                onOpenProject = { id -> navController.navigate(NexaRoutes.editorRoute(id)) },
                                onOpenApkBuilder = { navigateTop(NexaRoutes.APK_BUILDER) },
                                onOpenGitHub = { navigateTop(NexaRoutes.GITHUB) },
                                onOpenSettings = { navigateTop(NexaRoutes.SETTINGS) },
                                onOpenCommandPalette = { openGlobalCommandPalette(emptyList()) }
                            )
                        }

                        composable(NexaRoutes.PROJECTS) {
                            ProjectsScreen(
                                projects = projects,
                                initialSearch = settings.lastProjectsSearch,
                                initialFilterLangId = settings.lastProjectsFilterLangId,
                                onSearchChanged = mainViewModel::setProjectsSearch,
                                onFilterLangChanged = mainViewModel::setProjectsFilterLang,
                                onOpenCommandPalette = { openGlobalCommandPalette(emptyList()) },
                                onCreateProject = { showCreateProjectDialog = true },
                                onOpenProject = { id -> navController.navigate(NexaRoutes.editorRoute(id)) },
                                onRenameProject = mainViewModel::renameProject,
                                onUpdateLanguages = mainViewModel::updateProjectLanguages,
                                onDuplicateProject = mainViewModel::duplicateProject,
                                onDeleteProject = mainViewModel::deleteProject,
                                onBatchDeleteProjects = mainViewModel::deleteProjectsBatch,
                                onImportZip = { uri, name ->
                                    mainViewModel.importZip(uri, name) { newId ->
                                        navController.navigate(NexaRoutes.editorRoute(newId))
                                    }
                                },
                                onExportZip = mainViewModel::exportProjectZip
                            )
                        }

                        composable(NexaRoutes.APK_BUILDER) {
                            val apkVm: ApkBuilderViewModel = viewModel(
                                factory = viewModelFactory {
                                    initializer { ApkBuilderViewModel(container) }
                                }
                            )
                            ApkBuilderScreen(
                                viewModel = apkVm,
                                isOnline = isOnline,
                                onOpenReleaseSheet = { releaseSheetVisible = true }
                            )
                        }

                        composable(NexaRoutes.GITHUB) {
                            val ghVm: GitHubViewModel = viewModel(
                                factory = viewModelFactory {
                                    initializer { GitHubViewModel(container) }
                                }
                            )
                            GitHubScreen(
                                viewModel = ghVm,
                                isOnline = isOnline,
                                onProjectImported = { id ->
                                    mainViewModel.refreshStorageStats()
                                    navController.navigate(NexaRoutes.editorRoute(id))
                                }
                            )
                        }

                        composable(NexaRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                storageStats = storageStats,
                                onSetTheme = mainViewModel::setThemeMode,
                                onSetMotion = mainViewModel::setMotionPreference,
                                onSetFontSize = mainViewModel::setFontSize,
                                onSetTabSize = mainViewModel::setTabSize,
                                onSetWordWrap = mainViewModel::setWordWrap,
                                onSetLineNumbers = mainViewModel::setShowLineNumbers,
                                onSetAutoIndent = mainViewModel::setAutoIndent,
                                onSetAutoSave = mainViewModel::setAutoSave,
                                onSetViewport = mainViewModel::setDefaultViewport,
                                onSetPreviewJs = mainViewModel::setPreviewJs,
                                onSetConsoleAutoOpen = mainViewModel::setConsoleAutoOpen,
                                onSetExecutionUrl = mainViewModel::setExecutionApiUrl,
                                onSetApkServerUrl = mainViewModel::setApkBuildServerUrl,
                                onClearAllData = mainViewModel::clearAllLocalData,
                                onReplayIntro = mainViewModel::replayIntro,
                                onOpenReleaseSheet = { releaseSheetVisible = true }
                            )
                        }

                        composable(
                            route = NexaRoutes.EDITOR,
                            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                        ) { entry ->
                            val projectId = entry.arguments?.getString("projectId").orEmpty()
                            val editorVm: EditorViewModel = viewModel(
                                key = "editor_$projectId",
                                factory = viewModelFactory {
                                    initializer { EditorViewModel(container, projectId) }
                                }
                            )
                            EditorScreen(
                                viewModel = editorVm,
                                settings = settings,
                                isOnline = isOnline,
                                onNavigateBack = {
                                    mainViewModel.refreshStorageStats()
                                    navController.popBackStack()
                                },
                                onShowMessage = showFeedback,
                                onTabChanged = mainViewModel::setLastEditorTab,
                                onToggleExplorerPinned = mainViewModel::setExplorerPinnedOpen,
                                onOpenCommandPalette = openGlobalCommandPalette
                            )
                        }
                    }
                }
            }
        }
    }

    if (commandPaletteVisible) {
        CommandPaletteDialog(
            commands = paletteExtraCommands + globalCommands,
            recentCommandIds = settings.recentCommandIds,
            onDismiss = { commandPaletteVisible = false },
            onCommandExecuted = { cmd -> mainViewModel.recordRecentCommand(cmd.id) }
        )
    }

    if (releaseSheetVisible) {
        ReleaseApkSheet(
            onDismiss = { releaseSheetVisible = false },
            onCopiedMessage = { msg -> showFeedback(msg, null, null) }
        )
    }

    if (showCreateProjectDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateProjectDialog = false },
            onCreate = { name, langs ->
                showCreateProjectDialog = false
                mainViewModel.createProject(name, langs) { newId ->
                    navController.navigate(NexaRoutes.editorRoute(newId))
                }
            }
        )
    }

    // Non-blocking first-run visual intro overlay (remembered locally, instant Skip)
    StudioIntroOverlay(
        visible = showIntro,
        onSkip = { mainViewModel.markIntroSeen() },
        onStartCoding = {
            mainViewModel.markIntroSeen()
            openQuickCode()
        }
    )
}
