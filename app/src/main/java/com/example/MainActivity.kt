package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.navigation.AiActionsRoute
import com.example.ui.navigation.AssistantRoute
import com.example.ui.navigation.BlockEditorRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.ProjectRoute
import com.example.ui.navigation.ProvidersRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.TemplatesRoute
import com.example.ui.navigation.TrashRoute
import com.example.ui.screens.AiActionsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.BlockEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.MfthTheme
import com.example.ui.viewmodel.BlockEditorViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.ProjectViewModel
import com.example.ui.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    private var sharedTextState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShare(intent)

        val container = (application as MfthApplication).container

        setContent {
            val prefs by container.prefs.prefsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.prefs.UserPrefs()
            )
            MfthTheme(
                themeMode = prefs.themeMode,
                themePalette = prefs.themePalette,
            ) {
                MfthNavHost(
                    container = container,
                    pendingSharedText = sharedTextState,
                    onConsumeSharedText = { sharedTextState = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShare(intent)
    }

    private fun handleIncomingShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                sharedTextState = text
            }
        }
    }
}

@Composable
private fun MfthNavHost(
    container: AppContainer,
    pendingSharedText: String?,
    onConsumeSharedText: () -> Unit,
) {
    val navController = rememberNavController()

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = singleArgFactory { SettingsViewModel(container) }
    )

    // Si un texte est partagé depuis une autre app pendant qu'on est sur un sous-écran, revenir à l'accueil pour l'importer.
    LaunchedEffect(pendingSharedText) {
        if (!pendingSharedText.isNullOrBlank()) {
            navController.navigate(HomeRoute) {
                launchSingleTop = true
                popUpTo(HomeRoute) { inclusive = false }
            }
        }
    }

    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            val vm: HomeViewModel = viewModel(
                factory = singleArgFactory { HomeViewModel(container) }
            )
            HomeScreen(
                viewModel = vm,
                pendingSharedText = pendingSharedText,
                onConsumeSharedText = onConsumeSharedText,
                onOpenProject = { id -> navController.navigate(ProjectRoute(id)) },
                onOpenBlock = { projId, blockId -> navController.navigate(BlockEditorRoute(projId, blockId)) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenTrash = { navController.navigate(TrashRoute) },
                onOpenProviders = { navController.navigate(ProvidersRoute) },
            )
        }

        composable<ProjectRoute> { entry ->
            val route = entry.toRoute<ProjectRoute>()
            val vm: ProjectViewModel = viewModel(
                key = "project_${route.projectId}",
                factory = singleArgFactory { ProjectViewModel(container, route.projectId) },
            )
            ProjectScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onEditBlock = { blockId -> navController.navigate(BlockEditorRoute(route.projectId, blockId)) },
                onOpenAssistant = { navController.navigate(AssistantRoute(route.projectId)) },
                onOpenProviders = { navController.navigate(ProvidersRoute) },
            )
        }

        composable<BlockEditorRoute> { entry ->
            val route = entry.toRoute<BlockEditorRoute>()
            val vm: BlockEditorViewModel = viewModel(
                key = "editor_${route.blockId}",
                factory = singleArgFactory { BlockEditorViewModel(container, route.projectId, route.blockId) },
            )
            BlockEditorScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(ProvidersRoute) },
            )
        }

        composable<AssistantRoute> { entry ->
            val route = entry.toRoute<AssistantRoute>()
            val vm: ProjectViewModel = viewModel(
                key = "project_assist_${route.projectId}",
                factory = singleArgFactory { ProjectViewModel(container, route.projectId) },
            )
            AssistantScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(ProvidersRoute) },
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(ProvidersRoute) },
                onOpenAiActions = { navController.navigate(AiActionsRoute) },
                onOpenTemplates = { navController.navigate(TemplatesRoute) },
                onOpenTrash = { navController.navigate(TrashRoute) },
            )
        }

        composable<ProvidersRoute> {
            ProvidersScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<AiActionsRoute> {
            AiActionsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<TemplatesRoute> {
            TemplatesScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable<TrashRoute> {
            TrashScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T : ViewModel> singleArgFactory(creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
