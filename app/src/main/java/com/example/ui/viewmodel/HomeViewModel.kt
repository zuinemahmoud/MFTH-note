package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AppLanguage
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.prefs.UserPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val projects: List<ProjectSummary> = emptyList(),
    val templates: List<ProjectTemplateEntity> = emptyList(),
    val trashCount: Int = 0,
    val clipboardCount: Int = 0,
    val searchQuery: String = "",
    val showArchived: Boolean = false,
    val globalSearchHits: List<Pair<ProjectEntity, BlockEntity>> = emptyList(),
    val isOnline: Boolean = true,
    val activeModelCount: Int = 0,
    val prefs: UserPrefs = UserPrefs(),
    val isLoaded: Boolean = false,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val showArchived = MutableStateFlow(false)

    private val metaFlow = combine(
        container.networkMonitor.isOnlineFlow,
        container.aiSettingsRepository.models,
        container.aiSettingsRepository.providers,
        container.prefs.prefsFlow,
        container.clipboardRepository.activeCount,
    ) { online, models, providers, prefs, clipCount ->
        val enabledProviders = providers.filter { it.isEnabled }.map { it.id }.toSet()
        val activeModels = models.count { it.isEnabled && it.providerId in enabledProviders }
        HomeMeta(online, activeModels, prefs, clipCount)
    }

    private data class HomeMeta(
        val isOnline: Boolean,
        val activeModelCount: Int,
        val prefs: UserPrefs,
        val clipboardCount: Int,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        container.plannerRepository.projectSummaries,
        container.plannerRepository.allTemplates,
        container.plannerRepository.trashCount,
        container.plannerRepository.allActiveBlocks,
        combine(searchQuery, showArchived, metaFlow) { q, a, m -> Triple(q, a, m) },
    ) { summaries, templates, trashCount, allBlocks, (query, archived, meta) ->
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
            isOnline = meta.isOnline,
            activeModelCount = meta.activeModelCount,
            prefs = meta.prefs,
            clipboardCount = meta.clipboardCount,
            isLoaded = true,
        )
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun onSearchChange(q: String) { searchQuery.value = q }
    fun toggleShowArchived() { showArchived.value = !showArchived.value }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.prefs.setThemeMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch { container.prefs.setThemePalette(palette) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { container.prefs.setAppLanguage(language) }
    }

    fun toggleQuickAction(actionId: String) {
        viewModelScope.launch {
            val current = uiState.value.prefs.enabledQuickActionIds.toMutableList()
            if (actionId in current) {
                if (current.size > 1) current.remove(actionId)
            } else {
                current.add(actionId)
            }
            container.prefs.setEnabledQuickActions(current)
        }
    }

    fun moveQuickAction(actionId: String, direction: Int) {
        viewModelScope.launch {
            val current = uiState.value.prefs.enabledQuickActionIds.toMutableList()
            val idx = current.indexOf(actionId)
            val target = idx + direction
            if (idx >= 0 && target in current.indices) {
                val item = current.removeAt(idx)
                current.add(target, item)
                container.prefs.setEnabledQuickActions(current)
            }
        }
    }

    fun resetQuickActions() {
        viewModelScope.launch {
            container.prefs.setEnabledQuickActions(com.example.data.model.HomeQuickAction.DEFAULT_ORDER)
        }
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

    fun updateProject(project: ProjectEntity, name: String, objective: String, iconKey: String, colorHex: Long) {
        viewModelScope.launch {
            container.plannerRepository.updateProject(
                project.copy(
                    name = name.trim().ifBlank { project.name },
                    objective = objective.trim(),
                    iconKey = iconKey,
                    colorHex = colorHex,
                )
            )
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
            val info = com.example.util.ClipboardClassifier.classify(text)
            container.plannerRepository.createBlock(
                projectId = projectId,
                sectionId = null,
                title = info.title,
                content = text,
                type = info.category.suggestedBlockType,
                tags = info.autoTags,
                isCollapsed = false,
            )
            onDone(dup)
        }
    }
}
