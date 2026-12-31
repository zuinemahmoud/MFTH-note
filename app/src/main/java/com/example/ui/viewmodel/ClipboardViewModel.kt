package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.companion.CompanionCopy
import com.example.data.i18n.label
import com.example.data.model.AiActionSlot
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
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
            val lang = meta.prefs.appLanguage.resolve()
            val queryOk = trimmed.isEmpty() ||
                entry.title.lowercase().contains(trimmed) ||
                entry.content.lowercase().contains(trimmed) ||
                entry.autoTagsCsv.lowercase().contains(trimmed) ||
                entry.category.label(lang).lowercase().contains(trimmed)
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

    private fun curLang(): AppLanguage = uiState.value.prefs.appLanguage.resolve()

    fun captureNow() {
        val lang = curLang()
        container.clipboardMonitor.checkClipboardNow(bypassAutoFlag = true, emitBanner = false) { outcome ->
            statusMessage.value = when (outcome) {
                is CaptureOutcome.Added -> CompanionCopy.t(
                    lang,
                    "Capturé & classé dans « ${outcome.entry.category.label(lang)} ».",
                    "Captured & filed under \"${outcome.entry.category.label(lang)}\".",
                    "تم الالتقاط والتصنيف في « ${outcome.entry.category.label(lang)} ».",
                )
                is CaptureOutcome.UpdatedDuplicate -> CompanionCopy.t(
                    lang,
                    "Déjà présent : compteur ×${outcome.entry.copyCount} mis à jour.",
                    "Already saved: counter updated (×${outcome.entry.copyCount}).",
                    "موجود مسبقاً: تم تحديث العداد (×${outcome.entry.copyCount}).",
                )
                CaptureOutcome.SkippedSensitive -> CompanionCopy.t(
                    lang,
                    "Contenu sensible détecté et ignoré (réglage confidentialité).",
                    "Sensitive content detected and skipped (privacy setting).",
                    "تم اكتشاف محتوى حساس وتجاهله (إعداد الخصوصية).",
                )
                CaptureOutcome.SkippedDisabled -> CompanionCopy.t(
                    lang,
                    "Capture automatique désactivée.",
                    "Auto capture is disabled.",
                    "الالتقاط التلقائي معطّل.",
                )
                CaptureOutcome.SkippedEmpty -> CompanionCopy.t(
                    lang,
                    "Presse-papiers vide ou aucun texte.",
                    "Clipboard is empty or has no text.",
                    "الحافظة فارغة أو لا تحتوي نصاً.",
                )
            }
        }
    }

    fun addManualEntry(rawText: String, title: String = "", category: ClipboardCategory? = null) {
        if (rawText.isBlank()) return
        val lang = curLang()
        viewModelScope.launch {
            val outcome = container.clipboardRepository.captureText(
                rawText = rawText,
                sourceLabel = CompanionCopy.t(lang, "Ajout manuel", "Manual entry", "إضافة يدوية"),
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
                    statusMessage.value = CompanionCopy.t(
                        lang,
                        "Ajouté dans « ${patched.category.label(lang)} ».",
                        "Added to \"${patched.category.label(lang)}\".",
                        "تمت الإضافة إلى « ${patched.category.label(lang)} ».",
                    )
                }
                is CaptureOutcome.UpdatedDuplicate -> {
                    statusMessage.value = CompanionCopy.t(
                        lang,
                        "Déjà présent : remonté en haut (×${outcome.entry.copyCount}).",
                        "Already saved: moved to top (×${outcome.entry.copyCount}).",
                        "موجود مسبقاً: تم رفعه للأعلى (×${outcome.entry.copyCount}).",
                    )
                }
                else -> Unit
            }
        }
    }

    fun updateEntry(entry: ClipboardEntryEntity, title: String, content: String, category: ClipboardCategory, tagsCsv: String) {
        val lang = curLang()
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
            statusMessage.value = CompanionCopy.t(lang, "Élément mis à jour.", "Item updated.", "تم تحديث العنصر.")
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
        val lang = curLang()
        viewModelScope.launch {
            container.clipboardRepository.setCategory(ids, category)
            selectedIds.value = emptySet()
            statusMessage.value = CompanionCopy.t(
                lang,
                "${ids.size} élément(s) classé(s) dans « ${category.label(lang)} ».",
                "${ids.size} item(s) moved to \"${category.label(lang)}\".",
                "تم تصنيف ${ids.size} عنصر في « ${category.label(lang)} ».",
            )
        }
    }

    fun reorganizeLocally() {
        val lang = curLang()
        viewModelScope.launch {
            val changed = container.clipboardRepository.reorganizeAll()
            statusMessage.value = if (changed > 0) {
                CompanionCopy.t(
                    lang,
                    "Réorganisation terminée : $changed élément(s) reclassé(s).",
                    "Reorganization complete: $changed item(s) recategorized.",
                    "اكتمل التنظيم: تمت إعادة تصنيف $changed عنصر.",
                )
            } else {
                CompanionCopy.t(lang, "Tout est déjà parfaitement classé.", "Everything is already neatly organized.", "كل شيء مصنّف بالفعل بدقة.")
            }
        }
    }

    fun organizeWithAi() {
        if (isOrganizingWithAi.value) return
        val lang = curLang()
        val targets = uiState.value.entries.take(20)
        if (targets.isEmpty()) {
            statusMessage.value = CompanionCopy.t(lang, "Aucun élément à organiser.", "No items to organize.", "لا توجد عناصر لتنظيمها.")
            return
        }
        isOrganizingWithAi.value = true
        viewModelScope.launch {
            try {
                val payload = targets.joinToString("\n\n") { e ->
                    "ID: ${e.id}\nTitle: ${e.title}\nCategory: ${e.category.name}\nContent: ${e.content.take(360)}"
                }
                val targetLangHint = when (lang) {
                    AppLanguage.EN -> "in concise English"
                    AppLanguage.AR -> "in clear Arabic"
                    else -> "en français clair"
                }
                val sys = """
                    You are a clipboard organization assistant. Reply ONLY with a valid JSON object, no markdown or commentary.
                    Exact format:
                    {"items":[{"id":"...","title":"short clear title $targetLangHint (max 48 chars)","category":"LINK|CODE|PROMPT|CONTACT|TASK|DATA|NOTE","tags":["tag1","tag2"]}]}
                """.trimIndent()
                val res = container.aiOrchestrator.runWithFallback(
                    slot = AiActionSlot.FAST,
                    systemPrompt = sys,
                    userPrompt = "Classify and give clean titles to these items:\n\n$payload",
                    maxTokens = 2048,
                )
                if (res.errorFr != null) {
                    statusMessage.value = res.errorFr
                    return@launch
                }
                val rawJson = extractJsonObject(res.text)
                if (rawJson == null) {
                    statusMessage.value = CompanionCopy.t(
                        lang,
                        "Réponse IA illisible. Réessayez ou utilisez la réorganisation locale.",
                        "Unreadable AI reply. Retry or use local sorting.",
                        "تعذرت قراءة رد الذكاء. أعد المحاولة أو استخدم التنظيم المحلي.",
                    )
                    return@launch
                }
                val parsed = runCatching { json.decodeFromString<AiClipResponse>(rawJson) }.getOrNull()
                if (parsed == null || parsed.items.isEmpty()) {
                    statusMessage.value = CompanionCopy.t(
                        lang,
                        "Aucune amélioration renvoyée par l'IA.",
                        "No improvements returned by AI.",
                        "لم يُرجع الذكاء أي تحسينات.",
                    )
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
                statusMessage.value = CompanionCopy.t(
                    lang,
                    "IA (${res.modelUsedLabel}) : $updatedCount élément(s) organisé(s)$notice.",
                    "AI (${res.modelUsedLabel}): $updatedCount item(s) organized$notice.",
                    "الذكاء (${res.modelUsedLabel}): تم تنظيم $updatedCount عنصر$notice.",
                )
            } finally {
                isOrganizingWithAi.value = false
            }
        }
    }

    fun mergeSelected() {
        val ids = selectedIds.value
        val ordered = uiState.value.allEntries.filter { it.id in ids }
        if (ordered.size < 2) return
        val lang = curLang()
        viewModelScope.launch {
            container.clipboardRepository.mergeEntries(ordered)
            selectedIds.value = emptySet()
            statusMessage.value = CompanionCopy.t(
                lang,
                "${ordered.size} éléments fusionnés en un seul.",
                "${ordered.size} items merged into one.",
                "تم دمج ${ordered.size} عناصر في عنصر واحد.",
            )
        }
    }

    fun deleteEntry(id: String, emitStatus: Boolean = true) {
        val lang = curLang()
        viewModelScope.launch {
            container.clipboardRepository.deleteById(id)
            selectedIds.value = selectedIds.value - id
            if (emitStatus) statusMessage.value = CompanionCopy.t(lang, "Supprimé de l'historique.", "Removed from history.", "تمت الإزالة من السجل.")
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
        val lang = curLang()
        val snapshot = uiState.value.allEntries.filter { it.id in ids }
        viewModelScope.launch {
            container.clipboardRepository.deleteByIds(ids)
            selectedIds.value = emptySet()
            onSnapshotReady(snapshot)
            if (emitStatus) statusMessage.value = CompanionCopy.t(
                lang,
                "${ids.size} élément(s) supprimé(s).",
                "${ids.size} item(s) deleted.",
                "تم حذف ${ids.size} عنصر.",
            )
        }
    }

    fun clearUnpinned(
        emitStatus: Boolean = true,
        onSnapshotReady: (List<ClipboardEntryEntity>) -> Unit = {},
    ) {
        val lang = curLang()
        val snapshot = uiState.value.allEntries.filter { !it.isPinned && !it.isFavorite }
        viewModelScope.launch {
            container.clipboardRepository.clearUnpinned()
            selectedIds.value = emptySet()
            onSnapshotReady(snapshot)
            if (emitStatus) statusMessage.value = CompanionCopy.t(
                lang,
                "Historique non épinglé effacé.",
                "Unpinned history cleared.",
                "تم مسح السجل غير المثبت.",
            )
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
        val lang = curLang()
        viewModelScope.launch {
            val created = container.clipboardRepository.sendEntriesToProject(
                entries = entries,
                projectId = projectId,
                sectionId = sectionId,
                plannerRepository = container.plannerRepository,
            )
            selectedIds.value = emptySet()
            statusMessage.value = CompanionCopy.t(
                lang,
                "${created.size} bloc(s) envoyé(s) dans le projet.",
                "${created.size} block(s) sent to project.",
                "تم إرسال ${created.size} بطاقة إلى المشروع.",
            )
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
