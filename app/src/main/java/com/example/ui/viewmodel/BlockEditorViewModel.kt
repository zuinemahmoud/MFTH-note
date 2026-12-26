package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ProgressStatus
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    val saveIndicator: String = "Sauvegarde auto prête",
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
    private val saveIndicator = MutableStateFlow("Sauvegardé")
    private var autoSaveJob: Job? = null
    private var baselineSnapshotted = false

    val uiState: StateFlow<BlockEditorUiState> = combine(
        container.plannerRepository.observeBlock(blockId),
        container.plannerRepository.observeSections(projectId),
        container.plannerRepository.observeVersions(blockId),
        combine(title, content, type, sectionId, tagsText) { t, c, ty, s, tg -> EditorDraft(t, c, ty, s, tg) },
        combine(initialized, saveIndicator) { init, ind -> init to ind },
    ) { block, sections, versions, draft, (isInit, ind) ->
        if (block != null && !isInit) {
            title.value = block.title
            content.value = block.content
            type.value = block.type
            sectionId.value = block.sectionId
            tagsText.value = block.tagsCsv
            initialized.value = true
        }
        BlockEditorUiState(
            isLoaded = block != null && initialized.value,
            block = block,
            title = draft.title,
            content = draft.content,
            type = draft.type,
            sectionId = draft.sectionId,
            tagsText = draft.tagsText,
            sections = sections,
            versions = versions,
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

    private fun scheduleAutoSave() {
        saveIndicator.value = "Modification…"
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500L)
            persistNow()
        }
    }

    fun persistNow(onComplete: (() -> Unit)? = null) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            val current = container.plannerRepository.observeBlock(blockId).first() ?: return@launch
            val shouldSnapshot = !baselineSnapshotted &&
                (current.content != content.value || current.title != title.value)
            val tagsCsv = tagsText.value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
            container.plannerRepository.saveBlockWithVersion(
                updated = current.copy(
                    title = title.value.trim().ifBlank { current.title },
                    content = content.value,
                    type = type.value,
                    sectionId = sectionId.value ?: current.sectionId,
                    tagsCsv = tagsCsv,
                ),
                saveVersionSnapshot = shouldSnapshot,
                versionReason = "Édition",
            )
            if (shouldSnapshot) baselineSnapshotted = true
            saveIndicator.value = "Sauvegardé automatiquement"
            onComplete?.invoke()
        }
    }

    fun setSendStatus(status: SendStatus, destination: SendDestination = SendDestination.GEMINI_STUDIO) {
        val block = uiState.value.block ?: return
        viewModelScope.launch {
            container.plannerRepository.updateSendStatus(block, status, destination)
        }
    }

    fun setValidity(status: ValidityStatus) {
        val block = uiState.value.block ?: return
        viewModelScope.launch { container.plannerRepository.setValidity(block, status) }
    }

    fun setProgress(status: ProgressStatus) {
        val block = uiState.value.block ?: return
        viewModelScope.launch { container.plannerRepository.setProgress(block, status) }
    }

    fun restoreVersion(version: BlockVersionEntity) {
        viewModelScope.launch {
            container.plannerRepository.restoreVersion(blockId, version)
            title.value = version.title
            content.value = version.content
            saveIndicator.value = "Version restaurée"
        }
    }

    fun deleteBlock(onDeleted: () -> Unit) {
        viewModelScope.launch {
            container.plannerRepository.softDeleteBlocks(setOf(blockId))
            onDeleted()
        }
    }
}
