package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.companion.CompanionCopy
import com.example.companion.CompanionPersonality
import com.example.data.ai.PrivateLmStatus
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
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
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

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

    fun setAppLanguage(language: AppLanguage) { viewModelScope.launch { container.prefs.setAppLanguage(language) } }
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
    private fun curLang(): AppLanguage = uiState.value.prefs.appLanguage.resolve()

    fun connectPrivateLm(
        force: Boolean = true,
        hostOverride: String? = null,
        portTextOverride: String? = null,
        apiKeyOverride: String? = null,
    ) {
        viewModelScope.launch {
            val lang = curLang()
            val port = portTextOverride?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 }
            val result = container.privateLmAutoConnector.tryAutoConnect(
                force = force,
                hostOverride = hostOverride?.trim()?.takeIf { it.isNotEmpty() },
                portOverride = port,
                apiKeyOverride = apiKeyOverride?.takeIf { it.isNotBlank() },
            )
            if (force) {
                statusMessage.value = when (result) {
                    is PrivateLmStatus.Connected -> CompanionCopy.t(
                        lang,
                        "PrivateLM connecté (${result.baseUrl}, ${result.modelCount} modèle(s)).",
                        "PrivateLM connected (${result.baseUrl}, ${result.modelCount} model(s)).",
                        "تم ربط PrivateLM (${result.baseUrl}، ${result.modelCount} نموذج).",
                    )
                    is PrivateLmStatus.NeedsApiKey -> CompanionCopy.t(
                        lang,
                        "PrivateLM détecté sur ${result.baseUrl} : saisissez la clé API locale.",
                        "PrivateLM found on ${result.baseUrl}: enter local API key.",
                        "تم اكتشاف PrivateLM على ${result.baseUrl}: أدخل مفتاح API المحلي.",
                    )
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
            val lang = curLang()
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
                CompanionCopy.t(lang, "Tous les profils IA activés (secours auto).", "All AI profiles enabled (auto fallback).", "تم تفعيل كل ملفات الذكاء (تبديل تلقائي).")
            } else {
                val chosen = all.firstOrNull { it.id == providerId }?.name ?: "Profile"
                CompanionCopy.t(lang, "Profil actif : $chosen", "Active profile: $chosen", "الملف النشط: $chosen")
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
            val lang = curLang()
            statusMessage.value = CompanionCopy.t(lang, "Preset « $cleanTitle » enregistré.", "Preset \"$cleanTitle\" saved.", "تم حفظ القالب « $cleanTitle ».")
        }
    }

    fun duplicatePromptPreset(preset: com.example.data.model.PromptPreset) {
        viewModelScope.launch {
            val lang = curLang()
            val current = uiState.value.prefs.userPromptPresets.toMutableList()
            val copy = preset.copy(
                id = "pre_user_${UUID.randomUUID()}",
                title = "${preset.title} (${CompanionCopy.t(lang, "perso", "copy", "نسخة")})",
                isBuiltIn = false,
            )
            current.add(0, copy)
            container.prefs.setUserPromptPresets(current)
            statusMessage.value = CompanionCopy.t(lang, "Preset dupliqué.", "Preset duplicated.", "تم تكرار القالب.")
        }
    }

    fun deletePromptPreset(presetId: String) {
        viewModelScope.launch {
            val lang = curLang()
            val next = uiState.value.prefs.userPromptPresets.filterNot { it.id == presetId }
            container.prefs.setUserPromptPresets(next)
            statusMessage.value = CompanionCopy.t(lang, "Preset supprimé.", "Preset deleted.", "تم حذف القالب.")
        }
    }

    fun exportPromptPresetsJson(): String {
        val all = com.example.data.db.SeedData.defaultPromptPresets + uiState.value.prefs.userPromptPresets
        return json.encodeToString(all)
    }

    fun importPromptPresetsJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val lang = curLang()
            val res = runCatching {
                val incoming = json.decodeFromString<List<com.example.data.model.PromptPreset>>(rawJson.trim())
                val builtInIds = com.example.data.db.SeedData.defaultPromptPresets.map { it.id }.toSet()
                val merged = com.example.data.repository.BackupRepository.mergePromptPresetsWithoutDuplicates(
                    existing = com.example.data.db.SeedData.defaultPromptPresets + uiState.value.prefs.userPromptPresets,
                    incoming = incoming,
                ).filter { !it.isBuiltIn && it.id !in builtInIds }
                container.prefs.setUserPromptPresets(merged)
                CompanionCopy.t(
                    lang,
                    "${incoming.size} preset(s) analysé(s), bibliothèque fusionnée sans doublon.",
                    "${incoming.size} preset(s) processed, library merged without duplicates.",
                    "تمت معالجة ${incoming.size} قالب ودمجها دون تكرار.",
                )
            }
            val msg = res.getOrElse { CompanionCopy.t(lang, "JSON invalide pour les presets.", "Invalid JSON for presets.", "بيانات JSON غير صالحة للقوالب.") }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun exportActionsJson(): String = json.encodeToString(uiState.value.actions)

    fun importActionsJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val lang = curLang()
            val res = runCatching {
                val incoming = json.decodeFromString<List<AiActionEntity>>(rawJson.trim())
                val merged = com.example.data.repository.BackupRepository.mergeActionsWithoutDuplicates(
                    existing = uiState.value.actions,
                    incoming = incoming,
                )
                if (merged.isNotEmpty()) {
                    container.aiSettingsRepository.saveActions(merged)
                }
                CompanionCopy.t(
                    lang,
                    "${merged.size} nouvelle(s) action(s) IA importée(s) sans doublon.",
                    "${merged.size} new AI action(s) imported without duplicates.",
                    "تم استيراد ${merged.size} إجراء ذكاء جديد دون تكرار.",
                )
            }
            val msg = res.getOrElse { CompanionCopy.t(lang, "JSON invalide pour les actions IA.", "Invalid JSON for AI actions.", "بيانات JSON غير صالحة لإجراءات الذكاء.") }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun exportTemplatesJson(): String = json.encodeToString(uiState.value.templates)

    fun importTemplatesJson(rawJson: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val lang = curLang()
            val res = runCatching {
                val incoming = json.decodeFromString<List<ProjectTemplateEntity>>(rawJson.trim())
                val merged = com.example.data.repository.BackupRepository.mergeTemplatesWithoutDuplicates(
                    existing = uiState.value.templates,
                    incoming = incoming,
                )
                merged.forEach { container.plannerRepository.saveTemplate(it.copy(isBuiltIn = false)) }
                CompanionCopy.t(
                    lang,
                    "${merged.size} nouveau(x) modèle(s) importé(s) sans doublon.",
                    "${merged.size} new template(s) imported without duplicates.",
                    "تم استيراد ${merged.size} قالب جديد دون تكرار.",
                )
            }
            val msg = res.getOrElse { CompanionCopy.t(lang, "JSON invalide pour les modèles de projet.", "Invalid JSON for project templates.", "بيانات JSON غير صالحة لقوالب المشاريع.") }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun saveCustomSystemPrompts(assistant: String, finalPrompt: String, split: String) {
        viewModelScope.launch {
            val lang = curLang()
            container.prefs.setCustomSystemPrompts(assistant, finalPrompt, split)
            statusMessage.value = CompanionCopy.t(lang, "Prompts système enregistrés.", "System prompts saved.", "تم حفظ التوجيهات النظامية.")
        }
    }

    fun scanLocalServers(host: String, customPortText: String) {
        val port = customPortText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
        isScanningLocal.value = true
        viewModelScope.launch {
            val lang = curLang()
            val normalizedHost = com.example.data.ai.AiClient.normalizeProbeHost(host)
            val matchingKey = uiState.value.providers.firstOrNull { p ->
                val pHost = com.example.data.ai.UrlUtils.extractHost(p.baseUrl)
                pHost.equals(normalizedHost, ignoreCase = true) ||
                    (port != null && com.example.data.ai.UrlUtils.extractPort(p.baseUrl) == port)
            }?.let { CryptoManager.decrypt(it.encryptedApiKey) }.orEmpty()
            val found = container.aiClient.scanLocalServers(host, port, apiKey = matchingKey)
            localServers.value = found
            isScanningLocal.value = false
            val runningCount = found.count { it.isRunning }
            statusMessage.value = if (runningCount > 0) {
                CompanionCopy.t(
                    lang,
                    "$runningCount serveur(s) local(aux) détecté(s) !",
                    "$runningCount local server(s) detected!",
                    "تم اكتشاف $runningCount خادم محلي!",
                )
            } else {
                val safeHost = host.ifBlank { "127.0.0.1" }
                CompanionCopy.t(
                    lang,
                    "Aucun serveur local détecté sur $safeHost.",
                    "No local server detected on $safeHost.",
                    "لم يتم العثور على أي خادم محلي على $safeHost.",
                )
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
            val lang = curLang()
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
                CompanionCopy.t(
                    lang,
                    "${saved.name} prêt avec ${server.models.size} modèle(s).",
                    "${saved.name} ready with ${server.models.size} model(s).",
                    "${saved.name} جاهز مع ${server.models.size} نموذج.",
                )
            } else {
                CompanionCopy.t(
                    lang,
                    "${saved.name} ajouté. Ajoutez un modèle si nécessaire.",
                    "${saved.name} added. Add a model if needed.",
                    "تمت إضافة ${saved.name}. أضف نموذجاً إذا لزم.",
                )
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
        autoDiscover: Boolean = false,
        onSaved: (AiProviderEntity) -> Unit = {},
    ) {
        val lang = curLang()
        if (!validateHeadersJson(customHeadersJson)) {
            statusMessage.value = CompanionCopy.t(
                lang,
                "En-têtes personnalisés JSON invalides (format attendu : {\"Clé\":\"Valeur\"}).",
                "Invalid JSON custom headers (expected: {\"Key\":\"Value\"}).",
                "رؤوس JSON المخصصة غير صالحة (المتوقع: {\"Key\":\"Value\"}).",
            )
            return
        }
        viewModelScope.launch {
            val saved = container.aiSettingsRepository.saveProvider(id, name, type, baseUrl, plainApiKey, customHeadersJson)
            statusMessage.value = if (autoDiscover) {
                CompanionCopy.t(
                    lang,
                    "Fournisseur « ${saved.name} » enregistré — découverte automatique des modèles…",
                    "Provider \"${saved.name}\" saved — auto-discovering models…",
                    "تم حفظ المزود « ${saved.name} » — جاري اكتشاف النماذج تلقائياً…",
                )
            } else {
                CompanionCopy.t(
                    lang,
                    "Fournisseur « ${saved.name} » enregistré (clé chiffrée Keystore).",
                    "Provider \"${saved.name}\" saved (Keystore encrypted).",
                    "تم حفظ المزود « ${saved.name} » (مفتاح مشفر عبر Keystore).",
                )
            }
            onSaved(saved)
            if (autoDiscover) {
                discoverModels(saved)
            }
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
            val lang = curLang()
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
            statusMessage.value = CompanionCopy.t(lang, "URL mise à jour : $suggestedUrl", "URL updated: $suggestedUrl", "تم تحديث الرابط: $suggestedUrl")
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
            val lang = curLang()
            container.aiSettingsRepository.addModels(pId, chosen.map { it.modelId to it.displayName })
            statusMessage.value = CompanionCopy.t(
                lang,
                "${chosen.size} modèle(s) ajouté(s) à la chaîne de secours.",
                "${chosen.size} model(s) added to fallback chain.",
                "تمت إضافة ${chosen.size} نموذج إلى سلسلة التبديل.",
            )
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
            val lang = curLang()
            val added = container.aiSettingsRepository.addModelsCount(providerId, listOf(modelId to displayName))
            statusMessage.value = if (added > 0) {
                CompanionCopy.t(lang, "Modèle « ${modelId.trim()} » ajouté.", "Model \"${modelId.trim()}\" added.", "تمت إضافة النموذج « ${modelId.trim()} ».")
            } else {
                CompanionCopy.t(lang, "Ce modèle existe déjà pour ce fournisseur.", "This model already exists for this provider.", "هذا النموذج موجود مسبقاً لهذا المزوّد.")
            }
        }
    }

    fun addModelsBulk(providerId: String, rawInput: String) {
        val parsed = com.example.data.ai.AiClient.parseModelListInput(rawInput)
        if (parsed.isEmpty()) {
            val lang = curLang()
            statusMessage.value = CompanionCopy.t(
                lang,
                "Aucun modèle détecté dans le texte fourni.",
                "No models detected in the provided text.",
                "لم يتم العثور على أي نموذج في النص المقدم.",
            )
            return
        }
        addModelsBatch(providerId, parsed.map { it.modelId to it.displayName })
    }

    fun addModelsBatch(providerId: String, items: List<Pair<String, String>>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val lang = curLang()
            val added = container.aiSettingsRepository.addModelsCount(providerId, items)
            val skipped = (items.size - added).coerceAtLeast(0)
            statusMessage.value = when {
                added == 0 -> CompanionCopy.t(
                    lang,
                    "Tous les modèles sélectionnés existent déjà.",
                    "All selected models already exist.",
                    "جميع النماذج المحددة موجودة مسبقاً.",
                )
                skipped > 0 -> CompanionCopy.t(
                    lang,
                    "$added modèle(s) importé(s) ($skipped doublon(s) ignoré(s)).",
                    "$added model(s) imported ($skipped duplicate(s) skipped).",
                    "تم استيراد $added نموذج (تم تجاهل $skipped مكرر).",
                )
                else -> CompanionCopy.t(
                    lang,
                    "$added modèle(s) importé(s) avec succès.",
                    "$added model(s) imported successfully.",
                    "تم استيراد $added نموذج بنجاح.",
                )
            }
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
        val lang = curLang()
        val providerMap = current.providers.filter { it.isEnabled }.associateBy { it.id }
        val activeModels = current.models.filter { it.isEnabled && it.providerId in providerMap }
        if (activeModels.isEmpty()) {
            statusMessage.value = CompanionCopy.t(lang, "Aucun modèle actif à tester.", "No active models to test.", "لا توجد نماذج نشطة للاختبار.")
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
                val icon = if (ok) "OK" else CompanionCopy.t(lang, "ÉCHEC", "FAIL", "فشل")
                lines.add("[$icon] ${m.displayName} (${p.name}) — ${latAndMsg.second}")
            }
            testingModelId.value = null
            isTestingChain.value = false
            chainTestSummary.value = CompanionCopy.t(
                lang,
                "Bilan : $okCount/${activeModels.size} modèle(s) opérationnel(s)\n\n",
                "Summary: $okCount/${activeModels.size} model(s) operational\n\n",
                "الملخص: $okCount/${activeModels.size} نموذج جاهز للعمل\n\n",
            ) + lines.joinToString("\n")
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
                    name = name.trim().ifBlank { "AI Action" },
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
            val lang = curLang()
            container.aiSettingsRepository.saveAction(
                action.copy(
                    id = "act_user_${UUID.randomUUID()}",
                    name = "${action.name} (${CompanionCopy.t(lang, "copie", "copy", "نسخة")})",
                    isBuiltIn = false,
                    sortOrder = uiState.value.actions.size + 1,
                )
            )
            statusMessage.value = CompanionCopy.t(lang, "Action dupliquée.", "Action duplicated.", "تم تكرار الإجراء.")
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
        val lang = curLang()
        val cleanedSections = sectionNames.map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf(CompanionCopy.t(lang, "Boîte de réception", "Inbox", "صندوق الوارد")) }
        val palette = listOf(0xFF2B3A67L, 0xFF0E7C7BL, 0xFFD97706L, 0xFF1F6A52L, 0xFF5E3F8CL, 0xFFBA4A4FL)
        val defs = cleanedSections.mapIndexed { idx, sName ->
            com.example.data.model.TemplateSectionDef(
                name = sName,
                colorHex = palette[idx % palette.size],
                isFinalPrompts = sName.equals("Prompts finaux", ignoreCase = true) ||
                    sName.equals("Final prompts", ignoreCase = true) ||
                    sName.contains("الأوامر النهائية"),
            )
        }
        val sectionsJson = json.encodeToString(defs)
        val existing = uiState.value.templates.firstOrNull { it.id == id }
        val entity = ProjectTemplateEntity(
            id = existing?.id ?: "tpl_user_${UUID.randomUUID()}",
            name = name.trim().ifBlank { existing?.name ?: CompanionCopy.t(lang, "Modèle personnalisé", "Custom template", "قالب مخصص") },
            description = description.trim(),
            iconKey = existing?.iconKey ?: "apps",
            colorHex = existing?.colorHex ?: 0xFF2B3A67L,
            sectionsJson = sectionsJson,
            isBuiltIn = existing?.isBuiltIn ?: false,
        )
        viewModelScope.launch {
            container.plannerRepository.saveTemplate(entity)
            statusMessage.value = CompanionCopy.t(lang, "Modèle « ${entity.name} » enregistré.", "Template \"${entity.name}\" saved.", "تم حفظ القالب « ${entity.name} ».")
        }
    }

    fun duplicateTemplate(template: ProjectTemplateEntity) {
        viewModelScope.launch {
            val lang = curLang()
            container.plannerRepository.saveTemplate(
                template.copy(
                    id = "tpl_user_${UUID.randomUUID()}",
                    name = "${template.name} (${CompanionCopy.t(lang, "perso", "copy", "نسخة")})",
                    isBuiltIn = false,
                )
            )
            statusMessage.value = CompanionCopy.t(lang, "Modèle dupliqué et modifiable.", "Template duplicated and editable.", "تم تكرار القالب وهو جاهز للتعديل.")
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
        val lang = curLang()
        viewModelScope.launch {
            allIds.forEach { container.plannerRepository.restoreFromTrash(it) }
            statusMessage.value = CompanionCopy.t(
                lang,
                "${allIds.size} bloc(s) restaurés.",
                "${allIds.size} block(s) restored.",
                "تمت استعادة ${allIds.size} بطاقة.",
            )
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
            val lang = curLang()
            val res = container.backupRepository.importJson(rawJson, replaceExisting)
            val msg = res.getOrElse {
                CompanionCopy.t(
                    lang,
                    "Échec de l'import : ${it.localizedMessage ?: "JSON invalide"}",
                    "Import failed: ${it.localizedMessage ?: "Invalid JSON"}",
                    "فشل الاستيراد: ${it.localizedMessage ?: "تنسيق JSON غير صالح"}",
                )
            }
            statusMessage.value = msg
            onDone(msg)
        }
    }

    fun sendPresetToActiveProject(title: String, content: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val lang = curLang()
            val prefs = container.prefs.prefsFlow.first()
            val summaries = container.plannerRepository.projectSummaries.first()
            val target = summaries.firstOrNull { it.project.id == prefs.lastProjectId }
                ?: summaries.firstOrNull { !it.project.isArchived }
                ?: summaries.firstOrNull()
            if (target == null) {
                onDone(
                    false,
                    CompanionCopy.t(
                        lang,
                        "Créez d'abord un projet pour y envoyer ce preset.",
                        "Create a project first to send this preset.",
                        "أنشئ مشروعاً أولاً لإرسال هذا القالب إليه.",
                    ),
                )
                return@launch
            }
            runCatching {
                container.plannerRepository.createBlock(
                    projectId = target.project.id,
                    sectionId = null,
                    title = title,
                    content = content,
                    type = com.example.data.model.BlockType.PROMPT,
                    tags = listOf("preset"),
                )
            }.onSuccess {
                onDone(
                    true,
                    CompanionCopy.t(
                        lang,
                        "Envoyé dans « ${target.project.name} ».",
                        "Sent to \"${target.project.name}\".",
                        "تم الإرسال إلى « ${target.project.name} ».",
                    ),
                )
            }.onFailure { err ->
                AppErrorLog.record("Templates", "sendPresetToActiveProject failed: ${err.message}", err, com.example.util.ErrorSeverity.WARNING)
                onDone(
                    false,
                    CompanionCopy.t(
                        lang,
                        "Impossible d'ajouter ce bloc.",
                        "Could not add this block.",
                        "تعذرت إضافة هذه البطاقة.",
                    ),
                )
            }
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
