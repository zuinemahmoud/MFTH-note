package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.companion.CompanionCopy
import com.example.data.ai.ActiveStreamHandle
import com.example.data.i18n.L10n
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AppLanguage
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ProgressStatus
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import com.example.data.prefs.UserPrefs
import com.example.ui.components.AiStreamUiState
import com.example.util.TokenEstimator
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BlockEditorUiState(
    val isLoaded: Boolean = false,
    val block: BlockEntity? = null,
    val title: String = "",
    val content: String = "",
    val type: BlockType = BlockType.NOTE,
    val sectionId: String? = null,
    val tagsText: String = "",
    val sections: List<SectionEntity> = emptyList(),
    val versions: List<BlockVersionEntity> = emptyList(),
    val actions: List<AiActionEntity> = emptyList(),
    val isOnline: Boolean = true,
    val activeModelCount: Int = 0,
    val vibrateOnCopy: Boolean = true,
    val soundFeedbackEnabled: Boolean = true,
    val aiRoutingMode: com.example.data.model.AiRoutingMode = com.example.data.model.AiRoutingMode.AUTO_CLOUD_FIRST,
    val prefs: UserPrefs = UserPrefs(),
    val aiStream: AiStreamUiState = AiStreamUiState(),
    val saveIndicator: String = "",
)

