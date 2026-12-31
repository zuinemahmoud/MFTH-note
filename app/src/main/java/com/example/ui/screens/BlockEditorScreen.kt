package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MfthApplication
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.SeedDataLocalized.localizedInstruction
import com.example.data.i18n.SeedDataLocalized.localizedName
import com.example.data.i18n.label
import com.example.data.model.AiRoutingMode
import com.example.data.model.BlockType
import com.example.data.model.ProgressStatus
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import com.example.ui.components.AiStreamBottomSheet
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.ModifiedSinceSentBadge
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ProgressStatusPill
import com.example.ui.components.SendStatusPill
import com.example.ui.components.ValidityStatusPill
import com.example.ui.components.rememberVoiceMicTrigger
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.BlockEditorViewModel
import com.example.util.ClipboardHelper
import com.example.util.DateFormatHelper
import com.example.util.SpeechTextUtils
import com.example.util.TokenEstimator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockEditorScreen(
    viewModel: BlockEditorViewModel,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showHistory by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }

    val container = remember(context) { (context.applicationContext as MfthApplication).container }
    val ttsController = container.ttsController
    val sttController = container.sttController
    val isSpeaking by ttsController.isSpeaking.collectAsStateWithLifecycle()
    val ttsStatus by ttsController.statusMessage.collectAsStateWithLifecycle()
    val isListening by sttController.isListening.collectAsStateWithLifecycle()
    val partialSpeech by sttController.partialText.collectAsStateWithLifecycle()

    val triggerMic = rememberVoiceMicTrigger(
        sttController = sttController,
        prefs = state.prefs,
        onResult = { spoken ->
            val updated = SpeechTextUtils.combineDictation(
                existing = state.content,
                spoken = spoken,
                append = state.prefs.sttAppendMode,
            )
            viewModel.onContentChange(updated)
        },
        onNotice = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )

    LaunchedEffect(ttsStatus) {
        ttsStatus?.let {
            snackbarHostState.showSnackbar(it)
            ttsController.clearStatus()
        }
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.stop() }
    }

    // Sauvegarde automatique garantie en arrière-plan ou rotation
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.persistNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sauvegarde automatique garantie même via le geste Retour système
    BackHandler {
        viewModel.persistNow { onBack() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.persistNow { onBack() } },
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.common.back)
                    }
                },
                title = {
                    Column {
                        Text(s.editor.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = state.saveIndicator,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAiSheet = true },
                        modifier = Modifier.testTag("editor_ai_button"),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = s.editor.aiToolsTitle, tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = {
                        ClipboardHelper.copyText(
                            context = context,
                            label = state.title,
                            text = state.content,
                            vibrate = state.vibrateOnCopy,
                            playSound = state.soundFeedbackEnabled,
                        )
                        scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = s.common.copy)
                    }
                    IconButton(onClick = { showHistory = true }, modifier = Modifier.testTag("editor_history_button")) {
                        Icon(Icons.Outlined.History, contentDescription = "${s.editor.versionsTitle} (${state.versions.size})")
                    }
                    IconButton(onClick = { viewModel.persistNow() }) {
                        Icon(Icons.Outlined.Save, contentDescription = s.common.save)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = TokenEstimator.formatStats(state.content, lang),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CompanionCopy.t(
                            lang,
                            "${state.versions.size} version(s)",
                            "${state.versions.size} version(s)",
                            "${state.versions.size} نسخة",
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.block?.let { block ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SendStatusPill(
                        status = block.sendStatus,
                        destination = block.sentDestination,
                        sentAt = block.sentAt,
                        compact = false,
                        onClick = {
                            viewModel.setSendStatus(
                                if (block.sendStatus == SendStatus.SENT) SendStatus.NOT_SENT else SendStatus.SENT
                            )
                        },
                    )
                    ValidityStatusPill(
                        status = block.validityStatus,
                        onClick = {
                            val next = when (block.validityStatus) {
                                ValidityStatus.TO_VERIFY -> ValidityStatus.VALID
                                ValidityStatus.VALID -> ValidityStatus.INVALID
                                ValidityStatus.INVALID -> ValidityStatus.TO_VERIFY
                            }
                            viewModel.setValidity(next)
                        },
                    )
                    ProgressStatusPill(
                        status = block.progressStatus,
                        onClick = {
                            val next = when (block.progressStatus) {
                                ProgressStatus.TODO -> ProgressStatus.IN_PROGRESS
                                ProgressStatus.IN_PROGRESS -> ProgressStatus.DONE
                                ProgressStatus.DONE -> ProgressStatus.TODO
                            }
                            viewModel.setProgress(next)
                        },
                    )
                    if (block.isModifiedSinceSent) ModifiedSinceSentBadge()
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text(s.editor.blockTitleHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input"),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = isListening,
                    onClick = triggerMic,
                    leadingIcon = {
                        Icon(
                            if (isListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = {
                        Text(
                            if (isListening) CompanionCopy.t(lang, "Arrêter la dictée", "Stop dictation", "إيقاف الإملاء")
                            else s.voice.dictateBtn
                        )
                    },
                    modifier = Modifier.testTag("editor_mic_button"),
                )
                FilterChip(
                    selected = isSpeaking,
                    onClick = {
                        if (isSpeaking) {
                            ttsController.stop()
                        } else {
                            val toRead = buildString {
                                if (state.title.isNotBlank()) append(state.title).append(". ")
                                append(state.content)
                            }
                            ttsController.speak(toRead, state.prefs)
                        }
                    },
                    leadingIcon = {
                        Icon(
                            if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = {
                        Text(if (isSpeaking) s.voice.stopReadingBtn else s.editor.readBlockAloud)
                    },
                    modifier = Modifier.testTag("editor_tts_button"),
                )
                AssistChip(
                    onClick = {
                        val cleaned = ClipboardHelper.cleanClipText(state.content)
                        if (cleaned == state.content) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    CompanionCopy.t(lang, "Mise en forme déjà propre.", "Formatting already clean.", "التنسيق نظيف بالفعل.")
                                )
                            }
                        } else {
                            viewModel.onContentChange(cleaned)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    CompanionCopy.t(lang, "Espaces et retours nettoyés.", "Whitespace and line breaks cleaned.", "تم تنظيف المسافات والأسطر.")
                                )
                            }
                        }
                    },
                    enabled = state.content.isNotBlank(),
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(CompanionCopy.t(lang, "Nettoyer", "Clean", "تنظيف")) },
                    modifier = Modifier.testTag("editor_clean_button"),
                )
            }
            if (isListening && partialSpeech.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = partialSpeech,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            OutlinedTextField(
                value = state.content,
                onValueChange = viewModel::onContentChange,
                label = { Text(s.editor.blockContentHint) },
                minLines = 10,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = if (state.type == BlockType.CODE) MonoFontFamily
                    else MaterialTheme.typography.bodyLarge.fontFamily,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_content_input"),
            )

            OutlinedTextField(
                value = state.tagsText,
                onValueChange = viewModel::onTagsChange,
                label = { Text(s.editor.addTagHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(s.editor.blockTypeLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BlockType.entries.forEach { t ->
                    FilterChip(
                        selected = state.type == t,
                        onClick = { viewModel.onTypeChange(t) },
                        label = { Text(t.label(lang)) },
                    )
                }
            }

            Text(s.editor.sectionLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.sections.forEach { sec ->
                    FilterChip(
                        selected = state.sectionId == sec.id,
                        onClick = { viewModel.onSectionChange(sec.id) },
                        label = { Text(sec.name) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAiSheet) {
        var customInstruction by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showAiSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(s.editor.aiToolsTitle, style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.aiRoutingMode == AiRoutingMode.AUTO_CLOUD_FIRST,
                        onClick = { viewModel.setAiRoutingMode(AiRoutingMode.AUTO_CLOUD_FIRST) },
                        label = { Text(AiRoutingMode.AUTO_CLOUD_FIRST.label(lang)) },
                    )
                    FilterChip(
                        selected = state.aiRoutingMode == AiRoutingMode.CLOUD_ONLY,
                        onClick = { viewModel.setAiRoutingMode(AiRoutingMode.CLOUD_ONLY) },
                        label = { Text(AiRoutingMode.CLOUD_ONLY.label(lang)) },
                    )
                    FilterChip(
                        selected = state.aiRoutingMode == AiRoutingMode.LOCAL_ONLY ||
                            state.aiRoutingMode == AiRoutingMode.LOCAL_FIRST,
                        onClick = { viewModel.setAiRoutingMode(AiRoutingMode.LOCAL_FIRST) },
                        label = { Text(AiRoutingMode.LOCAL_FIRST.label(lang)) },
                    )
                }
                if (!state.isOnline) OfflineBanner(modifier = Modifier.padding(vertical = 4.dp))
                if (state.activeModelCount == 0) {
                    androidx.compose.material3.OutlinedButton(onClick = { showAiSheet = false; onOpenProviders() }) {
                        Text(s.common.openAiProviders)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customInstruction,
                        onValueChange = { customInstruction = it },
                        placeholder = { Text(s.editor.customInstructionHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val instr = customInstruction.trim()
                            showAiSheet = false
                            viewModel.runCustomAi(instr)
                        },
                        enabled = customInstruction.isNotBlank() && state.content.isNotBlank(),
                    ) { Text(s.editor.runActionBtn) }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                state.actions.forEach { act ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAiSheet = false
                                viewModel.runAiAction(act)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(act.localizedName(lang), style = MaterialTheme.typography.titleSmall)
                                Text(act.localizedInstruction(lang), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistory) {
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(s.editor.versionsTitle, style = MaterialTheme.typography.titleLarge)
                if (state.versions.isEmpty()) {
                    Text(
                        s.editor.noVersions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.versions.forEach { ver ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.restoreVersion(ver)
                                    showHistory = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            CompanionCopy.t(lang, "Version restaurée.", "Version restored.", "تمت استعادة النسخة.")
                                        )
                                    }
                                },
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${ver.reason} · ${DateFormatHelper.formatShort(ver.createdAt, lang)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(s.editor.restoreVersion, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Text(ver.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(ver.content, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = CompanionCopy.t(lang, "Déplacer vers la corbeille ?", "Move to trash?", "نقل إلى المهملات؟"),
            message = CompanionCopy.t(
                lang,
                "Ce bloc sera récupérable dans la corbeille.",
                "This block can be recovered from Trash.",
                "يمكن استعادة هذه البطاقة من سلة المهملات.",
            ),
            confirmLabel = s.providers.trashTitle,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteBlock { onBack() }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    AiStreamBottomSheet(
        state = state.aiStream,
        onStop = viewModel::stopAiStream,
        onReplace = { edited ->
            viewModel.applyAiReplace(edited)
            scope.launch {
                snackbarHostState.showSnackbar(
                    CompanionCopy.t(
                        lang,
                        "Texte remplacé (ancienne version conservée).",
                        "Text replaced (previous version kept).",
                        "تم استبدال النص (مع الاحتفاظ بالنسخة السابقة).",
                    )
                )
            }
        },
        onSaveAsNew = { edited ->
            viewModel.applyAiSaveAsNew(edited) { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        },
        onCopy = { edited ->
            ClipboardHelper.copyText(
                context = context,
                label = state.aiStream.title,
                text = edited,
                vibrate = state.vibrateOnCopy,
                playSound = state.soundFeedbackEnabled,
            )
            scope.launch { snackbarHostState.showSnackbar(s.common.copiedToast) }
        },
        onShare = { edited ->
            if (!ClipboardHelper.shareText(context, state.aiStream.title, edited)) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        CompanionCopy.t(lang, "Aucune application de partage trouvée.", "No sharing app found.", "لم يتم العثور على تطبيق للمشاركة.")
                    )
                }
            }
        },
        onRetryNext = { viewModel.retryAiStream(skipLast = true) },
        onRetrySame = { viewModel.retryAiStream(skipLast = false) },
        onOpenProviders = onOpenProviders,
        ttsPrefs = state.prefs,
        onDismiss = viewModel::dismissAiStream,
    )
}
