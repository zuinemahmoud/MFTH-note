package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.BlockEntity
import com.example.data.model.DiscoverModelsResult
import com.example.data.model.DiscoveredModel
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.data.prefs.UserPrefs
import com.example.data.security.CryptoManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class SettingsUiState(
    val prefs: UserPrefs = UserPrefs(),
    val providers: List<AiProviderEntity> = emptyList(),
    val models: List<AiModelEntity> = emptyList(),
    val actions: List<AiActionEntity> = emptyList(),
    val templates: List<ProjectTemplateEntity> = emptyList(),
    val trashBlocks: List<BlockEntity> = emptyList(),
    val discoveringProviderId: String? = null,
    val discoveredModels: List<DiscoveredModel> = emptyList(),
    val discoveryResultMeta: DiscoverModelsResult? = null,
    val testingModelId: String? = null,
    val statusMessage: String? = null,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val discoveringProviderId = MutableStateFlow<String?>(null)
    private val discoveredModels = MutableStateFlow<List<DiscoveredModel>>(emptyList())
    private val discoveryMeta = MutableStateFlow<DiscoverModelsResult?>(null)
    private val testingModelId = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        container.prefs.prefsFlow,
        container.aiSettingsRepository.providers,
        container.aiSettingsRepository.models,
        container.aiSettingsRepository.actions,
        combine(
            container.plannerRepository.allTemplates,
            container.plannerRepository.trashBlocks,
            discoveringProviderId,
            discoveredModels,
            combine(discoveryMeta, testingModelId, statusMessage) { m, t, s -> Triple(m, t, s) },
        ) { tpls, trash, discId, discList, (meta, testId, msg) ->
            ExtraBundle(tpls, trash, discId, discList, meta, testId, msg)
        },
    ) { prefs, providers, models, actions, extra ->
        SettingsUiState(
            prefs = prefs,
            providers = providers,
            models = models,
            actions = actions,
            templates = extra.templates,
            trashBlocks = extra.trash,
            discoveringProviderId = extra.discId,
            discoveredModels = extra.discList,
            discoveryResultMeta = extra.meta,
            testingModelId = extra.testId,
            statusMessage = extra.msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    private data class ExtraBundle(
        val templates: List<ProjectTemplateEntity>,
        val trash: List<BlockEntity>,
        val discId: String?,
        val discList: List<DiscoveredModel>,
        val meta: DiscoverModelsResult?,
        val testId: String?,
        val msg: String?,
    )

    fun clearMessage() { statusMessage.value = null }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.prefs.setThemeMode(mode) }
    }

    fun setAutoMarkSent(enabled: Boolean) {
        viewModelScope.launch { container.prefs.setAutoMarkSentOnCopy(enabled) }
    }

    fun setTimeoutSec(sec: Int) {
        viewModelScope.launch { container.prefs.setTimeoutSec(sec) }
    }

    fun setPreferredModel(slot: AiActionSlot, modelId: String?) {
        viewModelScope.launch { container.prefs.setPreferredModel(slot, modelId) }
    }

    fun maskedKey(provider: AiProviderEntity): String {
        val plain = CryptoManager.decrypt(provider.encryptedApiKey)
        return CryptoManager.maskForDisplay(plain)
    }

    fun saveProvider(
        id: String?,
        name: String,
        type: ProviderType,
        baseUrl: String,
        plainApiKey: String?,
        customHeadersJson: String,
        onSaved: (AiProviderEntity) -> Unit = {},
    ) {
        viewModelScope.launch {
            val saved = container.aiSettingsRepository.saveProvider(id, name, type, baseUrl, plainApiKey, customHeadersJson)
            statusMessage.value = "Fournisseur « ${saved.name} » enregistré (clé chiffrée Keystore)."
            onSaved(saved)
        }
    }

    fun toggleProviderEnabled(provider: AiProviderEntity) {
        viewModelScope.launch {
            container.aiSettingsRepository.saveProvider(
                id = provider.id,
                name = provider.name,
                type = provider.type,
                baseUrl = provider.baseUrl,
                plainApiKey = null,
                customHeadersJson = provider.customHeadersJson,
                isEnabled = !provider.isEnabled,
            )
        }
    }

    fun deleteProvider(providerId: String) {
        viewModelScope.launch { container.aiSettingsRepository.deleteProvider(providerId) }
    }

    fun discoverModels(provider: AiProviderEntity) {
        discoveringProviderId.value = provider.id
        discoveredModels.value = emptyList()
        discoveryMeta.value = null
        viewModelScope.launch {
            val res = container.aiClient.discoverModels(provider)
            discoveryMeta.value = res
            discoveredModels.value = res.models
            if (res.errorFr != null) {
                statusMessage.value = res.errorFr
            }
        }
    }

    fun applySuggestedUrl(provider: AiProviderEntity, suggestedUrl: String) {
        viewModelScope.launch {
            container.aiSettingsRepository.saveProvider(
                id = provider.id,
                name = provider.name,
                type = provider.type,
                baseUrl = suggestedUrl,
                plainApiKey = null,
                customHeadersJson = provider.customHeadersJson,
                isEnabled = provider.isEnabled,
            )
            discoveryMeta.value = discoveryMeta.value?.copy(suggestedBaseUrl = null)
            statusMessage.value = "URL mise à jour : $suggestedUrl"
        }
    }

    fun toggleDiscoveredModel(modelId: String) {
        discoveredModels.value = discoveredModels.value.map {
            if (it.modelId == modelId) it.copy(selected = !it.selected) else it
        }
    }

    fun addSelectedDiscoveredModels() {
        val pId = discoveringProviderId.value ?: return
        val chosen = discoveredModels.value.filter { it.selected }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            container.aiSettingsRepository.addModels(pId, chosen.map { it.modelId to it.displayName })
            statusMessage.value = "${chosen.size} modèle(s) ajouté(s) à la chaîne de secours."
            closeDiscovery()
        }
    }

    fun closeDiscovery() {
        discoveringProviderId.value = null
        discoveredModels.value = emptyList()
        discoveryMeta.value = null
    }

    fun addManualModel(providerId: String, modelId: String, displayName: String) {
        if (modelId.isBlank()) return
        viewModelScope.launch {
            container.aiSettingsRepository.addModels(providerId, listOf(modelId to displayName))
            statusMessage.value = "Modèle « $modelId » ajouté."
        }
    }

    fun toggleModelEnabled(model: AiModelEntity) {
        viewModelScope.launch { container.aiSettingsRepository.updateModel(model.copy(isEnabled = !model.isEnabled)) }
    }

    fun moveModelPriority(modelId: String, direction: Int) {
        viewModelScope.launch { container.aiSettingsRepository.moveModelPriority(modelId, direction) }
    }

    fun deleteModel(modelId: String) {
        viewModelScope.launch { container.aiSettingsRepository.deleteModel(modelId) }
    }

    fun testModel(provider: AiProviderEntity, model: AiModelEntity) {
        testingModelId.value = model.id
        viewModelScope.launch {
            val (ok, latencyAndMsg) = container.aiClient.testModel(provider, model)
            container.aiSettingsRepository.updateModel(
                model.copy(
                    lastTestSuccess = ok,
                    lastTestLatencyMs = latencyAndMsg.first,
                    lastTestMessage = latencyAndMsg.second,
                    lastTestAt = System.currentTimeMillis(),
                )
            )
            statusMessage.value = "${model.displayName} : ${latencyAndMsg.second}"
            testingModelId.value = null
        }
    }

    fun saveAction(
        id: String?,
        name: String,
        instruction: String,
        slot: AiActionSlot,
    ) {
        viewModelScope.launch {
            val existing = uiState.value.actions.firstOrNull { it.id == id }
            container.aiSettingsRepository.saveAction(
                AiActionEntity(
                    id = id ?: "act_user_${UUID.randomUUID()}",
                    name = name.trim().ifBlank { "Action IA" },
                    instruction = instruction.trim(),
                    iconKey = existing?.iconKey ?: "auto_awesome",
                    isBuiltIn = existing?.isBuiltIn ?: false,
                    preferredSlot = slot.key,
                    sortOrder = existing?.sortOrder ?: (uiState.value.actions.size + 1),
                )
            )
        }
    }

    fun deleteAction(id: String) {
        viewModelScope.launch { container.aiSettingsRepository.deleteAction(id) }
    }

    fun saveTemplate(template: ProjectTemplateEntity) {
        viewModelScope.launch { container.plannerRepository.saveTemplate(template) }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch { container.plannerRepository.deleteTemplate(id) }
    }

    fun restoreFromTrash(blockId: String) {
        viewModelScope.launch { container.plannerRepository.restoreFromTrash(blockId) }
    }

    fun deleteForever(blockId: String) {
        viewModelScope.launch { container.plannerRepository.deleteForever(blockId) }
    }

    fun emptyTrash() {
        viewModelScope.launch { container.plannerRepository.emptyTrash() }
    }

    suspend fun exportAllJson(): String = container.backupRepository.exportFullJson()
    suspend fun exportAllMarkdown(): String = container.backupRepository.exportAllMarkdown()

    fun importBackupJson(rawJson: String, replaceExisting: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = container.backupRepository.importJson(rawJson, replaceExisting)
            val msg = res.getOrElse { "Échec de l'import : ${it.localizedMessage ?: "JSON invalide"}" }
            statusMessage.value = msg
            onDone(msg)
        }
    }
}
