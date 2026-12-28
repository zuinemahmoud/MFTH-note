package com.example.data.repository

import com.example.data.db.ClipboardDao
import com.example.data.model.BlockEntity
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.data.prefs.AppPreferences
import com.example.util.ClipboardClassifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

sealed interface CaptureOutcome {
    data class Added(val entry: ClipboardEntryEntity) : CaptureOutcome
    data class UpdatedDuplicate(val entry: ClipboardEntryEntity) : CaptureOutcome
    data object SkippedDisabled : CaptureOutcome
    data object SkippedSensitive : CaptureOutcome
    data object SkippedEmpty : CaptureOutcome
}

class ClipboardRepository(
    private val clipboardDao: ClipboardDao,
    private val prefs: AppPreferences,
) {
    val entries: Flow<List<ClipboardEntryEntity>> = clipboardDao.observeAll()
    val activeCount: Flow<Int> = clipboardDao.observeActiveCount()

    suspend fun captureText(
        rawText: String,
        sourceLabel: String = "",
        isOsSensitive: Boolean = false,
        bypassAutoFlag: Boolean = false,
        respectSensitiveFlag: Boolean = true,
    ): CaptureOutcome {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return CaptureOutcome.SkippedEmpty

        val userPrefs = prefs.prefsFlow.first()
        if (!bypassAutoFlag && !userPrefs.clipboardAutoCapture) {
            return CaptureOutcome.SkippedDisabled
        }

        val info = ClipboardClassifier.classify(rawText, isOsSensitive = isOsSensitive)
        if (respectSensitiveFlag && userPrefs.clipboardIgnoreSensitive && info.isLikelySensitive) {
            return CaptureOutcome.SkippedSensitive
        }

        val now = System.currentTimeMillis()
        if (userPrefs.clipboardDedupe) {
            val existing = clipboardDao.findByHash(info.normalizedHash)
            if (existing != null) {
                val updated = existing.copy(
                    copyCount = existing.copyCount + 1,
                    lastCopiedAt = now,
                    isArchived = false,
                )
                clipboardDao.update(updated)
                com.example.util.AppWindowHelper.extractNormalizedUrl(rawText)?.let { url ->
                    prefs.upsertWebsite(rawUrl = url, incrementVisit = false)
                }
                return CaptureOutcome.UpdatedDuplicate(updated)
            }
        }

        val entry = ClipboardEntryEntity(
            id = UUID.randomUUID().toString(),
            title = info.title,
            content = rawText,
            category = info.category,
            autoTagsCsv = info.autoTags.joinToString(","),
            sourceLabel = sourceLabel.trim().take(40),
            normalizedHash = info.normalizedHash,
            capturedAt = now,
            lastCopiedAt = now,
        )
        clipboardDao.upsert(entry)
        clipboardDao.trimOldUnpinned(userPrefs.clipboardMaxHistory)
        com.example.util.AppWindowHelper.extractNormalizedUrl(rawText)?.let { url ->
            prefs.upsertWebsite(rawUrl = url, incrementVisit = false)
        }
        return CaptureOutcome.Added(entry)
    }

    suspend fun updateEntry(entry: ClipboardEntryEntity, reclassifyIfContentChanged: Boolean = false) {
        val current = clipboardDao.getById(entry.id)
        val contentChanged = current != null && current.content != entry.content
        val finalEntry = if (contentChanged && reclassifyIfContentChanged) {
            val info = ClipboardClassifier.classify(entry.content)
            entry.copy(
                normalizedHash = info.normalizedHash,
                category = info.category,
                autoTagsCsv = info.autoTags.joinToString(","),
            )
        } else if (contentChanged) {
            entry.copy(normalizedHash = ClipboardClassifier.sha256Normalized(entry.content))
        } else {
            entry
        }
        clipboardDao.upsert(finalEntry)
    }

    suspend fun setCategory(ids: Set<String>, category: ClipboardCategory) {
        val all = clipboardDao.getAllOnce().filter { it.id in ids }
        if (all.isNotEmpty()) {
            clipboardDao.upsertAll(all.map { it.copy(category = category) })
        }
    }

    suspend fun togglePin(entry: ClipboardEntryEntity) {
        clipboardDao.update(entry.copy(isPinned = !entry.isPinned))
    }

    suspend fun toggleFavorite(entry: ClipboardEntryEntity) {
        clipboardDao.update(entry.copy(isFavorite = !entry.isFavorite))
    }

    suspend fun toggleArchive(entry: ClipboardEntryEntity) {
        clipboardDao.update(entry.copy(isArchived = !entry.isArchived))
    }

    suspend fun markSentToProject(ids: Set<String>, projectId: String) {
        val all = clipboardDao.getAllOnce().filter { it.id in ids }
        if (all.isNotEmpty()) {
            clipboardDao.upsertAll(all.map { it.copy(sentToProjectId = projectId) })
        }
    }

    suspend fun reorganizeAll(): Int {
        val all = clipboardDao.getAllOnce()
        var changed = 0
        val updates = all.map { entry ->
            val info = ClipboardClassifier.classify(entry.content)
            val newTags = (entry.autoTags + info.autoTags).distinct().take(6).joinToString(",")
            if (entry.category != info.category || entry.autoTagsCsv != newTags) {
                changed++
                entry.copy(
                    category = info.category,
                    autoTagsCsv = newTags,
                    normalizedHash = info.normalizedHash,
                )
            } else {
                entry
            }
        }
        if (changed > 0) clipboardDao.upsertAll(updates)
        return changed
    }

    suspend fun mergeEntries(entries: List<ClipboardEntryEntity>): ClipboardEntryEntity? {
        if (entries.size < 2) return null
        val mergedTitle = entries.joinToString(" + ") { it.title }.take(64)
        val mergedContent = entries.joinToString("\n\n---\n\n") { it.content.trim() }
        val mergedTags = entries.flatMap { it.autoTags }.distinct().take(6)
        val now = System.currentTimeMillis()
        val info = ClipboardClassifier.classify(mergedContent)
        val merged = ClipboardEntryEntity(
            id = UUID.randomUUID().toString(),
            title = mergedTitle,
            content = mergedContent,
            category = entries.first().category,
            autoTagsCsv = mergedTags.joinToString(","),
            normalizedHash = info.normalizedHash,
            isPinned = entries.any { it.isPinned },
            capturedAt = now,
            lastCopiedAt = now,
        )
        clipboardDao.upsert(merged)
        entries.forEach { clipboardDao.deleteById(it.id) }
        return merged
    }

    suspend fun deleteById(id: String) {
        clipboardDao.deleteById(id)
    }

    suspend fun deleteByIds(ids: Set<String>) {
        ids.forEach { clipboardDao.deleteById(it) }
    }

    suspend fun restoreEntry(entry: ClipboardEntryEntity) {
        clipboardDao.upsert(entry)
    }

    suspend fun restoreEntries(entries: List<ClipboardEntryEntity>) {
        if (entries.isNotEmpty()) {
            clipboardDao.upsertAll(entries)
        }
    }

    suspend fun clearUnpinned() {
        clipboardDao.clearUnpinned()
    }

    suspend fun sendEntriesToProject(
        entries: List<ClipboardEntryEntity>,
        projectId: String,
        sectionId: String?,
        plannerRepository: PlannerRepository,
    ): List<BlockEntity> {
        val created = entries.map { entry ->
            plannerRepository.createBlock(
                projectId = projectId,
                sectionId = sectionId,
                title = entry.title,
                content = entry.content,
                type = entry.category.suggestedBlockType,
                tags = entry.autoTags,
                isCollapsed = false,
            )
        }
        markSentToProject(entries.map { it.id }.toSet(), projectId)
        return created
    }

    fun formatEntriesForCopy(entries: List<ClipboardEntryEntity>): String =
        entries.joinToString("\n\n────────────────────────\n\n") { it.content.trim() }

    companion object {
        fun formatEntriesAsMarkdown(entries: List<ClipboardEntryEntity>): String {
            if (entries.isEmpty()) return ""
            return buildString {
                appendLine("# Export Presse-papiers — MFTH Planner")
                appendLine()
                appendLine("Nombre d'extraits : ${entries.size}")
                appendLine()
                entries.forEachIndexed { idx, e ->
                    appendLine("## ${idx + 1}. ${e.title}")
                    val meta = buildList {
                        add("Catégorie : ${e.category.labelFr}")
                        if (e.isPinned) add("Épinglé")
                        if (e.isFavorite) add("Favori")
                        if (e.copyCount > 1) add("Copies : ×${e.copyCount}")
                        if (e.autoTags.isNotEmpty()) add("Tags : ${e.autoTags.joinToString(", ") { "#$it" }}")
                    }.joinToString(" · ")
                    appendLine("*$meta*")
                    appendLine()
                    if (e.category == ClipboardCategory.CODE) {
                        appendLine("```")
                        appendLine(e.content.trim())
                        appendLine("```")
                    } else {
                        appendLine(e.content.trim())
                    }
                    appendLine()
                    appendLine("---")
                    appendLine()
                }
            }.trim()
        }
    }
}
