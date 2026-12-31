package com.example.data.ai

import com.example.data.model.ProviderType
import com.example.data.prefs.AppPreferences
import com.example.data.repository.AiSettingsRepository
import com.example.data.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

sealed interface PrivateLmStatus {
    data object Idle : PrivateLmStatus
    data object Checking : PrivateLmStatus
    data class Connected(
        val label: String,
        val baseUrl: String,
        val modelCount: Int,
        val checkedAt: Long = System.currentTimeMillis(),
    ) : PrivateLmStatus
    data class NeedsApiKey(
        val baseUrl: String,
        val port: Int,
    ) : PrivateLmStatus
    data class Offline(val detail: String) : PrivateLmStatus
}

/**
 * Connecteur automatique et léger pour PrivateLM (API locale compatible OpenAI).
 * Les clés API ne sont jamais écrites en clair : elles sont stockées via CryptoManager (Keystore).
 */
class PrivateLmAutoConnector(
    private val aiClient: AiClient,
    private val settingsRepo: AiSettingsRepository,
    private val prefs: AppPreferences,
) {
    companion object {
        private const val AUTO_COOLDOWN_MS = 15_000L
        const val PROVIDER_NAME = "PrivateLM (auto)"
        const val FALLBACK_MODEL_ID = "local-model"
    }

    private val mutex = Mutex()
    private val lastAttemptMs = AtomicLong(0L)

    private val _status = MutableStateFlow<PrivateLmStatus>(PrivateLmStatus.Idle)
    val status: StateFlow<PrivateLmStatus> = _status.asStateFlow()

    suspend fun tryAutoConnect(
        force: Boolean = false,
        hostOverride: String? = null,
        portOverride: Int? = null,
        apiKeyOverride: String? = null,
    ): PrivateLmStatus = withContext(Dispatchers.IO) {
        val currentPrefs = prefs.prefsFlow.first()
        if (!force && !currentPrefs.privateLmAutoConnect) {
            return@withContext _status.value
        }
        val now = System.currentTimeMillis()
        if (!force && now - lastAttemptMs.get() < AUTO_COOLDOWN_MS) {
            return@withContext _status.value
        }
        if (!mutex.tryLock()) {
            return@withContext _status.value
        }
        try {
            lastAttemptMs.set(now)
            _status.value = PrivateLmStatus.Checking

            val host = AiClient.normalizeProbeHost(hostOverride ?: currentPrefs.privateLmHost)
            val port = (portOverride ?: currentPrefs.privateLmPort).coerceIn(1, 65535)
            if (hostOverride != null || portOverride != null) {
                prefs.setPrivateLmEndpoint(host, port)
            }

            val existingProviders = settingsRepo.getProvidersOnce()
            val existingPrivateLm = existingProviders.firstOrNull { p ->
                val pHost = UrlUtils.extractHost(p.baseUrl)
                val pPort = UrlUtils.extractPort(p.baseUrl)
                p.name.contains("PrivateLM", ignoreCase = true) ||
                    (pHost.equals(host, ignoreCase = true) && (pPort == port || p.baseUrl.equals("http://$host:$port/v1", ignoreCase = true)))
            }
            val effectiveKey = when {
                apiKeyOverride != null -> apiKeyOverride.trim()
                existingPrivateLm != null -> CryptoManager.decrypt(existingPrivateLm.encryptedApiKey)
                else -> ""
            }

            val detected = aiClient.autoConnectPrivateLm(
                customHost = host,
                preferredPort = port,
                apiKey = effectiveKey,
            )

            if (detected == null || !detected.isRunning) {
                val offline = PrivateLmStatus.Offline(
                    "Aucun serveur PrivateLM actif détecté sur $host (port $port)."
                )
                _status.value = offline
                return@withContext offline
            }

            // Enregistre le port détecté si le serveur tourne sur un autre port standard
            if (detected.port != currentPrefs.privateLmPort || host != currentPrefs.privateLmHost) {
                prefs.setPrivateLmEndpoint(host, detected.port)
            }

            val plainKeyToSave: String? = when {
                apiKeyOverride != null -> apiKeyOverride.trim()
                existingPrivateLm != null -> null // conserve la clé chiffrée existante
                else -> ""
            }

            val matchedByUrl = existingProviders.firstOrNull {
                it.baseUrl.equals(detected.baseUrl, ignoreCase = true)
            } ?: existingPrivateLm

            val savedProvider = settingsRepo.saveProvider(
                id = matchedByUrl?.id,
                name = matchedByUrl?.name?.takeIf { it.isNotBlank() } ?: PROVIDER_NAME,
                type = ProviderType.OPENAI_COMPATIBLE,
                baseUrl = detected.baseUrl,
                plainApiKey = plainKeyToSave,
                customHeadersJson = matchedByUrl?.customHeadersJson ?: "{}",
                isEnabled = true,
            )

            if (detected.statusDetail.contains("clé API requise", ignoreCase = true)) {
                val needsKey = PrivateLmStatus.NeedsApiKey(detected.baseUrl, detected.port)
                _status.value = needsKey
                return@withContext needsKey
            }

            val existingModels = settingsRepo.getModelsOnce().filter { it.providerId == savedProvider.id }
            val modelItems = when {
                detected.models.isNotEmpty() -> detected.models.map { it.modelId to it.displayName }
                existingModels.isEmpty() -> listOf(FALLBACK_MODEL_ID to "PrivateLM (local)")
                else -> emptyList()
            }
            if (modelItems.isNotEmpty()) {
                settingsRepo.addModels(savedProvider.id, modelItems)
            }
            val finalModelCount = settingsRepo.getModelsOnce().count { it.providerId == savedProvider.id && it.isEnabled }
            val connected = PrivateLmStatus.Connected(
                label = savedProvider.name,
                baseUrl = detected.baseUrl,
                modelCount = finalModelCount,
            )
            _status.value = connected
            connected
        } finally {
            mutex.unlock()
        }
    }
}
