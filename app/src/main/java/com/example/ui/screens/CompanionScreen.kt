package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MfthApplication
import com.example.companion.CompanionActionKind
import com.example.companion.CompanionCommandNavigation
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AppLanguage
import com.example.data.prefs.UserPrefs
import com.example.ui.components.CompanionLivingOrb
import com.example.ui.components.rememberVoiceMicTrigger
import com.example.util.AppWindowHelper
import com.example.util.DateFormatHelper
import com.example.util.SpeechTextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionScreen(
    initialTab: Int = 0,
    onBack: () -> Unit,
    onNavigateModule: (CompanionCommandNavigation) -> Unit,
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val container = remember(context) { (context.applicationContext as MfthApplication).container }
    val prefs by container.prefs.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
    val mood by container.companionEngine.mood.collectAsStateWithLifecycle()
    val currentThought by container.companionEngine.currentThought.collectAsStateWithLifecycle()
    val chatMessages by container.companionEngine.chatMessages.collectAsStateWithLifecycle()
    val activityLog by container.companionEngine.activityLog.collectAsStateWithLifecycle()
    val isThinking by container.companionEngine.isThinking.collectAsStateWithLifecycle()
    val musicState by container.musicPlayer.state.collectAsStateWithLifecycle()
    val notifications by container.companionNotificationHelper.recentNotifications.collectAsStateWithLifecycle()
    val isSpeaking by container.ttsController.isSpeaking.collectAsStateWithLifecycle()
    val isListening by container.sttController.isListening.collectAsStateWithLifecycle()
    val partialSpeech by container.sttController.partialText.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var draft by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<com.example.util.LaunchableAppInfo>>(emptyList()) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val chatListState = rememberLazyListState()

    val triggerMic = rememberVoiceMicTrigger(
        sttController = container.sttController,
        prefs = prefs,
        onResult = { spoken ->
            val combined = SpeechTextUtils.combineDictation(draft, spoken, append = prefs.sttAppendMode)
            if (prefs.sttAutoSendAssistant) {
                draft = ""
                container.companionEngine.sendUserMessage(combined, spokenViaVoice = true)
            } else {
                draft = combined
            }
        },
        onNotice = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )

    LaunchedEffect(Unit) {
        container.companionEngine.navigationEvents.collect { target ->
            if (target != CompanionCommandNavigation.Companion) {
                onNavigateModule(target)
            }
        }
    }

    LaunchedEffect(Unit) {
        container.companionEngine.statusToast.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 2 && apps.isEmpty()) {
            apps = withContext(Dispatchers.IO) {
                AppWindowHelper.listLaunchableApps(context)
            }
        }
    }

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty() && selectedTab == 0) {
            chatListState.animateScrollToItem(chatMessages.lastIndex)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("companion_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = {
                    Column {
                        Text(prefs.companionName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${prefs.companionPersonality.label(lang)} · ${mood.label(lang)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { container.companionEngine.triggerInitiativeNow() }) {
                        Icon(Icons.Outlined.Bolt, contentDescription = s.companion.surpriseBtn, tint = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(onClick = { container.companionEngine.announceNotificationsNow() }) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = s.companion.readNotifsBtn)
                    }
                    IconButton(
                        onClick = {
                            if (isSpeaking) container.companionEngine.silenceVoice()
                            else container.companionEngine.speakCurrentThought()
                        },
                    ) {
                        Icon(
                            if (isSpeaking) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = if (isSpeaking) s.common.stop else s.project.aiStreamReadAloud,
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (selectedTab == 0) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        musicState.currentTrack?.takeIf { musicState.isPlaying || musicState.positionMs > 0L }?.let { track ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth().testTag("companion_chat_mini_player"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { container.musicPlayer.adjustVolume(-0.15f) }) {
                                        Icon(Icons.AutoMirrored.Outlined.VolumeDown, contentDescription = CompanionCopy.t(lang, "Baisser", "Down", "خفض"), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = container.musicPlayer::previous) {
                                        Icon(Icons.Outlined.SkipPrevious, contentDescription = s.common.previous, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = container.musicPlayer::togglePlayPause) {
                                        Icon(
                                            if (musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = if (musicState.isPlaying) CompanionCopy.t(lang, "Pause", "Pause", "إيقاف مؤقت") else CompanionCopy.t(lang, "Lecture", "Play", "تشغيل"),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(onClick = container.musicPlayer::next) {
                                        Icon(Icons.Outlined.SkipNext, contentDescription = s.common.next, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { container.musicPlayer.adjustVolume(0.15f) }) {
                                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = CompanionCopy.t(lang, "Monter", "Up", "رفع"), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (isListening && partialSpeech.isNotBlank()) {
                            Text(
                                text = "🎙️ $partialSpeech",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilledIconButton(
                                onClick = triggerMic,
                                modifier = Modifier.testTag("companion_mic_button"),
                            ) {
                                Icon(
                                    if (isListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                    contentDescription = s.voice.dictateBtn,
                                )
                            }
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                placeholder = { Text(s.companion.talkTabHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("companion_chat_input"),
                            )
                            FilledIconButton(
                                onClick = {
                                    val msg = draft.trim()
                                    if (msg.isNotEmpty()) {
                                        draft = ""
                                        container.companionEngine.sendUserMessage(msg)
                                    }
                                },
                                enabled = draft.isNotBlank(),
                                modifier = Modifier.testTag("companion_send_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = s.companion.sendCmdBtn)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.companion.tabChat) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.companion.tabMusic) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(s.companion.tabApps) })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(s.companion.tabLife) })
            }

            if (isThinking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CompanionLivingOrb(
                                        mood = mood,
                                        isSpeaking = isSpeaking,
                                        isPlayingMusic = musicState.isPlaying,
                                        batterySaverMode = prefs.batterySaverMode,
                                        size = 58.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = currentThought.categoryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = currentThought.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        val actLabel = currentThought.actionLabel
                                        if (!actLabel.isNullOrBlank() && currentThought.actionKind != CompanionActionKind.NONE) {
                                            FilledTonalButton(
                                                onClick = { container.companionEngine.executeQuickAction(currentThought.actionKind) },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("companion_thought_action_button"),
                                            ) {
                                                Text(actLabel, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val quickPrompts = remember(lang) {
                                when (lang.resolve()) {
                                    AppLanguage.EN -> listOf(
                                        "Note that" to "Note that",
                                        "Surprise me" to "Surprise me",
                                        "Play Lo-Fi" to "Play focus lo-fi",
                                        "Volume +" to "Volume up",
                                        "Volume -" to "Volume down",
                                        "Pause music" to "Pause music",
                                        "Clean clip" to "Clean clipboard",
                                        "Templates" to "Open templates",
                                        "Local AI" to "Connect local AI",
                                        "Read notifs" to "Read notifications",
                                        "Summarize" to "Summarize my projects",
                                        "Diagnostic" to "Run diagnostic",
                                        "Dark mode" to "Dark mode",
                                    )
                                    AppLanguage.AR -> listOf(
                                        "سجل هذا" to "سجل هذا",
                                        "فاجئني" to "فاجئني",
                                        "شغّل لو فاي" to "شغّل موسيقى لو فاي",
                                        "صوت +" to "ارفع الصوت",
                                        "صوت -" to "اخفض الصوت",
                                        "أوقف الموسيقى" to "أوقف الموسيقى",
                                        "نظّف الحافظة" to "نظف الحافظة",
                                        "القوالب" to "افتح القوالب",
                                        "ذكاء محلي" to "الذكاء المحلي",
                                        "اقرأ الإشعارات" to "اقرأ الإشعارات",
                                        "لخّص مشاريعي" to "لخص مشاريعي",
                                        "تشخيص" to "شغل التشخيص",
                                        "الوضع الداكن" to "الوضع الداكن",
                                    )
                                    else -> listOf(
                                        "Note ça" to "Note ça",
                                        "Surprends-moi" to "Surprends-moi",
                                        "Joue Lo-Fi" to "Joue focus lo-fi",
                                        "Volume +" to "Monte le son",
                                        "Volume -" to "Baisse le son",
                                        "Pause musique" to "Pause musique",
                                        "Nettoie clip" to "Nettoie le presse-papiers",
                                        "Modèles" to "Ouvre les modèles",
                                        "IA locale" to "Connecte serveur local",
                                        "Lis les notifs" to "Lis les notifications",
                                        "Résume projets" to "Résume mes projets",
                                        "Auto-diagnostic" to "Lance un diagnostic",
                                        "Mode sombre" to "Mode sombre",
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickPrompts) { (label, command) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { container.companionEngine.sendUserMessage(command) },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }

                        items(chatMessages, key = { it.id }) { msg ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (msg.isFromUser) Alignment.CenterEnd else Alignment.CenterStart,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (msg.isFromUser) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (msg.isFromUser) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(0.88f),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (!msg.executedActionSummary.isNullOrBlank()) {
                                            Text(
                                                text = "⚡ ${msg.executedActionSummary}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (msg.isFromUser) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (msg.isFromUser) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = DateFormatHelper.formatRelative(msg.timestampMs, lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (msg.isFromUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> CompanionMusicTab(
                    musicState = musicState,
                    musicPlayer = container.musicPlayer,
                    onAddTracksCount = { added ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (added > 0) {
                                    CompanionCopy.t(
                                        lang,
                                        "$added piste(s) ajoutée(s) au lecteur.",
                                        "$added track(s) added to player.",
                                        "تمت إضافة $added مقطع إلى المشغّل.",
                                    )
                                } else {
                                    CompanionCopy.t(
                                        lang,
                                        "Piste(s) déjà présente(s) ou illisible(s).",
                                        "Track(s) already added or unreadable.",
                                        "المقاطع مضافة مسبقاً أو غير قابلة للقراءة.",
                                    )
                                },
                            )
                        }
                    },
                )
                2 -> CompanionAppsTab(
                    apps = apps,
                    favoritePackages = prefs.favoriteAppPackages,
                    recentPackages = prefs.recentAppPackages,
                    onLaunchApp = { app ->
                        container.companionEngine.launchInstalledApp(app.packageName, app.label)
                    },
                    onToggleFavorite = { pkg ->
                        scope.launch { container.prefs.toggleFavoriteApp(pkg) }
                    },
                    onNavigateModule = { key ->
                        when (key) {
                            "home" -> onNavigateModule(CompanionCommandNavigation.Home)
                            "clipboard" -> onNavigateModule(CompanionCommandNavigation.Clipboard)
                            "providers" -> onNavigateModule(CompanionCommandNavigation.Providers)
                            "templates" -> onNavigateModule(CompanionCommandNavigation.Templates)
                            "ai_actions" -> onNavigateModule(CompanionCommandNavigation.AiActions)
                            "trash" -> onNavigateModule(CompanionCommandNavigation.Trash)
                            "wiki" -> onNavigateModule(CompanionCommandNavigation.Wiki)
                            "about" -> onNavigateModule(CompanionCommandNavigation.About)
                            "settings" -> onNavigateModule(CompanionCommandNavigation.Settings)
                        }
                    },
                )
                else -> CompanionAutonomyTab(
                    prefs = prefs,
                    hasNotifPermission = container.companionNotificationHelper.hasNotificationPermission(),
                    activityLog = activityLog,
                    notifications = notifications,
                    onNameChange = { n -> scope.launch { container.prefs.setCompanionName(n) } },
                    onPersonalityChange = { p -> scope.launch { container.prefs.setCompanionPersonality(p) } },
                    onEnabledChange = { v -> scope.launch { container.prefs.setCompanionEnabled(v) } },
                    onProactiveChange = { v -> scope.launch { container.prefs.setCompanionProactiveEnabled(v) } },
                    onAutoSpeakChange = { v -> scope.launch { container.prefs.setCompanionAutoSpeakEnabled(v) } },
                    onAutoExecuteChange = { v -> scope.launch { container.prefs.setCompanionAutoExecuteEnabled(v) } },
                    onSpeakNotifsChange = { v -> scope.launch { container.prefs.setCompanionSpeakNotifications(v) } },
                    onNotifyClipChange = { v -> scope.launch { container.prefs.setCompanionNotifyClipboard(v) } },
                    onNotifySystemChange = { v -> scope.launch { container.prefs.setCompanionNotifySystem(v) } },
                    onAutoDuckChange = { v -> scope.launch { container.prefs.setMusicAutoDuckOnSpeech(v) } },
                    onIntervalChange = { sec -> scope.launch { container.prefs.setCompanionIntervalSec(sec) } },
                    onSystemOverlayChange = { v -> scope.launch { container.prefs.setSystemOverlayEnabled(v) } },
                    onDictationAiCleanupChange = { v -> scope.launch { container.prefs.setDictationAiCleanup(v) } },
                    onDictationAutoCopyChange = { v -> scope.launch { container.prefs.setDictationAutoCopy(v) } },
                    onDictationHandsFreeChange = { v -> scope.launch { container.prefs.setDictationHandsFreeEnabled(v) } },
                    onAddMemory = { fact -> container.companionEngine.addMemory(fact) },
                    onDeleteMemory = { id -> container.companionEngine.deleteMemory(id) },
                    onClearMemories = { container.companionEngine.clearMemories() },
                    onTriggerNow = { container.companionEngine.triggerInitiativeNow() },
                    onEmitSampleNotif = { container.companionEngine.emitSampleNotificationAndSpeak() },
                )
            }
        }
    }
}
