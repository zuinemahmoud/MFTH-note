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
import com.example.data.model.ThemePalette
import com.example.data.prefs.UserPrefs
import com.example.data.security.CryptoManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
    val isTestingChain: Boolean = false,
    val chainTestSummary: String? = null,
    val isOnline: Boolean = true,
    val clipboardCount: Int = 0,
    val statusMessage: String? = null,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true }
    private val discoveringProviderId = MutableStateFlow<String?>(null)
    private val discoveredModels = MutableStateFlow<List<DiscoveredModel>>(emptyList())
    private val discoveryMeta = MutableStateFlow<DiscoverModelsResult?>(null)
    private val testingModelId = MutableStateFlow<String?>(null)
    private val isTestingChain = MutableStateFlow(false)
    private val chainTestSummary = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val chainFlow = combine(
        isTestingChain,
        chainTestSummary,
        container.networkMonitor.isOnlineFlow,
        container.clipboardRepository.activeCount,
    ) { testing, sum, online, clipCount -> ChainMeta(testing, sum, online, clipCount) }

    private data class ChainMeta(
        val testing: Boolean,
        val summary: String?,
        val online: Boolean,
        val clipboardCount: Int,
    )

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
            combine(discoveryMeta, testingModelId, statusMessage, chainFlow) { m, t, s, c ->
                MetaBundle(m, t, s, c)
            },
        ) { tpls, trash, discId, discList, meta ->
            ExtraBundle(tpls, trash, discId, discList, meta)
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
            discoveryResultMeta = extra.meta.discMeta,
            testingModelId = extra.meta.testId,
            statusMessage = extra.meta.msg,
            isTestingChain = extra.meta.chain.testing,
            chainTestSummary = extra.meta.chain.summary,
            isOnline = extra.meta.chain.online,
            clipboardCount = extra.meta.chain.clipboardCount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    private data class MetaBundle(
        val discMeta: DiscoverModelsResult?,
        val testId: String?,
        val msg: String?,
        val chain: ChainMeta,
    )

    private data class ExtraBundle(
        val templates: List<ProjectTemplateEntity>,
        val trash: List<BlockEntity>,
        val discId: String?,
        val discList: List<DiscoveredModel>,
        val meta: MetaBundle,
    )

    fun clearMessage() { statusMessage.value = null }
    fun clearChainSummary() { chainTestSummary.value = null }

    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { container.prefs.setThemeMode(mode) } }
    fun setThemePalette(palette: ThemePalette) { viewModelScope.launch { container.prefs.setThemePalette(palette) } }
    fun setAutoMarkSent(enabled: Boolean) { viewModelScope.launch { container.prefs.setAutoMarkSentOnCopy(enabled) } }
    fun setVibrateOnCopy(enabled: Boolean) { viewModelScope.launch { container.prefs.setVibrateOnCopy(enabled) } }
    fun setTimeoutSec(sec: Int) { viewModelScope.launch { container.prefs.setTimeoutSec(sec) } }
    fun setAiTemperature(temp: Float) { viewModelScope.launch { container.prefs.setAiTemperature(temp) } }
    fun setAiMaxTokens(tokens: Int) { viewModelScope.launch { container.prefs.setAiMaxTokens(tokens) } }

    fun setPreferredModel(slot: AiActionSlot, modelId: String?) {
        viewModelScope.launch { container.prefs.setPreferredModel(slot, modelId) }
    }

    fun maskedKey(provider: AiProviderEntity): String {
        val plain = CryptoManager.decrypt(provider.encryptedApiKey)
        return CryptoManager.maskForDisplay(plain)
    }

    fun validateHeadersJson(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "{}") return true
        return runCatching { json.decodeFromString<Map<String, String>>(trimmed) }.isSuccess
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
        if (!validateHeadersJson(customHeadersJson)) {
            statusMessage.value = "En-têtes personnalisés JSON invalides (format attendu : {\"Clé\":\"Valeur\"})."
            return
        }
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

    fun selectAllDiscovered(filteredIds: Set<String>) {
        discoveredModels.value = discoveredModels.value.map {
            if (it.modelId in filteredIds) it.copy(selected = true) else it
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

    fun testAllActiveModels() {
        val current = uiState.value
        val providerMap = current.providers.filter { it.isEnabled }.associateBy { it.id }
        val activeModels = current.models.filter { it.isEnabled && it.providerId in providerMap }
        if (activeModels.isEmpty()) {
            statusMessage.value = "Aucun modèle actif à tester."
            return
        }
        isTestingChain.value = true
        chainTestSummary.value = null
        viewModelScope.launch {
            val lines = mutableListOf<String>()
            var okCount = 0
            activeModels.forEach { m ->
                val p = providerMap[m.providerId] ?: return@forEach
                testingModelId.value = m.id
                val (ok, latAndMsg) = container.aiClient.testModel(p, m, timeoutSec = 25)
                if (ok) okCount++
                container.aiSettingsRepository.updateModel(
                    m.copy(
                        lastTestSuccess = ok,
                        lastTestLatencyMs = latAndMsg.first,
                        lastTestMessage = latAndMsg.second,
                        lastTestAt = System.currentTimeMillis(),
                    )
                )
                val icon = if (ok) "OK" else "ÉCHEC"
                lines.add("[$icon] ${m.displayName} (${p.name}) — ${latAndMsg.second}")
            }
            testingModelId.value = null
            isTestingChain.value = false
            chainTestSummary.value = "Bilan : $okCount/${activeModels.size} modèle(s) opérationnel(s)\n\n" + lines.joinToString("\n")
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

    fun duplicateAction(action: AiActionEntity) {
        viewModelScope.launch {
            container.aiSettingsRepository.saveAction(
                action.copy(
                    id = "act_user_${UUID.randomUUID()}",
                    name = "${action.name} (copie)",
                    isBuiltIn = false,
                    sortOrder = uiState.value.actions.size + 1,
                )
            )
            statusMessage.value = "Action dupliquée."
        }
    }

    fun saveTemplate(template: ProjectTemplateEntity) {
        viewModelScope.launch { container.plannerRepository.saveTemplate(template) }
    }

    fun createOrUpdateTemplate(
        id: String?,
        name: String,
        description: String,
        sectionNames: List<String>,
    ) {
        val cleanedSections = sectionNames.map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("Boîte de réception") }
        val palette = listOf(0xFF2B3A67L, 0xFF0E7C7BL, 0xFFD97706L, 0xFF1F6A52L, 0xFF5E3F8CL, 0xFFBA4A4FL)
        val defs = cleanedSections.mapIndexed { idx, sName ->
            com.example.data.model.TemplateSectionDef(
                name = sName,
                colorHex = palette[idx % palette.size],
                isFinalPrompts = sName.equals("Prompts finaux", ignoreCase = true),
            )
        }
        val sectionsJson = json.encodeToString(defs)
        val existing = uiState.value.templates.firstOrNull { it.id == id }
        val entity = ProjectTemplateEntity(
            id = existing?.id ?: "tpl_user_${UUID.randomUUID()}",
            name = name.trim().ifBlank { existing?.name ?: "Modèle personnalisé" },
            description = description.trim(),
            iconKey = existing?.iconKey ?: "apps",
            colorHex = existing?.colorHex ?: 0xFF2B3A67L,
            sectionsJson = sectionsJson,
            isBuiltIn = existing?.isBuiltIn ?: false,
        )
        viewModelScope.launch {
            container.plannerRepository.saveTemplate(entity)
            statusMessage.value = "Modèle « ${entity.name} » enregistré."
        }
    }

    fun duplicateTemplate(template: ProjectTemplateEntity) {
        viewModelScope.launch {
            container.plannerRepository.saveTemplate(
                template.copy(
                    id = "tpl_user_${UUID.randomUUID()}",
                    name = "${template.name} (perso)",
                    isBuiltIn = false,
                )
            )
            statusMessage.value = "Modèle dupliqué et modifiable."
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch { container.plannerRepository.deleteTemplate(id) }
    }

    fun restoreFromTrash(blockId: String) {
        viewModelScope.launch { container.plannerRepository.restoreFromTrash(blockId) }
    }

    fun restoreAllFromTrash() {
        val allIds = uiState.value.trashBlocks.map { it.id }
        if (allIds.isEmpty()) return
        viewModelScope.launch {
            allIds.forEach { container.plannerRepository.restoreFromTrash(it) }
            statusMessage.value = "${allIds.size} bloc(s) restaurés."
        }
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