class BlockEditorViewModel(
    private val container: AppContainer,
    private val projectId: String,
    private val blockId: String,
) : ViewModel() {
    private val title = MutableStateFlow("")
    private val content = MutableStateFlow("")
    private val type = MutableStateFlow(BlockType.NOTE)
    private val sectionId = MutableStateFlow<String?>(null)
    private val tagsText = MutableStateFlow("")
    private val initialized = MutableStateFlow(false)
    private val saveIndicator = MutableStateFlow("")
    private val aiStream = MutableStateFlow(AiStreamUiState())

    private var autoSaveJob: Job? = null
    private var baselineSnapshotted = false
    private var activeHandle: ActiveStreamHandle? = null
    private var streamJob: Job? = null
    private var lastSystemPrompt = ""
    private var lastUserPrompt = ""
    private var lastSlot = AiActionSlot.DEFAULT

    private val modelCountFlow = combine(
        container.aiSettingsRepository.models,
        container.aiSettingsRepository.providers,
        container.prefs.prefsFlow,
    ) { models, providers, prefs ->
        val enabledIds = providers.filter { it.isEnabled }.map { it.id }.toSet()
        Triple(models.count { it.isEnabled && it.providerId in enabledIds }, prefs, Unit)
    }

    private val aiBundle = combine(
        container.aiSettingsRepository.actions,
        container.networkMonitor.isOnlineFlow,
        aiStream,
        modelCountFlow,
    ) { acts, online, stream, meta ->
        EditorAiBundle(
            actions = acts,
            isOnline = online,
            stream = stream,
            activeModels = meta.first,
            vibrateOnCopy = meta.second.vibrateOnCopy,
            soundFeedbackEnabled = meta.second.soundFeedbackEnabled,
            aiRoutingMode = meta.second.aiRoutingMode,
            prefs = meta.second,
        )
    }

    private data class EditorAiBundle(
        val actions: List<AiActionEntity>,
        val isOnline: Boolean,
        val stream: AiStreamUiState,
        val activeModels: Int,
        val vibrateOnCopy: Boolean,
        val soundFeedbackEnabled: Boolean,
        val aiRoutingMode: com.example.data.model.AiRoutingMode,
        val prefs: UserPrefs,
    )

    init {
        viewModelScope.launch {
            val block = container.plannerRepository.observeBlock(blockId).first()
            if (block != null && !initialized.value) {
                title.value = block.title
                content.value = block.content
                type.value = block.type
                sectionId.value = block.sectionId
                tagsText.value = block.tagsCsv
                initialized.value = true
            }
        }
    }

    val uiState: StateFlow<BlockEditorUiState> = combine(
        container.plannerRepository.observeBlock(blockId),
        container.plannerRepository.observeSections(projectId),
        container.plannerRepository.observeVersions(blockId),
        combine(title, content, type, sectionId, tagsText) { t, c, ty, s, tg -> EditorDraft(t, c, ty, s, tg) },
        combine(initialized, saveIndicator, aiBundle) { init, ind, ai -> Triple(init, ind, ai) },
    ) { block, sections, versions, draft, (isInit, ind, ai) ->
        BlockEditorUiState(
            isLoaded = block != null && isInit,
            block = block,
            title = draft.title,
            content = draft.content,
            type = draft.type,
            sectionId = draft.sectionId,
            tagsText = draft.tagsText,
            sections = sections,
            versions = versions,
            actions = ai.actions,
            isOnline = ai.isOnline,
            activeModelCount = ai.activeModels,
            vibrateOnCopy = ai.vibrateOnCopy,
            soundFeedbackEnabled = ai.soundFeedbackEnabled,
            aiRoutingMode = ai.aiRoutingMode,
            prefs = ai.prefs,
            aiStream = ai.stream,
            saveIndicator = ind,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BlockEditorUiState())

    private data class EditorDraft(
        val title: String,
        val content: String,
        val type: BlockType,
        val sectionId: String?,
        val tagsText: String,
    )

    fun onTitleChange(v: String) { title.value = v; scheduleAutoSave() }
    fun onContentChange(v: String) { content.value = v; scheduleAutoSave() }
    fun onTypeChange(v: BlockType) { type.value = v; scheduleAutoSave() }
    fun onSectionChange(v: String?) { sectionId.value = v; scheduleAutoSave() }
    fun onTagsChange(v: String) { tagsText.value = v; scheduleAutoSave() }

    private fun curLang(): AppLanguage = uiState.value.prefs.appLanguage.resolve()

    private fun scheduleAutoSave() {
        saveIndicator.value = CompanionCopy.t(curLang(), "Modification…", "Editing…", "جارٍ التعديل…")
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(450L)
            persistNow()
        }
    }

    fun persistNow(onComplete: (() -> Unit)? = null) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            if (!initialized.value) {
                onComplete?.invoke()
                return@launch
            }
            val current = container.plannerRepository.observeBlock(blockId).first() ?: run {
                onComplete?.invoke()
                return@launch
            }
            val lang = container.prefs.prefsFlow.first().appLanguage.resolve()
            val resolvedTitle = title.value.trim().ifBlank {
                TokenEstimator.autoTitleFromText(content.value, lang = lang).ifBlank { current.title }
            }
            val shouldSnapshot = !baselineSnapshotted &&
                (current.content != content.value || current.title != resolvedTitle)
            val tagsCsv = tagsText.value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
            withContext(NonCancellable) {
                container.plannerRepository.saveBlockWithVersion(
                    updated = current.copy(
                        title = resolvedTitle,
                        content = content.value,
                        type = type.value,
                        sectionId = sectionId.value ?: current.sectionId,
                        tagsCsv = tagsCsv,
                    ),
                    saveVersionSnapshot = shouldSnapshot,
                    versionReason = CompanionCopy.t(lang, "Édition", "Edit", "تعديل"),
                )
            }
            if (shouldSnapshot) baselineSnapshotted = true
            saveIndicator.value = L10n.strings(lang).editor.saveSuccess
            onComplete?.invoke()
        }
    }

    fun setSendStatus(status: SendStatus, destination: SendDestination = SendDestination.GEMINI_STUDIO) {
        viewModelScope.launch {
            container.plannerRepository.updateStatuses(blockId, sendStatus = status, sendDestination = destination)
        }
    }

    fun setValidity(status: ValidityStatus) {
        viewModelScope.launch { container.plannerRepository.updateStatuses(blockId, validityStatus = status) }
    }

    fun setProgress(status: ProgressStatus) {
        viewModelScope.launch { container.plannerRepository.updateStatuses(blockId, progressStatus = status) }
    }

    fun setAiRoutingMode(mode: com.example.data.model.AiRoutingMode) {
        viewModelScope.launch { container.prefs.setAiRoutingMode(mode) }
    }

    fun restoreVersion(version: BlockVersionEntity) {
        viewModelScope.launch {
            container.plannerRepository.restoreVersion(blockId, version)
            title.value = version.title
            content.value = version.content
            saveIndicator.value = CompanionCopy.t(curLang(), "Version restaurée", "Version restored", "تمت استعادة النسخة")
        }
    }

    fun runAiAction(action: AiActionEntity) {
        val text = content.value
        if (text.isBlank()) return
        lastSystemPrompt = action.instruction
        lastUserPrompt = text
        lastSlot = AiActionSlot.entries.firstOrNull { it.key == action.preferredSlot } ?: AiActionSlot.DEFAULT
        launchAiStream(action.name, text, emptySet())
    }

    fun runCustomAi(instruction: String) {
        val text = content.value
        if (text.isBlank() || instruction.isBlank()) return
        val lang = curLang()
        val langDirective = when (lang) {
            AppLanguage.EN -> "Reply clearly in English."
            AppLanguage.AR -> "أجب بوضوح باللغة العربية."
            else -> "Réponds clairement en français."
        }
        lastSystemPrompt = "${instruction.trim()}\n$langDirective"
        lastUserPrompt = text
        lastSlot = AiActionSlot.DEFAULT
        launchAiStream(CompanionCopy.t(lang, "Instruction rapide", "Quick instruction", "تعليمة سريعة"), text, emptySet())
    }

    private fun launchAiStream(label: String, original: String, skip: Set<String>) {
        activeHandle?.cancel()
        streamJob?.cancel()
        val handle = ActiveStreamHandle()
        activeHandle = handle
        val lang = curLang()
        val throttleMs = if (uiState.value.prefs.batterySaverMode) 110L else 45L
        aiStream.value = AiStreamUiState(
            isVisible = true,
            title = label,
            originalText = original,
            isStreaming = true,
            statusLine = CompanionCopy.t(lang, "Préparation…", "Preparing…", "جارٍ التحضير…"),
            targetBlockIds = listOf(blockId),
        )
        streamJob = viewModelScope.launch {
            val streamBuf = StringBuilder()
            var lastEmitMs = 0L
            val res = container.aiOrchestrator.runWithFallback(
                slot = lastSlot,
                systemPrompt = lastSystemPrompt,
                userPrompt = lastUserPrompt,
                handle = handle,
                skipModelIds = skip,
                onAttemptChanged = { modelLabel, log ->
                    if (activeHandle === handle) {
                        aiStream.update {
                            it.copy(
                                statusLine = CompanionCopy.t(lang, "Appel : $modelLabel…", "Calling: $modelLabel…", "اتصال: $modelLabel…"),
                                attemptLog = log,
                            )
                        }
                    }
                },
                onToken = { chunk ->
                    if (activeHandle !== handle || handle.cancelled) return@runWithFallback
                    streamBuf.append(chunk)
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= throttleMs) {
                        lastEmitMs = now
                        val snap = streamBuf.toString()
                        aiStream.update { it.copy(streamedText = snap) }
                    }
                },
                onResetPartial = {
                    if (activeHandle !== handle) return@runWithFallback
                    streamBuf.clear()
                    lastEmitMs = 0L
                    aiStream.update { it.copy(streamedText = "") }
                },
            )
            if (activeHandle !== handle) return@launch
            val finalStreamed = if (res.text.isNotBlank()) res.text else streamBuf.toString()
            aiStream.update { cur ->
                cur.copy(
                    isStreaming = false,
                    streamedText = finalStreamed.ifBlank { cur.streamedText },
                    modelUsedLabel = res.modelUsedLabel,
                    lastModelEntityId = res.modelEntityId,
                    attemptLog = res.attemptLog,
                    isPartialCut = res.isPartialCut,
                    errorFr = res.errorFr,
                    statusLine = if (res.cancelled) CompanionCopy.t(lang, "Arrêté par l'utilisateur", "Stopped by user", "تم الإيقاف بواسطة المستخدم") else "",
                    fallbackNotice = res.fallbackNotice,
                )
            }
        }
    }

    fun stopAiStream() {
        activeHandle?.cancel()
        streamJob?.cancel()
        streamJob = null
        aiStream.update {
            it.copy(
                isStreaming = false,
                statusLine = CompanionCopy.t(curLang(), "Arrêté", "Stopped", "متوقف"),
            )
        }
    }

    fun retryAiStream(skipLast: Boolean) {
        val cur = aiStream.value
        val skip = if (skipLast && cur.lastModelEntityId.isNotBlank()) setOf(cur.lastModelEntityId) else emptySet()
        launchAiStream(cur.title, cur.originalText, skip)
    }

    fun applyAiReplace(newText: String) {
        val cleaned = newText.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            val lang = container.prefs.prefsFlow.first().appLanguage.resolve()
            val current = container.plannerRepository.observeBlock(blockId).first() ?: return@launch
            container.plannerRepository.saveBlockWithVersion(
                updated = current.copy(content = cleaned),
                saveVersionSnapshot = true,
                versionReason = "${CompanionCopy.t(lang, "Avant IA", "Before AI", "قبل الذكاء")} : ${aiStream.value.title}",
            )
            content.value = cleaned
            saveIndicator.value = CompanionCopy.t(
                lang,
                "Remplacé (ancienne version conservée)",
                "Replaced (previous version kept)",
                "تم الاستبدال (تم حفظ النسخة السابقة)",
            )
            dismissAiStream()
        }
    }

    fun applyAiSaveAsNew(newText: String, onDone: (String) -> Unit) {
        val cleaned = newText.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            val lang = container.prefs.prefsFlow.first().appLanguage.resolve()
            container.plannerRepository.createBlock(
                projectId = projectId,
                sectionId = sectionId.value,
                title = "${aiStream.value.title} — ${title.value}".take(60),
                content = cleaned,
                type = BlockType.AI_RESPONSE,
                tags = listOf(CompanionCopy.t(lang, "ia", "ai", "ذكاء")),
                isCollapsed = false,
            )
            dismissAiStream()
            onDone(CompanionCopy.t(lang, "Nouveau bloc créé.", "New block created.", "تم إنشاء بطاقة جديدة."))
        }
    }

    fun dismissAiStream() {
        activeHandle?.cancel()
        streamJob?.cancel()
        streamJob = null
        aiStream.value = AiStreamUiState()
    }

    fun deleteBlock(onDeleted: () -> Unit) {
        viewModelScope.launch {
            container.plannerRepository.softDeleteBlocks(setOf(blockId))
            onDeleted()
        }
    }

    override fun onCleared() {
        autoSaveJob?.cancel()
        activeHandle?.cancel()
        streamJob?.cancel()
        super.onCleared()
    }
}
