package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.companion.CompanionCopy
import com.example.data.ai.ActiveStreamHandle
import com.example.data.ai.AiContextBudgeter
import com.example.data.ai.AiPrompts
import com.example.data.ai.ContradictionItem
import com.example.data.i18n.guidance
import com.example.data.i18n.label
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AppLanguage
import com.example.data.model.AssistantActionProposal
import com.example.data.model.BlockEntity
import com.example.data.model.BlockFilter
import com.example.data.model.BlockType
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatTurn
import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.ProgressStatus
import com.example.data.model.ProjectEntity
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.SplitBlockProposal
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.model.UndoSnapshot
import com.example.data.model.ValidityStatus
import com.example.data.prefs.UserPrefs
import com.example.ui.components.AiStreamUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class ProjectUiState(
    val project: ProjectEntity? = null,
    val sections: List<SectionEntity> = emptyList(),
    val allBlocksUnfiltered: List<BlockEntity> = emptyList(),
    val blocks: List<BlockEntity> = emptyList(),
    val allTags: List<String> = emptyList(),
    val actions: List<AiActionEntity> = emptyList(),
    val searchQuery: String = "",
    val filter: BlockFilter = BlockFilter(),
    val selectedBlockIds: Set<String> = emptySet(),
    val isOnline: Boolean = true,
    val activeModelCount: Int = 0,
    val prefs: UserPrefs = UserPrefs(),
    val autoMarkSentOnCopy: Boolean = false,
    val aiStream: AiStreamUiState = AiStreamUiState(),
    val isSplitting: Boolean = false,
    val splitProposals: List<SplitBlockProposal> = emptyList(),
    val splitError: String? = null,
    val isCheckingContradictions: Boolean = false,
    val contradictions: List<ContradictionItem> = emptyList(),
    val contradictionError: String? = null,
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val isAssistantBusy: Boolean = false,
    val assistantError: String? = null,
    val assistantStatusLine: String = "",
    val assistantFallbackNotice: String? = null,
    val lastUndoSnapshot: UndoSnapshot? = null,
    val lastUsedContextPreview: String = "",
)

