package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AiActionSlot
import com.example.data.model.AiRoutingMode
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.SectionEntity
import com.example.data.prefs.UserPrefs
import com.example.data.repository.CaptureOutcome
import com.example.data.repository.ClipboardRepository
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ClipboardFilterMode(val labelFr: String) {
    ALL("Tout"),
    PINNED("Épinglés"),
    SENT("Classés"),
    ARCHIVED("Archivés"),
}

data class ClipboardUiState(
    val entries: List<ClipboardEntryEntity> = emptyList(),
    val allEntries: List<ClipboardEntryEntity> = emptyList(),
    val categoryCounts: Map<ClipboardCategory, Int> = emptyMap(),
    val projects: List<ProjectSummary> = emptyList(),
    val searchQuery: String = "",
    val filterMode: ClipboardFilterMode = ClipboardFilterMode.ALL,
    val selectedCategory: ClipboardCategory? = null,
    val selectedIds: Set<String> = emptySet(),
    val prefs: UserPrefs = UserPrefs(),
    val isOnline: Boolean = true,
    val activeModelCount: Int = 0,
    val isOrganizingWithAi: Boolean = false,
    val statusMessage: String? = null,
    val sectionsByProject: Map<String, List<SectionEntity>> = emptyMap(),
)

@Serializable
private data class AiClipItem(
    val id: String,
    val title: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
)

@Serializable
private data class AiClipResponse(
    val items: List<AiClipItem> = emptyList(),
)

