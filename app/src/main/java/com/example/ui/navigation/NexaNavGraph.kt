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
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.example.ui.components.CreateProjectDialog
import com.example.ui.components.NexaLogoMark
import com.example.ui.screens.ApkBuilderScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.GitHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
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
    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val storageStats by mainViewModel.storageStats.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreateProjectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        mainViewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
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
                            NexaLogoMark(size = 36.dp, modifier = Modifier.padding(vertical = 12.dp))
                        }
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = NexaRoutes.HOME
                    ) {
                        composable(NexaRoutes.HOME) {
                            HomeScreen(
                                recentProjects = projects,
                                storageStats = storageStats,
                                isOnline = isOnline,
                                onCreateProject = { showCreateProjectDialog = true },
                                onQuickCode = {
                                    mainViewModel.createProject("Quick Workspace", emptyList()) { newId ->
                                        navController.navigate(NexaRoutes.editorRoute(newId))
                                    }
                                },
                                onOpenProjects = { navigateTop(NexaRoutes.PROJECTS) },
                                onOpenProject = { id -> navController.navigate(NexaRoutes.editorRoute(id)) },
                                onOpenApkBuilder = { navigateTop(NexaRoutes.APK_BUILDER) },
                                onOpenGitHub = { navigateTop(NexaRoutes.GITHUB) },
                                onOpenSettings = { navigateTop(NexaRoutes.SETTINGS) }
                            )
                        }

                        composable(NexaRoutes.PROJECTS) {
                            ProjectsScreen(
                                projects = projects,
                                onCreateProject = { showCreateProjectDialog = true },
                                onOpenProject = { id -> navController.navigate(NexaRoutes.editorRoute(id)) },
                                onRenameProject = mainViewModel::renameProject,
                                onUpdateLanguages = mainViewModel::updateProjectLanguages,
                                onDuplicateProject = mainViewModel::duplicateProject,
                                onDeleteProject = mainViewModel::deleteProject,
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
                                isOnline = isOnline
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
                                onClearAllData = mainViewModel::clearAllLocalData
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
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }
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
}
