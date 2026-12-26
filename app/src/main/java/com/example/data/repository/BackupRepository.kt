package com.example.data.repository

import com.example.data.db.AiDao
import com.example.data.db.BlockDao
import com.example.data.db.ChatDao
import com.example.data.db.ClipboardDao
import com.example.data.db.ProjectDao
import com.example.data.db.SectionDao
import com.example.data.db.TemplateDao
import com.example.data.model.BackupPayload
import com.example.data.model.ProviderMetaExport
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Exporte et importe les données en JSON et Markdown.
 * GARANTIE DE SÉCURITÉ : aucune clé API ni en-tête personnalisé n'est inclus dans les exports.
 */
class BackupRepository(
    private val projectDao: ProjectDao,
    private val sectionDao: SectionDao,
    private val blockDao: BlockDao,
    private val aiDao: AiDao,
    private val templateDao: TemplateDao,
    private val chatDao: ChatDao,
    private val clipboardDao: ClipboardDao? = null,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportFullJson(): String {
        val providersMeta = aiDao.getProvidersOnce().map {
            ProviderMetaExport(
                id = it.id,
                name = it.name,
                type = it.type,
                baseUrl = it.baseUrl,
                isEnabled = it.isEnabled,
            )
        }
        val payload = BackupPayload(
            projects = projectDao.getAllOnce(),
            sections = sectionDao.getAllOnce(),
            blocks = blockDao.getAllOnce(),
            versions = blockDao.getAllVersionsOnce(),
            actions = aiDao.getActionsOnce(),
            templates = templateDao.getAllOnce().filter { !it.isBuiltIn },
            chatMessages = chatDao.getAllOnce(),
            clipboardEntries = clipboardDao?.getAllOnce().orEmpty(),
            providersMeta = providersMeta,
        )
        return json.encodeToString(payload)
    }

    suspend fun exportProjectJson(projectId: String): String {
        val project = projectDao.getById(projectId) ?: return "{}"
        val sections = sectionDao.getByProjectOnce(projectId)
        val blocks = blockDao.getAllOnce().filter { it.projectId == projectId }
        val blockIds = blocks.map { it.id }.toSet()
        val versions = blockDao.getAllVersionsOnce().filter { it.blockId in blockIds }
        val chats = chatDao.getAllOnce().filter { it.projectId == projectId }
        val payload = BackupPayload(
            projects = listOf(project),
            sections = sections,
            blocks = blocks,
            versions = versions,
            chatMessages = chats,
        )
        return json.encodeToString(payload)
    }

    suspend fun exportProjectMarkdown(projectId: String): String {
        val project = projectDao.getById(projectId) ?: return ""
        val sections = sectionDao.getByProjectOnce(projectId)
        val blocks = blockDao.getActiveByProjectOnce(projectId)
        val bySection = blocks.groupBy { it.sectionId }

        return buildString {
            appendLine("# ${project.name}")
            if (project.objective.isNotBlank()) {
                appendLine()
                appendLine("> ${project.objective}")
            }
            appendLine()
            sections.forEach { sec ->
                val list = bySection[sec.id].orEmpty()
                if (list.isEmpty()) return@forEach
                appendLine("## ${sec.name}")
                appendLine()
                list.forEach { b ->
                    appendLine("### ${b.title}")
                    appendLine("*Type : ${b.type.labelFr} · Envoi : ${b.sendStatus.labelFr} · Validité : ${b.validityStatus.labelFr} · Avancement : ${b.progressStatus.labelFr}*")
                    if (b.tags.isNotEmpty()) appendLine("*Tags : ${b.tags.joinToString(", ")}*")
                    appendLine()
                    appendLine(b.content.trim())
                    appendLine()
                    appendLine("---")
                    appendLine()
                }
            }
        }.trim()
    }

    suspend fun exportAllMarkdown(): String {
        val projects = projectDao.getAllOnce()
        return projects.map { exportProjectMarkdown(it.id) }
            .joinToString("\n\n========================================\n\n")
    }

    suspend fun importJson(rawJson: String, replaceExisting: Boolean): Result<String> {
        val cleaned = rawJson.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Le fichier ou texte JSON est vide."))
        }
        return runCatching {
            val payload = runCatching { json.decodeFromString<BackupPayload>(cleaned) }
                .getOrElse { throw IllegalArgumentException("Format JSON non reconnu (sauvegarde MFTH Planner attendue).") }
            if (replaceExisting) {
                projectDao.deleteAll()
            }
            if (payload.templates.isNotEmpty()) templateDao.upsertAll(payload.templates)
            if (payload.actions.isNotEmpty()) aiDao.upsertActions(payload.actions)
            if (payload.projects.isNotEmpty()) projectDao.upsertAll(payload.projects)
            if (payload.sections.isNotEmpty()) sectionDao.upsertAll(payload.sections)
            if (payload.blocks.isNotEmpty()) blockDao.upsertAll(payload.blocks)
            if (payload.versions.isNotEmpty()) blockDao.insertVersions(payload.versions)
            if (payload.chatMessages.isNotEmpty()) chatDao.insertAll(payload.chatMessages)
            if (payload.clipboardEntries.isNotEmpty()) clipboardDao?.upsertAll(payload.clipboardEntries)

            val clipSuffix = if (payload.clipboardEntries.isNotEmpty()) ", ${payload.clipboardEntries.size} extrait(s) presse-papiers" else ""
            "${payload.projects.size} projet(s), ${payload.sections.size} rubrique(s), ${payload.blocks.size} bloc(s)$clipSuffix importés."
        }
    }
}
