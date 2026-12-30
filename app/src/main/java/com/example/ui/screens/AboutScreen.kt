package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.BuildConfig
import com.example.MfthApplication
import com.example.data.ai.PrivateLmStatus
import com.example.data.model.ThemePalette
import com.example.data.prefs.UserPrefs
import com.example.service.OverlayFloatingService
import com.example.ui.theme.MfthThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.example.util.AppErrorLog
import com.example.util.ClipboardHelper
import com.example.util.DateFormatHelper
import com.example.util.DiagnosticReport
import com.example.util.DiagnosticRunner
import com.example.util.DiagnosticState
import com.example.util.ErrorSeverity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenWiki: () -> Unit,
    onReplayTutorial: () -> Unit,
) {
    val entries by AppErrorLog.entries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as MfthApplication).container }
    val prefs by container.prefs.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
    val isOnline by container.networkMonitor.isOnlineFlow.collectAsStateWithLifecycle(
        initialValue = container.networkMonitor.isCurrentlyOnline(),
    )
    val privateLmStatus by container.privateLmAutoConnector.status.collectAsStateWithLifecycle()
    val bubbleRunning by OverlayFloatingService.isRunning.collectAsStateWithLifecycle()
    val sttAvailable = remember(container) { container.sttController.isRecognitionAvailable() }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var diagnosticReport by remember { mutableStateOf<DiagnosticReport?>(null) }
    var isRunningDiag by remember { mutableStateOf(false) }
    var selectedSeverity by remember { mutableStateOf<ErrorSeverity?>(null) }

    val filteredEntries = remember(entries, selectedSeverity) {
        if (selectedSeverity == null) entries else entries.filter { it.severity == selectedSeverity }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("À propos & diagnostic") },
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
            // Identité MFTH Studio
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("MFTH Planner", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Label MFTH Studio · Développé par Mahmoud (MFTH)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) · Hors ligne d'abord · Zéro pisteurs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenWiki, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Wiki interactif")
                }
                OutlinedButton(
                    onClick = {
                        onReplayTutorial()
                        scope.launch { snackbarHostState.showSnackbar("Tutoriel prêt à l'accueil.") }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Revoir le tutoriel")
                }
            }

            HorizontalDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Console diagnostic & auto-test", style = MaterialTheme.typography.titleMedium)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusIndicatorChip(
                            label = if (isOnline) "Réseau : en ligne" else "Réseau : hors ligne",
                            active = isOnline,
                        )
                        StatusIndicatorChip(
                            label = when (privateLmStatus) {
                                is PrivateLmStatus.Connected -> "PrivateLM : connecté"
                                is PrivateLmStatus.NeedsApiKey -> "PrivateLM : clé requise"
                                is PrivateLmStatus.Checking -> "PrivateLM : sonde…"
                                else -> "PrivateLM : veille"
                            },
                            active = privateLmStatus is PrivateLmStatus.Connected,
                        )
                        StatusIndicatorChip(
                            label = if (sttAvailable) "STT natif : prêt" else "STT : absent",
                            active = sttAvailable,
                        )
                        StatusIndicatorChip(
                            label = if (bubbleRunning) "Bulle : active" else "Bulle : arrêtée",
                            active = bubbleRunning,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (!isRunningDiag) {
                                    isRunningDiag = true
                                    scope.launch {
                                        diagnosticReport = DiagnosticRunner.runAll(context, container)
                                        isRunningDiag = false
                                    }
                                }
                            },
                            enabled = !isRunningDiag,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("about_run_diagnostic_button"),
                        ) {
                            if (isRunningDiag) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRunningDiag) "Test en cours…" else "Lancer auto-diagnostic")
                        }
                        OutlinedButton(
                            onClick = { container.ttsController.testVoice(prefs) },
                            modifier = Modifier.testTag("about_test_tts_button"),
                        ) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tester voix")
                        }
                    }

                    diagnosticReport?.let { report ->
                        HorizontalDivider()
                        Text(
                            text = "Résultat en ${report.totalMs} ms · ${DateFormatHelper.formatRelative(report.timestampMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        report.checks.forEach { check ->
                            val tokens = when (check.state) {
                                DiagnosticState.PASS -> MfthThemeTokens.status.valid
                                DiagnosticState.WARN -> MfthThemeTokens.status.toVerify
                                DiagnosticState.FAIL -> MfthThemeTokens.status.invalid
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.container.copy(alpha = 0.65f),
                                border = BorderStroke(0.5.dp, tokens.content.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = when (check.state) {
                                            DiagnosticState.PASS -> Icons.Outlined.CheckCircle
                                            DiagnosticState.WARN -> Icons.Outlined.Info
                                            DiagnosticState.FAIL -> Icons.Outlined.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = tokens.content,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = check.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.content,
                                            )
                                            Text(
                                                text = "${check.state.labelFr} · ${check.durationMs} ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoFontFamily,
                                                color = tokens.content,
                                            )
                                        }
                                        Text(
                                            text = check.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Text("Nouveautés de cette version", style = MaterialTheme.typography.titleMedium)

            val changelog = remember {
                listOf(
                    "Stabilité, fluidité & économie : filtrage des projets et blocs déplacé hors du thread UI, flux IA isolés contre les courses critiques, sauvegardes protégées contre la fermeture rapide et rafraîchissement allégé en mode économie batterie.",
                    "Logique IA & budget de contexte : suppression automatique des balises de raisonnement (<think> / <thought>) des modèles locaux, support NDJSON/Ollama robuste et sélection intelligente des blocs prioritaires (épinglés + valides).",
                    "Voix native Android & PrivateLM : synthèse vocale (TTS) et dictée (STT) natives avec lecture directe dans les fiches de réponse IA, bouton « Nettoyer » dans l'éditeur et connexion automatique au serveur local PrivateLM.",
                    "Bulle flottante adaptative : thème clair/sombre système automatique, taille, opacité, ancrage discret au bord, retouche rapide (« Nettoyer » / « ``` Code »), injection « + Ajouter / Remplacer » et liste d'apps où masquer la bulle.",
                    "Console diagnostic & tests : auto-test matériel/logiciel en un bouton (Room, Keystore AES-256, réseau, voix, PrivateLM, bulle), filtres par sévérité du journal et thèmes (${ThemePalette.entries.size} palettes).",
                )
            }
            changelog.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(item, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Text("Journal technique (${filteredEntries.size}/${entries.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { AppErrorLog.clear() }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Effacer")
                    }
                }
            }

            Text(
                text = "Les clés API et jetons sont masqués automatiquement avant toute écriture dans ce journal.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = selectedSeverity == null,
                    onClick = { selectedSeverity = null },
                    label = { Text("Tout (${entries.size})") },
                    modifier = Modifier.testTag("log_filter_all"),
                )
                ErrorSeverity.entries.forEach { sev ->
                    val count = entries.count { it.severity == sev }
                    FilterChip(
                        selected = selectedSeverity == sev,
                        onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                        label = { Text("${sev.labelFr} ($count)") },
                        modifier = Modifier.testTag("log_filter_${sev.name.lowercase()}"),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val envSummary = DiagnosticRunner.buildEnvironmentSummary(context, container, prefs)
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME, envSummary)
                        ClipboardHelper.copyText(context, "Journal MFTH Planner", report, vibrate = true)
                        scope.launch { snackbarHostState.showSnackbar("Rapport copié dans le presse-papiers.") }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copier rapport")
                }
                OutlinedButton(
                    onClick = {
                        val envSummary = DiagnosticRunner.buildEnvironmentSummary(context, container, prefs)
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME, envSummary)
                        val shared = ClipboardHelper.shareText(context, "Journal MFTH Planner", report)
                        if (!shared) {
                            scope.launch { snackbarHostState.showSnackbar("Aucune application de partage trouvée.") }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partager")
                }
            }

            if (filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (entries.isEmpty()) "Aucune erreur enregistrée durant cette session."
                        else "Aucune entrée pour ce filtre.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                filteredEntries.take(35).forEach { entry ->
                    val entryContainer = when (entry.severity) {
                        ErrorSeverity.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        ErrorSeverity.WARNING -> MfthThemeTokens.status.toVerify.container.copy(alpha = 0.35f)
                        ErrorSeverity.INFO -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val entryBorder = when (entry.severity) {
                        ErrorSeverity.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                        ErrorSeverity.WARNING -> MfthThemeTokens.status.toVerify.content.copy(alpha = 0.35f)
                        ErrorSeverity.INFO -> MaterialTheme.colorScheme.outlineVariant
                    }
                    val entryTitleColor = when (entry.severity) {
                        ErrorSeverity.ERROR -> MaterialTheme.colorScheme.error
                        ErrorSeverity.WARNING -> MfthThemeTokens.status.toVerify.content
                        ErrorSeverity.INFO -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = entryContainer,
                        border = BorderStroke(0.5.dp, entryBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "[${entry.severity.labelFr}] ${entry.tag}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = entryTitleColor,
                                )
                                Text(
                                    text = DateFormatHelper.formatRelative(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(entry.message, style = MaterialTheme.typography.bodySmall)
                            if (entry.details.isNotBlank()) {
                                Text(
                                    text = entry.details,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.padding(bottom = 18.dp))
        }
    }
}

@Composable
private fun StatusIndicatorChip(
    label: String,
    active: Boolean,
) {
    val bg = if (active) MfthThemeTokens.status.valid.container else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (active) MfthThemeTokens.status.valid.content else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
