package com.example.data.ai

import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AssistantActionProposal
import com.example.data.model.AssistantStructuredReply
import com.example.data.model.AttemptLogEntry
import com.example.data.model.SplitBlockProposal
import com.example.data.prefs.AppPreferences
import com.example.data.repository.AiSettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class FallbackRunResult(
    val text: String,
    val modelUsedLabel: String,
    val modelEntityId: String,
    val attemptLog: List<AttemptLogEntry>,
    val isPartialCut: Boolean = false,
    val errorFr: String? = null,
    val cancelled: Boolean = false,
)

@Serializable
data class ContradictionItem(
    val question: String,
    val options: List<String> = emptyList(),
)

@Serializable
private data class ContradictionWrapper(val contradictions: List<ContradictionItem> = emptyList())

@Serializable
private data class SplitWrapper(val blocks: List<SplitBlockProposal> = emptyList())

class AiOrchestrator(
    private val aiClient: AiClient,
    private val settingsRepo: AiSettingsRepository,
    private val prefs: AppPreferences,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private suspend fun buildOrderedCandidates(
        slot: AiActionSlot,
        skipModelIds: Set<String> = emptySet(),
    ): List<Pair<AiProviderEntity, AiModelEntity>> {
        val providers = settingsRepo.getProvidersOnce().filter { it.isEnabled }.associateBy { it.id }
        val models = settingsRepo.getModelsOnce().filter {
            it.isEnabled && providers.containsKey(it.providerId) && !skipModelIds.contains(it.id)
        }
        val userPrefs = prefs.prefsFlow.first()
        val preferredId = userPrefs.preferredModelsBySlot[slot.key]
            ?: userPrefs.preferredModelsBySlot[AiActionSlot.DEFAULT.key]

        val sorted = models.sortedWith(
            compareBy<AiModelEntity> { if (it.id == preferredId) 0 else 1 }
                .thenBy { it.priority }
                .thenBy { it.displayName.lowercase() }
        )
        return sorted.mapNotNull { m ->
            val p = providers[m.providerId] ?: return@mapNotNull null
            p to m
        }
    }

    suspend fun runWithFallback(
        slot: AiActionSlot,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 4096,
        skipModelIds: Set<String> = emptySet(),
        handle: ActiveStreamHandle? = null,
        onAttemptChanged: (String, List<AttemptLogEntry>) -> Unit = { _, _ -> },
        onToken: (String) -> Unit = {},
        onResetPartial: () -> Unit = {},
    ): FallbackRunResult {
        val candidates = buildOrderedCandidates(slot, skipModelIds)
        if (candidates.isEmpty()) {
            return FallbackRunResult(
                text = "",
                modelUsedLabel = "",
                modelEntityId = "",
                attemptLog = emptyList(),
                errorFr = "Aucun modèle IA actif configuré. Ajoutez un fournisseur et un modèle dans Réglages > Fournisseurs IA.",
            )
        }
        val anyReachable = candidates.any { (p, _) -> aiClient.isNetworkAvailable(p.baseUrl) }
        if (!anyReachable) {
            return FallbackRunResult(
                text = "",
                modelUsedLabel = "",
                modelEntityId = "",
                attemptLog = emptyList(),
                errorFr = "Appareil hors ligne (mode avion ou sans réseau). Tout fonctionne sauf l'IA.",
            )
        }

        val userPrefs = prefs.prefsFlow.first()
        val timeoutSec = userPrefs.defaultTimeoutSec
        val configuredTemp = userPrefs.aiTemperature
        val effectiveMaxTokens = if (maxTokens >= 8192) {
            maxOf(maxTokens, userPrefs.aiMaxTokens)
        } else {
            userPrefs.aiMaxTokens.coerceIn(512, 16384)
        }
        val logs = mutableListOf<AttemptLogEntry>()

        for ((provider, model) in candidates) {
            if (handle?.cancelled == true) {
                return FallbackRunResult("", "", "", logs, cancelled = true)
            }
            val label = "${model.displayName} (${provider.name})"
            onAttemptChanged(label, logs.toList())
            val start = System.currentTimeMillis()
            var retried429 = false

            while (true) {
                try {
                    val result = aiClient.streamCompletion(
                        provider = provider,
                        modelId = model.modelId,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        timeoutSec = timeoutSec,
                        maxTokens = effectiveMaxTokens,
                        temperature = configuredTemp,
                        handle = handle,
                        onToken = onToken,
                    )
                    val duration = System.currentTimeMillis() - start
                    logs.add(
                        AttemptLogEntry(
                            modelLabel = model.displayName,
                            providerName = provider.name,
                            succeeded = true,
                            durationMs = duration,
                            retried429 = retried429,
                        )
                    )
                    return FallbackRunResult(
                        text = result,
                        modelUsedLabel = label,
                        modelEntityId = model.id,
                        attemptLog = logs.toList(),
                        cancelled = handle?.cancelled == true,
                    )
                } catch (e: AiCallException) {
                    if (e.isPartialCut && e.partialText.isNotBlank()) {
                        val duration = System.currentTimeMillis() - start
                        logs.add(
                            AttemptLogEntry(
                                modelLabel = model.displayName,
                                providerName = provider.name,
                                succeeded = false,
                                errorFr = e.messageFr,
                                durationMs = duration,
                                retried429 = retried429,
                            )
                        )
                        return FallbackRunResult(
                            text = e.partialText,
                            modelUsedLabel = label,
                            modelEntityId = model.id,
                            attemptLog = logs.toList(),
                            isPartialCut = true,
                            errorFr = e.messageFr,
                        )
                    }
                    // Sur une erreur 429 : un seul nouvel essai après courte attente
                    if (e.httpCode == 429 && !retried429 && handle?.cancelled != true) {
                        retried429 = true
                        onAttemptChanged("$label (nouvel essai après 429…)", logs.toList())
                        delay(1500L)
                        continue
                    }
                    val duration = System.currentTimeMillis() - start
                    logs.add(
                        AttemptLogEntry(
                            modelLabel = model.displayName,
                            providerName = provider.name,
                            succeeded = false,
                            errorFr = e.messageFr,
                            durationMs = duration,
                            retried429 = retried429,
                        )
                    )
                    onResetPartial()
                    break
                }
            }
        }

        val summary = logs.joinToString("\n") { entry ->
            "• ${entry.modelLabel} (${entry.providerName}) : ${entry.errorFr ?: "échec"}"
        }
        return FallbackRunResult(
            text = "",
            modelUsedLabel = "",
            modelEntityId = "",
            attemptLog = logs,
            errorFr = "Tous les modèles ont échoué :\n$summary",
        )
    }

    /**
     * Si le contenu source est trop long, découpe par morceaux (map-reduce) puis assemble.
     */
    suspend fun generateFinalPromptChunked(
        systemPrompt: String,
        sourceText: String,
        extraGuidance: String,
        handle: ActiveStreamHandle?,
        onStatus: (String) -> Unit,
        onAttemptChanged: (String, List<AttemptLogEntry>) -> Unit,
        onToken: (String) -> Unit,
        onResetPartial: () -> Unit,
    ): FallbackRunResult {
        val maxSinglePassChars = 28_000
        if (sourceText.length <= maxSinglePassChars) {
            val fullUser = buildString {
                append(sourceText)
                if (extraGuidance.isNotBlank()) {
                    appendLine()
                    appendLine("## Arbitrages et consignes complémentaires")
                    append(extraGuidance)
                }
            }
            return runWithFallback(
                slot = AiActionSlot.FINAL_PROMPT,
                systemPrompt = systemPrompt,
                userPrompt = fullUser,
                maxTokens = 8192,
                handle = handle,
                onAttemptChanged = onAttemptChanged,
                onToken = onToken,
                onResetPartial = onResetPartial,
            )
        }

        // Map phase : synthèses fidèles par morceaux alignés sur les blocs
        val chunks = splitOnBoundaries(sourceText, maxLen = 20_000)
        val digests = mutableListOf<String>()
        for ((index, chunk) in chunks.withIndex()) {
            if (handle?.cancelled == true) {
                return FallbackRunResult("", "", "", emptyList(), cancelled = true)
            }
            onStatus("Analyse du morceau ${index + 1}/${chunks.size}…")
            val digestRes = runWithFallback(
                slot = AiActionSlot.FAST,
                systemPrompt = AiPrompts.buildChunkDigestSystem(),
                userPrompt = "MORCEAU ${index + 1}/${chunks.size} :\n\n$chunk",
                maxTokens = 3072,
                handle = handle,
                onAttemptChanged = onAttemptChanged,
            )
            if (digestRes.errorFr != null && digestRes.text.isBlank()) return digestRes
            digests.add("### Synthèse partie ${index + 1}\n${digestRes.text}")
        }

        // Reduce phase : assemblage final en streaming
        onStatus("Assemblage du prompt final…")
        val reducedUser = buildString {
            append(digests.joinToString("\n\n"))
            if (extraGuidance.isNotBlank()) {
                appendLine("\n\n## Arbitrages et consignes complémentaires")
                append(extraGuidance)
            }
        }
        return runWithFallback(
            slot = AiActionSlot.FINAL_PROMPT,
            systemPrompt = systemPrompt,
            userPrompt = reducedUser,
            maxTokens = 8192,
            handle = handle,
            onAttemptChanged = onAttemptChanged,
            onToken = onToken,
            onResetPartial = onResetPartial,
        )
    }

    suspend fun detectContradictions(sourceText: String): Pair<List<ContradictionItem>, String?> {
        if (sourceText.isBlank()) return emptyList<ContradictionItem>() to null
        val res = runWithFallback(
            slot = AiActionSlot.FAST,
            systemPrompt = AiPrompts.buildContradictionCheckSystem(),
            userPrompt = sourceText.take(24_000),
            maxTokens = 1024,
        )
        if (res.errorFr != null) return emptyList<ContradictionItem>() to res.errorFr
        val cleaned = extractJsonObject(res.text)
        val parsed = runCatching { json.decodeFromString<ContradictionWrapper>(cleaned).contradictions }.getOrNull()
        if (parsed != null) return parsed to null
        val arrCandidate = extractJsonArray(res.text)
        val arrParsed = arrCandidate?.let {
            runCatching { json.decodeFromString<List<ContradictionItem>>(it) }.getOrNull()
        }
        return if (arrParsed != null) {
            arrParsed to null
        } else {
            emptyList<ContradictionItem>() to "Réponse IA illisible lors de l'analyse des contradictions. Réessayez avec un autre modèle."
        }
    }

    suspend fun splitTextIntoBlocks(
        rawText: String,
        existingSections: List<String>,
    ): Pair<List<SplitBlockProposal>, String?> {
        val res = runWithFallback(
            slot = AiActionSlot.SPLIT,
            systemPrompt = AiPrompts.buildSplitTextSystem(existingSections),
            userPrompt = rawText,
            maxTokens = 4096,
        )
        if (res.errorFr != null) return emptyList<SplitBlockProposal>() to res.errorFr
        val cleaned = extractJsonObject(res.text)
        val parsed = runCatching { json.decodeFromString<SplitWrapper>(cleaned).blocks }.getOrNull()
            ?: extractJsonArray(res.text)?.let {
                runCatching { json.decodeFromString<List<SplitBlockProposal>>(it) }.getOrNull()
            }
        return if (parsed != null && parsed.isNotEmpty()) {
            parsed to null
        } else {
            emptyList<SplitBlockProposal>() to "Impossible de lire le JSON renvoyé par l'IA. Réessayez ou changez de modèle."
        }
    }

    fun parseAssistantReply(rawText: String): AssistantStructuredReply {
        val candidate = extractJsonObject(rawText)
        val parsed = runCatching {
            json.decodeFromString<AssistantStructuredReply>(candidate)
        }.getOrNull()
        if (parsed != null && (parsed.message.isNotBlank() || parsed.actions.isNotEmpty())) {
            val withIds = parsed.actions.mapIndexed { idx, act ->
                act.copy(id = act.id.ifBlank { "act_${System.currentTimeMillis()}_$idx" }, selected = true)
            }
            return parsed.copy(actions = withIds)
        }
        // Si le JSON est illisible : afficher le texte brut proprement
        return AssistantStructuredReply(message = rawText.trim(), actions = emptyList())
    }

    private fun splitOnBoundaries(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val result = mutableListOf<String>()
        val paragraphs = text.split(Regex("\\n(?=## |### |---\\n|\\n)"))
        val current = StringBuilder()
        for (part in paragraphs) {
            if (current.isNotEmpty() && current.length + part.length > maxLen) {
                result.add(current.toString().trim())
                current.clear()
            }
            if (part.length > maxLen) {
                part.chunked(maxLen).forEach { result.add(it) }
            } else {
                current.append(part).append("\n")
            }
        }
        if (current.isNotBlank()) result.add(current.toString().trim())
        return result.ifEmpty { text.chunked(maxLen) }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*(\\{[\\s\\S]*\\})\\s*```", RegexOption.IGNORE_CASE)
        fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }

    private fun extractJsonArray(raw: String): String? {
        val trimmed = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*(\\[[\\s\\S]*\\])\\s*```", RegexOption.IGNORE_CASE)
        fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }
        val start = trimmed.indexOf('[')
        val end = trimmed.lastIndexOf(']')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return null
    }
}
