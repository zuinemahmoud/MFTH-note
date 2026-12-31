package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MfthApplication
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
import com.example.data.model.AssistantActionProposal
import com.example.data.model.ChatMessageEntity
import com.example.ui.components.AiStatusChip
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.rememberVoiceMicTrigger
import com.example.ui.viewmodel.ProjectViewModel
import com.example.util.ClipboardHelper
import com.example.util.SoundFeedbackHelper
import com.example.util.SpeechTextUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private fun assistantQuickPrompts(lang: AppLanguage): List<String> = when (lang.resolve()) {
    AppLanguage.EN -> listOf(
        "Summarize the project in key points",
        "What gaps or contradictions do you see?",
        "Propose 5 concrete tasks to add",
        "How can we better organize sections?",
        "Prepare a prioritized action plan",
    )
    AppLanguage.AR -> listOf(
        "لخّص المشروع في نقاط رئيسية",
        "ما الثغرات أو التعارضات التي تراها؟",
        "اقترح 5 مهام عملية للإضافة",
        "كيف ننظم الأقسام بشكل أفضل؟",
        "أعد خطة عمل مرتبة حسب الأولوية",
    )
    else -> listOf(
        "Résume le projet en points clés",
        "Quels manques ou contradictions vois-tu ?",
        "Propose 5 tâches concrètes à ajouter",
        "Comment mieux organiser les rubriques ?",
        "Prépare un plan d'action priorisé",
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    viewModel: ProjectViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }
    val quickPrompts = remember(lang) { assistantQuickPrompts(lang) }

    var input by remember { mutableStateOf("") }
    var showPlanDialog by remember { mutableStateOf(false) }
    var showContextDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val container = remember(context) { (context.applicationContext as MfthApplication).container }
    val ttsController = container.ttsController
    val sttController = container.sttController
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val ttsStatus by ttsController.statusMessage.collectAsStateWithLifecycle()
    val isListening by sttController.isListening.collectAsStateWithLifecycle()
    val partialSpeech by sttController.partialText.collectAsStateWithLifecycle()
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var baselineInitialized by remember { mutableStateOf(false) }
    var lastSpokenAssistantId by remember { mutableStateOf<String?>(null) }

    val triggerMic = rememberVoiceMicTrigger(
        sttController = sttController,
        prefs = state.prefs,
        onResult = { spoken ->
            val combined = SpeechTextUtils.combineDictation(
                existing = input,
                spoken = spoken,
                append = state.prefs.sttAppendMode,
            )
            if (state.prefs.sttAutoSendAssistant && !state.isAssistantBusy && combined.isNotBlank()) {
                input = ""
                SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.TAP)
                viewModel.sendAssistantMessage(
                    userText = combined,
                    onErrorRestore = { failed -> if (input.isBlank()) input = failed },
                )
            } else {
                input = combined
            }
        },
        onNotice = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )

    LaunchedEffect(ttsStatus) {
        ttsStatus?.let {
            snackbarHostState.showSnackbar(it)
            ttsController.clearStatus()
        }
    }

    LaunchedEffect(isSpeaking) {
        if (!isSpeaking) speakingMessageId = null
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.stop() }
    }

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.size - 1)
            val latestAssistant = state.chatMessages.lastOrNull { it.role != "user" && it.content.isNotBlank() }
            if (!baselineInitialized) {
                lastSpokenAssistantId = latestAssistant?.id
                baselineInitialized = true
            } else if (
                latestAssistant != null &&
                latestAssistant.id != lastSpokenAssistantId &&
                state.prefs.ttsEnabled &&
                state.prefs.ttsAutoReadReplies &&
                !state.isAssistantBusy
            ) {
                lastSpokenAssistantId = latestAssistant.id
                speakingMessageId = latestAssistant.id
                ttsController.speak(latestAssistant.content, state.prefs)
            }
        } else {
            baselineInitialized = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("assistant_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = {
                    Column {
                        Text(s.project.assistantTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = state.project?.name ?: CompanionCopy.t(lang, "Projet", "Project", "المشروع"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showContextDialog = true },
                        modifier = Modifier.testTag("assistant_context_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Visibility,
                            contentDescription = CompanionCopy.t(lang, "Voir le contexte envoyé", "View sent context", "عرض السياق المرسل"),
                        )
                    }
                    if (state.chatMessages.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("assistant_clear_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.project.assistantClearChat)
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    state.lastUndoSnapshot?.let { snap ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(snap.label, style = MaterialTheme.typography.labelMedium)
                                TextButton(
                                    onClick = {
                                        SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.UNDO)
                                        viewModel.undoLastAssistantApply()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                CompanionCopy.t(lang, "Modifications annulées.", "Changes undone.", "تم التراجع عن التغييرات.")
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("assistant_undo_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(s.common.undo)
                                }
                            }
                        }
                    }

                    if (isListening) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = partialSpeech.ifBlank { s.voice.listeningStatus },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            placeholder = { Text(s.project.assistantHint) },
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("assistant_input"),
                        )
                        IconButton(
                            onClick = triggerMic,
                            modifier = Modifier.testTag("assistant_mic_button"),
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                                contentDescription = if (isListening) {
                                    CompanionCopy.t(lang, "Arrêter la dictée", "Stop dictation", "إيقاف الإملاء")
                                } else {
                                    s.voice.dictateBtn
                                },
                                tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = {
                                val text = input
                                input = ""
                                SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.TAP)
                                viewModel.sendAssistantMessage(
                                    userText = text,
                                    onErrorRestore = { failed -> if (input.isBlank()) input = failed },
                                )
                            },
                            enabled = input.isNotBlank() && !state.isAssistantBusy,
                            modifier = Modifier.testTag("assistant_send_button"),
                        ) {
                            if (state.isAssistantBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = s.project.assistantSend, tint = MaterialTheme.colorScheme.primary)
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
                .padding(padding)
                .padding(horizontal = 14.dp),
        ) {
            if (!state.isOnline) OfflineBanner(modifier = Modifier.padding(bottom = 8.dp))

            if (state.activeModelCount == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            CompanionCopy.t(
                                lang,
                                "Aucun modèle IA actif. Configurez un fournisseur pour discuter.",
                                "No active AI model. Configure a provider to chat.",
                                "لا يوجد نموذج ذكاء نشط. أعد مزوّداً لبدء المحادثة.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onOpenProviders) {
                            Text(CompanionCopy.t(lang, "Configurer", "Configure", "إعداد"))
                        }
                    }
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    AiStatusChip(
                        isOnline = state.isOnline,
                        activeModelCount = state.activeModelCount,
                        onClick = onOpenProviders,
                    )
                }
                items(AiRoutingMode.entries, key = { it.name }) { mode ->
                    FilterChip(
                        selected = state.prefs.aiRoutingMode == mode,
                        onClick = { viewModel.setAiRoutingMode(mode) },
                        label = { Text(mode.label(lang)) },
                        modifier = Modifier.testTag("assistant_routing_${mode.name.lowercase()}"),
                    )
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    FilledTonalButton(
                        onClick = { showPlanDialog = true },
                        enabled = !state.isAssistantBusy,
                        modifier = Modifier.testTag("plan_with_ai_button"),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(CompanionCopy.t(lang, "Planifier avec l'IA", "Plan with AI", "تخطيط بالذكاء"))
                    }
                }
                items(quickPrompts) { q ->
                    AssistChip(
                        onClick = {
                            if (!state.isAssistantBusy) {
                                SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.TAP)
                                viewModel.sendAssistantMessage(
                                    userText = q,
                                    onErrorRestore = { failed -> if (input.isBlank()) input = failed },
                                )
                            }
                        },
                        label = { Text(q) },
                    )
                }
            }

            if (state.isAssistantBusy) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.assistantStatusLine.ifBlank { s.project.aiStreamGenerating },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = {
                                    SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.UNDO)
                                    viewModel.stopAssistantMessage()
                                },
                                modifier = Modifier.testTag("assistant_stop_button"),
                            ) {
                                Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.common.stop)
                            }
                        }
                    }
                }
            }

            state.assistantFallbackNotice?.let { notice ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = viewModel::dismissFallbackNotice) {
                            Icon(Icons.Outlined.Close, contentDescription = s.common.close, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            state.assistantError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        if (
                            err.contains("Aucun modèle", true) ||
                            err.contains("No active", true) ||
                            err.contains("نموذج", true) ||
                            err.contains("clé API", true) ||
                            err.contains("API key", true) ||
                            err.contains("Mode B", true) ||
                            err.contains("local", true) ||
                            err.contains("hors ligne", true) ||
                            err.contains("offline", true)
                        ) {
                            OutlinedButton(
                                onClick = onOpenProviders,
                                modifier = Modifier.testTag("assistant_open_providers_button"),
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.common.openAiProviders)
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                if (state.chatMessages.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.AutoAwesome,
                            title = CompanionCopy.t(lang, "Assistant du projet", "Project assistant", "مساعد المشروع"),
                            description = CompanionCopy.t(
                                lang,
                                "Il connaît le contenu de vos rubriques et blocs. Demandez-lui de planifier, réorganiser, renommer, fusionner ou changer des statuts — rien n'est appliqué sans votre accord.",
                                "It reads your project sections and blocks. Ask it to plan, reorganize, rename, merge, or update statuses — nothing changes without your approval.",
                                "يقرأ محتوى أقسامك وبطاقاتك. اطلب منه التخطيط أو إعادة التنظيم أو التسمية أو الدمج أو تعديل الحالات — لن يُطبّق شيء دون موافقتك.",
                            ),
                            actionLabel = if (state.activeModelCount == 0) {
                                CompanionCopy.t(lang, "Configurer l'IA", "Configure AI", "إعداد الذكاء")
                            } else {
                                CompanionCopy.t(lang, "Planifier avec l'IA", "Plan with AI", "تخطيط بالذكاء")
                            },
                            onAction = {
                                if (state.activeModelCount == 0) onOpenProviders() else showPlanDialog = true
                            },
                        )
                    }
                } else {
                    items(state.chatMessages, key = { it.id }) { msg ->
                        ChatBubble(
                            msg = msg,
                            json = json,
                            isSpeakingThis = isSpeaking && speakingMessageId == msg.id,
                            onToggleSpeak = { text ->
                                if (isSpeaking && speakingMessageId == msg.id) {
                                    ttsController.stop()
                                    speakingMessageId = null
                                } else {
                                    speakingMessageId = msg.id
                                    ttsController.speak(text, state.prefs)
                                }
                            },
                            onCopy = { text ->
                                ClipboardHelper.copyText(
                                    context,
                                    s.project.assistantTitle,
                                    text,
                                    vibrate = state.prefs.vibrateOnCopy,
                                    playSound = state.prefs.soundFeedbackEnabled,
                                )
                                scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                            },
                            onSaveBlock = { text ->
                                viewModel.createBlockFromAssistant(
                                    CompanionCopy.t(lang, "Réponse Assistant IA", "AI Assistant Reply", "رد المساعد الذكي"),
                                    text,
                                ) { info ->
                                    SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.SUCCESS)
                                    scope.launch { snackbarHostState.showSnackbar(info) }
                                }
                            },
                            onApply = { chosen ->
                                viewModel.applyAssistantProposals(msg.id, chosen) { info ->
                                    SoundFeedbackHelper.play(context, state.prefs.soundFeedbackEnabled, SoundFeedbackHelper.SoundKind.SUCCESS)
                                    scope.launch { snackbarHostState.showSnackbar(info) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showPlanDialog) {
        var sentence by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            title = { Text(CompanionCopy.t(lang, "Planifier avec l'IA", "Plan with AI", "تخطيط بالذكاء")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        CompanionCopy.t(
                            lang,
                            "Décrivez votre projet en une phrase : l'IA proposera des rubriques et premiers blocs à cocher.",
                            "Describe your project in one sentence: AI will propose sections and starter blocks to check.",
                            "صف مشروعك في جملة واحدة: سيقترح الذكاء أقساماً وبطاقات أولى لاختيارها.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = sentence,
                        onValueChange = { sentence = it },
                        label = {
                            Text(CompanionCopy.t(lang, "Votre idée en une phrase", "Your idea in one sentence", "فكرتك في جملة واحدة"))
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val prompt = sentence
                        showPlanDialog = false
                        viewModel.sendAssistantMessage(
                            userText = prompt,
                            isPlanMode = true,
                            onErrorRestore = { failed -> if (input.isBlank()) input = failed },
                        )
                    },
                    enabled = sentence.isNotBlank(),
                    modifier = Modifier.testTag("assistant_plan_confirm_button"),
                ) { Text(CompanionCopy.t(lang, "Proposer", "Propose", "اقتراح")) }
            },
            dismissButton = { TextButton(onClick = { showPlanDialog = false }) { Text(s.common.cancel) } },
        )
    }

    if (showContextDialog) {
        val ctxPreview = state.lastUsedContextPreview
        AlertDialog(
            onDismissRequest = { showContextDialog = false },
            title = {
                Text(CompanionCopy.t(lang, "Contexte envoyé à l'IA", "Context sent to AI", "السياق المرسل إلى الذكاء"))
            },
            text = {
                Text(
                    text = ctxPreview.ifBlank {
                        CompanionCopy.t(
                            lang,
                            "Aucun appel effectué pour l'instant. Lors du prochain message, les rubriques et blocs valides/à vérifier seront transmis.",
                            "No call made yet. On your next message, sections and valid/to-verify blocks will be sent.",
                            "لم يتم إجراء أي طلب بعد. في الرسالة القادمة سيتم إرسال الأقسام والبطاقات الصالحة والتي بحاجة لمراجعة.",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showContextDialog = false }) { Text(s.common.close) }
            },
            dismissButton = if (ctxPreview.isNotBlank()) {
                {
                    TextButton(
                        onClick = {
                            ClipboardHelper.copyText(
                                context,
                                CompanionCopy.t(lang, "Contexte IA", "AI Context", "سياق الذكاء"),
                                ctxPreview,
                                vibrate = state.prefs.vibrateOnCopy,
                                playSound = state.prefs.soundFeedbackEnabled,
                            )
                            scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                        },
                        modifier = Modifier.testTag("assistant_copy_context_button"),
                    ) { Text(s.common.copy) }
                }
            } else null,
        )
    }

    if (showClearConfirm) {
        ConfirmDangerDialog(
            title = s.project.assistantClearChat,
            message = CompanionCopy.t(
                lang,
                "Tous les messages de l'assistant pour ce projet seront supprimés.",
                "All assistant messages for this project will be deleted.",
                "سيتم حذف جميع رسائل المساعد لهذا المشروع.",
            ),
            confirmLabel = s.common.clear,
            onConfirm = {
                showClearConfirm = false
                viewModel.clearChat()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun ChatBubble(
    msg: ChatMessageEntity,
    json: Json,
    isSpeakingThis: Boolean,
    onToggleSpeak: (String) -> Unit,
    onCopy: (String) -> Unit,
    onSaveBlock: (String) -> Unit,
    onApply: (List<AssistantActionProposal>) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val isUser = msg.role == "user"
    val proposals = remember(msg.proposalsJson) {
        if (msg.proposalsJson.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<AssistantActionProposal>>(msg.proposalsJson) }
            .getOrDefault(emptyList())
    }
    val checkedMap = remember(msg.id, proposals) {
        mutableStateMapOf<String, Boolean>().apply {
            proposals.forEach { put(it.id, true) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectionContainer {
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (msg.contextSummary.isNotBlank() || msg.modelUsed.isNotBlank()) {
                    Text(
                        text = listOfNotNull(
                            msg.contextSummary.takeIf { it.isNotBlank() },
                            msg.modelUsed.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!isUser && msg.content.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { onToggleSpeak(msg.content) }) {
                            Icon(
                                if (isSpeakingThis) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (isSpeakingThis) s.common.stop
                                else CompanionCopy.t(lang, "Écouter", "Listen", "استماع")
                            )
                        }
                        TextButton(onClick = { onCopy(msg.content) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.common.copy)
                        }
                        TextButton(onClick = { onSaveBlock(msg.content) }) {
                            Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(CompanionCopy.t(lang, "En bloc", "As block", "كبطاقة"))
                        }
                    }
                }

                if (proposals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (msg.proposalsApplied) {
                                CompanionCopy.t(
                                    lang,
                                    "Actions appliquées (${proposals.size})",
                                    "Actions applied (${proposals.size})",
                                    "تم تطبيق (${proposals.size}) إجراء",
                                )
                            } else {
                                CompanionCopy.t(
                                    lang,
                                    "Actions proposées (${proposals.count { checkedMap[it.id] == true }}/${proposals.size}) :",
                                    "Proposed actions (${proposals.count { checkedMap[it.id] == true }}/${proposals.size}):",
                                    "إجراءات مقترحة (${proposals.count { checkedMap[it.id] == true }}/${proposals.size}):",
                                )
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        if (!msg.proposalsApplied && proposals.size >= 2) {
                            val allChecked = proposals.all { checkedMap[it.id] == true }
                            TextButton(onClick = {
                                val next = !allChecked
                                proposals.forEach { checkedMap[it.id] = next }
                            }) {
                                Text(if (allChecked) s.common.none else s.common.all)
                            }
                        }
                    }
                    proposals.forEach { prop ->
                        val checked = checkedMap[prop.id] ?: true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !msg.proposalsApplied) {
                                    checkedMap[prop.id] = !checked
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (!msg.proposalsApplied) checkedMap[prop.id] = it },
                                enabled = !msg.proposalsApplied,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prop.description.ifBlank { "${prop.action} : ${prop.newName ?: prop.title.orEmpty()}" },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                prop.sectionName?.let {
                                    Text(
                                        "${s.editor.sectionLabel}: $it",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (!msg.proposalsApplied) {
                        Button(
                            onClick = {
                                val chosen = proposals.filter { checkedMap[it.id] == true }
                                onApply(chosen)
                            },
                            enabled = proposals.any { checkedMap[it.id] == true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(s.common.apply)
                        }
                    }
                }
            }
        }
    }
}
