package com.example.data.repository

import com.example.data.ai.UrlUtils
import com.example.data.db.AiDao
import com.example.data.db.ChatDao
import com.example.data.model.AiActionEntity
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ProviderType
import com.example.data.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class AiSettingsRepository(
    private val aiDao: AiDao,
    private val chatDao: ChatDao,
) {
    val providers: Flow<List<AiProviderEntity>> = aiDao.observeProviders()
    val models: Flow<List<AiModelEntity>> = aiDao.observeModels()
    val actions: Flow<List<AiActionEntity>> = aiDao.observeActions()

    fun observeChat(projectId: String): Flow<List<ChatMessageEntity>> = chatDao.observeByProject(projectId)

    suspend fun getProvidersOnce(): List<AiProviderEntity> = aiDao.getProvidersOnce()
    suspend fun getModelsOnce(): List<AiModelEntity> = aiDao.getModelsOnce()

    suspend fun saveProvider(
        id: String?,
        name: String,
        type: ProviderType,
        baseUrl: String,
        plainApiKey: String?,
        customHeadersJson: String,
        isEnabled: Boolean = true,
    ): AiProviderEntity {
        val existing = id?.let { aiDao.getProviderById(it) }
        val encrypted = when {
            plainApiKey == null -> existing?.encryptedApiKey.orEmpty() // conserver l'existant
            plainApiKey.isBlank() -> ""
            else -> CryptoManager.encrypt(plainApiKey.trim())
        }
        val entity = AiProviderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Fournisseur IA" },
            type = type,
            baseUrl = UrlUtils.normalizeWithScheme(baseUrl),
            encryptedApiKey = encrypted,
            customHeadersJson = customHeadersJson.trim().ifBlank { "{}" },
            isEnabled = isEnabled,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        aiDao.upsertProvider(entity)
        return entity
    }

    suspend fun deleteProvider(providerId: String) {
        aiDao.deleteProviderById(providerId)
    }

    suspend fun addModels(providerId: String, items: List<Pair<String, String>>) {
        addModelsCount(providerId, items)
    }

    suspend fun addModelsCount(providerId: String, items: List<Pair<String, String>>): Int {
        val existing = aiDao.getModelsOnce()
        var nextPriority = (existing.maxOfOrNull { it.priority } ?: -1) + 1
        val existingKeys = existing.map { "${it.providerId}:${it.modelId.lowercase()}" }.toMutableSet()
        val toInsert = items.mapNotNull { (modelId, display) ->
            val cleanId = modelId.trim()
            if (cleanId.isEmpty()) return@mapNotNull null
            val key = "$providerId:${cleanId.lowercase()}"
            if (!existingKeys.add(key)) return@mapNotNull null
            AiModelEntity(
                id = UUID.randomUUID().toString(),
                providerId = providerId,
                modelId = cleanId,
                displayName = display.trim().ifBlank { cleanId },
                priority = nextPriority++,
            )
        }
        if (toInsert.isNotEmpty()) aiDao.upsertModels(toInsert)
        return toInsert.size
    }

    suspend fun updateModel(model: AiModelEntity) {
        aiDao.upsertModel(model)
    }

    suspend fun deleteModel(modelId: String) {
        aiDao.deleteModelById(modelId)
    }

    suspend fun moveModelPriority(modelId: String, direction: Int) {
        val list = aiDao.getModelsOnce().sortedWith(compareBy({ it.priority }, { it.displayName })).toMutableList()
        val idx = list.indexOfFirst { it.id == modelId }
        val target = idx + direction
        if (idx < 0 || target !in list.indices) return
        val moved = list.removeAt(idx)
        list.add(target, moved)
        aiDao.upsertModels(list.mapIndexed { i, m -> m.copy(priority = i) })
    }

    suspend fun saveAction(action: AiActionEntity) {
        aiDao.upsertAction(action)
    }

    suspend fun saveActions(actions: List<AiActionEntity>) {
        aiDao.upsertActions(actions)
    }

    suspend fun deleteAction(actionId: String) {
        aiDao.deleteActionById(actionId)
    }

    suspend fun addChatMessage(message: ChatMessageEntity) {
        chatDao.insert(message)
    }

    suspend fun markChatApplied(messageId: String, applied: Boolean) {
        chatDao.markProposalsApplied(messageId, applied)
    }

    suspend fun clearProjectChat(projectId: String) {
        chatDao.clearProject(projectId)
    }
}
