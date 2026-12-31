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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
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
import com.example.companion.CompanionCopy
import com.example.data.ai.PrivateLmStatus
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePalette
import com.example.data.prefs.UserPrefs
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
    val bubbleRunning = prefs.floatingMenuEnabled
    val sttAvailable = remember(container) { container.sttController.isRecognitionAvailable() }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current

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
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = { Text(s.settings.aboutTitle) },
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
                            CompanionCopy.t(
                                lang,
                                "Label MFTH Studio · Développé par Mahmoud (MFTH)",
                                "MFTH Studio · Developed by Mahmoud (MFTH)",
                                "MFTH Studio · تطوير محمود (MFTH)",
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Version ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) · Hors ligne d'abord · Zéro pisteurs",
                                "Version ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) · Offline first · Zero trackers",
                                "الإصدار ${BuildConfig.VERSION_NAME} (رمز ${BuildConfig.VERSION_CODE}) · دون إنترنت أولاً · بلا تتبع",
                            ),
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
                    Text(s.wiki.title)
                }
                OutlinedButton(
                    onClick = {
                        onReplayTutorial()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                CompanionCopy.t(lang, "Tutoriel prêt à l'accueil.", "Tutorial ready on Home.", "الدليل جاهز على الشاشة الرئيسية.")
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.settings.replayTutorialBtn)
                }
            }

            HorizontalDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(s.settings.diagnosticSection, style = MaterialTheme.typography.titleMedium)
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
                            label = if (isOnline) {
                                "${CompanionCopy.t(lang, "Réseau", "Network", "الشبكة")} : ${s.common.online}"
                            } else {
                                "${CompanionCopy.t(lang, "Réseau", "Network", "الشبكة")} : ${s.common.offline}"
                            },
                            active = isOnline,
                        )
                        StatusIndicatorChip(
                            label = when (privateLmStatus) {
                                is PrivateLmStatus.Connected -> CompanionCopy.t(lang, "PrivateLM : connecté", "PrivateLM: connected", "PrivateLM: متصل")
                                is PrivateLmStatus.NeedsApiKey -> CompanionCopy.t(lang, "PrivateLM : clé requise", "PrivateLM: key needed", "PrivateLM: مفتاح مطلوب")
                                is PrivateLmStatus.Checking -> CompanionCopy.t(lang, "PrivateLM : sonde…", "PrivateLM: probing…", "PrivateLM: جارٍ الفحص…")
                                else -> CompanionCopy.t(lang, "PrivateLM : veille", "PrivateLM: idle", "PrivateLM: في الانتظار")
                            },
                            active = privateLmStatus is PrivateLmStatus.Connected,
                        )
                        StatusIndicatorChip(
                            label = if (sttAvailable) {
                                CompanionCopy.t(lang, "STT natif : prêt", "Native STT: ready", "الإملاء: جاهز")
                            } else {
                                CompanionCopy.t(lang, "STT : absent", "STT: missing", "الإملاء: غير متاح")
                            },
                            active = sttAvailable,
                        )
                        StatusIndicatorChip(
                            label = if (bubbleRunning) {
                                CompanionCopy.t(lang, "Bouton flottant : actif", "Floating button: on", "الزر العائم: نشط")
                            } else {
                                CompanionCopy.t(lang, "Bouton flottant : masqué", "Floating button: off", "الزر العائم: مخفي")
                            },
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
                            Text(if (isRunningDiag) s.common.loading else s.settings.runDiagnosticBtn)
                        }
                        OutlinedButton(
                            onClick = { container.ttsController.testVoice(prefs) },
                            modifier = Modifier.testTag("about_test_tts_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.voice.testVoiceBtn)
                        }
                    }

                    diagnosticReport?.let { report ->
                        HorizontalDivider()
                        Text(
                            text = "${CompanionCopy.t(lang, "Résultat en", "Result in", "النتيجة في")} ${report.totalMs} ms · ${DateFormatHelper.formatRelative(report.timestampMs, lang)}",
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
                                                text = "${check.state.label(lang)} · ${check.durationMs} ms",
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
            Text(
                CompanionCopy.t(lang, "Nouveautés de cette version", "What's new in this version", "ما الجديد في هذا الإصدار"),
                style = MaterialTheme.typography.titleMedium,
            )

            val changelog = remember(lang) {
                when (lang.resolve()) {
                    AppLanguage.EN -> listOf(
                        "Full Trilingual & RTL (AR/FR/EN): live switching between Arabic (true RTL layout), French, and English across every screen, Companion, Wiki, AI prompts, voice, and floating bubble.",
                        "Companion Friend & Audio Player: autonomous proactive buddy with music & ambient soundscapes, app/web shortcuts, notification reader, and live command parser.",
                        "Stability, speed & battery saver: background filtering for projects/blocks, race-free AI streams, non-cancellable saves, and reduced refresh in battery saver mode.",
                        "AI logic & context budget: automatic reasoning tag stripping (<think>/<thought>), robust NDJSON/Ollama streaming, and priority block selection.",
                        "Native Android Voice & PrivateLM: built-in TTS/STT with one-tap reading, editor Clean button, and automatic local PrivateLM connection.",
                        "Adaptive In-App Floating Hub: light/dark theme, customizable size, opacity, and discreet edge docking with zero intrusive OS permissions.",
                        "Diagnostics & Themes: one-tap hardware/software check (Room, AES-256 Keystore, network, voice, PrivateLM, floating hub) and ${ThemePalette.entries.size} palettes.",
                    )
                    AppLanguage.AR -> listOf(
                        "تكامل ثلاثي اللغات مع دعم كامل من اليمين لليسار (RTL): العربية والفرنسية والإنجليزية عبر كل الشاشات، الرفيق الذكي، الدليل، الأوامر الصوتية والزر العائم.",
                        "الرفيق النشط ومشغل الصوت: صديق استباقي بمشغل موسيقى وأجواء هادئة، اختصارات التطبيقات والمواقع، قارئ الإشعارات ومحلل الأوامر الفوري.",
                        "الاستقرار والسرعة وتوفير الطاقة: تصفية في الخلفية للمشاريع والبطاقات، حماية بث الذكاء، حفظ آمن وتحديث مخفف في وضع توفير البطارية.",
                        "منطق الذكاء وميزانية السياق: إزالة تلقائية لوسوم التفكير، دعم NDJSON وOllama، واختيار ذكي للبطاقات ذات الأولوية.",
                        "الصوت الأصلي وPrivateLM: تحويل النص لصوت وإملاء صوتي آمن دون أذونات ميكروفون حساسة، وربط تلقائي بـ PrivateLM.",
                        "الزر العائم المتكيف: مظهر تلقائي فاتح/داكن، الحجم والشفافية والالتصاق بالحافة داخل التطبيق دون أذونات نظام مقيدة.",
                        "التشخيص والمظاهر: فحص شامل بضغطة واحدة (Room وKeystore والشبكة والصوت والزر العائم) مع ${ThemePalette.entries.size} لوحة ألوان.",
                    )
                    else -> listOf(
                        "Trilingue intégral AR / FR / EN & RTL : bascule instantanée entre arabe (mise en page RTL complète), français et anglais sur tous les écrans, Compagnon, Wiki et voix.",
                        "Compagnon actif & lecteur audio : ami proactif avec musiques et ambiances, lanceur d'applis/web, lecture des notifications et exécution de commandes.",
                        "Stabilité, fluidité & économie : filtrage des projets et blocs hors du thread UI, flux IA isolés, sauvegardes protégées et rafraîchissement allégé en mode économie.",
                        "Logique IA & budget de contexte : suppression des balises de raisonnement (<think>), support NDJSON/Ollama robuste et sélection des blocs prioritaires.",
                        "Voix native Android & PrivateLM : synthèse vocale (TTS) et dictée système sécurisée sans permission intrusive, et connexion automatique à PrivateLM.",
                        "Bouton flottant interne adaptatif : thème auto, taille, opacité et aimantation au bord sans aucune permission spéciale bloquante.",
                        "Console diagnostic & thèmes : auto-test complet en un bouton (Room, Keystore AES-256, réseau, voix, PrivateLM, hub flottant) et ${ThemePalette.entries.size} palettes.",
                    )
                }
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
                    Text("${s.settings.errorLogTitle} (${filteredEntries.size}/${entries.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { AppErrorLog.clear() }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.settings.clearErrorLogBtn)
                    }
                }
            }

            Text(
                text = CompanionCopy.t(
                    lang,
                    "Les clés API et jetons sont masqués automatiquement avant toute écriture dans ce journal.",
                    "API keys and tokens are automatically masked before anything is written to this log.",
                    "تُخفى مفاتيح API والرموز تلقائياً قبل كتابة أي سجل هنا.",
                ),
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
                    label = { Text("${s.common.all} (${entries.size})") },
                    modifier = Modifier.testTag("log_filter_all"),
                )
                ErrorSeverity.entries.forEach { sev ->
                    val count = entries.count { it.severity == sev }
                    FilterChip(
                        selected = selectedSeverity == sev,
                        onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                        label = { Text("${sev.label(lang)} ($count)") },
                        modifier = Modifier.testTag("log_filter_${sev.name.lowercase()}"),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val envSummary = DiagnosticRunner.buildEnvironmentSummary(context, container, prefs)
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME, envSummary)
                        ClipboardHelper.copyText(context, s.settings.errorLogTitle, report, vibrate = true)
                        scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CompanionCopy.t(lang, "Copier rapport", "Copy report", "نسخ التقرير"))
                }
                OutlinedButton(
                    onClick = {
                        val envSummary = DiagnosticRunner.buildEnvironmentSummary(context, container, prefs)
                        val report = AppErrorLog.exportTextReport(BuildConfig.VERSION_NAME, envSummary)
                        val shared = ClipboardHelper.shareText(context, s.settings.errorLogTitle, report)
                        if (!shared) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يتم العثور على تطبيق للمشاركة.")
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.common.share)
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
                        text = if (entries.isEmpty()) {
                            CompanionCopy.t(lang, "Aucune erreur enregistrée durant cette session.", "No errors recorded during this session.", "لم تُسجّل أي أخطاء خلال هذه الجلسة.")
                        } else {
                            CompanionCopy.t(lang, "Aucune entrée pour ce filtre.", "No entries for this filter.", "لا توجد عناصر لهذا المرشح.")
                        },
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
                                    text = "[${entry.severity.label(lang)}] ${entry.tag}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = entryTitleColor,
                                )
                                Text(
                                    text = DateFormatHelper.formatRelative(entry.timestampMs, lang),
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
