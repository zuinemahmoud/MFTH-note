package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectTemplateEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val projects: List<ProjectSummary> = emptyList(),
    val templates: List<ProjectTemplateEntity> = emptyList(),
    val trashCount: Int = 0,
    val searchQuery: String = "",
    val showArchived: Boolean = false,
    val globalSearchHits: List<Pair<ProjectEntity, BlockEntity>> = emptyList(),
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        container.plannerRepository.projectSummaries,
        container.plannerRepository.allTemplates,
        container.plannerRepository.trashCount,
        container.plannerRepository.allActiveBlocks,
        combine(searchQuery, showArchived) { q, a -> q to a },
    ) { summaries, templates, trashCount, allBlocks, (query, archived) ->
        val trimmed = query.trim().lowercase()
        val filteredProjects = summaries.filter { s ->
            (archived || !s.project.isArchived) &&
                (trimmed.isEmpty() ||
                    s.project.name.lowercase().contains(trimmed) ||
                    s.project.objective.lowercase().contains(trimmed))
        }
        val projectMap = summaries.associate { it.project.id to it.project }
        val blockHits = if (trimmed.length >= 2) {
            allBlocks.filter { b ->
                b.title.lowercase().contains(trimmed) ||
                    b.content.lowercase().contains(trimmed) ||
                    b.tagsCsv.lowercase().contains(trimmed)
            }.mapNotNull { b ->
                val p = projectMap[b.projectId] ?: return@mapNotNull null
                p to b
            }.take(30)
        } else emptyList()

        HomeUiState(
            projects = filteredProjects,
            templates = templates,
            trashCount = trashCount,
            searchQuery = query,
            showArchived = archived,
            globalSearchHits = blockHits,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun onSearchChange(q: String) {
        searchQuery.value = q
    }

    fun toggleShowArchived() {
        showArchived.value = !showArchived.value
    }

    fun createProject(
        name: String,
        objective: String,
        iconKey: String,
        colorHex: Long,
        template: ProjectTemplateEntity?,
        onCreated: (ProjectEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val created = container.plannerRepository.createProject(name, objective, iconKey, colorHex, template)
            onCreated(created)
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch { container.plannerRepository.duplicateProject(projectId) }
    }

    fun toggleArchive(project: ProjectEntity) {
        viewModelScope.launch { container.plannerRepository.toggleArchiveProject(project) }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch { container.plannerRepository.deleteProjectForever(projectId) }
    }

    fun quickPasteIntoProject(projectId: String, text: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val dup = container.plannerRepository.checkDuplicateContent(projectId, text)
            container.plannerRepository.createBlock(
                projectId = projectId,
                sectionId = null,
                title = "",
                content = text,
                type = BlockType.NOTE,
                isCollapsed = false,
            )
            onDone(dup)
        }
    }
}
