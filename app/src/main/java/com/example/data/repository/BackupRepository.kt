package com.example.data.repository

import com.example.data.db.AiDao
import com.example.data.db.BlockDao
import com.example.data.db.ChatDao
import com.example.data.db.ClipboardDao
import com.example.data.db.ProjectDao
import com.example.data.db.SectionDao
import com.example.data.db.SeedData
import com.example.data.db.TemplateDao
import com.example.data.model.AiActionEntity
import com.example.data.model.BackupPayload
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.PromptPreset
import com.example.data.model.ProviderMetaExport
import com.example.data.prefs.AppPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Exporte et importe les données, réglages (sans secrets), presets et modèles en JSON et Markdown.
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
    private val prefs: AppPreferences? = null,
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
            promptPresets = prefs?.exportUserPromptPresets().orEmpty(),
            settings = prefs?.exportSettingsBackup(),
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
            if (payload.templates.isNotEmpty()) {
                val mergedTpls = mergeTemplatesWithoutDuplicates(
                    existing = templateDao.getAllOnce(),
                    incoming = payload.templates,
                )
                if (mergedTpls.isNotEmpty()) templateDao.upsertAll(mergedTpls)
            }
            if (payload.actions.isNotEmpty()) {
                val mergedActs = mergeActionsWithoutDuplicates(
                    existing = aiDao.getActionsOnce(),
                    incoming = payload.actions,
                )
                if (mergedActs.isNotEmpty()) aiDao.upsertActions(mergedActs)
            }
            if (payload.projects.isNotEmpty()) projectDao.upsertAll(payload.projects)
            if (payload.sections.isNotEmpty()) sectionDao.upsertAll(payload.sections)
            if (payload.blocks.isNotEmpty()) blockDao.upsertAll(payload.blocks)
            if (payload.versions.isNotEmpty()) blockDao.insertVersions(payload.versions)
            if (payload.chatMessages.isNotEmpty()) chatDao.insertAll(payload.chatMessages)
            if (payload.clipboardEntries.isNotEmpty()) clipboardDao?.upsertAll(payload.clipboardEntries)

            if (prefs != null) {
                if (payload.promptPresets.isNotEmpty() || replaceExisting) {
                    val base = if (replaceExisting) emptyList() else prefs.exportUserPromptPresets()
                    val merged = if (replaceExisting) {
                        val builtInIds = SeedData.defaultPromptPresets.map { it.id }.toSet()
                        mergePromptPresetsWithoutDuplicates(
                            existing = SeedData.defaultPromptPresets,
                            incoming = payload.promptPresets,
                        ).filter { !it.isBuiltIn && it.id !in builtInIds }
                    } else {
                        mergeUserPresets(base, payload.promptPresets)
                    }
                    prefs.setUserPromptPresets(merged)
                }
                payload.settings?.let {
                    prefs.applySettingsBackup(it, mergeFavorites = !replaceExisting)
                }
            }

            val extras = buildList {
                if (payload.clipboardEntries.isNotEmpty()) add("${payload.clipboardEntries.size} extrait(s)")
                if (payload.promptPresets.isNotEmpty()) add("${payload.promptPresets.size} preset(s)")
                if (payload.settings != null) add("réglages")
            }
            val suffix = if (extras.isEmpty()) "" else ", ${extras.joinToString(", ")}"
            "${payload.projects.size} projet(s), ${payload.sections.size} rubrique(s), ${payload.blocks.size} bloc(s)$suffix importés."
        }
    }

    private fun mergeUserPresets(existing: List<PromptPreset>, incoming: List<PromptPreset>): List<PromptPreset> {
        val byId = existing.associateBy { it.id }.toMutableMap()
        val builtInIds = SeedData.defaultPromptPresets.map { it.id }.toSet()
        val seenKeys = (existing + SeedData.defaultPromptPresets)
            .map { "${it.title.trim().lowercase()}::${it.content.trim().lowercase()}" }
            .toMutableSet()
        incoming.forEach { item ->
            if (item.id in builtInIds) return@forEach
            val key = "${item.title.trim().lowercase()}::${item.content.trim().lowercase()}"
            if (item.id in byId || key !in seenKeys) {
                byId[item.id] = item.copy(isBuiltIn = false)
                seenKeys.add(key)
            }
        }
        return byId.values.toList()
    }

    companion object {
        fun mergeTemplatesWithoutDuplicates(
            existing: List<ProjectTemplateEntity>,
            incoming: List<ProjectTemplateEntity>,
        ): List<ProjectTemplateEntity> {
            val seenIds = existing.map { it.id }.toMutableSet()
            val seenFingerprints = existing.map { "${it.name.trim().lowercase()}::${it.sectionsJson}" }.toMutableSet()
            val result = mutableListOf<ProjectTemplateEntity>()
            val existingIds = seenIds.toSet()
            for (tpl in incoming) {
                val fp = "${tpl.name.trim().lowercase()}::${tpl.sectionsJson}"
                if (tpl.id in existingIds || (tpl.id !in seenIds && fp !in seenFingerprints)) {
                    result.add(tpl)
                    seenIds.add(tpl.id)
                    seenFingerprints.add(fp)
                }
            }
            return result
        }

        fun mergeActionsWithoutDuplicates(
            existing: List<AiActionEntity>,
            incoming: List<AiActionEntity>,
        ): List<AiActionEntity> {
            val seenIds = existing.map { it.id }.toMutableSet()
            val seenFingerprints = existing.map { "${it.name.trim().lowercase()}::${it.instruction.trim().lowercase()}" }.toMutableSet()
            val result = mutableListOf<AiActionEntity>()
            val existingIds = seenIds.toSet()
            for (act in incoming) {
                val fp = "${act.name.trim().lowercase()}::${act.instruction.trim().lowercase()}"
                if (act.id in existingIds || (act.id !in seenIds && fp !in seenFingerprints)) {
                    result.add(act)
                    seenIds.add(act.id)
                    seenFingerprints.add(fp)
                }
            }
            return result
        }

        fun mergePromptPresetsWithoutDuplicates(
            existing: List<PromptPreset>,
            incoming: List<PromptPreset>,
        ): List<PromptPreset> {
            val byId = existing.associateBy { it.id }.toMutableMap()
            val existingFingerprints = existing.map { "${it.title.trim().lowercase()}::${it.content.trim().lowercase()}" }.toMutableSet()
            incoming.forEach { preset ->
                val fp = "${preset.title.trim().lowercase()}::${preset.content.trim().lowercase()}"
                if (preset.id in byId || fp !in existingFingerprints) {
                    byId[preset.id] = preset
                    existingFingerprints.add(fp)
                }
            }
            return byId.values.toList()
        }
    }
}
