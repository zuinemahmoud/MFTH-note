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
import com.example.ui.components.QuickActionsSheet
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
            scope.launch { snackbarHostState.showSnackbar("Presse-papiers vide.") }
            return
        }
        val targetId = state.prefs.lastProjectId ?: state.projects.firstOrNull { !it.project.isArchived }?.project?.id
        if (targetId == null) {
            showCreateDialog = true
            scope.launch { snackbarHostState.showSnackbar("Créez d'abord un projet pour coller l'extrait.") }
        } else {
            viewModel.quickPasteIntoProject(targetId, clip) { isDup ->
                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isDup) "Collé dans Boîte de réception (doublon détecté !)"
                        else "Collé dans Boîte de réception."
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
                            Text(text = "MFTH Planner", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Hors ligne · ${state.prefs.themePalette.labelFr}",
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
                        Icon(Icons.Outlined.Bolt, contentDescription = "Actions rapides", tint = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(
                        onClick = { showThemeSheet = true },
                        modifier = Modifier.testTag("home_theme_button"),
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Thèmes", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Réglages")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Nouveau projet") },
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
                    label = if (state.clipboardCount > 0) "${state.clipboardCount}" else "Copier",
                    icon = Icons.Outlined.ContentPaste,
                    contentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    onClick = onOpenClipboard,
                    testTag = "home_clipboard_button",
                )
                IconButton(onClick = { showHelpDialog = true }) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = "Guide & astuces", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Corbeille vide")
                    }
                }
            }

            // Barre d'actions rapides 1-tap personnalisable (Phase 4)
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
                                        if (com.example.util.AppWindowHelper.hasOverlayPermission(context)) {
                                            com.example.service.OverlayFloatingService.start(context, openPanelImmediately = true)
                                        } else {
                                            onOpenSettings()
                                        }
                                    }
                                    HomeQuickAction.TEMPLATES -> onOpenTemplates()
                                    HomeQuickAction.PROMPT_PRESETS -> onOpenAiActions()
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
                                contentDescription = action.labelFr,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = action.labelFr,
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
                                contentDescription = "Personnaliser la barre rapide",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Personnaliser",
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
                                text = "Texte partagé reçu — touchez un projet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onConsumeSharedText) { Text("Ignorer") }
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
                            scope.launch { snackbarHostState.showSnackbar("Activez la voix TTS dans Réglages.") }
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
                                appContainer.companionEngine.sendUserMessage("résume mes projets")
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
                placeholder = { Text("Rechercher projets ou blocs…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Effacer la recherche")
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
                    text = "${state.projects.size} projet(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilterChip(
                    selected = state.showArchived,
                    onClick = viewModel::toggleShowArchived,
                    label = { Text(if (state.showArchived) "Archivés visibles" else "Voir archivés") },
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
                            text = "Blocs correspondants (${state.globalSearchHits.size})",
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
                                    text = "${proj.name} · ${block.type.labelFr}",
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
                            title = if (state.searchQuery.isBlank()) "Créez votre premier projet" else "Aucun projet trouvé",
                            description = if (state.searchQuery.isBlank())
                                "Rassemblez vos copier-coller, organisez-les par rubriques, suivez leur statut et assemblez vos prompts finaux hors ligne."
                            else "Essayez un autre mot-clé ou affichez les projets archivés.",
                            actionLabel = "Nouveau projet",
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
                                                if (isDup) "Texte partagé ajouté (doublon détecté !)"
                                                else "Texte partagé ajouté dans Boîte de réception"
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
                                    scope.launch { snackbarHostState.showSnackbar("Presse-papiers vide.") }
                                } else {
                                    viewModel.quickPasteIntoProject(summary.project.id, clip) { isDup ->
                                        triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (isDup) "Collé dans « ${summary.project.name} » (doublon détecté !)"
                                                else "Collé dans « ${summary.project.name} »."
                                            )
                                        }
                                    }
                                }
                            },
                            onDuplicate = {
                                viewModel.duplicateProject(summary.project.id)
                                triggerFeedback(SoundFeedbackHelper.SoundKind.SUCCESS)
                                scope.launch { snackbarHostState.showSnackbar("Projet dupliqué.") }
                            },
                            onToggleArchive = {
                                val wasArchived = summary.project.isArchived
                                viewModel.toggleArchive(summary.project)
                                triggerFeedback(SoundFeedbackHelper.SoundKind.UNDO)
                                scope.launch {
                                    val res = snackbarHostState.showSnackbar(
                                        message = if (wasArchived) "Projet désarchivé." else "Projet archivé.",
                                        actionLabel = "Annuler",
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
                add(SmartInsight("$totalUnsent non envoyé(s)", Icons.Outlined.Upcoming, statusColors.neutral.content, statusColors.neutral.container))
            }
            if (totalToVerify > 0) {
                add(SmartInsight("$totalToVerify à vérifier", Icons.AutoMirrored.Outlined.HelpOutline, statusColors.toVerify.content, statusColors.toVerify.container))
            }
            if (state.clipboardCount > 0) {
                add(
                    SmartInsight(
                        "${state.clipboardCount} extrait(s) copiés",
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
                        "${state.trashCount} corbeille",
                        Icons.Outlined.DeleteOutline,
                        MaterialTheme.colorScheme.error,
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        onClick = onOpenTrash,
                    )
                )
            }
        }
        SmartPopupSheet(
            title = "Popup intelligent",
            subtitle = "${state.projects.size} projet(s) · ${ThemePalette.entries.size} thèmes",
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
                                if (isDup) "Collé (doublon détecté !)" else "Collé dans Boîte de réception."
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
                            if (isDup) "Collé (doublon détecté !)" else "Collé dans Boîte de réception."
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
                QuickActionItem(Icons.Outlined.Face, "Compagnon & musique", "Ami autonome, apps, notifs & lecteur audio") {
                    onOpenCompanion(0)
                },
                QuickActionItem(Icons.Outlined.Add, "Nouveau projet", "Depuis un modèle ou libre") {
                    showCreateDialog = true
                },
                QuickActionItem(Icons.Outlined.ContentPaste, "Presse-papiers auto", "${state.clipboardCount} extrait(s) classé(s)") {
                    onOpenClipboard()
                },
                QuickActionItem(Icons.Outlined.Palette, "Changer de thème", "${ThemePalette.entries.size} palettes clair / sombre") {
                    showThemeSheet = true
                },
                QuickActionItem(Icons.Outlined.Key, "Fournisseurs IA", "${state.activeModelCount} modèle(s) actif(s)") {
                    onOpenProviders()
                },
                QuickActionItem(Icons.Outlined.DeleteOutline, "Corbeille", "${state.trashCount} bloc(s)") {
                    onOpenTrash()
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.MenuBook, "Wiki & aide IA", "Fiches hors ligne et assistant") {
                    onOpenWiki()
                },
                QuickActionItem(Icons.Outlined.Settings, "Réglages", "Sauvegarde JSON & options") {
                    onOpenSettings()
                },
                QuickActionItem(Icons.AutoMirrored.Outlined.HelpOutline, "Guide & astuces", "Raccourcis et bonnes pratiques") {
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
            title = "Supprimer définitivement ?",
            message = "Le projet « ${target.name} » et tous ses blocs seront supprimés définitivement. Pour conserver une copie, exportez-le d'abord en JSON.",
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
                                    text = "Archivé",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = p.objective.ifBlank { p.templateName.ifBlank { "Projet" } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Options du projet")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Coller ici") },
                            leadingIcon = { Icon(Icons.Outlined.ContentPaste, contentDescription = null) },
                            onClick = { menuExpanded = false; onQuickPaste() },
                        )
                        DropdownMenuItem(
                            text = { Text("Modifier") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text("Dupliquer") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = { menuExpanded = false; onDuplicate() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (p.isArchived) "Désarchiver" else "Archiver") },
                            leadingIcon = { Icon(if (p.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, contentDescription = null) },
                            onClick = { menuExpanded = false; onToggleArchive() },
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${summary.doneBlocks}/${summary.totalBlocks} fait(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateFormatHelper.formatRelative(p.updatedAt),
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
                    label = "${summary.unsentBlocks} non envoyé(s)",
                    icon = Icons.Outlined.Upcoming,
                    contentColor = colors.neutral.content,
                    containerColor = colors.neutral.container,
                )
                if (summary.toVerifyBlocks > 0) {
                    StatusPill(
                        label = "${summary.toVerifyBlocks} à vérifier",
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
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var objective by remember(existing?.id) { mutableStateOf(existing?.objective.orEmpty()) }
    var selectedTemplate by remember(existing?.id, templates) { mutableStateOf(templates.firstOrNull()) }
    var selectedIcon by remember(existing?.id) { mutableStateOf(existing?.iconKey ?: templates.firstOrNull()?.iconKey ?: "android") }
    var selectedColor by remember(existing?.id) { mutableLongStateOf(existing?.colorHex ?: templates.firstOrNull()?.colorHex ?: AccentPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau projet" else "Modifier le projet") },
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
                    label = { Text("Nom du projet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input"),
                )
                OutlinedTextField(
                    value = objective,
                    onValueChange = { objective = it },
                    label = { Text("Objectif (facultatif)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing == null) {
                    Text("Modèle", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            FilterChip(
                                selected = selectedTemplate?.id == tpl.id,
                                onClick = {
                                    selectedTemplate = tpl
                                    selectedIcon = tpl.iconKey
                                    selectedColor = tpl.colorHex
                                },
                                label = { Text(tpl.name) },
                            )
                        }
                    }
                }
                Text("Couleur", style = MaterialTheme.typography.labelLarge)
                ColorDotPicker(selectedHex = selectedColor, onSelect = { selectedColor = it })
                Text("Icône", style = MaterialTheme.typography.labelLarge)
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
                    val finalName = name.ifBlank { existing?.name ?: selectedTemplate?.name ?: "Nouveau projet" }
                    onSave(finalName, objective, selectedIcon, selectedColor, selectedTemplate)
                },
                modifier = Modifier.testTag("confirm_create_project_button"),
            ) {
                Text(if (existing == null) "Créer" else "Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
