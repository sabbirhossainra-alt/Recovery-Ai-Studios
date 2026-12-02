package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.ai.configureAppCheck
import com.example.core.di.AppContainer
import com.example.core.di.RecoveryApplication
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.RecoveryStudioTheme
import com.example.core.ui.theme.StudioGraphiteDeep
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioTextSecondary
import com.example.feature.ai.AiStudioScreen
import com.example.feature.ai.AiStudioViewModel
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.editor.EditorScreen
import com.example.feature.editor.EditorViewModel
import com.example.feature.projects.ProjectsScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsViewModel
import com.example.navigation.AiStudioRoute
import com.example.navigation.EditorRoute
import com.example.navigation.HomeRoute
import com.example.navigation.ProjectsRoute
import com.example.navigation.SettingsRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val container = (application as? RecoveryApplication)?.container ?: AppContainer(this)

        setContent {
            RecoveryStudioTheme {
                RecoveryStudioApp(container = container, appContext = applicationContext)
            }
        }
    }
}

private data class TopLevelTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(HomeRoute, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(ProjectsRoute, R.string.nav_projects, Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy, "nav_projects"),
    TopLevelTab(AiStudioRoute, R.string.nav_ai_studio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai_studio"),
    TopLevelTab(SettingsRoute, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun RecoveryStudioApp(
    container: AppContainer,
    appContext: android.content.Context
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isEditorScreen = currentDestination?.hasRoute<EditorRoute>() == true

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(
            projectRepository = container.projectRepository,
            preferencesRepository = container.preferencesRepository,
            mediaInspector = container.mediaInspector,
            appContext = appContext
        )
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            preferencesRepository = container.preferencesRepository,
            mediaInspector = container.mediaInspector
        )
    )

    val aiStudioViewModel: AiStudioViewModel = viewModel(
        factory = AiStudioViewModel.Factory(
            projectRepository = container.projectRepository,
            preferencesRepository = container.preferencesRepository,
            mediaInspector = container.mediaInspector,
            localMediaAnalyzer = container.localMediaAnalyzer,
            smartCutAiProvider = container.smartCutAiProvider,
            appContext = appContext
        )
    )

    val openEditor: (String) -> Unit = { projectId ->
        navController.navigate(EditorRoute(projectId)) {
            launchSingleTop = true
        }
    }

    val navigateToTab: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val useNavRail = !isEditorScreen && maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = StudioObsidian,
            contentWindowInsets = if (isEditorScreen) WindowInsets(0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (!isEditorScreen && !useNavRail) {
                    NavigationBar(
                        containerColor = StudioGraphiteDeep,
                        tonalElevation = 0.dp
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(tab.route::class)
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = IceCyan,
                                    selectedTextColor = IceCyan,
                                    indicatorColor = ElectricCobalt.copy(alpha = 0.24f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = StudioGraphiteDeep,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(tab.route::class)
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = IceCyan,
                                    selectedTextColor = IceCyan,
                                    indicatorColor = ElectricCobalt.copy(alpha = 0.24f),
                                    unselectedIconColor = StudioTextSecondary,
                                    unselectedTextColor = StudioTextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            DashboardScreen(
                                viewModel = dashboardViewModel,
                                onOpenProject = openEditor,
                                onNavigateToProjects = { navigateToTab(ProjectsRoute) },
                                onNavigateToAiStudio = { navigateToTab(AiStudioRoute) }
                            )
                        }
                        composable<ProjectsRoute> {
                            ProjectsScreen(
                                viewModel = dashboardViewModel,
                                onOpenProject = openEditor
                            )
                        }
                        composable<AiStudioRoute> {
                            AiStudioScreen(
                                viewModel = aiStudioViewModel,
                                onOpenProject = openEditor
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(viewModel = settingsViewModel)
                        }
                        composable<EditorRoute> { entry ->
                            val route = entry.toRoute<EditorRoute>()
                            val editorViewModel: EditorViewModel = viewModel(
                                key = "editor_${route.projectId}",
                                factory = EditorViewModel.Factory(
                                    projectId = route.projectId,
                                    projectRepository = container.projectRepository,
                                    preferencesRepository = container.preferencesRepository,
                                    mediaInspector = container.mediaInspector,
                                    audioRecorder = container.createAudioRecorderManager(),
                                    exportManager = container.createVideoExportManager(),
                                    appContext = appContext
                                )
                            )
                            EditorScreen(
                                viewModel = editorViewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
