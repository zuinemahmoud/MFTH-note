package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.companion.CompanionCommandParser
import com.example.companion.CompanionCopy
import com.example.companion.DictationState
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.label
import com.example.data.prefs.UserPrefs
import kotlinx.coroutines.delay

/**
 * Pop-up instantané de Dove :
 * - Lance l'écoute vocale native Android dès l'ouverture
 * - Affiche toujours la réponse de Dove en pop-up tout en la lisant à voix haute (TTS natif)
 * - Intègre le mode dictée continue mains libres (RECORD_AUDIO optionnel + fallback RecognizerIntent)
 *   jusqu'à « arrête dicter », nettoyage/titre IA, copie auto et sauvegarde vers un projet dédié
 * - Propose des actions rapides en un geste (Dictée, Scanner Download, Musique, Apps, Notes, Presse-papiers)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoveVoicePopup(
    container: AppContainer,
    prefs: UserPrefs,
    autoListenOnOpen: Boolean,
    onConsumeAutoListen: () -> Unit,
    onScanDownloads: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val engine = container.companionEngine
    val mood by engine.mood.collectAsStateWithLifecycle()
    val isThinking by engine.isThinking.collectAsStateWithLifecycle()
    val dictationState by engine.dictationState.collectAsStateWithLifecycle()
    val lastVoiceReply by engine.lastVoiceReply.collectAsStateWithLifecycle()
    val lastVoiceAction by engine.lastVoiceActionLabel.collectAsStateWithLifecycle()
    val currentThought by engine.currentThought.collectAsStateWithLifecycle()
    val isSpeaking by container.ttsController.isSpeaking.collectAsStateWithLifecycle()
    val isContinuousListening by container.sttController.isContinuousMode.collectAsStateWithLifecycle()
    val partialSpeech by container.sttController.partialText.collectAsStateWithLifecycle()
    val isMusicPlaying by container.musicPlayer.state.collectAsStateWithLifecycle()
    val projectSummaries by container.plannerRepository.projectSummaries.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProjects = remember(projectSummaries) { projectSummaries.filter { !it.project.isArchived } }

    var inputDraft by remember { mutableStateOf("") }
    var lastHeard by remember { mutableStateOf("") }
    var localNotice by remember { mutableStateOf<String?>(null) }

    var titleDraft by remember(dictationState) {
        mutableStateOf(
            (dictationState as? DictationState.AwaitingTitle)?.suggestedTitle.orEmpty()
        )
    }
    var selectedProjectId by remember(activeProjects, prefs.dictationTargetProjectId, prefs.lastProjectId) {
        mutableStateOf(
            prefs.dictationTargetProjectId?.takeIf { id -> activeProjects.any { it.project.id == id } }
                ?: activeProjects.firstOrNull {
                    it.project.name.contains("dict", ignoreCase = true) && it.project.name.contains("dove", ignoreCase = true)
                }?.project?.id
                ?: prefs.lastProjectId?.takeIf { id -> activeProjects.any { it.project.id == id } }
                ?: activeProjects.firstOrNull()?.project?.id
        )
    }

    val micTrigger = rememberVoiceMicTrigger(
        sttController = container.sttController,
        prefs = prefs,
        onResult = { spoken ->
            lastHeard = spoken
            localNotice = null
            engine.sendUserMessage(spoken, spokenViaVoice = true)
        },
        onNotice = { msg -> localNotice = msg },
    )

    val startHandsFreeDictation: () -> Unit = remember(container.sttController, prefs, lang) {
        {
            val started = container.sttController.startContinuousListening(
                languageTag = prefs.sttLanguageTag,
                preferOffline = prefs.sttPreferOffline,
                appLanguage = prefs.appLanguage,
                onSegment = { seg ->
                    lastHeard = seg
                    localNotice = null
                    engine.sendUserMessage(seg, spokenViaVoice = true)
                    !CompanionCommandParser.isStopDictationPhrase(seg)
                },
                onFatalError = { err ->
                    localNotice = err
                },
            )
            if (!started) {
                localNotice = CompanionCopy.t(
                    lang,
                    "Écoute continue indisponible — bascule sur le micro classique.",
                    "Continuous listening unavailable—using standard mic.",
                    "الاستماع المتواصل غير متاح — سيتم استخدام الميكروفون العادي.",
                )
                micTrigger()
            }
        }
    }

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && prefs.dictationHandsFreeEnabled) {
            localNotice = null
            startHandsFreeDictation()
        } else {
            localNotice = CompanionCopy.t(
                lang,
                "Permission micro refusée — tu peux dicter phrase par phrase.",
                "Mic permission denied—you can dictate one phrase at a time.",
                "تم رفض إذن الميكروفون — يمكنك الإملاء جملة بجملة.",
            )
            micTrigger()
        }
    }

    val hasRecordAudioPermission = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    val toggleHandsFreeDictation = {
        if (isContinuousListening) {
            container.sttController.stopContinuousListening()
        } else if (hasRecordAudioPermission()) {
            startHandsFreeDictation()
        } else {
            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var isLiveConversation by remember { mutableStateOf(false) }
    var wasSpeaking by remember { mutableStateOf(false) }

    val startLiveTurn: () -> Unit = remember(container.sttController, prefs, lang) {
        {
            if (isSpeaking) engine.silenceVoice()
            val started = if (hasRecordAudioPermission()) {
                container.sttController.startContinuousListening(
                    languageTag = prefs.sttLanguageTag,
                    preferOffline = prefs.sttPreferOffline,
                    appLanguage = prefs.appLanguage,
                    onSegment = { seg ->
                        lastHeard = seg
                        localNotice = null
                        engine.sendUserMessage(seg, spokenViaVoice = true)
                        // Pause listening while Dove thinks/speaks; auto-resumes when TTS finishes!
                        false
                    },
                    onFatalError = { err ->
                        localNotice = err
                    },
                )
            } else {
                false
            }
            if (!started) {
                micTrigger()
            }
        }
    }

    val livePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            isLiveConversation = true
            startLiveTurn()
        } else {
            isLiveConversation = false
            localNotice = CompanionCopy.t(
                lang,
                "Mode Live continu nécessite le micro — utilise le bouton Parler.",
                "Live hands-free mode needs mic permission—use the Talk button.",
                "الوضع المباشر يتطلب إذن الميكروفون — استخدم زر التحدث.",
            )
            micTrigger()
        }
    }

    LaunchedEffect(dictationState is DictationState.Recording, prefs.dictationHandsFreeEnabled) {
        if (dictationState is DictationState.Recording) {
            if (prefs.dictationHandsFreeEnabled && hasRecordAudioPermission() && !isContinuousListening) {
                delay(220L)
                startHandsFreeDictation()
            }
        } else if (isContinuousListening && !isLiveConversation) {
            container.sttController.stopContinuousListening()
        }
    }

    // Gemini Live auto-turn loop: as soon as Dove finishes speaking, listen again!
    LaunchedEffect(isSpeaking, isThinking, isLiveConversation) {
        if (isSpeaking) {
            wasSpeaking = true
        } else if (wasSpeaking && !isThinking && isLiveConversation && dictationState is DictationState.Idle) {
            wasSpeaking = false
            delay(280L)
            if (isLiveConversation && !isSpeaking && !isThinking) {
                startLiveTurn()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isLiveConversation = false
            container.sttController.stopContinuousListening()
        }
    }

    LaunchedEffect(autoListenOnOpen) {
        if (autoListenOnOpen) {
            onConsumeAutoListen()
            delay(180L)
            micTrigger()
        }
    }

    val displayedReply = lastVoiceReply.ifBlank { currentThought.text }
    val doveName = prefs.companionName.ifBlank { "Dove" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 640.dp)
                .testTag("dove_voice_popup"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header with living orb, mood, stop-voice & close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CompanionLivingOrb(
                        mood = mood,
                        isSpeaking = isSpeaking,
                        isPlayingMusic = isMusicPlaying.isPlaying,
                        batterySaverMode = prefs.batterySaverMode,
                        size = 48.dp,
                        modifier = Modifier
                            .clickable {
                                if (isSpeaking) engine.silenceVoice()
                                if (isLiveConversation) startLiveTurn() else micTrigger()
                            }
                            .testTag("dove_popup_orb_barge_in"),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doveName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                dictationState is DictationState.Recording -> CompanionCopy.t(
                                    lang,
                                    "Enregistrement de dictée en cours…",
                                    "Recording dictation…",
                                    "جاري تسجيل الإملاء…",
                                )
                                dictationState is DictationState.AwaitingTitle -> CompanionCopy.t(
                                    lang,
                                    "Choisis le nom de sauvegarde",
                                    "Pick a save name",
                                    "اختر اسم الحفظ",
                                )
                                isThinking -> CompanionCopy.t(lang, "Je réfléchis…", "Thinking…", "أفكر…")
                                isSpeaking -> CompanionCopy.t(lang, "Je te parle · touche la bulle pour couper", "Speaking · tap orb to interrupt", "أتحدث معك · المس للمقاطعة")
                                isContinuousListening && isLiveConversation -> CompanionCopy.t(lang, "Live · Je t'écoute…", "Live · Listening…", "مباشر · أستمع…")
                                isLiveConversation -> CompanionCopy.t(lang, "Live actif", "Live active", "الوضع المباشر نشط")
                                else -> mood.label(lang)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilterChip(
                        selected = isLiveConversation,
                        onClick = {
                            if (isLiveConversation) {
                                isLiveConversation = false
                                container.sttController.stopContinuousListening()
                            } else if (hasRecordAudioPermission()) {
                                isLiveConversation = true
                                startLiveTurn()
                            } else {
                                livePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        leadingIcon = { Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(CompanionCopy.t(lang, "Live", "Live", "مباشر"), maxLines = 1) },
                        modifier = Modifier.testTag("dove_popup_live_toggle"),
                    )
                    if (isSpeaking) {
                        IconButton(
                            onClick = { engine.silenceVoice() },
                            modifier = Modifier.testTag("dove_popup_mute_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.VolumeOff,
                                contentDescription = CompanionCopy.t(lang, "Couper la voix", "Mute voice", "كتم الصوت"),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dove_popup_close_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = CompanionCopy.t(lang, "Fermer", "Close", "إغلاق"),
                        )
                    }
                }

                // Last heard transcript
                if (lastHeard.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "« $lastHeard »",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                // Dove popup response card (always visible even while TTS speaks!)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        lastVoiceAction?.takeIf { it.isNotBlank() }?.let { badge ->
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (isThinking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    CompanionCopy.t(lang, "Je prépare ma réponse…", "Preparing reply…", "أُعدّ الرد…"),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            Text(
                                text = displayedReply,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.testTag("dove_popup_reply_text"),
                            )
                        }
                    }
                }

                // Live Dictation panel
                when (val ds = dictationState) {
                    is DictationState.Recording -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = buildString {
                                        append(
                                            CompanionCopy.t(
                                                lang,
                                                "Dictée en cours · ${ds.wordCount} mot(s) enregistré(s)",
                                                "Dictation active · ${ds.wordCount} word(s) recorded",
                                                "الإملاء نشط · تم تسجيل ${ds.wordCount} كلمة",
                                            )
                                        )
                                        if (isContinuousListening) {
                                            append(
                                                CompanionCopy.t(lang, " · Mains libres", " · Hands-free", " · بدون لمس")
                                            )
                                        }
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                if (isContinuousListening && partialSpeech.isNotBlank()) {
                                    Text(
                                        text = "… $partialSpeech",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("dove_dictation_partial_text"),
                                    )
                                }
                                Text(
                                    text = ds.fullText.ifBlank {
                                        CompanionCopy.t(
                                            lang,
                                            "Parle librement en mode mains libres ou appuie sur le micro. Dis « arrête dicter » pour terminer.",
                                            "Speak freely in hands-free mode or tap the mic. Say \"stop dictating\" to finish.",
                                            "تحدث بحرية أو اضغط على الميكروفون. قل «توقف عن الإملاء» للإنهاء.",
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            if (prefs.dictationHandsFreeEnabled) toggleHandsFreeDictation() else micTrigger()
                                        },
                                        modifier = Modifier.weight(1f).testTag("dove_dictation_continue_mic"),
                                    ) {
                                        Icon(
                                            if (isContinuousListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            when {
                                                isContinuousListening -> CompanionCopy.t(lang, "Pause micro", "Pause mic", "إيقاف مؤقت")
                                                prefs.dictationHandsFreeEnabled -> CompanionCopy.t(lang, "Mains libres", "Hands-free", "متواصل")
                                                else -> CompanionCopy.t(lang, "Continuer", "Continue", "واصل")
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            container.sttController.stopContinuousListening()
                                            engine.stopDictation()
                                        },
                                        modifier = Modifier.weight(1f).testTag("dove_dictation_stop_button"),
                                    ) {
                                        Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(CompanionCopy.t(lang, "Arrêter", "Stop", "إيقاف"), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    is DictationState.AwaitingTitle -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = CompanionCopy.t(
                                            lang,
                                            "Sous quel nom veux-tu enregistrer ta dictée ?",
                                            "What name should we save your dictation under?",
                                            "بأي اسم تريد حفظ هذا الإملاء؟",
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (ds.aiCleaned) {
                                        Icon(
                                            Icons.Outlined.AutoAwesome,
                                            contentDescription = CompanionCopy.t(lang, "Nettoyée par IA", "AI cleaned", "منظّف بالذكاء"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (ds.aiCleaned || prefs.dictationAutoCopy) {
                                    Text(
                                        text = buildString {
                                            if (ds.aiCleaned) {
                                                append(CompanionCopy.t(lang, "Texte & titre nettoyés par IA", "Text & title AI cleaned", "تم تنظيف النص والعنوان بالذكاء"))
                                            }
                                            if (ds.aiCleaned && prefs.dictationAutoCopy) append(" · ")
                                            if (prefs.dictationAutoCopy) {
                                                append(CompanionCopy.t(lang, "Copie auto active", "Auto-copy on", "النسخ التلقائي مفعّل"))
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                OutlinedTextField(
                                    value = titleDraft,
                                    onValueChange = { titleDraft = it },
                                    label = { Text(CompanionCopy.t(lang, "Nom de la note", "Note name", "اسم الملاحظة")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("dove_dictation_title_input"),
                                )
                                if (activeProjects.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        activeProjects.take(5).forEach { summary ->
                                            FilterChip(
                                                selected = selectedProjectId == summary.project.id,
                                                onClick = { selectedProjectId = summary.project.id },
                                                label = {
                                                    Text(
                                                        summary.project.name,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = CompanionCopy.t(
                                            lang,
                                            "Le projet « Dictées vocales Dove » sera créé automatiquement.",
                                            "The \"Dove Voice Dictations\" project will be created automatically.",
                                            "سيتم إنشاء مشروع «إملاءات Dove الصوتية» تلقائياً.",
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = ds.content.take(220) + if (ds.content.length > 220) "…" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            engine.saveDictation(
                                                title = titleDraft,
                                                projectId = selectedProjectId,
                                                copyToClipboard = true,
                                            )
                                        },
                                        modifier = Modifier.weight(1f).testTag("dove_dictation_copy_save_button"),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(CompanionCopy.t(lang, "Copier + Sauver", "Copy + Save", "نسخ وحفظ"), maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            engine.saveDictation(
                                                title = titleDraft,
                                                projectId = selectedProjectId,
                                                copyToClipboard = false,
                                            )
                                        },
                                        modifier = Modifier.weight(1f).testTag("dove_dictation_save_button"),
                                    ) {
                                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(CompanionCopy.t(lang, "Enregistrer", "Save", "حفظ"), maxLines = 1)
                                    }
                                }
                                TextButton(
                                    onClick = { engine.discardDictation() },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text(CompanionCopy.t(lang, "Annuler la dictée", "Discard dictation", "إلغاء الإملاء"))
                                }
                            }
                        }
                    }

                    DictationState.Idle -> Unit
                }

                localNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // Primary Mic Talk Button
                Button(
                    onClick = micTrigger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dove_popup_mic_button"),
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (dictationState) {
                            is DictationState.Recording -> CompanionCopy.t(lang, "Ajouter une phrase au micro", "Speak next sentence", "إضافة جملة بالميكروفون")
                            is DictationState.AwaitingTitle -> CompanionCopy.t(lang, "Dicter le nom de sauvegarde", "Speak the save name", "نطق اسم الحفظ")
                            DictationState.Idle -> CompanionCopy.t(lang, "Parler à $doveName", "Talk to $doveName", "تحدث مع $doveName")
                        },
                    )
                }

                // Compact Live Music Mini-Player inside Dove pop-up
                isMusicPlaying.currentTrack?.let { currentTrack ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth().testTag("dove_popup_mini_player"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentTrack.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${(isMusicPlaying.volume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { container.musicPlayer.adjustVolume(-0.15f) }) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeDown, contentDescription = CompanionCopy.t(lang, "Baisser volume", "Volume down", "خفض الصوت"), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { container.musicPlayer.seekRelative(-10_000L) }) {
                                    Icon(Icons.Outlined.Replay10, contentDescription = "-10s", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = container.musicPlayer::previous) {
                                    Icon(Icons.Outlined.SkipPrevious, contentDescription = CompanionCopy.t(lang, "Précédent", "Previous", "السابق"), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = container.musicPlayer::togglePlayPause) {
                                    Icon(
                                        if (isMusicPlaying.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = if (isMusicPlaying.isPlaying) CompanionCopy.t(lang, "Pause", "Pause", "إيقاف مؤقت") else CompanionCopy.t(lang, "Lecture", "Play", "تشغيل"),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(onClick = container.musicPlayer::next) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = CompanionCopy.t(lang, "Suivant", "Next", "التالي"), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { container.musicPlayer.seekRelative(10_000L) }) {
                                    Icon(Icons.Outlined.Forward10, contentDescription = "+10s", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { container.musicPlayer.adjustVolume(0.15f) }) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = CompanionCopy.t(lang, "Monter volume", "Volume up", "رفع الصوت"), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Quick voice/action shortcuts
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { engine.noteLastMessage() },
                        leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(CompanionCopy.t(lang, "Note ça", "Note that", "سجل هذا")) },
                        modifier = Modifier.testTag("dove_chip_note_that"),
                    )
                    FilterChip(
                        selected = dictationState !is DictationState.Idle,
                        onClick = {
                            if (dictationState is DictationState.Recording) {
                                engine.stopDictation()
                            } else {
                                engine.startDictation()
                            }
                        },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (dictationState is DictationState.Recording) {
                                    CompanionCopy.t(lang, "Arrêter dictée", "Stop dictating", "إيقاف الإملاء")
                                } else {
                                    CompanionCopy.t(lang, "Dicter", "Dictate", "إملاء")
                                }
                            )
                        },
                        modifier = Modifier.testTag("dove_chip_dictate"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onScanDownloads,
                        leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(CompanionCopy.t(lang, "Scanner Download", "Scan Download", "فحص التنزيلات")) },
                        modifier = Modifier.testTag("dove_chip_scan_downloads"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { engine.sendUserMessage(CompanionCopy.t(lang, "joue de la musique", "play music", "شغل موسيقى"), spokenViaVoice = false) },
                        leadingIcon = { Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(CompanionCopy.t(lang, "Musique", "Music", "موسيقى")) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { engine.sendUserMessage(CompanionCopy.t(lang, "lis le presse-papiers", "read clipboard", "اقرأ الحافظة"), spokenViaVoice = false) },
                        label = { Text(CompanionCopy.t(lang, "Presse-papiers", "Clipboard", "الحافظة")) },
                    )
                }

                HorizontalDivider()

                // Text fallback input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inputDraft,
                        onValueChange = { inputDraft = it },
                        placeholder = {
                            Text(
                                CompanionCopy.t(
                                    lang,
                                    "Ou écris : « ouvre YouTube », « cherche… », « dicter »",
                                    "Or type: \"open YouTube\", \"search…\", \"dictate\"",
                                    "أو اكتب: «افتح يوتيوب»، «ابحث...»، «إملاء»",
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputDraft.isNotBlank()) {
                                    val msg = inputDraft
                                    inputDraft = ""
                                    lastHeard = msg
                                    engine.sendUserMessage(msg, spokenViaVoice = false)
                                }
                            },
                        ),
                        modifier = Modifier.weight(1f).testTag("dove_popup_text_input"),
                    )
                    IconButton(
                        onClick = {
                            if (inputDraft.isNotBlank()) {
                                val msg = inputDraft
                                inputDraft = ""
                                lastHeard = msg
                                engine.sendUserMessage(msg, spokenViaVoice = false)
                            }
                        },
                        modifier = Modifier.testTag("dove_popup_send_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Send,
                            contentDescription = CompanionCopy.t(lang, "Envoyer", "Send", "إرسال"),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
