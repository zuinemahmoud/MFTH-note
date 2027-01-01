package com.example

import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.companion.CompanionCommandNavigation
import com.example.companion.CompanionCopy
import com.example.companion.DoveOverlayService
import com.example.companion.MusicPlayerController
import com.example.data.prefs.UserPrefs
import kotlinx.coroutines.flow.first
import com.example.data.wiki.WikiTargetRoute
import com.example.ui.components.ClipboardAutoCapturedBanner
import com.example.ui.components.DoveVoicePopup
import com.example.ui.components.FloatingQuickMenu
import com.example.ui.components.MfthSplashOverlay
import com.example.ui.components.OnboardingTutorialDialog
import com.example.ui.components.QuickThemeSheet
import com.example.ui.navigation.AboutRoute
import com.example.ui.navigation.AiActionsRoute
import com.example.ui.navigation.AssistantRoute
import com.example.ui.navigation.BlockEditorRoute
import com.example.ui.navigation.ClipboardRoute
import com.example.ui.navigation.CompanionRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.ProjectRoute
import com.example.ui.navigation.ProvidersRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.TemplatesRoute
import com.example.ui.navigation.TrashRoute
import com.example.ui.navigation.WikiRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AiActionsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.BlockEditorScreen
import com.example.ui.screens.ClipboardScreen
import com.example.ui.screens.CompanionScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.WikiScreen
import com.example.ui.theme.MfthTheme
import com.example.ui.viewmodel.BlockEditorViewModel
import com.example.ui.viewmodel.ClipboardViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.ProjectViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.WikiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_QUICK_PASTE = "com.example.ACTION_QUICK_PASTE"
        const val ACTION_NEW_PROJECT = "com.example.ACTION_NEW_PROJECT"
        const val ACTION_OPEN_CLIPBOARD = "com.example.ACTION_OPEN_CLIPBOARD"
        const val ACTION_OPEN_WIKI = "com.example.ACTION_OPEN_WIKI"
        const val ACTION_OPEN_COMPANION = "com.example.ACTION_OPEN_COMPANION"
        const val ACTION_START_DOVE_VOICE = "com.example.ACTION_START_DOVE_VOICE"
        const val EXTRA_START_DOVE_VOICE = "extra_start_dove_voice"
    }

    private var sharedTextState by mutableStateOf<String?>(null)
    private var shortcutActionState by mutableStateOf<String?>(null)
    private var openDoveVoiceState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val container = (application as MfthApplication).container

        setContent {
            val loadedPrefs by container.prefs.prefsFlow.collectAsStateWithLifecycle(initialValue = null)
            val activePrefs = loadedPrefs ?: UserPrefs()
            var splashDone by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(loadedPrefs?.appLanguage) {
                val chosen = loadedPrefs?.appLanguage ?: return@LaunchedEffect
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val lm = getSystemService(LocaleManager::class.java)
                    val targetTags = if (chosen.tag.isBlank()) "" else chosen.tag
                    val currentTags = lm?.applicationLocales?.toLanguageTags().orEmpty()
                    if (currentTags != targetTags) {
                        lm?.applicationLocales = LocaleList.forLanguageTags(targetTags)
                    }
                }
            }

            MfthTheme(
                themeMode = activePrefs.themeMode,
                themePalette = activePrefs.themePalette,
                textScale = activePrefs.textScale,
                appLanguage = activePrefs.appLanguage,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MfthNavHost(
                        container = container,
                        activePrefs = activePrefs,
                        pendingSharedText = sharedTextState,
                        onConsumeSharedText = { sharedTextState = null },
                        pendingShortcutAction = shortcutActionState,
                        onConsumeShortcutAction = { shortcutActionState = null },
                        pendingOpenDoveVoice = openDoveVoiceState,
                        onConsumeOpenDoveVoice = { openDoveVoiceState = false },
                    )
                    if (splashDone && loadedPrefs != null && !loadedPrefs!!.hasSeenOnboarding) {
                        OnboardingTutorialDialog(
                            onComplete = {
                                scope.launch { container.prefs.setHasSeenOnboarding(true) }
                            },
                            currentLanguage = activePrefs.appLanguage,
                            onSelectLanguage = { lang ->
                                scope.launch { container.prefs.setAppLanguage(lang) }
                            },
                        )
                    }
                    MfthSplashOverlay(
                        visible = !splashDone,
                        batterySaverMode = activePrefs.batterySaverMode,
                        onFinished = { splashDone = true },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as MfthApplication).container.clipboardMonitor.startListening()
    }

    override fun onResume() {
        super.onResume()
        val app = application as MfthApplication
        app.container.clipboardMonitor.checkClipboardNow(
            bypassAutoFlag = false,
            emitBanner = true,
        )
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            app.container.privateLmAutoConnector.tryAutoConnect(force = false)
            val p = runCatching { app.container.prefs.prefsFlow.first() }.getOrNull()
            if (p != null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    if (p.systemOverlayEnabled && DoveOverlayService.canDrawOverlays(this@MainActivity)) {
                        DoveOverlayService.start(this@MainActivity)
                    } else if (!p.systemOverlayEnabled || !DoveOverlayService.canDrawOverlays(this@MainActivity)) {
                        DoveOverlayService.stop(this@MainActivity)
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            (application as MfthApplication).container.clipboardMonitor.checkClipboardNow(
                bypassAutoFlag = false,
                emitBanner = true,
            )
        }
    }

    override fun onStop() {
        super.onStop()
        (application as MfthApplication).container.clipboardMonitor.stopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_START_DOVE_VOICE, false) || intent.action == ACTION_START_DOVE_VOICE) {
            openDoveVoiceState = true
            return
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text/") == true) {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!text.isNullOrBlank()) {
                        sharedTextState = text
                    }
                }
            }
            ACTION_QUICK_PASTE,
            ACTION_NEW_PROJECT,
            ACTION_OPEN_CLIPBOARD,
            ACTION_OPEN_WIKI,
            ACTION_OPEN_COMPANION -> {
                shortcutActionState = intent.action
            }
        }
    }
}

