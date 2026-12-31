package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.companion.CompanionCopy
import com.example.companion.CompanionPersonality
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.displayLabel
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.model.AppLanguage
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.ClipboardHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenAiActions: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenClipboard: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenCompanion: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showImportDialog by remember { mutableStateOf(false) }
    var showCustomizeQuickBar by remember { mutableStateOf(false) }
    var pendingImportText by remember { mutableStateOf("") }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = viewModel.exportAllJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            snackbarHostState.showSnackbar(
                if (ok) CompanionCopy.t(
                    lang,
                    "Sauvegarde JSON enregistrée (sans clés API).",
                    "JSON backup saved (without API keys).",
                    "تم حفظ النسخة الاحتياطية JSON (دون مفاتيح API).",
                )
                else CompanionCopy.t(lang, "Erreur d'écriture du fichier.", "File write error.", "خطأ في كتابة الملف."),
            )
        }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = viewModel.exportAllMarkdown()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            snackbarHostState.showSnackbar(
                if (ok) CompanionCopy.t(lang, "Export Markdown enregistré.", "Markdown export saved.", "تم حفظ تصدير Markdown.")
                else CompanionCopy.t(lang, "Erreur d'écriture du fichier.", "File write error.", "خطأ في كتابة الملف."),
            )
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) {
                pendingImportText = raw
                showImportDialog = true
            } else {
                snackbarHostState.showSnackbar(
                    CompanionCopy.t(lang, "Impossible de lire ce fichier JSON.", "Unable to read this JSON file.", "تعذّر قراءة ملف JSON."),
                )
            }
        }
    }

    val dateStamp = remember {
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = { Text(s.settings.title) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_language_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.settings.languageSectionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        s.common.languageSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { option ->
                            FilterChip(
                                selected = state.prefs.appLanguage == option,
                                onClick = { viewModel.setAppLanguage(option) },
                                label = { Text(option.displayLabel(lang)) },
                                modifier = Modifier.testTag("settings_lang_${option.name.lowercase()}"),
                            )
                        }
                    }
                    if (lang.isRtl) {
                        Text(
                            text = s.common.rtlActiveHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Text(s.settings.appearanceSection, style = MaterialTheme.typography.titleMedium)
            Text(s.settings.themeModeLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.prefs.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label(lang)) },
                    )
                }
            }

            Text("${s.settings.paletteLabel} (${ThemePalette.entries.size})", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePalette.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { palette ->
                            val selected = state.prefs.themePalette == palette
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setThemePalette(palette) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (selected) 2.dp else 0.5.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    com.example.ui.components.PaletteTriDotSwatch(palette = palette, selected = selected)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(palette.label(lang), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        Text(palette.subtitle(lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Text(s.settings.textScaleLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextScaleOption.entries.forEach { scale ->
                    FilterChip(
                        selected = state.prefs.textScale == scale,
                        onClick = { viewModel.setTextScale(scale) },
                        label = { Text(scale.label(lang)) },
                    )
                }
            }

            SettingsToggleCard(
                title = s.settings.batterySaverLabel,
                subtitle = s.settings.batterySaverDesc,
                checked = state.prefs.batterySaverMode,
                onCheckedChange = viewModel::setBatterySaverMode,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (state.prefs.floatingMenuEnabled) 1.5.dp else 0.5.dp,
                    if (state.prefs.floatingMenuEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_system_overlay_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.settings.floatingMenuLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                s.settings.floatingMenuDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.prefs.floatingMenuEnabled,
                            onCheckedChange = viewModel::setFloatingMenuEnabled,
                            modifier = Modifier.testTag("settings_floating_menu_switch"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        "${s.settings.overlaySizeLabel} (${state.prefs.bubbleSizeDp} dp)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = state.prefs.bubbleSizeDp.toFloat(),
                        onValueChange = { viewModel.setBubbleSizeDp(it.toInt()) },
                        valueRange = 42f..64f,
                        steps = 10,
                        enabled = state.prefs.floatingMenuEnabled,
                        modifier = Modifier.testTag("settings_bubble_size_slider"),
                    )

                    Text(
                        "${s.settings.overlayOpacityLabel} (${(state.prefs.bubbleOpacity * 100).toInt()} %)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = state.prefs.bubbleOpacity,
                        onValueChange = { viewModel.setBubbleOpacity(it) },
                        valueRange = 0.45f..1.0f,
                        enabled = state.prefs.floatingMenuEnabled,
                        modifier = Modifier.testTag("settings_bubble_opacity_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(s.settings.overlayEdgeDockLabel, style = MaterialTheme.typography.labelMedium)
                            Text(
                                s.overlay.dockEdgeHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.prefs.bubbleEdgeDockEnabled,
                            onCheckedChange = viewModel::setBubbleEdgeDockEnabled,
                            enabled = state.prefs.floatingMenuEnabled,
                            modifier = Modifier.testTag("settings_bubble_edge_dock_switch"),
                        )
                    }
                }
            }

            HorizontalDivider()
            Text(s.settings.behaviorSection, style = MaterialTheme.typography.titleMedium)

            SettingsToggleCard(
                title = s.settings.autoMarkSentLabel,
                subtitle = CompanionCopy.t(
                    lang,
                    "Désactivé : propose un raccourci après chaque copie.",
                    "Off: offers a quick action after copying.",
                    "عند الإيقاف: يقترح اختصاراً بعد كل نسخ.",
                ),
                checked = state.prefs.autoMarkSentOnCopy,
                onCheckedChange = viewModel::setAutoMarkSent,
            )

            SettingsToggleCard(
                title = s.settings.vibrateCopyLabel,
                subtitle = CompanionCopy.t(
                    lang,
                    "Retour haptique discret lors de la copie d'un bloc.",
                    "Subtle haptic feedback when copying a block.",
                    "اهتزاز لطيف عند نسخ بطاقة.",
                ),
                checked = state.prefs.vibrateOnCopy,
                onCheckedChange = viewModel::setVibrateOnCopy,
            )

            SettingsToggleCard(
                title = s.settings.soundFeedbackLabel,
                subtitle = CompanionCopy.t(
                    lang,
                    "Son court et doux lors de la copie, des actions rapides et annulations.",
                    "Soft click sound on copy, quick actions, and undo.",
                    "صوت خفيف ولطيف عند النسخ والإجراءات السريعة والتراجع.",
                ),
                checked = state.prefs.soundFeedbackEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setSoundFeedbackEnabled(enabled)
                    if (enabled) com.example.util.SoundFeedbackHelper.play(context, true)
                },
            )

            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = s.home.customizeActions,
                subtitle = CompanionCopy.t(
                    lang,
                    "${state.prefs.enabledQuickActionIds.size} action(s) épinglée(s) à l'accueil",
                    "${state.prefs.enabledQuickActionIds.size} action(s) pinned on Home",
                    "${state.prefs.enabledQuickActionIds.size} إجراء مثبّت في الرئيسية",
                ),
                onClick = { showCustomizeQuickBar = true },
                testTag = "settings_quick_actions_row",
            )

            HorizontalDivider()
            Text(s.voice.cardTitle, style = MaterialTheme.typography.titleMedium)

            com.example.ui.components.VoiceSettingsCard(
                prefs = state.prefs,
                onTtsEnabledChange = viewModel::setTtsEnabled,
                onTtsAutoReadChange = viewModel::setTtsAutoReadReplies,
                onTtsStripMarkdownChange = viewModel::setTtsStripMarkdown,
                onTtsRateChange = viewModel::setTtsSpeechRate,
                onTtsPitchChange = viewModel::setTtsPitch,
                onTtsLanguageChange = viewModel::setTtsLanguageTag,
                onSttLanguageChange = viewModel::setSttLanguageTag,
                onSttPreferOfflineChange = viewModel::setSttPreferOffline,
                onSttAutoSendChange = viewModel::setSttAutoSendAssistant,
                onSttAppendModeChange = viewModel::setSttAppendMode,
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )

            HorizontalDivider()
            Text(s.companion.title, style = MaterialTheme.typography.titleMedium)

            SettingsNavRow(
                icon = Icons.Outlined.Face,
                title = CompanionCopy.t(
                    lang,
                    "Ouvrir ${state.prefs.companionName} (Ami, Musique, Apps)",
                    "Open ${state.prefs.companionName} (Friend, Music, Apps)",
                    "فتح ${state.prefs.companionName} (الصديق، الموسيقى، التطبيقات)",
                ),
                subtitle = "${state.prefs.companionPersonality.label(lang)} · ${state.prefs.musicTracks.size} + 4",
                onClick = onOpenCompanion,
                testTag = "settings_companion_row",
            )

            SettingsToggleCard(
                title = s.companion.statusActive,
                subtitle = CompanionCopy.t(
                    lang,
                    "Affiche la carte vivante, les pensées spontanées et le mini-lecteur.",
                    "Shows the living card, spontaneous thoughts, and mini-player.",
                    "يعرض البطاقة الحية والأفكار العفوية والمشغّل المصغر.",
                ),
                checked = state.prefs.companionEnabled,
                onCheckedChange = viewModel::setCompanionEnabled,
            )

            SettingsToggleCard(
                title = s.companion.proactiveToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "L'ami observe projets, presse-papiers, heure et réseau pour réagir tout seul.",
                    "Companion watches projects, clipboard, time, and network to react autonomously.",
                    "يراقب المشاريع والحافظة والوقت والشبكة ليتفاعل تلقائياً.",
                ),
                checked = state.prefs.companionProactiveEnabled,
                onCheckedChange = viewModel::setCompanionProactiveEnabled,
            )

            SettingsToggleCard(
                title = s.companion.autoSpeakToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Lit ses pensées autonomes avec la voix Android.",
                    "Speaks autonomous thoughts with Android voice.",
                    "ينطق أفكاره التلقائية بصوت أندرويد.",
                ),
                checked = state.prefs.companionAutoSpeakEnabled,
                onCheckedChange = viewModel::setCompanionAutoSpeakEnabled,
            )

            SettingsToggleCard(
                title = s.companion.autoExecuteToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Relance PrivateLM automatiquement et publie des rappels discrets.",
                    "Auto-reconnects PrivateLM and posts subtle reminders.",
                    "يعيد ربط PrivateLM تلقائياً وينشر تذكيرات لطيفة.",
                ),
                checked = state.prefs.companionAutoExecuteEnabled,
                onCheckedChange = viewModel::setCompanionAutoExecuteEnabled,
            )

            SettingsToggleCard(
                title = s.companion.speakNotifsToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Annonce batterie faible, minuteur musical et résumés du Compagnon.",
                    "Announces low battery, music timer, and Companion summaries.",
                    "يعلن انخفاض البطارية ومؤقت الموسيقى وملخصات الرفيق.",
                ),
                checked = state.prefs.companionSpeakNotifications,
                onCheckedChange = viewModel::setCompanionSpeakNotifications,
            )

            SettingsToggleCard(
                title = s.companion.duckingLabel,
                subtitle = CompanionCopy.t(
                    lang,
                    "Réduit doucement le volume musical (ducking) pendant la synthèse vocale.",
                    "Gently lowers music volume (ducking) while speaking.",
                    "يخفض مستوى الموسيقى بلطف أثناء النطق.",
                ),
                checked = state.prefs.musicAutoDuckOnSpeech,
                onCheckedChange = viewModel::setMusicAutoDuckOnSpeech,
            )

            Text(s.companion.personalityLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompanionPersonality.entries.forEach { p ->
                    FilterChip(
                        selected = state.prefs.companionPersonality == p,
                        onClick = { viewModel.setCompanionPersonality(p) },
                        label = { Text(p.label(lang)) },
                    )
                }
            }

            HorizontalDivider()
            Text(CompanionCopy.t(lang, "Paramètres IA", "AI Parameters", "إعدادات الذكاء الاصطناعي"), style = MaterialTheme.typography.titleMedium)

            SettingsToggleCard(
                title = s.providers.privateLmAutoToggle,
                subtitle = "${state.prefs.privateLmHost}:${state.prefs.privateLmPort}",
                checked = state.prefs.privateLmAutoConnect,
                onCheckedChange = viewModel::setPrivateLmAutoConnect,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var timeoutDraft by remember(state.prefs.defaultTimeoutSec) { mutableFloatStateOf(state.prefs.defaultTimeoutSec.toFloat()) }
                    var tempDraft by remember(state.prefs.aiTemperature) { mutableFloatStateOf(state.prefs.aiTemperature) }
                    var tokensDraft by remember(state.prefs.aiMaxTokens) { mutableFloatStateOf(state.prefs.aiMaxTokens.toFloat()) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${s.providers.timeoutLabel} : ${timeoutDraft.toInt()}s",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(onClick = {
                            timeoutDraft = 60f
                            tempDraft = 0.4f
                            tokensDraft = 4096f
                            viewModel.setTimeoutSec(60)
                            viewModel.setAiTemperature(0.4f)
                            viewModel.setAiMaxTokens(4096)
                        }) { Text(CompanionCopy.t(lang, "Par défaut", "Default", "افتراضي")) }
                    }
                    Slider(
                        value = timeoutDraft.coerceIn(15f, 300f),
                        onValueChange = { timeoutDraft = it },
                        onValueChangeFinished = { viewModel.setTimeoutSec(timeoutDraft.toInt()) },
                        valueRange = 15f..300f,
                        steps = 18,
                    )

                    Text(
                        "${s.providers.tempLabel} : ${"%.1f".format(Locale.US, tempDraft)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Bas (0.0–0.3) = précis & fidèle · Élevé (0.7–2.0) = plus créatif.",
                            "Low (0.0–0.3) = precise & faithful · High (0.7–2.0) = more creative.",
                            "منخفض (0.0–0.3) = دقيق · مرتفع (0.7–2.0) = أكثر إبداعاً.",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = tempDraft.coerceIn(0f, 2.0f),
                        onValueChange = { tempDraft = ((it * 10).toInt() / 10f) },
                        onValueChangeFinished = { viewModel.setAiTemperature(tempDraft) },
                        valueRange = 0f..2.0f,
                        steps = 19,
                    )

                    val roundedTokens = ((tokensDraft / 512).toInt().coerceAtLeast(1)) * 512
                    Text(
                        "${s.providers.maxTokensLabel} : $roundedTokens",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = tokensDraft.coerceIn(512f, 32768f),
                        onValueChange = { tokensDraft = it },
                        onValueChangeFinished = {
                            val snapped = ((tokensDraft / 512).toInt().coerceAtLeast(1)) * 512
                            viewModel.setAiMaxTokens(snapped)
                        },
                        valueRange = 512f..32768f,
                    )
                }
            }

            HorizontalDivider()
            Text(s.settings.modulesSection, style = MaterialTheme.typography.titleMedium)

            SettingsNavRow(
                icon = Icons.Outlined.Key,
                title = s.providers.title,
                subtitle = CompanionCopy.t(
                    lang,
                    "${state.providers.size} fournisseur(s), ${state.models.size} modèle(s)",
                    "${state.providers.size} provider(s), ${state.models.size} model(s)",
                    "${state.providers.size} مزوّد، ${state.models.size} نموذج",
                ),
                onClick = onOpenProviders,
                testTag = "settings_providers_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = s.providers.aiActionsTitle,
                subtitle = CompanionCopy.t(
                    lang,
                    "${state.actions.size} action(s) (modifiables & personnalisables)",
                    "${state.actions.size} action(s) (editable & customizable)",
                    "${state.actions.size} إجراء (قابل للتعديل والتخصيص)",
                ),
                onClick = onOpenAiActions,
                testTag = "settings_actions_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DashboardCustomize,
                title = s.providers.templatesTitle,
                subtitle = CompanionCopy.t(lang, "${state.templates.size} modèle(s)", "${state.templates.size} template(s)", "${state.templates.size} قالب"),
                onClick = onOpenTemplates,
                testTag = "settings_templates_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.ContentPaste,
                title = s.clipboard.title,
                subtitle = "${state.clipboardCount} · ${if (state.prefs.clipboardAutoCapture) s.common.active else s.common.inactive}",
                onClick = onOpenClipboard,
                testTag = "settings_clipboard_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DeleteOutline,
                title = s.providers.trashTitle,
                subtitle = CompanionCopy.t(
                    lang,
                    "${state.trashBlocks.size} bloc(s) récupérable(s)",
                    "${state.trashBlocks.size} recoverable block(s)",
                    "${state.trashBlocks.size} بطاقة قابلة للاستعادة",
                ),
                onClick = onOpenTrash,
                testTag = "settings_trash_row",
            )
            SettingsNavRow(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = s.wiki.title,
                subtitle = CompanionCopy.t(
                    lang,
                    "Guides rapides, recherche hors ligne & assistant du Wiki",
                    "Quick guides, offline search & Wiki assistant",
                    "أدلة سريعة وبحث دون إنترنت ومساعد الدليل",
                ),
                onClick = onOpenWiki,
                testTag = "settings_wiki_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.Info,
                title = s.settings.aboutTitle,
                subtitle = if (state.errorLogCount > 0) "${s.settings.aboutSubtitle} · ${state.errorLogCount}" else s.settings.aboutSubtitle,
                onClick = onOpenAbout,
                testTag = "settings_about_row",
            )

            HorizontalDivider()
            Text(s.settings.backupSection, style = MaterialTheme.typography.titleMedium)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { exportJsonLauncher.launch("mfth-planner-$dateStamp.json") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.settings.exportJsonBtn)
                }
                OutlinedButton(
                    onClick = { exportMdLauncher.launch("mfth-planner-$dateStamp.md") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.settings.exportMdBtn)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.settings.importJsonBtn)
                }
                OutlinedButton(
                    onClick = {
                        pendingImportText = ClipboardHelper.readText(context).orEmpty()
                        showImportDialog = true
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CompanionCopy.t(lang, "Coller JSON", "Paste JSON", "لصق JSON"))
                }
            }

            TextButton(
                onClick = {
                    scope.launch {
                        val shared = ClipboardHelper.shareText(context, "mfth-planner-$dateStamp.json", viewModel.exportAllJson())
                        if (!shared) {
                            snackbarHostState.showSnackbar(
                                CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يُعثر على تطبيق مشاركة."),
                            )
                        }
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.common.share)
            }

            Spacer(modifier = Modifier.padding(bottom = 16.dp))
        }
    }

    if (showImportDialog) {
        var jsonInput by remember(pendingImportText) { mutableStateOf(pendingImportText) }
        var replaceAll by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(s.settings.importJsonBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        ClipboardHelper.readText(context)?.let { jsonInput = it }
                    }) {
                        Text(s.common.paste)
                    }
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("JSON") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !replaceAll, onClick = { replaceAll = false }, label = { Text(s.settings.importMergeLabel) })
                        FilterChip(selected = replaceAll, onClick = { replaceAll = true }, label = { Text(s.settings.importReplaceLabel) })
                    }
                    if (replaceAll) {
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Attention : « ${s.settings.importReplaceLabel} » effacera les projets actuels avant l'import.",
                                "Warning: “${s.settings.importReplaceLabel}” clears current projects before importing.",
                                "تنبيه: «${s.settings.importReplaceLabel}» سيمسح المشاريع الحالية قبل الاستيراد.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importBackupJson(jsonInput, replaceAll) { msg ->
                            showImportDialog = false
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    enabled = jsonInput.isNotBlank(),
                ) { Text(s.common.importLabel) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text(s.common.cancel) } },
        )
    }

    if (showCustomizeQuickBar) {
        com.example.ui.components.QuickActionsCustomizerDialog(
            enabledIds = state.prefs.enabledQuickActionIds,
            onToggle = viewModel::toggleQuickAction,
            onMove = viewModel::moveQuickAction,
            onReset = viewModel::resetQuickActions,
            onDismiss = { showCustomizeQuickBar = false },
        )
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