class ClipboardViewModel(private val container: AppContainer) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val searchQuery = MutableStateFlow("")
    private val filterMode = MutableStateFlow(ClipboardFilterMode.ALL)
    private val selectedCategory = MutableStateFlow<ClipboardCategory?>(null)
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val isOrganizingWithAi = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val sectionsCache = MutableStateFlow<Map<String, List<SectionEntity>>>(emptyMap())

    private val filterBundleFlow = combine(
        searchQuery,
        filterMode,
        selectedCategory,
        selectedIds,
    ) { q, mode, cat, sel -> FilterBundle(q, mode, cat, sel) }

    private val metaFlow = combine(
        container.prefs.prefsFlow,
        container.networkMonitor.isOnlineFlow,
        container.aiSettingsRepository.models,
        container.aiSettingsRepository.providers,
        combine(isOrganizingWithAi, statusMessage, sectionsCache) { org, msg, secs ->
            Triple(org, msg, secs)
        },
    ) { prefs, online, models, providers, extra ->
        val enabledProviders = providers.filter { it.isEnabled }.map { it.id }.toSet()
        val activeModels = models.count { it.isEnabled && it.providerId in enabledProviders }
        MetaBundle(prefs, online, activeModels, extra.first, extra.second, extra.third)
    }

    val uiState: StateFlow<ClipboardUiState> = combine(
        container.clipboardRepository.entries,
        container.plannerRepository.projectSummaries,
        filterBundleFlow,
        metaFlow,
    ) { all, projects, filter, meta ->
        val activePool = all.filter { !it.isArchived }
        val categoryCounts = ClipboardCategory.entries.associateWith { cat ->
            activePool.count { it.category == cat }
        }
        val trimmed = filter.query.trim().lowercase()
        val filtered = all.filter { entry ->
            val modeOk = when (filter.mode) {
                ClipboardFilterMode.ALL -> !entry.isArchived
                ClipboardFilterMode.PINNED -> !entry.isArchived && (entry.isPinned || entry.isFavorite)
                ClipboardFilterMode.SENT -> !entry.isArchived && entry.sentToProjectId != null
                ClipboardFilterMode.ARCHIVED -> entry.isArchived
            }
            val catOk = filter.category == null || entry.category == filter.category
            val queryOk = trimmed.isEmpty() ||
                entry.title.lowercase().contains(trimmed) ||
                entry.content.lowercase().contains(trimmed) ||
                entry.autoTagsCsv.lowercase().contains(trimmed) ||
                entry.category.labelFr.lowercase().contains(trimmed)
            modeOk && catOk && queryOk
        }

        ClipboardUiState(
            entries = filtered,
            allEntries = all,
            categoryCounts = categoryCounts,
            projects = projects.filter { !it.project.isArchived },
            searchQuery = filter.query,
            filterMode = filter.mode,
            selectedCategory = filter.category,
            selectedIds = filter.selected,
            prefs = meta.prefs,
            isOnline = meta.online,
            activeModelCount = meta.activeModels,
            isOrganizingWithAi = meta.organizing,
            statusMessage = meta.statusMsg,
            sectionsByProject = meta.sectionsByProject,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ClipboardUiState())

    fun onSearchChange(q: String) { searchQuery.value = q }

    fun setFilterMode(mode: ClipboardFilterMode) {
        filterMode.value = mode
        if (mode == ClipboardFilterMode.ARCHIVED) {
            selectedCategory.value = null
        }
    }

    fun selectCategory(category: ClipboardCategory?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
        if (filterMode.value == ClipboardFilterMode.ARCHIVED && category != null) {
            filterMode.value = ClipboardFilterMode.ALL
        }
    }

    fun toggleSelection(id: String) {
        val current = selectedIds.value
        selectedIds.value = if (id in current) current - id else current + id
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun selectAllVisible() {
        selectedIds.value = uiState.value.entries.map { it.id }.toSet()
    }

    fun consumeStatusMessage() {
        statusMessage.value = null
    }

    fun setAutoCapture(enabled: Boolean) {
        viewModelScope.launch {
            container.prefs.setClipboardAutoCapture(enabled)
            if (enabled) container.clipboardMonitor.checkClipboardNow(bypassAutoFlag = false, emitBanner = false)
        }
    }

    fun setIgnoreSensitive(enabled: Boolean) {
        viewModelScope.launch { container.prefs.setClipboardIgnoreSensitive(enabled) }
    }

    fun setDedupe(enabled: Boolean) {
        viewModelScope.launch { container.prefs.setClipboardDedupe(enabled) }
    }

    fun setMaxHistory(limit: Int) {
        viewModelScope.launch { container.prefs.setClipboardMaxHistory(limit) }
    }

    fun toggleGroupByCategory() {
        viewModelScope.launch {
            container.prefs.setClipboardGroupByCategory(!uiState.value.prefs.clipboardGroupByCategory)
        }
    }

    fun setAiRoutingMode(mode: AiRoutingMode) {
        viewModelScope.launch {
            container.prefs.setAiRoutingMode(mode)
        }
    }

    fun captureNow() {
        container.clipboardMonitor.checkClipboardNow(bypassAutoFlag = true, emitBanner = false) { outcome ->
            statusMessage.value = when (outcome) {
                is CaptureOutcome.Added -> "Capturé & classé dans « ${outcome.entry.category.labelFr} »."
                is CaptureOutcome.UpdatedDuplicate -> "Déjà présent : compteur ×${outcome.entry.copyCount} mis à jour."
                CaptureOutcome.SkippedSensitive -> "Contenu sensible détecté et ignoré (réglage confidentialité)."
                CaptureOutcome.SkippedDisabled -> "Capture automatique désactivée."
                CaptureOutcome.SkippedEmpty -> "Presse-papiers vide ou aucun texte."
            }
        }
    }

    fun addManualEntry(rawText: String, title: String = "", category: ClipboardCategory? = null) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val outcome = container.clipboardRepository.captureText(
                rawText = rawText,
                sourceLabel = "Ajout manuel",
                bypassAutoFlag = true,
                respectSensitiveFlag = false,
            )
            when (outcome) {
                is CaptureOutcome.Added -> {
                    val patched = outcome.entry.copy(
                        title = title.trim().ifBlank { outcome.entry.title },
                        category = category ?: outcome.entry.category,
                    )
                    if (patched != outcome.entry) {
                        container.clipboardRepository.updateEntry(patched)
                    }
                    statusMessage.value = "Ajouté dans « ${patched.category.labelFr} »."
                }
                is CaptureOutcome.UpdatedDuplicate -> {
                    statusMessage.value = "Déjà présent : remonté en haut (×${outcome.entry.copyCount})."
                }
                else -> Unit
            }
        }
    }

    fun updateEntry(entry: ClipboardEntryEntity, title: String, content: String, category: ClipboardCategory, tagsCsv: String) {
        viewModelScope.launch {
            container.clipboardRepository.updateEntry(
                entry.copy(
                    title = title.trim().ifBlank { entry.title },
                    content = content,
                    category = category,
                    autoTagsCsv = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","),
                ),
                reclassifyIfContentChanged = false,
            )
            statusMessage.value = "Élément mis à jour."
        }
    }

    fun togglePin(entry: ClipboardEntryEntity) {
        viewModelScope.launch { container.clipboardRepository.togglePin(entry) }
    }

    fun toggleFavorite(entry: ClipboardEntryEntity) {
        viewModelScope.launch { container.clipboardRepository.toggleFavorite(entry) }
    }

    fun toggleArchive(entry: ClipboardEntryEntity) {
        viewModelScope.launch { container.clipboardRepository.toggleArchive(entry) }
    }

    fun setCategory(ids: Set<String>, category: ClipboardCategory) {
        viewModelScope.launch {
            container.clipboardRepository.setCategory(ids, category)
            selectedIds.value = emptySet()
            statusMessage.value = "${ids.size} élément(s) classé(s) dans « ${category.labelFr} »."
        }
    }

    fun reorganizeLocally() {
        viewModelScope.launch {
            val changed = container.clipboardRepository.reorganizeAll()
            statusMessage.value = if (changed > 0) {
                "Réorganisation terminée : $changed élément(s) reclassé(s)."
            } else {
                "Tout est déjà parfaitement classé."
            }
        }
    }

    fun organizeWithAi() {
        if (isOrganizingWithAi.value) return
        val targets = uiState.value.entries.take(20)
        if (targets.isEmpty()) {
            statusMessage.value = "Aucun élément à organiser."
            return
        }
        isOrganizingWithAi.value = true
        viewModelScope.launch {
            try {
                val payload = targets.joinToString("\n\n") { e ->
                    "ID: ${e.id}\nTitre actuel: ${e.title}\nCatégorie actuelle: ${e.category.name}\nContenu: ${e.content.take(360)}"
                }
                val sys = """
                    Tu es un assistant d'organisation de presse-papiers. Réponds UNIQUEMENT avec un objet JSON valide, sans markdown ni commentaire.
                    Format exact :
                    {"items":[{"id":"...","title":"titre court clair en français (max 48 car.)","category":"LINK|CODE|PROMPT|CONTACT|TASK|DATA|NOTE","tags":["tag1","tag2"]}]}
                """.trimIndent()
                val res = container.aiOrchestrator.runWithFallback(
                    slot = AiActionSlot.FAST,
                    systemPrompt = sys,
                    userPrompt = "Classe et donne des titres propres aux éléments suivants :\n\n$payload",
                    maxTokens = 2048,
                )
                if (res.errorFr != null) {
                    statusMessage.value = res.errorFr
                    return@launch
                }
                val rawJson = extractJsonObject(res.text)
                if (rawJson == null) {
                    statusMessage.value = "Réponse IA illisible. Réessayez ou utilisez la réorganisation locale."
                    return@launch
                }
                val parsed = runCatching { json.decodeFromString<AiClipResponse>(rawJson) }.getOrNull()
                if (parsed == null || parsed.items.isEmpty()) {
                    statusMessage.value = "Aucune amélioration renvoyée par l'IA."
                    return@launch
                }
                val byId = targets.associateBy { it.id }
                var updatedCount = 0
                parsed.items.forEach { item ->
                    val existing = byId[item.id] ?: return@forEach
                    val newCat = ClipboardCategory.entries.firstOrNull { it.name.equals(item.category?.trim(), ignoreCase = true) }
                        ?: existing.category
                    val newTitle = item.title?.trim()?.take(60).takeIf { !it.isNullOrBlank() } ?: existing.title
                    val newTags = item.tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(4)
                    val mergedTags = newTags.ifEmpty { existing.autoTags }.joinToString(",")
                    container.clipboardRepository.updateEntry(
                        existing.copy(
                            title = newTitle,
                            category = newCat,
                            autoTagsCsv = mergedTags,
                        )
                    )
                    updatedCount++
                }
                val notice = res.fallbackNotice?.let { " ($it)" }.orEmpty()
                statusMessage.value = "IA (${res.modelUsedLabel}) : $updatedCount élément(s) organisé(s)$notice."
            } finally {
                isOrganizingWithAi.value = false
            }
        }
    }

    fun mergeSelected() {
        val ids = selectedIds.value
        val ordered = uiState.value.allEntries.filter { it.id in ids }
        if (ordered.size < 2) return
        viewModelScope.launch {
            container.clipboardRepository.mergeEntries(ordered)
            selectedIds.value = emptySet()
            statusMessage.value = "${ordered.size} éléments fusionnés en un seul."
        }
    }

    fun deleteEntry(id: String, emitStatus: Boolean = true) {
        viewModelScope.launch {
            container.clipboardRepository.deleteById(id)
            selectedIds.value = selectedIds.value - id
            if (emitStatus) statusMessage.value = "Supprimé de l'historique."
        }
    }

    fun restoreEntry(entry: ClipboardEntryEntity) {
        viewModelScope.launch {
            container.clipboardRepository.restoreEntry(entry)
        }
    }

    fun restoreEntries(entries: List<ClipboardEntryEntity>) {
        viewModelScope.launch {
            container.clipboardRepository.restoreEntries(entries)
        }
    }

    fun deleteSelected(
        emitStatus: Boolean = true,
        onSnapshotReady: (List<ClipboardEntryEntity>) -> Unit = {},
    ) {
        val ids = selectedIds.value
        if (ids.isEmpty()) return
        val snapshot = uiState.value.allEntries.filter { it.id in ids }
        viewModelScope.launch {
            container.clipboardRepository.deleteByIds(ids)
            selectedIds.value = emptySet()
            onSnapshotReady(snapshot)
            if (emitStatus) statusMessage.value = "${ids.size} élément(s) supprimé(s)."
        }
    }

    fun clearUnpinned(
        emitStatus: Boolean = true,
        onSnapshotReady: (List<ClipboardEntryEntity>) -> Unit = {},
    ) {
        val snapshot = uiState.value.allEntries.filter { !it.isPinned && !it.isFavorite }
        viewModelScope.launch {
            container.clipboardRepository.clearUnpinned()
            selectedIds.value = emptySet()
            onSnapshotReady(snapshot)
            if (emitStatus) statusMessage.value = "Historique non épinglé effacé."
        }
    }

    fun loadSectionsForProject(projectId: String) {
        viewModelScope.launch {
            val sections = container.plannerRepository.getSectionsOnce(projectId)
            sectionsCache.value = sectionsCache.value + (projectId to sections)
        }
    }

    fun sendEntriesToProject(
        entries: List<ClipboardEntryEntity>,
        projectId: String,
        sectionId: String?,
        onDone: (Int) -> Unit = {},
    ) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            val created = container.clipboardRepository.sendEntriesToProject(
                entries = entries,
                projectId = projectId,
                sectionId = sectionId,
                plannerRepository = container.plannerRepository,
            )
            selectedIds.value = emptySet()
            statusMessage.value = "${created.size} bloc(s) envoyé(s) dans le projet."
            onDone(created.size)
        }
    }

    fun formatForCopy(entries: List<ClipboardEntryEntity>): String =
        container.clipboardRepository.formatEntriesForCopy(entries)

    fun formatForMarkdownExport(entries: List<ClipboardEntryEntity>): String =
        ClipboardRepository.formatEntriesAsMarkdown(entries)

    fun exportEntriesJson(entries: List<ClipboardEntryEntity>): String =
        json.encodeToString(entries)

    private fun extractJsonObject(raw: String): String? {
        val fenceRegex = Regex("```(?:json)?\\s*(\\{.*\\})\\s*```", RegexOption.DOT_MATCHES_ALL)
        fenceRegex.find(raw)?.groupValues?.getOrNull(1)?.let { return it }
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else null
    }

    private data class FilterBundle(
        val query: String,
        val mode: ClipboardFilterMode,
        val category: ClipboardCategory?,
        val selected: Set<String>,
    )

    private data class MetaBundle(
        val prefs: UserPrefs,
        val online: Boolean,
        val activeModels: Int,
        val organizing: Boolean,
        val statusMsg: String?,
        val sectionsByProject: Map<String, List<SectionEntity>>,
    )
}