@Composable
private fun MfthNavHost(
    container: AppContainer,
    activePrefs: UserPrefs,
    pendingSharedText: String?,
    onConsumeSharedText: () -> Unit,
    pendingShortcutAction: String?,
    onConsumeShortcutAction: () -> Unit,
    pendingOpenDoveVoice: Boolean,
    onConsumeOpenDoveVoice: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteName = backStackEntry?.destination?.route.orEmpty()
    val isOnClipboardScreen = currentRouteName.contains("ClipboardRoute")
    val isOnTypingScreen = currentRouteName.contains("BlockEditorRoute") ||
        currentRouteName.contains("AssistantRoute") ||
        currentRouteName.contains("CompanionRoute")
    val captureEvent by container.clipboardMonitor.latestEvent.collectAsStateWithLifecycle()
    var showFloatingThemeSheet by remember { mutableStateOf(false) }
    var showDoveVoicePopup by remember { mutableStateOf(false) }
    var dovePopupAutoListen by remember { mutableStateOf(false) }

    val downloadScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            val lang = activePrefs.appLanguage.resolve()
            container.musicPlayer.scanAudioFolderUri(treeUri) { added ->
                val msg = if (added > 0) {
                    CompanionCopy.t(
                        lang,
                        "$added fichier(s) audio importé(s) dans le lecteur de Dove !",
                        "$added audio track(s) imported into Dove's player!",
                        "تم استيراد $added ملف صوتي إلى مشغل Dove!",
                    )
                } else {
                    CompanionCopy.t(
                        lang,
                        "Aucun nouveau fichier audio trouvé dans ce dossier.",
                        "No new audio files found in that folder.",
                        "لم يتم العثور على ملفات صوتية جديدة في هذا المجلد.",
                    )
                }
                android.widget.Toast.makeText(
                    navController.context,
                    msg,
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    LaunchedEffect(activePrefs.systemOverlayEnabled) {
        val ctx = navController.context
        if (activePrefs.systemOverlayEnabled && DoveOverlayService.canDrawOverlays(ctx)) {
            DoveOverlayService.start(ctx)
        } else {
            DoveOverlayService.stop(ctx)
        }
    }

    LaunchedEffect(pendingOpenDoveVoice) {
        if (pendingOpenDoveVoice) {
            onConsumeOpenDoveVoice()
            dovePopupAutoListen = true
            showDoveVoicePopup = true
        }
    }

    LaunchedEffect(container.companionEngine) {
        container.companionEngine.navigationEvents.collect { target ->
            if (target == CompanionCommandNavigation.ScanDownloads) {
                downloadScannerLauncher.launch(MusicPlayerController.buildDownloadsInitialUri())
            }
        }
    }

    LaunchedEffect(captureEvent?.timestamp) {
        if (captureEvent != null) {
            delay(5000L)
            container.clipboardMonitor.dismissBanner()
        }
    }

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

    LaunchedEffect(pendingShortcutAction) {
        when (pendingShortcutAction) {
            MainActivity.ACTION_OPEN_CLIPBOARD -> {
                onConsumeShortcutAction()
                navController.navigate(ClipboardRoute) { launchSingleTop = true }
            }
            MainActivity.ACTION_OPEN_WIKI -> {
                onConsumeShortcutAction()
                navController.navigate(WikiRoute) { launchSingleTop = true }
            }
            MainActivity.ACTION_OPEN_COMPANION -> {
                onConsumeShortcutAction()
                navController.navigate(CompanionRoute(0)) { launchSingleTop = true }
            }
            MainActivity.ACTION_NEW_PROJECT,
            MainActivity.ACTION_QUICK_PASTE -> {
                navController.navigate(HomeRoute) {
                    launchSingleTop = true
                    popUpTo(HomeRoute) { inclusive = false }
                }
            }
        }
    }

    val transitionDuration = if (activePrefs.batterySaverMode) 70 else 220

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            enterTransition = {
                if (activePrefs.batterySaverMode) {
                    fadeIn(animationSpec = tween(transitionDuration))
                } else {
                    fadeIn(animationSpec = tween(transitionDuration)) +
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(transitionDuration)) { it / 12 }
                }
            },
            exitTransition = {
                fadeOut(animationSpec = tween(transitionDuration))
            },
            popEnterTransition = {
                if (activePrefs.batterySaverMode) {
                    fadeIn(animationSpec = tween(transitionDuration))
                } else {
                    fadeIn(animationSpec = tween(transitionDuration)) +
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(transitionDuration)) { it / 12 }
                }
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(transitionDuration))
            },
        ) {
            composable<HomeRoute> {
                val vm: HomeViewModel = viewModel(
                    factory = singleArgFactory { HomeViewModel(container) }
                )
                HomeScreen(
                    viewModel = vm,
                    pendingSharedText = pendingSharedText,
                    onConsumeSharedText = onConsumeSharedText,
                    pendingShortcutAction = pendingShortcutAction,
                    onConsumeShortcutAction = onConsumeShortcutAction,
                    onOpenProject = { id -> navController.navigate(ProjectRoute(id)) },
                    onOpenBlock = { projId, blockId -> navController.navigate(BlockEditorRoute(projId, blockId)) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onOpenTrash = { navController.navigate(TrashRoute) },
                    onOpenProviders = { navController.navigate(ProvidersRoute) },
                    onOpenClipboard = { navController.navigate(ClipboardRoute) },
                    onOpenWiki = { navController.navigate(WikiRoute) },
                    onOpenTemplates = { navController.navigate(TemplatesRoute) },
                    onOpenAiActions = { navController.navigate(AiActionsRoute) },
                    onOpenCompanion = { tab -> navController.navigate(CompanionRoute(tab)) { launchSingleTop = true } },
                    onOpenAbout = { navController.navigate(AboutRoute) },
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
                    onOpenClipboard = { navController.navigate(ClipboardRoute) },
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

            composable<ClipboardRoute> {
                val vm: ClipboardViewModel = viewModel(
                    factory = singleArgFactory { ClipboardViewModel(container) }
                )
                ClipboardScreen(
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
                    onOpenClipboard = { navController.navigate(ClipboardRoute) },
                    onOpenWiki = { navController.navigate(WikiRoute) },
                    onOpenAbout = { navController.navigate(AboutRoute) },
                    onOpenCompanion = { navController.navigate(CompanionRoute(0)) { launchSingleTop = true } },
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

            composable<WikiRoute> {
                val vm: WikiViewModel = viewModel(
                    factory = singleArgFactory { WikiViewModel(container) }
                )
                WikiScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNavigateTarget = { target ->
                        when (target) {
                            WikiTargetRoute.NONE -> Unit
                            WikiTargetRoute.HOME -> navController.navigate(HomeRoute) { launchSingleTop = true }
                            WikiTargetRoute.PROVIDERS -> navController.navigate(ProvidersRoute)
                            WikiTargetRoute.AI_ACTIONS -> navController.navigate(AiActionsRoute)
                            WikiTargetRoute.CLIPBOARD -> navController.navigate(ClipboardRoute)
                            WikiTargetRoute.TEMPLATES -> navController.navigate(TemplatesRoute)
                            WikiTargetRoute.SETTINGS -> navController.navigate(SettingsRoute)
                            WikiTargetRoute.TRASH -> navController.navigate(TrashRoute)
                            WikiTargetRoute.ABOUT -> navController.navigate(AboutRoute)
                            WikiTargetRoute.COMPANION -> navController.navigate(CompanionRoute(0)) { launchSingleTop = true }
                        }
                    },
                )
            }

            composable<CompanionRoute> { entry ->
                val route = entry.toRoute<CompanionRoute>()
                CompanionScreen(
                    initialTab = route.initialTab,
                    onBack = { navController.popBackStack() },
                    onNavigateModule = { target ->
                        when (target) {
                            CompanionCommandNavigation.Home -> navController.navigate(HomeRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Clipboard -> navController.navigate(ClipboardRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Providers -> navController.navigate(ProvidersRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Settings -> navController.navigate(SettingsRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Templates -> navController.navigate(TemplatesRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Wiki -> navController.navigate(WikiRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.Trash -> navController.navigate(TrashRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.About -> navController.navigate(AboutRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.AiActions -> navController.navigate(AiActionsRoute) { launchSingleTop = true }
                            CompanionCommandNavigation.ScanDownloads -> downloadScannerLauncher.launch(MusicPlayerController.buildDownloadsInitialUri())
                            CompanionCommandNavigation.Companion -> Unit
                        }
                    },
                )
            }

            composable<AboutRoute> {
                AboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenWiki = { navController.navigate(WikiRoute) },
                    onReplayTutorial = {
                        settingsViewModel.setHasSeenOnboarding(false)
                        navController.navigate(HomeRoute) {
                            launchSingleTop = true
                            popUpTo(HomeRoute) { inclusive = false }
                        }
                    },
                )
            }
        }

        ClipboardAutoCapturedBanner(
            event = if (isOnClipboardScreen) null else captureEvent,
            onOpenClipboard = {
                navController.navigate(ClipboardRoute) {
                    launchSingleTop = true
                }
            },
            onDismiss = { container.clipboardMonitor.dismissBanner() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (activePrefs.floatingMenuEnabled && !isOnTypingScreen) {
            FloatingQuickMenu(
                batterySaverMode = activePrefs.batterySaverMode,
                bubbleSizeDp = activePrefs.bubbleSizeDp,
                bubbleOpacity = activePrefs.bubbleOpacity,
                edgeDockEnabled = activePrefs.bubbleEdgeDockEnabled,
                onOpenHome = {
                    navController.navigate(HomeRoute) {
                        launchSingleTop = true
                        popUpTo(HomeRoute) { inclusive = false }
                    }
                },
                onOpenClipboard = { navController.navigate(ClipboardRoute) { launchSingleTop = true } },
                onOpenProviders = { navController.navigate(ProvidersRoute) { launchSingleTop = true } },
                onOpenThemes = { showFloatingThemeSheet = true },
                onOpenWiki = { navController.navigate(WikiRoute) { launchSingleTop = true } },
                onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                onOpenApps = { navController.navigate(CompanionRoute(2)) { launchSingleTop = true } },
                onOpenCompanion = { navController.navigate(CompanionRoute(0)) { launchSingleTop = true } },
                onOpenTemplates = { navController.navigate(TemplatesRoute) { launchSingleTop = true } },
                onOpenAiActions = { navController.navigate(AiActionsRoute) { launchSingleTop = true } },
                onOpenAbout = { navController.navigate(AboutRoute) { launchSingleTop = true } },
                onVoiceListen = {
                    dovePopupAutoListen = true
                    showDoveVoicePopup = true
                },
            )
        }

        if (showDoveVoicePopup) {
            DoveVoicePopup(
                container = container,
                prefs = activePrefs,
                autoListenOnOpen = dovePopupAutoListen,
                onConsumeAutoListen = { dovePopupAutoListen = false },
                onScanDownloads = {
                    downloadScannerLauncher.launch(MusicPlayerController.buildDownloadsInitialUri())
                },
                onDismiss = {
                    showDoveVoicePopup = false
                    dovePopupAutoListen = false
                },
            )
        }

        if (showFloatingThemeSheet) {
            QuickThemeSheet(
                currentMode = activePrefs.themeMode,
                currentPalette = activePrefs.themePalette,
                onSelectMode = settingsViewModel::setThemeMode,
                onSelectPalette = settingsViewModel::setThemePalette,
                onDismiss = { showFloatingThemeSheet = false },
                currentLanguage = activePrefs.appLanguage,
                onSelectLanguage = settingsViewModel::setAppLanguage,
            )
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T : ViewModel> singleArgFactory(creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