class ProjectViewModel(
    private val container: AppContainer,
    private val projectId: String,
) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(BlockFilter())
    private val selectedBlockIds = MutableStateFlow<Set<String>>(emptySet())
    private val aiStream = MutableStateFlow(AiStreamUiState())
    private val splitState = MutableStateFlow(Triple(false, emptyList<SplitBlockProposal>(), null as String?))
    private val contradictionState = MutableStateFlow(Triple(false, emptyList<ContradictionItem>(), null as String?))
    private val assistantBusy = MutableStateFlow(false)
    private val assistantError = MutableStateFlow<String?>(null)
    private val assistantStatusLine = MutableStateFlow("")
    private val assistantFallbackNotice = MutableStateFlow<String?>(null)
    private val lastUndoSnapshot = MutableStateFlow<UndoSnapshot?>(null)
    private val lastUsedContextPreview = MutableStateFlow("")

    private var activeHandle: ActiveStreamHandle? = null
    private var streamJob: Job? = null
    private var assistantHandle: ActiveStreamHandle? = null
    private var assistantJob: Job? = null
    private var lastAiSystemPrompt: String = ""
    private var lastAiUserPrompt: String = ""
    private var lastAiSlot: AiActionSlot = AiActionSlot.DEFAULT
    private var lastAiSourceTextForChunk: String? = null
    private var lastAiExtraGuidance: String = ""
    private var lastAiUsedIds: List<String> = emptyList()

    private val baseData = combine(
        container.plannerRepository.observeProject(projectId),
        container.plannerRepository.observeSections(projectId),
        container.plannerRepository.observeBlocks(projectId),
        container.aiSettingsRepository.actions,
        container.prefs.prefsFlow,
    ) { project, sections, blocks, actions, prefs ->
        BaseBundle(project, sections, blocks, actions, prefs)
    }

    private data class BaseBundle(
        val project: ProjectEntity?,
        val sections: List<SectionEntity>,
        val blocks: List<BlockEntity>,
        val actions: List<AiActionEntity>,
        val prefs: UserPrefs,
    )

    private val liveStatusFlow = combine(
        container.networkMonitor.isOnlineFlow,
        container.aiSettingsRepository.models,
        container.aiSettingsRepository.providers,
    ) { online, models, providers ->
        val enabledIds = providers.filter { it.isEnabled }.map { it.id }.toSet()
        online to models.count { it.isEnabled && it.providerId in enabledIds }
    }

    private val filterState = combine(searchQuery, filter, selectedBlockIds, liveStatusFlow) { q, f, s, live ->
        FilterBundle(q, f, s, live.first, live.second)
    }

    private data class FilterBundle(
        val q: String,
        val f: BlockFilter,
        val sel: Set<String>,
        val online: Boolean,
        val activeModels: Int,
    )

    private val assistantStatusBundle = combine(
        assistantBusy,
        assistantError,
        assistantStatusLine,
        assistantFallbackNotice,
    ) { busy, err, status, notice -> AssistantLiveStatus(busy, err, status, notice) }

    private data class AssistantLiveStatus(
        val busy: Boolean,
        val error: String?,
        val statusLine: String,
        val fallbackNotice: String?,
    )

    private val extraAiState = combine(
        aiStream,
        splitState,
        contradictionState,
        container.aiSettingsRepository.observeChat(projectId),
        combine(assistantStatusBundle, lastUndoSnapshot, lastUsedContextPreview) { st, u, c ->
            AssistantMeta(st.busy, st.error, st.statusLine, st.fallbackNotice, u, c)
        },
    ) { stream, split, contra, chats, meta ->
        AiBundle(stream, split, contra, chats, meta)
    }

    private data class AssistantMeta(
        val busy: Boolean,
        val error: String?,
        val statusLine: String,
        val fallbackNotice: String?,
        val undo: UndoSnapshot?,
        val contextPreview: String,
    )

    private data class AiBundle(
        val stream: AiStreamUiState,
        val split: Triple<Boolean, List<SplitBlockProposal>, String?>,
        val contra: Triple<Boolean, List<ContradictionItem>, String?>,
        val chats: List<ChatMessageEntity>,
        val meta: AssistantMeta,
    )

    private data class FilteredProjectSnapshot(
        val base: BaseBundle,
        val fb: FilterBundle,
        val filteredBlocks: List<BlockEntity>,
        val allTags: List<String>,
        val validSelection: Set<String>,
    )

    private val filteredProjectFlow = combine(baseData, filterState) { base, fb ->
        val trimmed = fb.q.trim().lowercase()
        val filteredBlocks = base.blocks.filter { b ->
            val matchQuery = trimmed.isEmpty() ||
                b.title.lowercase().contains(trimmed) ||
                b.content.lowercase().contains(trimmed) ||
                b.tagsCsv.lowercase().contains(trimmed)
            val matchSend = fb.f.sendStatuses.isEmpty() || b.sendStatus in fb.f.sendStatuses
            val matchValid = fb.f.validityStatuses.isEmpty() || b.validityStatus in fb.f.validityStatuses
            val matchProg = fb.f.progressStatuses.isEmpty() || b.progressStatus in fb.f.progressStatuses
            val matchType = fb.f.types.isEmpty() || b.type in fb.f.types
            val matchTags = fb.f.tags.isEmpty() || b.tags.any { it in fb.f.tags }
            val matchMod = !fb.f.onlyModifiedSinceSent || b.isModifiedSinceSent
            matchQuery && matchSend && matchValid && matchProg && matchType && matchTags && matchMod
        }
        val allTags = base.blocks.flatMap { it.tags }.distinct().sorted()
        val validIds = base.blocks.mapTo(HashSet(base.blocks.size)) { it.id }
        FilteredProjectSnapshot(
            base = base,
            fb = fb,
            filteredBlocks = filteredBlocks,
            allTags = allTags,
            validSelection = fb.sel.intersect(validIds),
        )
    }.flowOn(Dispatchers.Default).distinctUntilChanged()

    val uiState: StateFlow<ProjectUiState> = combine(filteredProjectFlow, extraAiState) { snap, ai ->
        ProjectUiState(
            project = snap.base.project,
            sections = snap.base.sections,
            allBlocksUnfiltered = snap.base.blocks,
            blocks = snap.filteredBlocks,
            allTags = snap.allTags,
            actions = snap.base.actions,
            searchQuery = snap.fb.q,
            filter = snap.fb.f,
            selectedBlockIds = snap.validSelection,
            isOnline = snap.fb.online,
            activeModelCount = snap.fb.activeModels,
            prefs = snap.base.prefs,
            autoMarkSentOnCopy = snap.base.prefs.autoMarkSentOnCopy,
            aiStream = ai.stream,
            isSplitting = ai.split.first,
            splitProposals = ai.split.second,
            splitError = ai.split.third,
            isCheckingContradictions = ai.contra.first,
            contradictions = ai.contra.second,
            contradictionError = ai.contra.third,
            chatMessages = ai.chats,
            isAssistantBusy = ai.meta.busy,
            assistantError = ai.meta.error,
            assistantStatusLine = ai.meta.statusLine,
            assistantFallbackNotice = ai.meta.fallbackNotice,
            lastUndoSnapshot = ai.meta.undo,
            lastUsedContextPreview = ai.meta.contextPreview,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProjectUiState())

    init {
        viewModelScope.launch { container.prefs.setLastProjectId(projectId) }
    }

    fun onSearchChange(q: String) { searchQuery.value = q }
    fun updateFilter(newFilter: BlockFilter) { filter.value = newFilter }
    fun clearFilters() { filter.value = BlockFilter() }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { container.prefs.setThemeMode(mode) } }
    fun setThemePalette(palette: ThemePalette) { viewModelScope.launch { container.prefs.setThemePalette(palette) } }
    fun setAppLanguage(language: AppLanguage) { viewModelScope.launch { container.prefs.setAppLanguage(language) } }
    fun setAiRoutingMode(mode: com.example.data.model.AiRoutingMode) {
        viewModelScope.launch { container.prefs.setAiRoutingMode(mode) }
    }

    fun toggleSelection(blockId: String) {
        selectedBlockIds.update { cur -> if (blockId in cur) cur - blockId else cur + blockId }
    }

    fun clearSelection() { selectedBlockIds.value = emptySet() }

    fun selectAllVisible() {
        selectedBlockIds.value = uiState.value.blocks.map { it.id }.toSet()
    }

    fun toggleSectionCollapsed(section: SectionEntity) {
        viewModelScope.launch {
            container.plannerRepository.updateSection(section.copy(isCollapsed = !section.isCollapsed))
        }
    }

    fun createSection(name: String, colorHex: Long) {
        viewModelScope.launch { container.plannerRepository.createSection(projectId, name, colorHex) }
    }

    fun renameSection(section: SectionEntity, newName: String, colorHex: Long) {
        viewModelScope.launch {
            container.plannerRepository.updateSection(section.copy(name = newName.trim().ifBlank { section.name }, colorHex = colorHex))
        }
    }

    fun deleteSection(sectionId: String) {
        viewModelScope.launch { container.plannerRepository.deleteSectionMoveBlocksToInbox(sectionId) }
    }

    fun updateProject(name: String, objective: String, iconKey: String, colorHex: Long) {
        val current = uiState.value.project ?: return
        viewModelScope.launch {
            container.plannerRepository.updateProject(
                current.copy(
                    name = name.trim().ifBlank { current.name },
                    objective = objective.trim(),
                    iconKey = iconKey,
                    colorHex = colorHex,
                )
            )
        }
    }

    fun saveAsTemplate(templateName: String, description: String) {
        viewModelScope.launch {
            container.plannerRepository.saveProjectAsTemplate(projectId, templateName, description)
        }
    }

    fun setAllCollapsed(collapsed: Boolean) {
        viewModelScope.launch { container.plannerRepository.setAllCollapsed(projectId, collapsed) }
    }

    fun toggleBlockCollapsed(block: BlockEntity) {
        viewModelScope.launch { container.plannerRepository.toggleCollapsed(block) }
    }

    fun toggleBlockPinned(block: BlockEntity) {
        viewModelScope.launch { container.plannerRepository.togglePinned(block) }
    }

    fun createBlock(
        sectionId: String?,
        title: String,
        content: String,
        type: BlockType,
        tags: List<String>,
        onCreated: (BlockEntity) -> Unit = {},
    ) {
        viewModelScope.launch {
            val block = container.plannerRepository.createBlock(
                projectId = projectId,
                sectionId = sectionId,
                title = title,
                content = content,
                type = type,
                tags = tags,
                isCollapsed = false,
            )
            onCreated(block)
        }
    }

    fun checkDuplicate(content: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(container.plannerRepository.checkDuplicateContent(projectId, content))
        }
    }

    fun markSent(block: BlockEntity, sent: Boolean, destination: SendDestination = SendDestination.GEMINI_STUDIO) {
        viewModelScope.launch {
            container.plannerRepository.updateStatuses(
                blockId = block.id,
                sendStatus = if (sent) SendStatus.SENT else SendStatus.NOT_SENT,
                sendDestination = destination,
            )
        }
    }

    fun cycleValidity(block: BlockEntity) {
        viewModelScope.launch { container.plannerRepository.cycleValidity(block) }
    }

    fun cycleProgress(block: BlockEntity) {
        viewModelScope.launch { container.plannerRepository.cycleProgress(block) }
    }

    fun duplicateBlock(block: BlockEntity) {
        viewModelScope.launch { container.plannerRepository.duplicateBlock(block) }
    }

    fun moveBlock(blockId: String, targetSectionId: String) {
        viewModelScope.launch { container.plannerRepository.moveBlocksToSection(setOf(blockId), targetSectionId) }
    }

    fun moveSelectedToSection(targetSectionId: String) {
        val ids = selectedBlockIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.plannerRepository.moveBlocksToSection(ids, targetSectionId)
            clearSelection()
        }
    }

    fun bulkUpdateStatus(
        send: SendStatus? = null,
        validity: ValidityStatus? = null,
        progress: ProgressStatus? = null,
    ) {
        val ids = selectedBlockIds.value
        viewModelScope.launch {
            ids.forEach { id ->
                container.plannerRepository.updateStatuses(
                    blockId = id,
                    sendStatus = send,
                    validityStatus = validity,
                    progressStatus = progress,
                )
            }
            clearSelection()
        }
    }

    fun mergeSelected() {
        val blocks = uiState.value.blocks.filter { it.id in selectedBlockIds.value }
        if (blocks.size < 2) return
        viewModelScope.launch {
            container.plannerRepository.mergeBlocks(blocks)
            clearSelection()
        }
    }

    fun deleteBlocks(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.plannerRepository.softDeleteBlocks(ids)
            selectedBlockIds.update { it - ids }
        }
    }

    fun restoreDeletedBlocks(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { container.plannerRepository.restoreFromTrash(it) }
        }
    }

    fun moveBlockRelative(block: BlockEntity, direction: Int) {
        viewModelScope.launch { container.plannerRepository.moveBlockRelative(block, direction) }
    }

    fun formatBlocksForCopy(blocks: List<BlockEntity>): String =
        container.plannerRepository.formatBlocksForCopy(blocks)

    fun formatSectionForCopy(sectionId: String): String {
        val list = uiState.value.blocks.filter { it.sectionId == sectionId }
        return formatBlocksForCopy(list)
    }

    fun formatProjectForCopy(): String {
        val state = uiState.value
        return AiPrompts.formatBlocksForContext(
            state.sections,
            state.allBlocksUnfiltered,
            includeIds = false,
            lang = state.prefs.appLanguage,
        )
    }

    suspend fun exportProjectJson(): String = container.backupRepository.exportProjectJson(projectId)
    suspend fun exportProjectMarkdown(): String = container.backupRepository.exportProjectMarkdown(projectId)

    // --- Actions IA sur 1 bloc ou sélection ---
    fun runAiAction(action: AiActionEntity, blocks: List<BlockEntity>) {
        if (blocks.isEmpty()) return
        val combinedText = if (blocks.size == 1) blocks.first().content
        else formatBlocksForCopy(blocks)
        val slot = AiActionSlot.entries.firstOrNull { it.key == action.preferredSlot } ?: AiActionSlot.DEFAULT

        lastAiSystemPrompt = action.instruction
        lastAiUserPrompt = combinedText
        lastAiSlot = slot
        lastAiSourceTextForChunk = null
        lastAiUsedIds = blocks.map { it.id }

        startAiStream(
            title = action.name,
            originalText = combinedText,
            targetBlockIds = blocks.map { it.id },
            isFinalPrompt = false,
            isUpdateMode = false,
            finalLengthLabel = "",
            skipModelIds = emptySet(),
        )
    }

    fun runCustomAiInstruction(instruction: String, blocks: List<BlockEntity>) {
        if (blocks.isEmpty() || instruction.isBlank()) return
        val lang = uiState.value.prefs.appLanguage
        val combinedText = if (blocks.size == 1) blocks.first().content else formatBlocksForCopy(blocks)
        lastAiSystemPrompt = "${instruction.trim()}\n" + CompanionCopy.t(
            lang,
            "Réponds clairement en français.",
            "Reply clearly in English.",
            "أجب بوضوح باللغة العربية.",
        )
        lastAiUserPrompt = combinedText
        lastAiSlot = AiActionSlot.DEFAULT
        lastAiSourceTextForChunk = null
        lastAiUsedIds = blocks.map { it.id }
        startAiStream(
            title = CompanionCopy.t(lang, "Instruction rapide", "Quick instruction", "تعليمة سريعة"),
            originalText = combinedText,
            targetBlockIds = blocks.map { it.id },
            isFinalPrompt = false,
            isUpdateMode = false,
            finalLengthLabel = "",
            skipModelIds = emptySet(),
        )
    }

    private fun startAiStream(
        title: String,
        originalText: String,
        targetBlockIds: List<String>,
        isFinalPrompt: Boolean,
        isUpdateMode: Boolean,
        finalLengthLabel: String,
        skipModelIds: Set<String>,
    ) {
        activeHandle?.cancel()
        streamJob?.cancel()
        val handle = ActiveStreamHandle()
        activeHandle = handle
        val prefsSnapshot = uiState.value.prefs
        val lang = prefsSnapshot.appLanguage
        val throttleMs = if (prefsSnapshot.batterySaverMode) 110L else 45L

        aiStream.value = AiStreamUiState(
            isVisible = true,
            title = title,
            originalText = originalText,
            streamedText = "",
            statusLine = CompanionCopy.t(lang, "Préparation de la requête…", "Preparing request…", "جارٍ تحضير الطلب…"),
            isStreaming = true,
            targetBlockIds = targetBlockIds,
            isFinalPrompt = isFinalPrompt,
            isUpdateMode = isUpdateMode,
            finalPromptLengthLabel = finalLengthLabel,
        )

        streamJob = viewModelScope.launch {
            val streamBuf = StringBuilder()
            var lastEmitMs = 0L
            fun emitToken(chunk: String) {
                if (activeHandle !== handle || handle.cancelled) return
                streamBuf.append(chunk)
                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= throttleMs) {
                    lastEmitMs = now
                    val snap = streamBuf.toString()
                    aiStream.update { it.copy(streamedText = snap) }
                }
            }
            fun resetBuf() {
                if (activeHandle !== handle) return
                streamBuf.clear()
                lastEmitMs = 0L
                aiStream.update { it.copy(streamedText = "") }
            }

            val res = if (isFinalPrompt && lastAiSourceTextForChunk != null && skipModelIds.isEmpty()) {
                container.aiOrchestrator.generateFinalPromptChunked(
                    systemPrompt = lastAiSystemPrompt,
                    sourceText = lastAiSourceTextForChunk!!,
                    extraGuidance = lastAiExtraGuidance,
                    handle = handle,
                    onStatus = { status ->
                        if (activeHandle === handle) aiStream.update { it.copy(statusLine = status) }
                    },
                    onAttemptChanged = { modelLabel, log ->
                        if (activeHandle === handle) {
                            val callText = CompanionCopy.t(lang, "Appel : $modelLabel…", "Calling: $modelLabel…", "اتصال: $modelLabel…")
                            aiStream.update { it.copy(statusLine = callText, attemptLog = log) }
                        }
                    },
                    onToken = ::emitToken,
                    onResetPartial = ::resetBuf,
                )
            } else {
                container.aiOrchestrator.runWithFallback(
                    slot = lastAiSlot,
                    systemPrompt = lastAiSystemPrompt,
                    userPrompt = lastAiUserPrompt,
                    maxTokens = if (isFinalPrompt) 8192 else 4096,
                    skipModelIds = skipModelIds,
                    handle = handle,
                    onAttemptChanged = { modelLabel, log ->
                        if (activeHandle === handle) {
                            val callText = CompanionCopy.t(lang, "Appel : $modelLabel…", "Calling: $modelLabel…", "اتصال: $modelLabel…")
                            aiStream.update { it.copy(statusLine = callText, attemptLog = log) }
                        }
                    },
                    onToken = ::emitToken,
                    onResetPartial = ::resetBuf,
                )
            }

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
        val lang = uiState.value.prefs.appLanguage
        activeHandle?.cancel()
        streamJob?.cancel()
        streamJob = null
        aiStream.update {
            it.copy(
                isStreaming = false,
                statusLine = CompanionCopy.t(lang, "Arrêté", "Stopped", "تم الإيقاف"),
            )
        }
    }

    fun retryAiStream(skipLastModel: Boolean) {
        val cur = aiStream.value
        val skip = if (skipLastModel && cur.lastModelEntityId.isNotBlank()) setOf(cur.lastModelEntityId) else emptySet()
        startAiStream(
            title = cur.title,
            originalText = cur.originalText,
            targetBlockIds = cur.targetBlockIds,
            isFinalPrompt = cur.isFinalPrompt,
            isUpdateMode = cur.isUpdateMode,
            finalLengthLabel = cur.finalPromptLengthLabel,
            skipModelIds = skip,
        )
    }

    fun applyAiReplace(overrideText: String? = null) {
        val cur = aiStream.value
        val id = cur.targetBlockIds.firstOrNull() ?: return
        val newText = (overrideText ?: cur.streamedText).trim()
        if (newText.isBlank()) return
        val lang = uiState.value.prefs.appLanguage
        viewModelScope.launch {
            val block = container.plannerRepository.observeBlock(id).first() ?: return@launch
            container.plannerRepository.saveBlockWithVersion(
                updated = block.copy(content = newText),
                saveVersionSnapshot = true,
                versionReason = CompanionCopy.t(
                    lang,
                    "Avant IA : ${cur.title}",
                    "Before AI: ${cur.title}",
                    "قبل الذكاء: ${cur.title}",
                ),
            )
            dismissAiStream()
        }
    }

    fun applyAiSaveAsNew(overrideText: String? = null, onDone: (String) -> Unit = {}) {
        val cur = aiStream.value
        val newText = (overrideText ?: cur.streamedText).trim()
        if (newText.isBlank()) return
        val lang = uiState.value.prefs.appLanguage
        viewModelScope.launch {
            if (cur.isFinalPrompt) {
                val created = container.plannerRepository.saveFinalPrompt(
                    projectId = projectId,
                    content = newText,
                    usedBlockIds = lastAiUsedIds,
                    isUpdateMode = cur.isUpdateMode,
                    lengthLabel = cur.finalPromptLengthLabel,
                )
                dismissAiStream()
                onDone(CompanionCopy.t(lang, "Enregistré : ${created.title}", "Saved: ${created.title}", "تم الحفظ: ${created.title}"))
            } else {
                val firstTarget = cur.targetBlockIds.firstOrNull()?.let { container.plannerRepository.observeBlock(it).first() }
                val fallbackSel = CompanionCopy.t(lang, "Sélection", "Selection", "تحديد")
                container.plannerRepository.createBlock(
                    projectId = projectId,
                    sectionId = firstTarget?.sectionId,
                    title = "${cur.title} — ${firstTarget?.title ?: fallbackSel}".take(60),
                    content = newText,
                    type = BlockType.AI_RESPONSE,
                    tags = listOf("ia"),
                    isCollapsed = false,
                )
                dismissAiStream()
                onDone(CompanionCopy.t(lang, "Nouveau bloc créé", "New block created", "تم إنشاء بطاقة جديدة"))
            }
        }
    }

    fun dismissAiStream() {
        activeHandle?.cancel()
        streamJob?.cancel()
        streamJob = null
        aiStream.value = AiStreamUiState()
    }

    // --- Découpage de texte long avec l'IA ---
    fun runSplitText(rawText: String) {
        if (rawText.isBlank()) return
        splitState.value = Triple(true, emptyList(), null)
        viewModelScope.launch {
            val sections = uiState.value.sections.map { it.name }
            val (proposals, err) = container.aiOrchestrator.splitTextIntoBlocks(rawText, sections)
            splitState.value = Triple(false, proposals, err)
        }
    }

    fun toggleSplitProposal(index: Int) {
        val cur = splitState.value
        val updated = cur.second.mapIndexed { i, p -> if (i == index) p.copy(selected = !p.selected) else p }
        splitState.value = cur.copy(second = updated)
    }

    fun toggleAllSplitProposals(selected: Boolean) {
        val cur = splitState.value
        val updated = cur.second.map { it.copy(selected = selected) }
        splitState.value = cur.copy(second = updated)
    }

    fun importSplitProposals(onDone: (Int) -> Unit) {
        val chosen = splitState.value.second.filter { it.selected }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            chosen.forEach { p ->
                val sec = container.plannerRepository.findOrCreateSection(projectId, p.sectionName)
                val type = BlockType.entries.firstOrNull { it.name.equals(p.type, ignoreCase = true) } ?: BlockType.NOTE
                container.plannerRepository.createBlock(
                    projectId = projectId,
                    sectionId = sec.id,
                    title = p.title,
                    content = p.content,
                    type = type,
                    tags = p.tags,
                    isCollapsed = true,
                )
            }
            splitState.value = Triple(false, emptyList(), null)
            onDone(chosen.size)
        }
    }

    fun clearSplitState() {
        splitState.value = Triple(false, emptyList(), null)
    }

    // --- Prompt Final ---
    fun checkContradictionsForFinalPrompt(blocks: List<BlockEntity>) {
        contradictionState.value = Triple(true, emptyList(), null)
        val lang = uiState.value.prefs.appLanguage
        viewModelScope.launch {
            val source = AiPrompts.formatBlocksForContext(uiState.value.sections, blocks, includeIds = false, lang = lang)
            val (items, err) = container.aiOrchestrator.detectContradictions(source)
            contradictionState.value = Triple(false, items, err)
        }
    }

    fun clearContradictions() {
        contradictionState.value = Triple(false, emptyList(), null)
    }

    fun launchFinalPromptGeneration(
        blocks: List<BlockEntity>,
        length: FinalPromptLength,
        destination: FinalPromptDestination,
        isUpdateMode: Boolean,
        extraGuidance: String,
    ) {
        if (blocks.isEmpty()) return
        val lang = uiState.value.prefs.appLanguage
        val source = AiPrompts.formatBlocksForContext(uiState.value.sections, blocks, includeIds = false, lang = lang)
        val customFinal = uiState.value.prefs.customSystemFinalPrompt
        val lengthLbl = length.label(lang)
        val lengthGuide = length.guidance(lang)
        lastAiSystemPrompt = if (customFinal.isNotBlank()) {
            "$customFinal\n\n" + CompanionCopy.t(
                lang,
                "Niveau : $lengthLbl ($lengthGuide)",
                "Level: $lengthLbl ($lengthGuide)",
                "المستوى: $lengthLbl ($lengthGuide)",
            )
        } else {
            AiPrompts.buildFinalPromptSystem(length, destination, isUpdateMode)
        }
        lastAiSourceTextForChunk = source
        lastAiExtraGuidance = extraGuidance
        lastAiUserPrompt = if (extraGuidance.isBlank()) source else "$source\n\n## Arbitrages\n$extraGuidance"
        lastAiSlot = AiActionSlot.FINAL_PROMPT
        lastAiUsedIds = blocks.map { it.id }

        startAiStream(
            title = if (isUpdateMode) {
                CompanionCopy.t(lang, "Prompt de mise à jour", "Update prompt", "أمر التحديث")
            } else {
                CompanionCopy.t(lang, "Prompt final ($lengthLbl)", "Final prompt ($lengthLbl)", "الأمر النهائي ($lengthLbl)")
            },
            originalText = "",
            targetBlockIds = lastAiUsedIds,
            isFinalPrompt = true,
            isUpdateMode = isUpdateMode,
            finalLengthLabel = lengthLbl,
            skipModelIds = emptySet(),
        )
    }

    // --- Assistant IA par projet ---
    fun createBlockFromAssistant(title: String, content: String, onDone: (String) -> Unit) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        val lang = uiState.value.prefs.appLanguage
        viewModelScope.launch {
            val sec = container.plannerRepository.findOrCreateSection(
                projectId,
                CompanionCopy.t(lang, "Boîte de réception", "Inbox", "صندوق الوارد"),
            )
            val created = container.plannerRepository.createBlock(
                projectId = projectId,
                sectionId = sec.id,
                title = title.trim().ifBlank {
                    CompanionCopy.t(lang, "Réponse Assistant IA", "AI Assistant Reply", "رد المساعد الذكي")
                },
                content = cleaned,
                type = BlockType.AI_RESPONSE,
                tags = listOf("ia", "assistant"),
                isCollapsed = false,
            )
            onDone(CompanionCopy.t(lang, "Bloc enregistré : ${created.title}", "Block saved: ${created.title}", "تم حفظ البطاقة: ${created.title}"))
        }
    }

    fun dismissFallbackNotice() {
        assistantFallbackNotice.value = null
    }

    fun stopAssistantMessage() {
        assistantHandle?.cancel()
        assistantJob?.cancel()
        assistantHandle = null
        assistantJob = null
        assistantBusy.value = false
        assistantStatusLine.value = ""
    }

    fun sendAssistantMessage(
        userText: String,
        isPlanMode: Boolean = false,
        onErrorRestore: ((String) -> Unit)? = null,
    ) {
        val state = uiState.value
        val project = state.project ?: return
        val cleaned = userText.trim()
        if (cleaned.isEmpty()) return

        assistantHandle?.cancel()
        assistantJob?.cancel()
        val handle = ActiveStreamHandle()
        assistantHandle = handle

        val lang = state.prefs.appLanguage
        assistantBusy.value = true
        assistantError.value = null
        assistantStatusLine.value = CompanionCopy.t(lang, "Préparation du contexte…", "Preparing context…", "جارٍ تحضير السياق…")
        assistantFallbackNotice.value = null

        val previousTurns = state.chatMessages
            .filter { it.role == "user" || it.role == "assistant" }
            .map { ChatTurn(role = it.role, content = it.content) }

        assistantJob = viewModelScope.launch {
            try {
                val budgetChars = AiContextBudgeter.budgetCharsFor(state.prefs.aiRoutingMode)
                val budgeted = AiContextBudgeter.buildAssistantContext(
                    sections = state.sections,
                    blocks = state.allBlocksUnfiltered,
                    maxChars = budgetChars,
                )
                val contextText = budgeted.text
                val contextSummary = CompanionCopy.t(
                    lang,
                    "${state.sections.size} rubrique(s), ${budgeted.includedBlocks}/${budgeted.totalCandidateBlocks} bloc(s) envoyé(s)",
                    "${state.sections.size} section(s), ${budgeted.includedBlocks}/${budgeted.totalCandidateBlocks} block(s) sent",
                    "${state.sections.size} قسم، تم إرسال ${budgeted.includedBlocks}/${budgeted.totalCandidateBlocks} بطاقة",
                )
                lastUsedContextPreview.value = contextText

                val promptText = if (isPlanMode) AiPrompts.buildProjectPlanPrompt(cleaned) else cleaned
                container.aiSettingsRepository.addChatMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = projectId,
                        role = "user",
                        content = cleaned,
                        contextSummary = contextSummary,
                    )
                )

                val fullUser = if (contextText.isBlank()) promptText
                else "ÉTAT ACTUEL DU PROJET :\n$contextText\n\nDEMANDE :\n$promptText"

                val customAssist = state.prefs.customSystemAssistant
                val systemAssistant = if (customAssist.isNotBlank()) {
                    "$customAssist\n\n${AiPrompts.buildAssistantSystem(project.name, project.objective)}"
                } else {
                    AiPrompts.buildAssistantSystem(project.name, project.objective)
                }
                val res = container.aiOrchestrator.runWithFallback(
                    slot = AiActionSlot.ASSISTANT,
                    systemPrompt = systemAssistant,
                    userPrompt = fullUser,
                    maxTokens = 4096,
                    historyTurns = previousTurns,
                    handle = handle,
                    onAttemptChanged = { modelLabel, _ ->
                        assistantStatusLine.value = CompanionCopy.t(lang, "Appel : $modelLabel…", "Calling: $modelLabel…", "اتصال: $modelLabel…")
                    },
                )

                if (res.cancelled) {
                    assistantStatusLine.value = CompanionCopy.t(lang, "Requête annulée.", "Request cancelled.", "تم إلغاء الطلب.")
                    return@launch
                }

                res.fallbackNotice?.let { assistantFallbackNotice.value = it }

                if (res.errorFr != null && res.text.isBlank()) {
                    assistantError.value = res.errorFr
                    onErrorRestore?.invoke(cleaned)
                } else {
                    val reply = container.aiOrchestrator.parseAssistantReply(res.text)
                    container.aiSettingsRepository.addChatMessage(
                        ChatMessageEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            role = "assistant",
                            content = reply.message.ifBlank { res.text },
                            contextSummary = contextSummary,
                            modelUsed = res.modelUsedLabel,
                            proposalsJson = if (reply.actions.isNotEmpty()) json.encodeToString(reply.actions) else "",
                        )
                    )
                }
            } finally {
                if (assistantHandle === handle) {
                    assistantHandle = null
                }
                assistantBusy.value = false
                assistantStatusLine.value = ""
            }
        }
    }

    fun applyAssistantProposals(
        messageId: String,
        proposals: List<AssistantActionProposal>,
        onDone: (String) -> Unit,
    ) {
        if (proposals.isEmpty()) return
        viewModelScope.launch {
            val createdBlocks = mutableListOf<String>()
            val createdSections = mutableListOf<String>()
            val prevBlocks = mutableListOf<BlockEntity>()
            val prevSections = mutableListOf<SectionEntity>()
            val allBlocks = container.plannerRepository.getBlocksOnce(projectId).associateBy { it.id }
            val allSections = container.plannerRepository.getSectionsOnce(projectId).associateBy { it.id }

            proposals.forEach { prop ->
                when (prop.action) {
                    "create_section" -> {
                        val name = prop.newName ?: prop.sectionName ?: return@forEach
                        val existing = container.plannerRepository.getSectionsOnce(projectId)
                            .firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                        if (existing == null) {
                            val sec = container.plannerRepository.createSection(projectId, name, 0xFF0E7C7BL)
                            createdSections.add(sec.id)
                        }
                    }
                    "create_block" -> {
                        val secName = prop.sectionName ?: "Boîte de réception"
                        val existingSec = container.plannerRepository.getSectionsOnce(projectId)
                            .firstOrNull { it.name.equals(secName.trim(), ignoreCase = true) }
                        val sec = existingSec ?: container.plannerRepository.createSection(projectId, secName, 0xFF2B3A67L).also {
                            createdSections.add(it.id)
                        }
                        val type = prop.blockType?.let { t -> BlockType.entries.firstOrNull { it.name.equals(t, ignoreCase = true) } } ?: BlockType.NOTE
                        val b = container.plannerRepository.createBlock(
                            projectId = projectId,
                            sectionId = sec.id,
                            title = prop.title.orEmpty(),
                            content = prop.content.orEmpty(),
                            type = type,
                            tags = prop.tags,
                            isCollapsed = true,
                        )
                        createdBlocks.add(b.id)
                    }
                    "rename_block" -> {
                        val target = prop.targetBlockId?.let { allBlocks[it] } ?: return@forEach
                        val newTitle = prop.newName ?: prop.title ?: return@forEach
                        prevBlocks.add(target)
                        container.plannerRepository.saveBlockWithVersion(target.copy(title = newTitle), true, "Renommage Assistant")
                    }
                    "rename_section" -> {
                        val target = prop.targetSectionId?.let { allSections[it] } ?: return@forEach
                        val newName = prop.newName ?: return@forEach
                        prevSections.add(target)
                        container.plannerRepository.updateSection(target.copy(name = newName))
                    }
                    "move_block" -> {
                        val target = prop.targetBlockId?.let { allBlocks[it] } ?: return@forEach
                        val secName = prop.sectionName ?: return@forEach
                        prevBlocks.add(target)
                        val sec = container.plannerRepository.findOrCreateSection(projectId, secName)
                        container.plannerRepository.moveBlocksToSection(setOf(target.id), sec.id)
                    }
                    "merge_blocks" -> {
                        val targets = prop.targetBlockIds.mapNotNull { allBlocks[it] }
                        if (targets.size >= 2) {
                            prevBlocks.addAll(targets)
                            val merged = container.plannerRepository.mergeBlocks(targets)
                            merged?.let { createdBlocks.add(it.id) }
                        }
                    }
                    "update_status" -> {
                        val target = prop.targetBlockId?.let { allBlocks[it] } ?: return@forEach
                        prevBlocks.add(target)
                        val v = prop.validityStatus?.let { s -> ValidityStatus.entries.firstOrNull { it.name.equals(s, true) } }
                        val p = prop.progressStatus?.let { s -> ProgressStatus.entries.firstOrNull { it.name.equals(s, true) } }
                        val snd = prop.sendStatus?.let { s -> SendStatus.entries.firstOrNull { it.name.equals(s, true) } }
                        container.plannerRepository.updateStatuses(
                            blockId = target.id,
                            sendStatus = snd,
                            validityStatus = v,
                            progressStatus = p,
                        )
                    }
                }
            }

            val lang = uiState.value.prefs.appLanguage
            val appliedLbl = CompanionCopy.t(
                lang,
                "${proposals.size} action(s) appliquée(s)",
                "${proposals.size} action(s) applied",
                "تم تطبيق ${proposals.size} إجراء",
            )
            container.aiSettingsRepository.markChatApplied(messageId, true)
            lastUndoSnapshot.value = UndoSnapshot(
                label = appliedLbl,
                createdBlockIds = createdBlocks,
                createdSectionIds = createdSections,
                previousBlocks = prevBlocks,
                previousSections = prevSections,
            )
            onDone(appliedLbl)
        }
    }

    fun undoLastAssistantApply() {
        val snap = lastUndoSnapshot.value ?: return
        viewModelScope.launch {
            container.plannerRepository.restoreUndoSnapshot(snap)
            lastUndoSnapshot.value = null
        }
    }

    fun clearChat() {
        viewModelScope.launch { container.aiSettingsRepository.clearProjectChat(projectId) }
    }

    override fun onCleared() {
        activeHandle?.cancel()
        streamJob?.cancel()
        assistantHandle?.cancel()
        assistantJob?.cancel()
        super.onCleared()
    }
}
