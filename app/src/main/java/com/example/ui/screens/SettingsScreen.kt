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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.companion.CompanionPersonality
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.service.OverlayFloatingService
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.AppWindowHelper
import com.example.util.ClipboardHelper
import com.example.util.LaunchableAppInfo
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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showImportDialog by remember { mutableStateOf(false) }
    var showCustomizeQuickBar by remember { mutableStateOf(false) }
    var showHiddenAppsDialog by remember { mutableStateOf(false) }
    var pendingImportText by remember { mutableStateOf("") }
    val overlayRunning by OverlayFloatingService.isRunning.collectAsStateWithLifecycle()

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        if (AppWindowHelper.hasOverlayPermission(context)) {
            viewModel.setSystemOverlayEnabled(true)
            OverlayFloatingService.start(context)
        } else {
            AppWindowHelper.openOverlayPermissionSettings(context)
        }
    }

    // Sélecteurs de fichiers natifs Android (SAF — zéro permission de stockage requise)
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
            snackbarHostState.showSnackbar(if (ok) "Sauvegarde JSON enregistrée (sans clés API)." else "Erreur d'écriture du fichier.")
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
            snackbarHostState.showSnackbar(if (ok) "Export Markdown enregistré." else "Erreur d'écriture du fichier.")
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
                snackbarHostState.showSnackbar("Impossible de lire ce fichier JSON.")
            }
        }
    }

    val dateStamp = remember {
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.FRANCE).format(Date())
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Réglages & sauvegarde") },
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
            Text("Apparence & thèmes", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.prefs.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.labelFr) },
                    )
                }
            }

            Text("Palettes (${ThemePalette.entries.size})", style = MaterialTheme.typography.labelLarge)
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
                                        Text(palette.labelFr, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        Text(palette.subtitleFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Text("Taille du texte", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextScaleOption.entries.forEach { scale ->
                    FilterChip(
                        selected = state.prefs.textScale == scale,
                        onClick = { viewModel.setTextScale(scale) },
                        label = { Text(scale.labelFr) },
                    )
                }
            }

            SettingsToggleCard(
                title = "Mode économie batterie & mémoire",
                subtitle = "Allège les animations des cartes et accélère le démarrage.",
                checked = state.prefs.batterySaverMode,
                onCheckedChange = viewModel::setBatterySaverMode,
            )

            SettingsToggleCard(
                title = "Bouton flottant d'accès rapide",
                subtitle = "Bulle discrète et déplaçable (masquée pendant la saisie).",
                checked = state.prefs.floatingMenuEnabled,
                onCheckedChange = viewModel::setFloatingMenuEnabled,
            )

            val hasOverlayPerm = AppWindowHelper.hasOverlayPermission(context)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (overlayRunning) 1.5.dp else 0.5.dp,
                    if (overlayRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_system_overlay_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bulle flottante (arrière-plan)", style = MaterialTheme.typography.titleSmall)
                            val statusText = when {
                                overlayRunning -> "Active au-dessus des autres apps (copier-coller, sites favoris, fenêtres)."
                                !hasOverlayPerm -> "Autorisation « Afficher par-dessus les autres apps » requise."
                                else -> "Désactivée. Reste visible même quand MFTH est en arrière-plan."
                            }
                            Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.prefs.systemOverlayEnabled && hasOverlayPerm,
                            onCheckedChange = { wantEnable ->
                                if (!wantEnable) {
                                    viewModel.setSystemOverlayEnabled(false)
                                    OverlayFloatingService.stop(context)
                                } else {
                                    val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    if (needsNotif) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else if (!AppWindowHelper.hasOverlayPermission(context)) {
                                        viewModel.setSystemOverlayEnabled(true)
                                        AppWindowHelper.openOverlayPermissionSettings(context)
                                        scope.launch { snackbarHostState.showSnackbar("Activez l'autorisation de superposition puis revenez.") }
                                    } else {
                                        viewModel.setSystemOverlayEnabled(true)
                                        OverlayFloatingService.start(context)
                                        scope.launch { snackbarHostState.showSnackbar("Bulle flottante activée !") }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("settings_system_overlay_switch"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasOverlayPerm) {
                            OutlinedButton(
                                onClick = { AppWindowHelper.openOverlayPermissionSettings(context) },
                                modifier = Modifier.testTag("settings_overlay_permission_button"),
                            ) {
                                Text("Autoriser superposition")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setSystemOverlayEnabled(true)
                                    OverlayFloatingService.start(context, openPanelImmediately = true)
                                },
                                modifier = Modifier.testTag("settings_overlay_open_hub_button"),
                            ) {
                                Text("Ouvrir le hub flottant")
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    val hasAccessPerm = AppWindowHelper.isAccessibilityServiceEnabled(context) ||
                        com.example.service.MfthAccessibilityService.isConnected()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Service d'accessibilité (injection & fenêtres)",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                if (hasAccessPerm) "Actif : injection directe dans les cases et aperçu des fenêtres (Récents)."
                                else "Recommandé : activez le service pour injecter directement sans coller manuellement.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!hasAccessPerm) {
                            OutlinedButton(
                                onClick = { AppWindowHelper.openAccessibilitySettings(context) },
                                modifier = Modifier.testTag("settings_accessibility_permission_button"),
                            ) {
                                Text("Activer")
                            }
                        } else {
                            Text(
                                "✓ Activé",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text("Mode d'injection par défaut", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.prefs.bubbleInjectAppendMode,
                            onClick = { viewModel.setBubbleInjectAppendMode(false) },
                            label = { Text("Remplacer") },
                            modifier = Modifier.testTag("settings_inject_mode_replace_chip"),
                        )
                        FilterChip(
                            selected = state.prefs.bubbleInjectAppendMode,
                            onClick = { viewModel.setBubbleInjectAppendMode(true) },
                            label = { Text("+ Ajouter") },
                            modifier = Modifier.testTag("settings_inject_mode_append_chip"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Apps où masquer la bulle", style = MaterialTheme.typography.labelMedium)
                            val count = state.prefs.hiddenBubbleAppPackages.size
                            Text(
                                if (count == 0) "Aucune exclusion (visible partout)."
                                else "$count application(s) exclue(s) pour plus de confort.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = { showHiddenAppsDialog = true },
                            modifier = Modifier.testTag("settings_hidden_bubble_apps_button"),
                        ) {
                            Text("Choisir")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        "Taille de la bulle (${state.prefs.bubbleSizeDp} dp)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = state.prefs.bubbleSizeDp.toFloat(),
                        onValueChange = { viewModel.setBubbleSizeDp(it.toInt()) },
                        valueRange = 42f..64f,
                        steps = 10,
                        modifier = Modifier.testTag("settings_bubble_size_slider"),
                    )

                    Text(
                        "Opacité (${(state.prefs.bubbleOpacity * 100).toInt()} %)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = state.prefs.bubbleOpacity,
                        onValueChange = { viewModel.setBubbleOpacity(it) },
                        valueRange = 0.45f..1.0f,
                        modifier = Modifier.testTag("settings_bubble_opacity_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Ancrage discret au bord", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "S'efface légèrement sur le bord après quelques secondes d'inactivité.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.prefs.bubbleEdgeDockEnabled,
                            onCheckedChange = viewModel::setBubbleEdgeDockEnabled,
                            modifier = Modifier.testTag("settings_bubble_edge_dock_switch"),
                        )
                    }
                }
            }

            HorizontalDivider()
            Text("Confort & copie", style = MaterialTheme.typography.titleMedium)

            SettingsToggleCard(
                title = "Marquer « Envoyé » auto après copie",
                subtitle = "Désactivé : propose un raccourci après chaque copie.",
                checked = state.prefs.autoMarkSentOnCopy,
                onCheckedChange = viewModel::setAutoMarkSent,
            )

            SettingsToggleCard(
                title = "Vibration légère à la copie",
                subtitle = "Retour haptique discret lors de la copie d'un bloc.",
                checked = state.prefs.vibrateOnCopy,
                onCheckedChange = viewModel::setVibrateOnCopy,
            )

            SettingsToggleCard(
                title = "Retour sonore discret",
                subtitle = "Son court et doux lors de la copie, des actions rapides et annulations.",
                checked = state.prefs.soundFeedbackEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setSoundFeedbackEnabled(enabled)
                    if (enabled) com.example.util.SoundFeedbackHelper.play(context, true)
                },
            )

            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "Personnaliser les actions rapides",
                subtitle = "${state.prefs.enabledQuickActionIds.size} action(s) épinglée(s) à l'accueil",
                onClick = { showCustomizeQuickBar = true },
                testTag = "settings_quick_actions_row",
            )

            HorizontalDivider()
            Text("Voix native Android (TTS & STT)", style = MaterialTheme.typography.titleMedium)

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
            Text("Compagnon vivant, musique & autonomie", style = MaterialTheme.typography.titleMedium)

            SettingsNavRow(
                icon = Icons.Outlined.Face,
                title = "Ouvrir ${state.prefs.companionName} (Ami, Musique, Apps)",
                subtitle = "${state.prefs.companionPersonality.labelFr} · ${state.prefs.musicTracks.size} piste(s) + 4 ambiances",
                onClick = onOpenCompanion,
                testTag = "settings_companion_row",
            )

            SettingsToggleCard(
                title = "Compagnon actif à l'accueil",
                subtitle = "Affiche la carte vivante, les pensées spontanées et le mini-lecteur.",
                checked = state.prefs.companionEnabled,
                onCheckedChange = viewModel::setCompanionEnabled,
            )

            SettingsToggleCard(
                title = "Prise de parole & réactions spontanées",
                subtitle = "L'ami observe projets, presse-papiers, heure et réseau pour réagir tout seul.",
                checked = state.prefs.companionProactiveEnabled,
                onCheckedChange = viewModel::setCompanionProactiveEnabled,
            )

            SettingsToggleCard(
                title = "Parler spontanément à voix haute",
                subtitle = "Lit ses pensées autonomes avec la voix Android (avec pause naturelle entre annonces).",
                checked = state.prefs.companionAutoSpeakEnabled,
                onCheckedChange = viewModel::setCompanionAutoSpeakEnabled,
            )

            SettingsToggleCard(
                title = "Micro-actions automatiques",
                subtitle = "Relance PrivateLM automatiquement et publie des rappels discrets.",
                checked = state.prefs.companionAutoExecuteEnabled,
                onCheckedChange = viewModel::setCompanionAutoExecuteEnabled,
            )

            SettingsToggleCard(
                title = "Notifications parlées & alertes Compagnon",
                subtitle = "Annonce batterie faible, minuteur musical et résumés du Compagnon.",
                checked = state.prefs.companionSpeakNotifications,
                onCheckedChange = viewModel::setCompanionSpeakNotifications,
            )

            SettingsToggleCard(
                title = "Baisser la musique quand il parle",
                subtitle = "Réduit doucement le volume musical (ducking) pendant la synthèse vocale.",
                checked = state.prefs.musicAutoDuckOnSpeech,
                onCheckedChange = viewModel::setMusicAutoDuckOnSpeech,
            )

            Text("Personnalité du Compagnon", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompanionPersonality.entries.forEach { p ->
                    FilterChip(
                        selected = state.prefs.companionPersonality == p,
                        onClick = { viewModel.setCompanionPersonality(p) },
                        label = { Text(p.labelFr) },
                    )
                }
            }

            HorizontalDivider()
            Text("Paramètres IA", style = MaterialTheme.typography.titleMedium)

            SettingsToggleCard(
                title = "Connexion auto à PrivateLM",
                subtitle = "Détecte et relie automatiquement PrivateLM (${state.prefs.privateLmHost}:${state.prefs.privateLmPort}) au retour dans l'app.",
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
                            "Délai d'attente IA : ${timeoutDraft.toInt()} s",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(onClick = {
                            timeoutDraft = 60f
                            tempDraft = 0.4f
                            tokensDraft = 4096f
                            viewModel.setTimeoutSec(60)
                            viewModel.setAiTemperature(0.4f)
                            viewModel.setAiMaxTokens(4096)
                        }) { Text("Par défaut") }
                    }
                    Slider(
                        value = timeoutDraft,
                        onValueChange = { timeoutDraft = it },
                        onValueChangeFinished = { viewModel.setTimeoutSec(timeoutDraft.toInt()) },
                        valueRange = 15f..180f,
                        steps = 10,
                    )

                    Text(
                        "Température créative : ${"%.1f".format(tempDraft)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Bas (0.0–0.3) = précis & fidèle · Élevé (0.7–1.2) = plus créatif.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = tempDraft,
                        onValueChange = { tempDraft = ((it * 10).toInt() / 10f) },
                        onValueChangeFinished = { viewModel.setAiTemperature(tempDraft) },
                        valueRange = 0f..1.2f,
                        steps = 11,
                    )

                    Text(
                        "Longueur max. de réponse : ${(tokensDraft / 512).toInt() * 512} tokens",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = tokensDraft,
                        onValueChange = { tokensDraft = it },
                        onValueChangeFinished = { viewModel.setAiMaxTokens((tokensDraft / 512).toInt() * 512) },
                        valueRange = 1024f..12288f,
                        steps = 21,
                    )
                }
            }

            HorizontalDivider()
            Text("Configuration", style = MaterialTheme.typography.titleMedium)

            SettingsNavRow(
                icon = Icons.Outlined.Key,
                title = "Fournisseurs & modèles IA",
                subtitle = "${state.providers.size} fournisseur(s), ${state.models.size} modèle(s)",
                onClick = onOpenProviders,
                testTag = "settings_providers_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "Actions IA",
                subtitle = "${state.actions.size} action(s) (modifiables & personnalisables)",
                onClick = onOpenAiActions,
                testTag = "settings_actions_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DashboardCustomize,
                title = "Modèles de projet",
                subtitle = "${state.templates.size} modèle(s)",
                onClick = onOpenTemplates,
                testTag = "settings_templates_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.ContentPaste,
                title = "Gestionnaire de presse-papiers",
                subtitle = "${state.clipboardCount} extrait(s) · capture auto ${if (state.prefs.clipboardAutoCapture) "active" else "en pause"}",
                onClick = onOpenClipboard,
                testTag = "settings_clipboard_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.DeleteOutline,
                title = "Corbeille",
                subtitle = "${state.trashBlocks.size} bloc(s) récupérable(s)",
                onClick = onOpenTrash,
                testTag = "settings_trash_row",
            )
            SettingsNavRow(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "Wiki interactif & aide IA",
                subtitle = "Guides rapides, recherche hors ligne & assistant du Wiki",
                onClick = onOpenWiki,
                testTag = "settings_wiki_row",
            )
            SettingsNavRow(
                icon = Icons.Outlined.Info,
                title = "À propos, nouveautés & diagnostic",
                subtitle = if (state.errorLogCount > 0)
                    "MFTH Studio · ${state.errorLogCount} entrée(s) dans le journal"
                else "MFTH Studio · Nouveautés & journal d'erreurs",
                onClick = onOpenAbout,
                testTag = "settings_about_row",
            )

            HorizontalDivider()
            Text("Sauvegarde & export (sans aucune clé API)", style = MaterialTheme.typography.titleMedium)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { exportJsonLauncher.launch("mfth-planner-$dateStamp.json") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sauver JSON")
                }
                OutlinedButton(
                    onClick = { exportMdLauncher.launch("mfth-planner-$dateStamp.md") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sauver MD")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importer fichier")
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
                    Text("Coller JSON")
                }
            }

            TextButton(
                onClick = {
                    scope.launch {
                        val shared = ClipboardHelper.shareText(context, "mfth-planner-$dateStamp.json", viewModel.exportAllJson())
                        if (!shared) {
                            snackbarHostState.showSnackbar("Aucune application de partage trouvée.")
                        }
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Partager la sauvegarde JSON via une appli")
            }

            Spacer(modifier = Modifier.padding(bottom = 16.dp))
        }
    }

    if (showHiddenAppsDialog) {
        var searchQuery by remember { mutableStateOf("") }
        var installedApps by remember { mutableStateOf<List<LaunchableAppInfo>?>(null) }
        val hiddenSet = state.prefs.hiddenBubbleAppPackages

        LaunchedEffect(Unit) {
            installedApps = withContext(Dispatchers.IO) {
                AppWindowHelper.listLaunchableApps(context)
            }
        }

        val filteredApps = remember(installedApps, searchQuery, hiddenSet) {
            val all = installedApps.orEmpty()
            val q = searchQuery.trim().lowercase()
            val matches = if (q.isEmpty()) all
            else all.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            matches.sortedWith(compareByDescending<LaunchableAppInfo> { it.packageName in hiddenSet }.thenBy { it.label.lowercase() })
        }

        AlertDialog(
            onDismissRequest = { showHiddenAppsDialog = false },
            modifier = Modifier.testTag("hidden_bubble_apps_dialog"),
            title = { Text("Masquer la bulle dans…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Rechercher une application") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("hidden_bubble_apps_search_input"),
                    )
                    if (installedApps == null) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else if (filteredApps.isEmpty()) {
                        Text(
                            "Aucune application correspondante.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                val isHidden = app.packageName in hiddenSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.toggleHiddenBubbleApp(app.packageName) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = isHidden,
                                        onCheckedChange = { viewModel.toggleHiddenBubbleApp(app.packageName) },
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                                        Text(app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                        Text(
                                            app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showHiddenAppsDialog = false },
                    modifier = Modifier.testTag("hidden_bubble_apps_done_button"),
                ) {
                    Text("Terminé")
                }
            },
        )
    }

    if (showImportDialog) {
        var jsonInput by remember(pendingImportText) { mutableStateOf(pendingImportText) }
        var replaceAll by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importer une sauvegarde JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        ClipboardHelper.readText(context)?.let { jsonInput = it }
                    }) {
                        Text("Coller le presse-papiers")
                    }
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("Contenu JSON") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !replaceAll, onClick = { replaceAll = false }, label = { Text("Fusionner") })
                        FilterChip(selected = replaceAll, onClick = { replaceAll = true }, label = { Text("Remplacer tout") })
                    }
                    if (replaceAll) {
                        Text(
                            "Attention : « Remplacer tout » effacera les projets actuels avant l'import.",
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
                ) { Text("Importer") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Annuler") } },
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
