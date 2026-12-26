package com.example.data.repository

import com.example.data.db.BlockDao
import com.example.data.db.ProjectDao
import com.example.data.db.SectionDao
import com.example.data.db.TemplateDao
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ProgressStatus
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.TemplateSectionDef
import com.example.data.model.UndoSnapshot
import com.example.data.model.ValidityStatus
import com.example.util.TokenEstimator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class PlannerRepository(
    private val projectDao: ProjectDao,
    private val sectionDao: SectionDao,
    private val blockDao: BlockDao,
    private val templateDao: TemplateDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val allTemplates: Flow<List<ProjectTemplateEntity>> = templateDao.observeAll()
    val trashBlocks: Flow<List<BlockEntity>> = blockDao.observeTrash()
    val trashCount: Flow<Int> = blockDao.observeTrashCount()
    val allActiveBlocks: Flow<List<BlockEntity>> = blockDao.observeAllActive()

    val projectSummaries: Flow<List<ProjectSummary>> = combine(
        projectDao.observeAll(),
        blockDao.observeAllActive(),
    ) { projects, blocks ->
        val byProject = blocks.groupBy { it.projectId }
        projects.map { p ->
            val pBlocks = byProject[p.id].orEmpty()
            ProjectSummary(
                project = p,
                totalBlocks = pBlocks.size,
                doneBlocks = pBlocks.count { it.progressStatus == ProgressStatus.DONE },
                unsentBlocks = pBlocks.count { it.sendStatus == SendStatus.NOT_SENT },
                toVerifyBlocks = pBlocks.count { it.validityStatus == ValidityStatus.TO_VERIFY },
                sectionCount = pBlocks.mapNotNull { it.sectionId }.distinct().size,
            )
        }
    }

    fun observeProject(projectId: String): Flow<ProjectEntity?> = projectDao.observeById(projectId)
    fun observeSections(projectId: String): Flow<List<SectionEntity>> = sectionDao.observeByProject(projectId)
    fun observeBlocks(projectId: String): Flow<List<BlockEntity>> = blockDao.observeByProject(projectId)
    fun observeBlock(blockId: String): Flow<BlockEntity?> = blockDao.observeById(blockId)
    fun observeVersions(blockId: String): Flow<List<BlockVersionEntity>> = blockDao.observeVersions(blockId)

    suspend fun getProjectOnce(projectId: String): ProjectEntity? = projectDao.getById(projectId)
    suspend fun getSectionsOnce(projectId: String): List<SectionEntity> = sectionDao.getByProjectOnce(projectId)
    suspend fun getBlocksOnce(projectId: String): List<BlockEntity> = blockDao.getActiveByProjectOnce(projectId)
    suspend fun getLatestFinalPrompt(projectId: String): BlockEntity? = blockDao.getLatestFinalPrompt(projectId)

    suspend fun createProject(
        name: String,
        objective: String,
        iconKey: String,
        colorHex: Long,
        template: ProjectTemplateEntity?,
    ): ProjectEntity {
        val now = System.currentTimeMillis()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            id = projectId,
            name = name.trim().ifBlank { "Nouveau projet" },
            objective = objective.trim(),
            iconKey = iconKey,
            colorHex = colorHex,
            templateName = template?.name ?: "Projet libre",
            createdAt = now,
            updatedAt = now,
        )
        projectDao.upsert(project)

        // Toujours créer la Boîte de réception en premier
        sectionDao.upsert(
            SectionEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = "Boîte de réception",
                colorHex = 0xFF64748BL,
                sortOrder = -1,
                isInbox = true,
                createdAt = now,
            )
        )

        val sectionDefs = template?.let {
            runCatching { json.decodeFromString<List<TemplateSectionDef>>(it.sectionsJson) }
                .getOrDefault(emptyList())
        }.orEmpty()

        sectionDefs.forEachIndexed { idx, def ->
            sectionDao.upsert(
                SectionEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    name = def.name,
                    colorHex = def.colorHex,
                    sortOrder = idx,
                    isFinalPrompts = def.isFinalPrompts,
                    createdAt = now + idx + 1,
                )
            )
        }
        return project
    }

    suspend fun updateProject(project: ProjectEntity) {
        projectDao.update(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleArchiveProject(project: ProjectEntity) {
        projectDao.update(project.copy(isArchived = !project.isArchived, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicateProject(projectId: String): ProjectEntity? {
        val orig = projectDao.getById(projectId) ?: return null
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val copy = orig.copy(
            id = newId,
            name = "${orig.name} (copie)",
            isArchived = false,
            createdAt = now,
            updatedAt = now,
        )
        projectDao.upsert(copy)

        val sections = sectionDao.getByProjectOnce(projectId)
        val sectionIdMap = mutableMapOf<String, String>()
        sections.forEach { sec ->
            val secNewId = UUID.randomUUID().toString()
            sectionIdMap[sec.id] = secNewId
            sectionDao.upsert(sec.copy(id = secNewId, projectId = newId, createdAt = now))
        }

        val blocks = blockDao.getActiveByProjectOnce(projectId)
        blocks.forEach { b ->
            blockDao.upsert(
                b.copy(
                    id = UUID.randomUUID().toString(),
                    projectId = newId,
                    sectionId = b.sectionId?.let { sectionIdMap[it] },
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
        return copy
    }

    suspend fun deleteProjectForever(projectId: String) {
        projectDao.deleteById(projectId)
    }

    suspend fun saveProjectAsTemplate(projectId: String, templateName: String, description: String) {
        val project = projectDao.getById(projectId) ?: return
        val sections = sectionDao.getByProjectOnce(projectId).filter { !it.isInbox }
        val defs = sections.map {
            TemplateSectionDef(name = it.name, colorHex = it.colorHex, isFinalPrompts = it.isFinalPrompts)
        }
        templateDao.upsert(
            ProjectTemplateEntity(
                id = "tpl_user_${UUID.randomUUID()}",
                name = templateName.trim().ifBlank { "${project.name} (modèle)" },
                description = description.trim(),
                iconKey = project.iconKey,
                colorHex = project.colorHex,
                sectionsJson = json.encodeToString(defs),
                isBuiltIn = false,
                sortOrder = 100,
            )
        )
    }

    suspend fun saveTemplate(template: ProjectTemplateEntity) {
        templateDao.upsert(template)
    }

    suspend fun deleteTemplate(templateId: String) {
        templateDao.deleteById(templateId)
    }

    suspend fun ensureInboxSection(projectId: String): SectionEntity {
        val existing = sectionDao.getByProjectOnce(projectId).firstOrNull { it.isInbox }
        if (existing != null) return existing
        val inbox = SectionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = "Boîte de réception",
            colorHex = 0xFF64748BL,
            sortOrder = -1,
            isInbox = true,
        )
        sectionDao.upsert(inbox)
        return inbox
    }

    suspend fun ensureFinalPromptsSection(projectId: String): SectionEntity {
        val existing = sectionDao.getByProjectOnce(projectId).firstOrNull {
            it.isFinalPrompts || it.name.equals("Prompts finaux", ignoreCase = true)
        }
        if (existing != null) return existing
        val current = sectionDao.getByProjectOnce(projectId)
        val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val sec = SectionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = "Prompts finaux",
            colorHex = 0xFFC96A1BL,
            sortOrder = nextOrder,
            isFinalPrompts = true,
        )
        sectionDao.upsert(sec)
        return sec
    }

    suspend fun findOrCreateSection(projectId: String, name: String, colorHex: Long = 0xFF0E7C7BL): SectionEntity {
        val sections = sectionDao.getByProjectOnce(projectId)
        val existing = sections.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        if (existing != null) return existing
        val nextOrder = (sections.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val created = SectionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = name.trim().ifBlank { "Nouvelle rubrique" },
            colorHex = colorHex,
            sortOrder = nextOrder,
        )
        sectionDao.upsert(created)
        touchProject(projectId)
        return created
    }

    suspend fun createSection(projectId: String, name: String, colorHex: Long = 0xFF0E7C7BL): SectionEntity {
        val current = sectionDao.getByProjectOnce(projectId)
        val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val sec = SectionEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = name.trim().ifBlank { "Rubrique" },
            colorHex = colorHex,
            sortOrder = nextOrder,
        )
        sectionDao.upsert(sec)
        touchProject(projectId)
        return sec
    }

    suspend fun updateSection(section: SectionEntity) {
        sectionDao.upsert(section)
        touchProject(section.projectId)
    }

    suspend fun deleteSectionMoveBlocksToInbox(sectionId: String) {
        val sec = sectionDao.getById(sectionId) ?: return
        if (sec.isInbox) return
        val inbox = ensureInboxSection(sec.projectId)
        val blocks = blockDao.getActiveByProjectOnce(sec.projectId).filter { it.sectionId == sectionId }
        blocks.forEach { blockDao.upsert(it.copy(sectionId = inbox.id, updatedAt = System.currentTimeMillis())) }
        sectionDao.deleteById(sectionId)
        touchProject(sec.projectId)
    }

    suspend fun checkDuplicateContent(projectId: String, content: String): Boolean {
        val normalized = normalizeForDuplicate(content)
        if (normalized.isBlank()) return false
        val exact = blockDao.countDuplicateContent(projectId, content) > 0
        if (exact) return true
        return blockDao.getActiveByProjectOnce(projectId).any {
            normalizeForDuplicate(it.content) == normalized
        }
    }

    private fun normalizeForDuplicate(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    suspend fun createBlock(
        projectId: String,
        sectionId: String?,
        title: String,
        content: String,
        type: BlockType = BlockType.NOTE,
        tags: List<String> = emptyList(),
        isCollapsed: Boolean = true,
        versionNumber: Int? = null,
        usedBlockIds: List<String> = emptyList(),
    ): BlockEntity {
        val targetSectionId = sectionId ?: ensureInboxSection(projectId).id
        val existing = blockDao.getActiveByProjectOnce(projectId).filter { it.sectionId == targetSectionId }
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        val finalTitle = title.trim().ifBlank { TokenEstimator.autoTitleFromText(content) }
        val block = BlockEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            sectionId = targetSectionId,
            title = finalTitle,
            content = content,
            type = type,
            tagsCsv = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","),
            sortOrder = nextOrder,
            isCollapsed = isCollapsed,
            versionNumber = versionNumber,
            usedBlockIdsCsv = usedBlockIds.joinToString(","),
            lastContentEditAt = now,
            createdAt = now,
            updatedAt = now,
        )
        blockDao.upsert(block)
        touchProject(projectId)
        return block
    }

    suspend fun saveBlockWithVersion(
        updated: BlockEntity,
        saveVersionSnapshot: Boolean,
        versionReason: String = "Modification",
    ) {
        val old = blockDao.getById(updated.id)
        if (old != null && saveVersionSnapshot && (old.content != updated.content || old.title != updated.title)) {
            blockDao.insertVersion(
                BlockVersionEntity(
                    id = UUID.randomUUID().toString(),
                    blockId = old.id,
                    title = old.title,
                    content = old.content,
                    reason = versionReason,
                )
            )
        }
        val contentChanged = old != null && (old.content != updated.content || old.title != updated.title)
        val now = System.currentTimeMillis()
        blockDao.upsert(
            updated.copy(
                lastContentEditAt = if (contentChanged) now else updated.lastContentEditAt,
                updatedAt = now,
            )
        )
        touchProject(updated.projectId)
    }

    suspend fun restoreVersion(blockId: String, version: BlockVersionEntity) {
        val current = blockDao.getById(blockId) ?: return
        blockDao.insertVersion(
            BlockVersionEntity(
                id = UUID.randomUUID().toString(),
                blockId = current.id,
                title = current.title,
                content = current.content,
                reason = "Avant restauration",
            )
        )
        val now = System.currentTimeMillis()
        blockDao.upsert(
            current.copy(
                title = version.title,
                content = version.content,
                lastContentEditAt = now,
                updatedAt = now,
            )
        )
        touchProject(current.projectId)
    }

    suspend fun toggleCollapsed(block: BlockEntity) {
        blockDao.upsert(block.copy(isCollapsed = !block.isCollapsed))
    }

    suspend fun setAllCollapsed(projectId: String, collapsed: Boolean) {
        val blocks = blockDao.getActiveByProjectOnce(projectId)
        blockDao.upsertAll(blocks.map { it.copy(isCollapsed = collapsed) })
    }

    suspend fun togglePinned(block: BlockEntity) {
        blockDao.upsert(block.copy(isPinned = !block.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateStatuses(
        blockId: String,
        sendStatus: SendStatus? = null,
        sendDestination: SendDestination? = null,
        validityStatus: ValidityStatus? = null,
        progressStatus: ProgressStatus? = null,
    ) {
        val current = blockDao.getById(blockId) ?: return
        val now = System.currentTimeMillis()
        val nextSend = sendStatus ?: current.sendStatus
        val sentAt = when {
            sendStatus == null -> current.sentAt
            sendStatus == SendStatus.SENT -> now
            else -> null
        }
        val dest = when {
            sendStatus == null -> current.sentDestination
            sendStatus == SendStatus.SENT -> sendDestination ?: current.sentDestination ?: SendDestination.GEMINI_STUDIO
            else -> null
        }
        val lastEdit = if (sendStatus == SendStatus.SENT) now else current.lastContentEditAt
        blockDao.upsert(
            current.copy(
                sendStatus = nextSend,
                sentAt = sentAt,
                sentDestination = dest,
                validityStatus = validityStatus ?: current.validityStatus,
                progressStatus = progressStatus ?: current.progressStatus,
                lastContentEditAt = lastEdit,
                updatedAt = now,
            )
        )
        touchProject(current.projectId)
    }

    suspend fun updateSendStatus(
        block: BlockEntity,
        status: SendStatus,
        destination: SendDestination? = block.sentDestination ?: SendDestination.GEMINI_STUDIO,
    ) {
        updateStatuses(block.id, sendStatus = status, sendDestination = destination)
    }

    suspend fun cycleValidity(block: BlockEntity) {
        val next = when (block.validityStatus) {
            ValidityStatus.TO_VERIFY -> ValidityStatus.VALID
            ValidityStatus.VALID -> ValidityStatus.INVALID
            ValidityStatus.INVALID -> ValidityStatus.TO_VERIFY
        }
        updateStatuses(block.id, validityStatus = next)
    }

    suspend fun setValidity(block: BlockEntity, validity: ValidityStatus) {
        updateStatuses(block.id, validityStatus = validity)
    }

    suspend fun cycleProgress(block: BlockEntity) {
        val next = when (block.progressStatus) {
            ProgressStatus.TODO -> ProgressStatus.IN_PROGRESS
            ProgressStatus.IN_PROGRESS -> ProgressStatus.DONE
            ProgressStatus.DONE -> ProgressStatus.TODO
        }
        updateStatuses(block.id, progressStatus = next)
    }

    suspend fun setProgress(block: BlockEntity, progress: ProgressStatus) {
        updateStatuses(block.id, progressStatus = progress)
    }

    suspend fun duplicateBlock(block: BlockEntity): BlockEntity {
        return createBlock(
            projectId = block.projectId,
            sectionId = block.sectionId,
            title = "${block.title} (copie)",
            content = block.content,
            type = block.type,
            tags = block.tags,
            isCollapsed = false,
        )
    }

    suspend fun moveBlocksToSection(blockIds: Set<String>, targetSectionId: String) {
        val now = System.currentTimeMillis()
        val touchedProjects = mutableSetOf<String>()
        blockIds.forEach { id ->
            val b = blockDao.getById(id) ?: return@forEach
            blockDao.upsert(b.copy(sectionId = targetSectionId, updatedAt = now))
            touchedProjects.add(b.projectId)
        }
        touchedProjects.forEach { touchProject(it) }
    }

    suspend fun moveBlockRelative(block: BlockEntity, direction: Int) {
        val siblings = blockDao.getActiveByProjectOnce(block.projectId)
            .filter { it.sectionId == block.sectionId && it.isPinned == block.isPinned }
            .sortedWith(compareBy({ it.sortOrder }, { it.updatedAt }))
        val idx = siblings.indexOfFirst { it.id == block.id }
        val targetIdx = idx + direction
        if (idx < 0 || targetIdx !in siblings.indices) return
        val reordered = siblings.toMutableList()
        val moved = reordered.removeAt(idx)
        reordered.add(targetIdx, moved)
        blockDao.upsertAll(reordered.mapIndexed { i, b -> b.copy(sortOrder = i) })
    }

    suspend fun reorderBlocksInSection(projectId: String, sectionId: String?, orderedIds: List<String>) {
        val all = blockDao.getActiveByProjectOnce(projectId).associateBy { it.id }
        val updates = orderedIds.mapIndexedNotNull { idx, id ->
            all[id]?.copy(sectionId = sectionId, sortOrder = idx)
        }
        if (updates.isNotEmpty()) blockDao.upsertAll(updates)
    }

    suspend fun mergeBlocks(blocks: List<BlockEntity>): BlockEntity? {
        if (blocks.size < 2) return null
        val first = blocks.first()
        val mergedTitle = blocks.joinToString(" + ") { it.title }.take(70)
        val mergedContent = blocks.joinToString("\n\n---\n\n") { "### ${it.title}\n${it.content}" }
        val mergedTags = blocks.flatMap { it.tags }.distinct()
        val created = createBlock(
            projectId = first.projectId,
            sectionId = first.sectionId,
            title = mergedTitle,
            content = mergedContent,
            type = first.type,
            tags = mergedTags,
            isCollapsed = false,
        )
        softDeleteBlocks(blocks.map { it.id }.toSet())
        return created
    }

    suspend fun softDeleteBlocks(ids: Set<String>) {
        val now = System.currentTimeMillis()
        val touchedProjects = mutableSetOf<String>()
        ids.forEach { id ->
            val b = blockDao.getById(id) ?: return@forEach
            blockDao.upsert(b.copy(isDeleted = true, deletedAt = now, updatedAt = now))
            touchedProjects.add(b.projectId)
        }
        touchedProjects.forEach { touchProject(it) }
    }

    suspend fun restoreFromTrash(blockId: String) {
        val b = blockDao.getById(blockId) ?: return
        blockDao.upsert(b.copy(isDeleted = false, deletedAt = null, updatedAt = System.currentTimeMillis()))
        touchProject(b.projectId)
    }

    suspend fun deleteForever(blockId: String) {
        blockDao.deleteForeverById(blockId)
    }

    suspend fun emptyTrash() {
        blockDao.emptyTrash()
    }

    suspend fun saveFinalPrompt(
        projectId: String,
        content: String,
        usedBlockIds: List<String>,
        isUpdateMode: Boolean,
        lengthLabel: String,
    ): BlockEntity {
        val section = ensureFinalPromptsSection(projectId)
        val latest = blockDao.getLatestFinalPrompt(projectId)
        val nextVersion = (latest?.versionNumber ?: 0) + 1
        val prefix = if (isUpdateMode) "Prompt de mise à jour" else "Prompt final"
        return createBlock(
            projectId = projectId,
            sectionId = section.id,
            title = "$prefix v$nextVersion ($lengthLabel)",
            content = content,
            type = BlockType.PROMPT,
            tags = listOf("prompt-final", "v$nextVersion"),
            isCollapsed = false,
            versionNumber = nextVersion,
            usedBlockIds = usedBlockIds,
        )
    }

    suspend fun restoreUndoSnapshot(snapshot: UndoSnapshot) {
        snapshot.createdBlockIds.forEach { blockDao.deleteForeverById(it) }
        snapshot.createdSectionIds.forEach { sectionDao.deleteById(it) }
        if (snapshot.previousSections.isNotEmpty()) sectionDao.upsertAll(snapshot.previousSections)
        if (snapshot.previousBlocks.isNotEmpty()) blockDao.upsertAll(snapshot.previousBlocks)
    }

    fun formatBlocksForCopy(blocks: List<BlockEntity>): String {
        return blocks.joinToString("\n\n────────────────────────\n\n") { b ->
            "# ${b.title}\n${b.content.trim()}"
        }
    }

    private suspend fun touchProject(projectId: String) {
        val p = projectDao.getById(projectId) ?: return
        projectDao.update(p.copy(updatedAt = System.currentTimeMillis()))
    }
}
