package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.companion.CompanionPersonality
import com.example.data.ai.PrivateLmStatus
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.BlockEntity
import com.example.data.model.DiscoverModelsResult
import com.example.data.model.DiscoveredModel
import com.example.data.model.LocalServerDetection
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.ProviderType
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.prefs.UserPrefs
import com.example.data.security.CryptoManager
import com.example.util.AppErrorLog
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
    val isScanningLocal: Boolean = false,
    val localServers: List<LocalServerDetection> = emptyList(),
    val testingLocalPort: Int? = null,
    val localServerTestResults: Map<Int, Pair<Boolean, String>> = emptyMap(),
    val isOnline: Boolean = true,
    val clipboardCount: Int = 0,
    val errorLogCount: Int = 0,
    val privateLmStatus: PrivateLmStatus = PrivateLmStatus.Idle,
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
    private val isScanningLocal = MutableStateFlow(false)
    private val localServers = MutableStateFlow<List<LocalServerDetection>>(emptyList())
    private val testingLocalPort = MutableStateFlow<Int?>(null)
    private val localServerTestResults = MutableStateFlow<Map<Int, Pair<Boolean, String>>>(emptyMap())
    private val statusMessage = MutableStateFlow<String?>(null)

    private val localScanFlow = combine(
        isScanningLocal,
        localServers,
        testingLocalPort,
        localServerTestResults,
        combine(AppErrorLog.entries, container.privateLmAutoConnector.status) { errors, plm ->
            errors.size to plm
        },
    ) { scanning, servers, testPort, testResults, errAndPlm ->
        LocalScanBundle(scanning, servers, testPort, testResults, errAndPlm.first, errAndPlm.second)
    }

    private data class LocalScanBundle(
        val scanning: Boolean,
        val servers: List<LocalServerDetection>,
        val testingPort: Int?,
        val testResults: Map<Int, Pair<Boolean, String>>,
        val errorCount: Int,
        val privateLmStatus: PrivateLmStatus,
    )

    private val chainFlow = combine(
        isTestingChain,
        chainTestSummary,
        container.networkMonitor.isOnlineFlow,
        container.clipboardRepository.activeCount,
        localScanFlow,
    ) { testing, sum, online, clipCount, local ->
        ChainMeta(
            testing = testing,
            summary = sum,
            online = online,
            clipboardCount = clipCount,
            isScanningLocal = local.scanning,
            localServers = local.servers,
            testingLocalPort = local.testingPort,
            localServerTestResults = local.testResults,
            errorLogCount = local.errorCount,
            privateLmStatus = local.privateLmStatus,
        )
    }

    private data class ChainMeta(
        val testing: Boolean,
        val summary: String?,
        val online: Boolean,
        val clipboardCount: Int,
        val isScanningLocal: Boolean,
        val localServers: List<LocalServerDetection>,
        val testingLocalPort: Int?,
        val localServerTestResults: Map<Int, Pair<Boolean, String>>,
        val errorLogCount: Int,
        val privateLmStatus: PrivateLmStatus,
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
            isScanningLocal = extra.meta.chain.isScanningLocal,
            localServers = extra.meta.chain.localServers,
            testingLocalPort = extra.meta.chain.testingLocalPort,
            localServerTestResults = extra.meta.chain.localServerTestResults,
            isOnline = extra.meta.chain.online,
            clipboardCount = extra.meta.chain.clipboardCount,
            errorLogCount = extra.meta.chain.errorLogCount,
            privateLmStatus = extra.meta.chain.privateLmStatus,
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
    fun setTextScale(scale: TextScaleOption) { viewModelScope.launch { container.prefs.setTextScale(scale) } }
    fun setBatterySaverMode(enabled: Boolean) { viewModelScope.launch { container.prefs.setBatterySaverMode(enabled) } }
    fun setFloatingMenuEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setFloatingMenuEnabled(enabled) } }
    fun setSystemOverlayEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setSystemOverlayEnabled(enabled) } }
    fun setBubbleInjectAppendMode(append: Boolean) { viewModelScope.launch { container.prefs.setBubbleInjectAppendMode(append) } }
    fun setBubbleSizeDp(sizeDp: Int) { viewModelScope.launch { container.prefs.setBubbleSizeDp(sizeDp) } }
    fun setBubbleOpacity(opacity: Float) { viewModelScope.launch { container.prefs.setBubbleOpacity(opacity) } }
    fun setBubbleEdgeDockEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setBubbleEdgeDockEnabled(enabled) } }
    fun setTtsEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setTtsEnabled(enabled) } }
    fun setTtsAutoReadReplies(enabled: Boolean) { viewModelScope.launch { container.prefs.setTtsAutoReadReplies(enabled) } }
    fun setTtsSpeechRate(rate: Float) { viewModelScope.launch { container.prefs.setTtsSpeechRate(rate) } }
    fun setTtsPitch(pitch: Float) { viewModelScope.launch { container.prefs.setTtsPitch(pitch) } }
    fun setTtsLanguageTag(tag: String) { viewModelScope.launch { container.prefs.setTtsLanguageTag(tag) } }
    fun setTtsStripMarkdown(enabled: Boolean) { viewModelScope.launch { container.prefs.setTtsStripMarkdown(enabled) } }
    fun setSttLanguageTag(tag: String) { viewModelScope.launch { container.prefs.setSttLanguageTag(tag) } }
    fun setSttPreferOffline(enabled: Boolean) { viewModelScope.launch { container.prefs.setSttPreferOffline(enabled) } }
    fun setSttAutoSendAssistant(enabled: Boolean) { viewModelScope.launch { container.prefs.setSttAutoSendAssistant(enabled) } }
    fun setSttAppendMode(enabled: Boolean) { viewModelScope.launch { container.prefs.setSttAppendMode(enabled) } }
    fun setPrivateLmAutoConnect(enabled: Boolean) {
        viewModelScope.launch {
            container.prefs.setPrivateLmAutoConnect(enabled)
            if (enabled) {
                container.privateLmAutoConnector.tryAutoConnect(force = true)
            }
        }
    }
    fun setPrivateLmEndpoint(host: String, portText: String) {
        val port = portText.trim().toIntOrNull()?.coerceIn(1, 65535) ?: 8080
        viewModelScope.launch { container.prefs.setPrivateLmEndpoint(host, port) }
    }
    fun connectPrivateLm(
        force: Boolean = true,
        hostOverride: String? = null,
        portTextOverride: String? = null,
        apiKeyOverride: String? = null,
    ) {
        viewModelScope.launch {
            val port = portTextOverride?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 }
            val result = container.privateLmAutoConnector.tryAutoConnect(
                force = force,
                hostOverride = hostOverride?.trim()?.takeIf { it.isNotEmpty() },
                portOverride = port,
                apiKeyOverride = apiKeyOverride?.takeIf { it.isNotBlank() },
            )
            if (force) {
                statusMessage.value = when (result) {
                    is PrivateLmStatus.Connected -> "PrivateLM connecté (${result.baseUrl}, ${result.modelCount} modèle(s))."
                    is PrivateLmStatus.NeedsApiKey -> "PrivateLM détecté sur ${result.baseUrl} : saisissez la clé API locale."
                    is PrivateLmStatus.Offline -> result.detail
                    else -> null
                }
            }
        }
    }
    fun toggleHiddenBubbleApp(packageName: String) { viewModelScope.launch { container.prefs.toggleHiddenBubbleApp(packageName) } }
    fun setHasSeenOnboarding(seen: Boolean) { viewModelScope.launch { container.prefs.setHasSeenOnboarding(seen) } }
    fun setAutoMarkSent(enabled: Boolean) { viewModelScope.launch { container.prefs.setAutoMarkSentOnCopy(enabled) } }
    fun setVibrateOnCopy(enabled: Boolean) { viewModelScope.launch { container.prefs.setVibrateOnCopy(enabled) } }
    fun setSoundFeedbackEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setSoundFeedbackEnabled(enabled) } }
    fun setTimeoutSec(sec: Int) { viewModelScope.launch { container.prefs.setTimeoutSec(sec) } }
    fun setAiTemperature(temp: Float) { viewModelScope.launch { container.prefs.setAiTemperature(temp) } }
    fun setAiMaxTokens(tokens: Int) { viewModelScope.launch { container.prefs.setAiMaxTokens(tokens) } }
    fun setAiRoutingMode(mode: AiRoutingMode) { viewModelScope.launch { container.prefs.setAiRoutingMode(mode) } }

    fun activateSingleProvider(providerId: String?) {
        viewModelScope.launch {
            val all = uiState.value.providers
            all.forEach { p ->
                val shouldEnable = providerId == null || p.id == providerId
                if (p.isEnabled != shouldEnable) {
                    container.aiSettingsRepository.saveProvider(
                        id = p.id,
                        name = p.name,
                        type = p.type,
                        baseUrl = p.baseUrl,
                        plainApiKey = null,
                        customHeadersJson = p.customHeadersJson,
                        isEnabled = shouldEnable,
                    )
                }
            }
            val label = if (providerId == null) {
                "Tous les profils IA activés (secours auto)."
            } else {
                val chosen = all.firstOrNull { it.id == providerId }?.name ?: "Profil"
                "Profil actif : $chosen"
            }
            statusMessage.value = label
        }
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

    fun toggleFavoriteAction(actionId: String) {
        viewModelScope.launch { container.prefs.toggleFavoriteAction(actionId) }
    }

    fun toggleFavoriteTemplate(templateId: String) {
        viewModelScope.launch { container.prefs.toggleFavoriteTemplate(templateId) }
    }

    fun toggleFavoritePromptPreset(presetId: String) {
        viewModelScope.launch { container.prefs.toggleFavoritePromptPreset(presetId) }
    }

    fun savePromptPreset(
        id: String?,
        title: String,
        description: String,
        content: String,
        category: com.example.data.model.PromptPresetCategory,
    ) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) return
        viewModelScope.launch {
            val current = uiState.value.prefs.userPromptPresets.toMutableList()
            val builtInIds = com.example.data.db.SeedData.defaultPromptPresets.map { it.id }.toSet()
            val existingIdx = if (id != null && id !in builtInIds) current.indexOfFirst { it.id == id } else -1
            if (existingIdx >= 0) {
                current[existingIdx] = current[existingIdx].copy(
                    title = cleanTitle,
                    description = description.trim(),
                    content = cleanContent,
                    category = category,
                )
            } else {
                val created = com.example.data.model.PromptPreset(
                    id = "pre_user_${UUID.randomUUID()}",
                    title = cleanTitle,
                    description = description.trim(),
                    content = cleanContent,
                    category = category,
                    isBuiltIn = false,
                )
                current.add(0, created)
            }
            container.prefs.setUserPromptPresets(current)
            statusMessage.value = "Preset « $cleanTitle » enregistré."
        }
    }

    fun duplicatePromptPreset(preset: com.example.data.model.PromptPreset) {
        viewModelScope.launch {
            val current = uiState.value.prefs.userPromptPresets.toMutableList()
            val copy = preset.copy(
                id = "pre_user_${UUID.randomUUID()}",
                title = "${preset.title} (perso)",
                isBuiltIn = false,
            )
            current.add(0, copy)
            container.prefs.setUserPromptPresets(current)
            statusMessage.value = "Preset dupliqué."
        }
    }

    fun deletePromptPreset(presetId: String) {
        viewModelScope.launch {
            val next = uiState.value.prefs.userPromptPresets.filterNot { it.id == presetId }
            container.prefs.setUserPromptPresets(next)
            statusMessage.value = "Preset supprimé."
        }
    }

    fun exportPromptPresetsJson(): String {
        val all = com.example.data.db.SeedData.defaultPromptPresets + uiState.value.prefs.userPromptPresets
        return json.encodeToString(all)
    }

    fun importPromptPresetsJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val incoming = json.decodeFromString<List<com.example.data.model.PromptPreset>>(rawJson.trim())
                val builtInIds = com.example.data.db.SeedData.defaultPromptPresets.map { it.id }.toSet()
                val merged = com.example.data.repository.BackupRepository.mergePromptPresetsWithoutDuplicates(
                    existing = com.example.data.db.SeedData.defaultPromptPresets + uiState.value.prefs.userPromptPresets,
                    incoming = incoming,
                ).filter { !it.isBuiltIn && it.id !in builtInIds }
                container.prefs.setUserPromptPresets(merged)
                "${incoming.size} preset(s) analysé(s), bibliothèque fusionnée sans doublon."
            }
            val msg = res.getOrElse { "JSON invalide pour les presets." }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun exportActionsJson(): String = json.encodeToString(uiState.value.actions)

    fun importActionsJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val incoming = json.decodeFromString<List<AiActionEntity>>(rawJson.trim())
                val merged = com.example.data.repository.BackupRepository.mergeActionsWithoutDuplicates(
                    existing = uiState.value.actions,
                    incoming = incoming,
                )
                if (merged.isNotEmpty()) {
                    container.aiSettingsRepository.saveActions(merged)
                }
                "${merged.size} nouvelle(s) action(s) IA importée(s) sans doublon."
            }
            val msg = res.getOrElse { "JSON invalide pour les actions IA." }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun exportTemplatesJson(): String = json.encodeToString(uiState.value.templates)

    fun importTemplatesJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = runCatching {
                val incoming = json.decodeFromString<List<ProjectTemplateEntity>>(rawJson.trim())
                val merged = com.example.data.repository.BackupRepository.mergeTemplatesWithoutDuplicates(
                    existing = uiState.value.templates,
                    incoming = incoming,
                )
                merged.forEach { container.plannerRepository.saveTemplate(it.copy(isBuiltIn = false)) }
                "${merged.size} nouveau(x) modèle(s) importé(s) sans doublon."
            }
            val msg = res.getOrElse { "JSON invalide pour les modèles de projet." }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun saveCustomSystemPrompts(assistant: String, finalPrompt: String, split: String) {
        viewModelScope.launch {
            container.prefs.setCustomSystemPrompts(assistant, finalPrompt, split)
            statusMessage.value = "Prompts système enregistrés."
        }
    }

    fun scanLocalServers(host: String, customPortText: String) {
        val port = customPortText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
        isScanningLocal.value = true
        viewModelScope.launch {
            val found = container.aiClient.scanLocalServers(host, port)
            localServers.value = found
            isScanningLocal.value = false
            val runningCount = found.count { it.isRunning }
            statusMessage.value = if (runningCount > 0) {
                "$runningCount serveur(s) local(aux) détecté(s) !"
            } else {
                "Aucun serveur local détecté sur ${host.ifBlank { "127.0.0.1" }}."
            }
        }
    }

    fun testDetectedLocalServer(server: LocalServerDetection) {
        testingLocalPort.value = server.port
        viewModelScope.launch {
            val result = container.aiClient.quickTestLocalServer(server)
            localServerTestResults.value = localServerTestResults.value + (server.port to result)
            testingLocalPort.value = null
            statusMessage.value = "${server.label} (:${server.port}) : ${result.second}"
        }
    }

    fun addDetectedLocalServer(server: LocalServerDetection) {
        viewModelScope.launch {
            val existing = uiState.value.providers.firstOrNull {
                it.baseUrl.equals(server.baseUrl, ignoreCase = true)
            }
            val saved = existing ?: container.aiSettingsRepository.saveProvider(
                id = null,
                name = "${server.label} (Mode B)",
                type = ProviderType.OPENAI_COMPATIBLE,
                baseUrl = server.baseUrl,
                plainApiKey = "",
                customHeadersJson = "{}",
                isEnabled = true,
            )
            if (server.models.isNotEmpty()) {
                container.aiSettingsRepository.addModels(
                    providerId = saved.id,
                    items = server.models.map { it.modelId to it.displayName },
                )
            }
            statusMessage.value = if (server.models.isNotEmpty()) {
                "${saved.name} prêt avec ${server.models.size} modèle(s)."
            } else {
                "${saved.name} ajouté. Ajoutez un modèle si nécessaire."
            }
        }
    }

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

    fun setCompanionEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionEnabled(enabled) } }
    fun setCompanionName(name: String) { viewModelScope.launch { container.prefs.setCompanionName(name) } }
    fun setCompanionPersonality(p: CompanionPersonality) { viewModelScope.launch { container.prefs.setCompanionPersonality(p) } }
    fun setCompanionProactiveEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionProactiveEnabled(enabled) } }
    fun setCompanionAutoSpeakEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionAutoSpeakEnabled(enabled) } }
    fun setCompanionAutoExecuteEnabled(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionAutoExecuteEnabled(enabled) } }
    fun setCompanionSpeakNotifications(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionSpeakNotifications(enabled) } }
    fun setCompanionNotifyClipboard(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionNotifyClipboard(enabled) } }
    fun setCompanionNotifySystem(enabled: Boolean) { viewModelScope.launch { container.prefs.setCompanionNotifySystem(enabled) } }
    fun setCompanionIntervalSec(seconds: Int) { viewModelScope.launch { container.prefs.setCompanionIntervalSec(seconds) } }
    fun setMusicAutoDuckOnSpeech(enabled: Boolean) { viewModelScope.launch { container.prefs.setMusicAutoDuckOnSpeech(enabled) } }
}
