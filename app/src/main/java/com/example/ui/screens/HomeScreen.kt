package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Upcoming
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.MfthApplication
import com.example.companion.CompanionActionKind
import com.example.companion.CompanionCommandNavigation
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.SeedDataLocalized.localizedName
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.model.HomeQuickAction
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.ThemePalette
import com.example.ui.components.AiStatusChip
import com.example.ui.components.ColorDotPicker
import com.example.ui.components.CompanionHomeCard
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProjectIcons
import com.example.ui.components.QuickActionItem
import com.example.ui.components.QuickActionsCustomizerDialog
import com.example.ui.components.QuickHelpDialog
import com.example.ui.components.QuickThemeSheet
import com.example.ui.components.SmartInsight
import com.example.ui.components.SmartPopupSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.iconForHomeQuickAction
import com.example.ui.components.iconForKey
import com.example.ui.components.rememberVoiceMicTrigger
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.viewmodel.HomeViewModel
import com.example.util.ClipboardHelper
import com.example.util.DateFormatHelper
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    pendingSharedText: String?,
    onConsumeSharedText: () -> Unit,
    pendingShortcutAction: String? = null,
    onConsumeShortcutAction: () -> Unit = {},
    onOpenProject: (String) -> Unit,
    onOpenBlock: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenClipboard: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenAiActions: () -> Unit = {},
    onOpenCompanion: (Int) -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val appContainer = remember(context) { (context.applicationContext as MfthApplication).container }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateDialog by remember { mutableStateOf(false) }
    var projectToEdit by remember { mutableStateOf<ProjectEntity?>(null) }
    var projectToDelete by remember { mutableStateOf<ProjectEntity?>(null) }
    var showQuickActions by remember { mutableStateOf(false) }
    var showCustomizeQuickBar by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    fun triggerFeedback(kind: SoundFeedbackHelper.SoundKind = SoundFeedbackHelper.SoundKind.TAP) {
        if (state.prefs.vibrateOnCopy) ClipboardHelper.vibrateLight(context)
        SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, kind)
    }

    fun triggerQuickPasteAction() {
        val clip = ClipboardHelper.readText(context)
        if (clip.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar(s.common.noTextInClipboard) }
            return
        }
        val targetId = state.prefs.lastProjectId ?: state.projects.firstOrNull { !it.project.isArchived }?.project?.id
        if (targetId == null) {
            showCreateDialog = true
            scope.launch {
                snackbarHostState.showSnackbar(
                    CompanionCopy.t(
                        lang,
                        "Créez d'abord un projet pour coller l'extrait.",
                        "Create a project first to paste the snippet.",
                        "أنشئ مشروعاً أولاً للصق المقتطف.",
                    ),
                )
            }
        } else {
            viewModel.quickPasteIntoProject(targetId, clip) { isDup ->
                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isDup) CompanionCopy.t(lang, "Collé dans Boîte de réception (doublon détecté !)", "Pasted to Inbox (duplicate detected!)", "تم اللصق في صندوق الوارد (تم رصد تكرار!)")
                        else CompanionCopy.t(lang, "Collé dans Boîte de réception.", "Pasted to Inbox.", "تم اللصق في صندوق الوارد."),
                    )
                }
            }
        }
    }

    LaunchedEffect(pendingShortcutAction, state.isLoaded) {
        when (pendingShortcutAction) {
            MainActivity.ACTION_NEW_PROJECT -> {
                onConsumeShortcutAction()
                showCreateDialog = true
            }
            MainActivity.ACTION_QUICK_PASTE -> {
                if (!state.isLoaded) return@LaunchedEffect
                onConsumeShortcutAction()
                triggerQuickPasteAction()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "M",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = s.common.appName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${s.common.offline} · ${state.prefs.themePalette.label(lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showQuickActions = true },
                        modifier = Modifier.testTag("home_quick_actions_button"),
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = s.home.quickActionsTitle, tint = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(
                        onClick = { showThemeSheet = true },
                        modifier = Modifier.testTag("home_theme_button"),
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = s.home.quickThemeTitle, tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = s.settings.title)
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(s.home.newProject) },
                modifier = Modifier.testTag("create_project_fab"),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            // Barre d'état rapide : statut IA, aide, corbeille
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AiStatusChip(
                    isOnline = state.isOnline,
                    activeModelCount = state.activeModelCount,
                    onClick = onOpenProviders,
                )
                Spacer(modifier = Modifier.weight(1f))
                StatusPill(
                    label = if (state.clipboardCount > 0) "${state.clipboardCount}" else s.common.copy,
                    icon = Icons.Outlined.ContentPaste,
                    contentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    onClick = onOpenClipboard,
                    testTag = "home_clipboard_button",
                )
                IconButton(onClick = { showHelpDialog = true }) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = s.common.quickGuide, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.trashCount > 0) {
                    StatusPill(
                        label = "${state.trashCount}",
                        icon = Icons.Outlined.DeleteOutline,
                        contentColor = MaterialTheme.colorScheme.error,
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        onClick = onOpenTrash,
                        testTag = "home_trash_button",
                    )
                } else {
                    IconButton(onClick = onOpenTrash, modifier = Modifier.testTag("home_trash_button")) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = s.providers.trashTitle)
                    }
                }
            }

            val quickActions = remember(state.prefs.enabledQuickActionIds) {
                state.prefs.enabledQuickActionIds.mapNotNull { HomeQuickAction.fromId(it) }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("home_custom_quick_bar"),
            ) {
                items(quickActions, key = { it.id }) { action ->
                    val actionLabel = action.label(lang)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                triggerFeedback()
                                when (action) {
                                    HomeQuickAction.COMPANION -> onOpenCompanion(0)
                                    HomeQuickAction.QUICK_PASTE -> triggerQuickPasteAction()
                                    HomeQuickAction.NEW_PROJECT -> showCreateDialog = true
                                    HomeQuickAction.CLIPBOARD -> onOpenClipboard()
                                    HomeQuickAction.SMART_POPUP -> showQuickActions = true
                                    HomeQuickAction.THEMES -> showThemeSheet = true
                                    HomeQuickAction.PROVIDERS -> onOpenProviders()
                                    HomeQuickAction.WIKI -> onOpenWiki()
                                    HomeQuickAction.TRASH -> onOpenTrash()
                                    HomeQuickAction.SETTINGS -> onOpenSettings()
                                    HomeQuickAction.OVERLAY_HUB -> {
                                        val next = !state.prefs.floatingMenuEnabled
                                        scope.launch {
                                            appContainer.prefs.setFloatingMenuEnabled(next)
                                            snackbarHostState.showSnackbar(
                                                if (next) {
                                                    CompanionCopy.t(
                                                        lang,
                                                        "Bouton flottant activé.",
                                                        "Floating quick button enabled.",
                                                        "تم تفعيل الزر العائم السريع.",
                                                    )
                                                } else {
                                                    CompanionCopy.t(
                                                        lang,
                                                        "Bouton flottant masqué.",
                                                        "Floating quick button hidden.",
                                                        "تم إخفاء الزر العائم السريع.",
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    HomeQuickAction.TEMPLATES -> onOpenTemplates()
                                    HomeQuickAction.PROMPT_PRESETS -> onOpenTemplates()
                                }
                            }
                            .testTag("quick_bar_${action.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = iconForHomeQuickAction(action),
                                contentDescription = actionLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                item(key = "customize_quick_bar") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showCustomizeQuickBar = true }
                            .testTag("customize_quick_bar_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = s.home.customizeActions,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = CompanionCopy.t(lang, "Personnaliser", "Customize", "تخصيص"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (!pendingSharedText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${s.home.shareImportTitle} — ${s.home.shareImportDesc}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onConsumeSharedText) { Text(s.common.close) }
                        }
                        Text(
                            text = pendingSharedText.take(140),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            if (state.prefs.companionEnabled) {
                val companionThought by appContainer.companionEngine.currentThought.collectAsStateWithLifecycle()
                val companionMood by appContainer.companionEngine.mood.collectAsStateWithLifecycle()
                val companionSpeaking by appContainer.ttsController.isSpeaking.collectAsStateWithLifecycle()
                val companionListening by appContainer.sttController.isListening.collectAsStateWithLifecycle()
                val musicState by appContainer.musicPlayer.state.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    appContainer.companionEngine.navigationEvents.collect { nav ->
                        when (nav) {
                            CompanionCommandNavigation.Companion -> onOpenCompanion(0)
                            CompanionCommandNavigation.Clipboard -> onOpenClipboard()
                            CompanionCommandNavigation.Providers -> onOpenProviders()
                            CompanionCommandNavigation.Settings -> onOpenSettings()
                            CompanionCommandNavigation.Templates -> onOpenTemplates()
                            CompanionCommandNavigation.Wiki -> onOpenWiki()
                            CompanionCommandNavigation.Trash -> onOpenTrash()
                            CompanionCommandNavigation.About -> onOpenAbout()
                            CompanionCommandNavigation.AiActions -> onOpenAiActions()
                            CompanionCommandNavigation.ScanDownloads -> Unit
                            CompanionCommandNavigation.Home -> Unit
                        }
                    }
                }

                val companionMicTrigger = rememberVoiceMicTrigger(
                    sttController = appContainer.sttController,
                    prefs = state.prefs,
                    onResult = { spoken ->
                        appContainer.companionEngine.sendUserMessage(spoken, spokenViaVoice = true)
                        onOpenCompanion(0)
                    },
                    onNotice = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                )

                CompanionHomeCard(
                    companionName = state.prefs.companionName,
                    thought = companionThought,
                    mood = companionMood,
                    isSpeaking = companionSpeaking,
                    isListening = companionListening,
                    musicState = musicState,
                    batterySaverMode = state.prefs.batterySaverMode,
                    onOpenCompanion = { onOpenCompanion(0) },
                    onTriggerMic = {
                        if (companionListening) appContainer.sttController.stopListening()
                        else companionMicTrigger()
                    },
                    onSpeakOrSilence = {
                        if (companionSpeaking) {
                            appContainer.ttsController.stop()
                        } else if (state.prefs.ttsEnabled) {
                            appContainer.ttsController.speak(companionThought.text, state.prefs)
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    CompanionCopy.t(
                                        lang,
                                        "Activez la voix TTS dans Réglages.",
                                        "Enable TTS voice in Settings.",
                                        "فعّل الصوت (TTS) في الإعدادات.",
                                    ),
                                )
                            }
                        }
                    },
                    onSurprise = { appContainer.companionEngine.triggerInitiativeNow() },
                    onToggleMusic = { appContainer.musicPlayer.togglePlayPause() },
                    onNextTrack = { appContainer.musicPlayer.next() },
                    onActionClick = { kind ->
                        when (kind) {
                            CompanionActionKind.OPEN_APPS -> onOpenCompanion(2)
                            CompanionActionKind.OPEN_MUSIC -> onOpenCompanion(1)
                            CompanionActionKind.OPEN_DIAGNOSTIC -> onOpenAbout()
                            CompanionActionKind.OPEN_PROJECTS -> {
                                appContainer.companionEngine.sendUserMessage(
                                    CompanionCopy.t(lang, "résume mes projets", "summarize my projects", "لخص مشاريعي"),
                                )
                                onOpenCompanion(0)
                            }
                            else -> appContainer.companionEngine.executeQuickAction(kind)
                        }
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchChange,
                placeholder = { Text(s.home.searchProjectsHint) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.clear)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = CompanionCopy.t(
                        lang,
                        "${state.projects.size} projet(s)",
                        "${state.projects.size} project(s)",
                        "${state.projects.size} مشروع",
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilterChip(
                    selected = state.showArchived,
                    onClick = viewModel::toggleShowArchived,
                    label = {
                        Text(
                            if (state.showArchived) {
                                CompanionCopy.t(lang, "Archivés visibles", "Archived shown", "المؤرشفة ظاهرة")
                            } else {
                                CompanionCopy.t(lang, "Voir archivés", "Show archived", "عرض المؤرشفة")
                            },
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (state.showArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("toggle_archived_chip"),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                if (state.globalSearchHits.isNotEmpty()) {
                    item {
                        Text(
                            text = CompanionCopy.t(
                                lang,
                                "Blocs correspondants (${state.globalSearchHits.size})",
                                "Matching blocks (${state.globalSearchHits.size})",
                                "بطاقات مطابقة (${state.globalSearchHits.size})",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(state.globalSearchHits, key = { "hit_${it.second.id}" }) { (proj, block) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBlock(proj.id, block.id) },
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${proj.name} · ${block.type.label(lang)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = block.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = block.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (state.projects.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.ViewKanban,
                            title = if (state.searchQuery.isBlank()) {
                                s.home.projectsEmptyTitle
                            } else {
                                CompanionCopy.t(lang, "Aucun projet trouvé", "No project found", "لم يُعثر على أي مشروع")
                            },
                            description = if (state.searchQuery.isBlank()) {
                                s.home.projectsEmptyBody
                            } else {
                                CompanionCopy.t(
                                    lang,
                                    "Essayez un autre mot-clé ou affichez les projets archivés.",
                                    "Try another keyword or show archived projects.",
                                    "جرّب كلمة أخرى أو أظهر المشاريع المؤرشفة.",
                                )
                            },
                            actionLabel = s.home.newProject,
                            onAction = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(state.projects, key = { it.project.id }) { summary ->
                        ProjectSummaryCard(
                            summary = summary,
                            highlightForShare = !pendingSharedText.isNullOrBlank(),
                            onClick = {
                                if (!pendingSharedText.isNullOrBlank()) {
                                    viewModel.quickPasteIntoProject(summary.project.id, pendingSharedText) { isDup ->
                                        onConsumeSharedText()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (isDup) CompanionCopy.t(lang, "Texte partagé ajouté (doublon détecté !)", "Shared text added (duplicate detected!)", "تمت إضافة النص المشارك (تكرار!)")
                                                else CompanionCopy.t(lang, "Texte partagé ajouté dans Boîte de réception", "Shared text added to Inbox", "تمت إضافة النص المشارك لصندوق الوارد"),
                                            )
                                        }
                                        onOpenProject(summary.project.id)
                                    }
                                } else {
                                    onOpenProject(summary.project.id)
                                }
                            },
                            onEdit = { projectToEdit = summary.project },
                            onQuickPaste = {
                                val clip = ClipboardHelper.readText(context)
                                if (clip.isNullOrBlank()) {
                                    scope.launch { snackbarHostState.showSnackbar(s.common.noTextInClipboard) }
                                } else {
                                    viewModel.quickPasteIntoProject(summary.project.id, clip) { isDup ->
                                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (isDup) CompanionCopy.t(lang, "Collé dans « ${summary.project.name} » (doublon détecté !)", "Pasted into “${summary.project.name}” (duplicate!)", "تم اللصق في «${summary.project.name}» (تكرار!)")
                                                else CompanionCopy.t(lang, "Collé dans « ${summary.project.name} ».", "Pasted into “${summary.project.name}”.", "تم اللصق في «${summary.project.name}»."),
                                            )
                                        }
                                    }
                                }
                            },
                            onDuplicate = {
                                viewModel.duplicateProject(summary.project.id)
                                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        CompanionCopy.t(lang, "Projet dupliqué.", "Project duplicated.", "تم تكرار المشروع."),
                                    )
                                }
                            },
                            onToggleArchive = {
                                val wasArchived = summary.project.isArchived
                                viewModel.toggleArchive(summary.project)
                                triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                                scope.launch {
                                    val res = snackbarHostState.showSnackbar(
                                        message = if (wasArchived) {
                                            CompanionCopy.t(lang, "Projet désarchivé.", "Project unarchived.", "تم إلغاء أرشفة المشروع.")
                                        } else {
                                            CompanionCopy.t(lang, "Projet archivé.", "Project archived.", "تمت أرشفة المشروع.")
                                        },
                                        actionLabel = s.common.undo,
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (res == SnackbarResult.ActionPerformed) {
                                        viewModel.toggleArchive(summary.project.copy(isArchived = !wasArchived))
                                    }
                                }
                            },
                            onDelete = { projectToDelete = summary.project },
                        )
                    }
                }
            }
        }
    }

    if (showQuickActions) {
        val lastId = state.prefs.lastProjectId ?: state.projects.firstOrNull()?.project?.id
        val totalUnsent = state.projects.sumOf { it.unsentBlocks }
        val totalToVerify = state.projects.sumOf { it.toVerifyBlocks }
        val statusColors = MfthThemeTokens.status
        val insights = buildList {
            if (totalUnsent > 0) {
                add(SmartInsight("$totalUnsent ${s.home.unsentLabel}", Icons.Outlined.Upcoming, statusColors.neutral.content, statusColors.neutral.container))
            }
            if (totalToVerify > 0) {
                add(SmartInsight("$totalToVerify ${s.home.toVerifyLabel}", Icons.AutoMirrored.Outlined.HelpOutline, statusColors.toVerify.content, statusColors.toVerify.container))
            }
            if (state.clipboardCount > 0) {
                add(
                    SmartInsight(
                        "${state.clipboardCount} ${s.clipboard.title}",
                        Icons.Outlined.ContentPaste,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.secondaryContainer,
                        onClick = onOpenClipboard,
                    )
                )
            }
            if (state.trashCount > 0) {
                add(
                    SmartInsight(
                        "${state.trashCount} ${s.providers.trashTitle}",
                        Icons.Outlined.DeleteOutline,
                        MaterialTheme.colorScheme.error,
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        onClick = onOpenTrash,
                    )
                )
            }
        }
        SmartPopupSheet(
            title = s.home.smartPopupTitle,
            subtitle = "${state.projects.size} · ${ThemePalette.entries.size} ${s.settings.paletteLabel}",
            insights = insights,
            quickProjects = state.projects.filter { !it.project.isArchived }.map { it.project },
            onOpenProject = onOpenProject,
            onPasteClipAsBlock = { clipText ->
                if (lastId == null) {
                    showCreateDialog = true
                } else {
                    viewModel.quickPasteIntoProject(lastId, clipText) { isDup ->
                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (isDup) CompanionCopy.t(lang, "Collé (doublon détecté !)", "Pasted (duplicate!)", "تم اللصق (تكرار!)")
                                else CompanionCopy.t(lang, "Collé dans Boîte de réception.", "Pasted to Inbox.", "تم اللصق في صندوق الوارد."),
                            )
                        }
                        onOpenProject(lastId)
                    }
                }
            },
            onPasteClipIntoProject = { targetProjectId, clipText ->
                viewModel.quickPasteIntoProject(targetProjectId, clipText) { isDup ->
                    triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (isDup) CompanionCopy.t(lang, "Collé (doublon détecté !)", "Pasted (duplicate!)", "تم اللصق (تكرار!)")
                            else CompanionCopy.t(lang, "Collé dans Boîte de réception.", "Pasted to Inbox.", "تم اللصق في صندوق الوارد."),
                        )
                    }
                    onOpenProject(targetProjectId)
                }
            },
            onOpenClipboard = onOpenClipboard,
            onConfigureAi = onOpenProviders,
            onOpenTheme = { showThemeSheet = true },
            isOnline = state.isOnline,
            activeModelCount = state.activeModelCount,
            aiRoutingMode = state.prefs.aiRoutingMode,
            vibrateOnCopy = state.prefs.vibrateOnCopy,
            playSoundOnAction = state.prefs.soundFeedbackEnabled,
            actions = listOf(
                QuickActionItem(Icons.Outlined.Face, HomeQuickAction.COMPANION.label(lang), HomeQuickAction.COMPANION.subtitle(lang)) {
                    onOpenCompanion(0)
                },
                QuickActionItem(Icons.Outlined.Add, s.home.newProject, HomeQuickAction.NEW_PROJECT.subtitle(lang)) {
                    showCreateDialog = true
                },
                QuickActionItem(Icons.Outlined.ContentPaste, s.clipboard.title, "${state.clipboardCount}") {
                    onOpenClipboard()
                },
                QuickActionItem(Icons.Outlined.Palette, s.home.quickThemeTitle, HomeQuickAction.THEMES.subtitle(lang)) {
                    showThemeSheet = true
                },
                QuickActionItem(Icons.Outlined.ViewKanban, s.providers.templatesTitle, HomeQuickAction.TEMPLATES.subtitle(lang)) {
                    onOpenTemplates()
                },
                QuickActionItem(Icons.Outlined.Tune, s.providers.aiActionsTitle, HomeQuickAction.PROMPT_PRESETS.subtitle(lang)) {
                    onOpenAiActions()
                },
                QuickActionItem(Icons.Outlined.Key, s.providers.title, "${state.activeModelCount}") {
                    onOpenProviders()
                },
                QuickActionItem(Icons.Outlined.DeleteOutline, s.providers.trashTitle, "${state.trashCount}") {
                    onOpenTrash()
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.MenuBook, s.wiki.title, HomeQuickAction.WIKI.subtitle(lang)) {
                    onOpenWiki()
                },
                QuickActionItem(Icons.Outlined.Settings, s.settings.title, HomeQuickAction.SETTINGS.subtitle(lang)) {
                    onOpenSettings()
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.HelpOutline, s.common.quickGuide, HomeQuickAction.WIKI.subtitle(lang)) {
                    showHelpDialog = true
                },
            ),
            onDismiss = { showQuickActions = false },
        )
    }

    if (showThemeSheet) {
        QuickThemeSheet(
            currentMode = state.prefs.themeMode,
            currentPalette = state.prefs.themePalette,
            onSelectMode = viewModel::setThemeMode,
            onSelectPalette = viewModel::setThemePalette,
            onDismiss = { showThemeSheet = false },
            currentLanguage = state.prefs.appLanguage,
            onSelectLanguage = viewModel::setAppLanguage,
        )
    }

    if (showHelpDialog) {
        QuickHelpDialog(
            onDismiss = { showHelpDialog = false },
            onOpenWiki = onOpenWiki,
        )
    }

    if (showCustomizeQuickBar) {
        QuickActionsCustomizerDialog(
            enabledIds = state.prefs.enabledQuickActionIds,
            onToggle = viewModel::toggleQuickAction,
            onMove = viewModel::moveQuickAction,
            onReset = viewModel::resetQuickActions,
            onDismiss = { showCustomizeQuickBar = false },
        )
    }

    if (showCreateDialog) {
        ProjectFormDialog(
            existing = null,
            templates = state.templates,
            onDismiss = { showCreateDialog = false },
            onSave = { name, objective, iconKey, colorHex, tpl ->
                showCreateDialog = false
                viewModel.createProject(name, objective, iconKey, colorHex, tpl) { created ->
                    onOpenProject(created.id)
                }
            },
        )
    }

    projectToEdit?.let { proj ->
        ProjectFormDialog(
            existing = proj,
            templates = state.templates,
            onDismiss = { projectToEdit = null },
            onSave = { name, objective, iconKey, colorHex, _ ->
                viewModel.updateProject(proj, name, objective, iconKey, colorHex)
                projectToEdit = null
            },
        )
    }

    projectToDelete?.let { target ->
        ConfirmDangerDialog(
            title = s.home.deleteProjectTitle,
            message = CompanionCopy.t(
                lang,
                "Le projet « ${target.name} » et tous ses blocs seront supprimés définitivement. Pour conserver une copie, exportez-le d'abord en JSON.",
                "Project “${target.name}” and all its blocks will be permanently deleted. Export JSON first to keep a backup.",
                "سيتم حذف المشروع «${target.name}» وجميع بطاقاته نهائياً. صدّره بصيغة JSON أولاً للاحتفاظ بنسخة.",
            ),
            onConfirm = {
                viewModel.deleteProject(target.id)
                projectToDelete = null
            },
            onDismiss = { projectToDelete = null },
        )
    }
}

@Composable
private fun ProjectSummaryCard(
    summary: ProjectSummary,
    highlightForShare: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onQuickPaste: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val p = summary.project
    val accent = Color(p.colorHex)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("project_card_${p.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (highlightForShare) 2.dp else 1.dp,
            if (highlightForShare) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForKey(p.iconKey),
                            contentDescription = p.name,
                            tint = accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (p.isArchived) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = CompanionCopy.t(lang, "Archivé", "Archived", "مؤرشف"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = p.objective.ifBlank { p.templateName.ifBlank { CompanionCopy.t(lang, "Projet", "Project", "مشروع") } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = s.common.moreOptions)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(s.home.quickPaste) },
                            leadingIcon = { Icon(Icons.Outlined.ContentPaste, contentDescription = null) },
                            onClick = { menuExpanded = false; onQuickPaste() },
                        )
                        DropdownMenuItem(
                            text = { Text(s.common.edit) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text(s.common.duplicate) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = { menuExpanded = false; onDuplicate() },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (p.isArchived) CompanionCopy.t(lang, "Désarchiver", "Unarchive", "إلغاء الأرشفة")
                                    else CompanionCopy.t(lang, "Archiver", "Archive", "أرشفة"),
                                )
                            },
                            leadingIcon = { Icon(if (p.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, contentDescription = null) },
                            onClick = { menuExpanded = false; onToggleArchive() },
                        )
                        DropdownMenuItem(
                            text = { Text(s.common.delete, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${summary.doneBlocks}/${summary.totalBlocks} ${CompanionCopy.t(lang, "fait(s)", "done", "منجز")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateFormatHelper.formatRelative(p.updatedAt, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { summary.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val colors = MfthThemeTokens.status
                StatusPill(
                    label = "${summary.unsentBlocks} ${s.home.unsentLabel}",
                    icon = Icons.Outlined.Upcoming,
                    contentColor = colors.neutral.content,
                    containerColor = colors.neutral.container,
                )
                if (summary.toVerifyBlocks > 0) {
                    StatusPill(
                        label = "${summary.toVerifyBlocks} ${s.home.toVerifyLabel}",
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentColor = colors.toVerify.content,
                        containerColor = colors.toVerify.container,
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectFormDialog(
    existing: ProjectEntity?,
    templates: List<ProjectTemplateEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, ProjectTemplateEntity?) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var objective by remember(existing?.id) { mutableStateOf(existing?.objective.orEmpty()) }
    var selectedTemplate by remember(existing?.id, templates) { mutableStateOf(templates.firstOrNull()) }
    var selectedIcon by remember(existing?.id) { mutableStateOf(existing?.iconKey ?: templates.firstOrNull()?.iconKey ?: "android") }
    var selectedColor by remember(existing?.id) { mutableLongStateOf(existing?.colorHex ?: templates.firstOrNull()?.colorHex ?: AccentPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.home.createProjectTitle else s.home.renameProject) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.home.projectNameHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input"),
                )
                OutlinedTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    label = { Text(s.home.projectDescHint) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing == null) {
                    Text(s.home.chooseTemplateLabel, style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            FilterChip(
                                selected = selectedTemplate?.id == tpl.id,
                                onClick = {
                                    selectedTemplate = tpl
                                    selectedIcon = tpl.iconKey
                                    selectedColor = tpl.colorHex
                                },
                                label = { Text(tpl.localizedName(lang)) },
                            )
                        }
                    }
                }
                Text(CompanionCopy.t(lang, "Couleur", "Color", "اللون"), style = MaterialTheme.typography.labelLarge)
                ColorDotPicker(selectedHex = selectedColor, onSelect = { selectedColor = it })
                Text(CompanionCopy.t(lang, "Icône", "Icon", "الأيقونة"), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProjectIcons, key = { it.first }) { (key, icon) ->
                        val active = key == selectedIcon
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (active) Color(selectedColor).copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = key,
                                tint = if (active) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.ifBlank { existing?.name ?: selectedTemplate?.name ?: s.home.newProject }
                    onSave(finalName, objective, selectedIcon, selectedColor, selectedTemplate)
                },
                modifier = Modifier.testTag("confirm_create_project_button"),
            ) {
                Text(if (existing == null) s.common.add else s.common.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.common.cancel) }
        },
    )
}
