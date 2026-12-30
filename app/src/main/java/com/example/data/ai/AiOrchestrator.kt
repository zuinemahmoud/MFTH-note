package com.example.data.ai

import com.example.data.model.AiActionSlot
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.AssistantActionProposal
import com.example.data.model.AssistantStructuredReply
import com.example.data.model.AttemptLogEntry
import com.example.data.model.ChatTurn
import com.example.data.model.SplitBlockProposal
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.UserPrefs
import com.example.data.repository.AiSettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class FallbackRunResult(
    val text: String,
    val modelUsedLabel: String,
    val modelEntityId: String,
    val attemptLog: List<AttemptLogEntry>,
    val isPartialCut: Boolean = false,
    val errorFr: String? = null,
    val cancelled: Boolean = false,
    val fallbackNotice: String? = null,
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
        userPrefs: UserPrefs,
        skipModelIds: Set<String> = emptySet(),
    ): List<Pair<AiProviderEntity, AiModelEntity>> {
        val providers = settingsRepo.getProvidersOnce().filter { it.isEnabled }.associateBy { it.id }
        val models = settingsRepo.getModelsOnce().filter {
            it.isEnabled && providers.containsKey(it.providerId) && !skipModelIds.contains(it.id)
        }
        val preferredId = userPrefs.preferredModelsBySlot[slot.key]
            ?: userPrefs.preferredModelsBySlot[AiActionSlot.DEFAULT.key]

        val rawPairs = models.mapNotNull { m ->
            val p = providers[m.providerId] ?: return@mapNotNull null
            p to m
        }.filter { (p, _) ->
            val isLocal = UrlUtils.isLocalEndpoint(p.baseUrl)
            when (userPrefs.aiRoutingMode) {
                AiRoutingMode.CLOUD_ONLY -> !isLocal
                AiRoutingMode.LOCAL_ONLY -> isLocal
                AiRoutingMode.AUTO_CLOUD_FIRST, AiRoutingMode.LOCAL_FIRST -> true
            }
        }

        return rawPairs.sortedWith(
            compareBy<Pair<AiProviderEntity, AiModelEntity>> { (p, _) ->
                val isLocal = UrlUtils.isLocalEndpoint(p.baseUrl)
                when (userPrefs.aiRoutingMode) {
                    AiRoutingMode.AUTO_CLOUD_FIRST -> if (!isLocal) 0 else 1
                    AiRoutingMode.LOCAL_FIRST -> if (isLocal) 0 else 1
                    AiRoutingMode.CLOUD_ONLY, AiRoutingMode.LOCAL_ONLY -> 0
                }
            }
                .thenBy { (_, m) -> if (m.id == preferredId) 0 else 1 }
                .thenBy { (_, m) -> m.priority }
                .thenBy { (_, m) -> m.displayName.lowercase() }
        )
    }

    suspend fun runWithFallback(
        slot: AiActionSlot,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 4096,
        historyTurns: List<ChatTurn> = emptyList(),
        skipModelIds: Set<String> = emptySet(),
        handle: ActiveStreamHandle? = null,
        onAttemptChanged: (String, List<AttemptLogEntry>) -> Unit = { _, _ -> },
        onToken: (String) -> Unit = {},
        onResetPartial: () -> Unit = {},
    ): FallbackRunResult {
        val userPrefs = prefs.prefsFlow.first()
        val candidates = buildOrderedCandidates(slot, userPrefs, skipModelIds)
        if (candidates.isEmpty()) {
            val hint = when (userPrefs.aiRoutingMode) {
                AiRoutingMode.LOCAL_ONLY -> "Aucun modèle local (Mode B) actif. Scannez un serveur local dans Réglages > Fournisseurs IA ou passez en mode Auto."
                AiRoutingMode.CLOUD_ONLY -> "Aucune API personnalisée (Mode A) active. Configurez un fournisseur ou passez en mode Auto."
                else -> "Aucun modèle IA actif configuré. Ajoutez un fournisseur et un modèle dans Réglages > Fournisseurs IA."
            }
            return FallbackRunResult(
                text = "",
                modelUsedLabel = "",
                modelEntityId = "",
                attemptLog = emptyList(),
                errorFr = hint,
            )
        }
        val anyReachable = candidates.any { (p, _) -> aiClient.isNetworkAvailable(p.baseUrl) }
        if (!anyReachable) {
            return FallbackRunResult(
                text = "",
                modelUsedLabel = "",
                modelEntityId = "",
                attemptLog = emptyList(),
                errorFr = "Appareil hors ligne (mode avion ou sans réseau). Les serveurs locaux (Mode B) et fonctions hors ligne restent utilisables.",
            )
        }

        val timeoutSec = userPrefs.defaultTimeoutSec
        val configuredTemp = userPrefs.aiTemperature
        val effectiveMaxTokens = if (maxTokens >= 8192) {
            maxOf(maxTokens, userPrefs.aiMaxTokens)
        } else {
            minOf(maxTokens, userPrefs.aiMaxTokens.coerceIn(512, 16384))
        }
        val logs = mutableListOf<AttemptLogEntry>()
        val firstIsLocal = UrlUtils.isLocalEndpoint(candidates.first().first.baseUrl)

        for ((index, pair) in candidates.withIndex()) {
            val (provider, model) = pair
            if (handle?.cancelled == true) {
                return FallbackRunResult("", "", "", logs, cancelled = true)
            }
            val isLocal = UrlUtils.isLocalEndpoint(provider.baseUrl)
            // Respecte la mémoire du téléphone pour les petits modèles locaux (Mode B)
            val candidateMaxTokens = if (isLocal) minOf(effectiveMaxTokens, 2048) else effectiveMaxTokens
            val candidateHistory = trimHistoryToBudget(
                turns = historyTurns,
                maxChars = if (isLocal) 3500 else 8000,
            )

            val modeTag = if (isLocal) "Mode B" else "Mode A"
            val label = "${model.displayName} (${provider.name} · $modeTag)"
            onAttemptChanged(label, logs.toList())
            val start = System.currentTimeMillis()
            var retriedTransient = false

            while (true) {
                try {
                    val result = aiClient.streamCompletion(
                        provider = provider,
                        modelId = model.modelId,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        timeoutSec = timeoutSec,
                        maxTokens = candidateMaxTokens,
                        temperature = configuredTemp,
                        historyTurns = candidateHistory,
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
                            retried429 = retriedTransient,
                        )
                    )
                    val switchedModes = index > 0 && isLocal != firstIsLocal
                    val notice = if (switchedModes) {
                        if (isLocal) "Bascule auto Mode A → Mode B (${model.displayName})"
                        else "Bascule auto Mode B → Mode A (${model.displayName})"
                    } else null
                    return FallbackRunResult(
                        text = result,
                        modelUsedLabel = label,
                        modelEntityId = model.id,
                        attemptLog = logs.toList(),
                        cancelled = handle?.cancelled == true,
                        fallbackNotice = notice,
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
                                retried429 = retriedTransient,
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
                    // Une nouvelle tentative automatique sur quota 429 ou surcharge serveur transitoire (502/503/504)
                    val isRetryable = e.httpCode in setOf(429, 502, 503, 504)
                    if (isRetryable && !retriedTransient && handle?.cancelled != true) {
                        retriedTransient = true
                        onResetPartial()
                        onAttemptChanged("$label (nouvel essai auto…)", logs.toList())
                        delay(if (e.httpCode == 429) 1500L else 900L)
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
                            retried429 = retriedTransient,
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
            if (digestRes.cancelled) return digestRes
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
        val customSplit = prefs.prefsFlow.first().customSystemSplit
        val systemPrompt = if (customSplit.isNotBlank()) {
            "$customSplit\n\nRubriques existantes : ${existingSections.joinToString(", ").ifBlank { "Boîte de réception" }}"
        } else {
            AiPrompts.buildSplitTextSystem(existingSections)
        }
        val res = runWithFallback(
            slot = AiActionSlot.SPLIT,
            systemPrompt = systemPrompt,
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
        val cleanedDisplay = stripReasoningTags(rawText)
        val candidate = extractJsonObject(cleanedDisplay)
        val parsed = runCatching {
            json.decodeFromString<AssistantStructuredReply>(candidate)
        }.getOrNull()
        if (parsed != null && (parsed.message.isNotBlank() || parsed.actions.isNotEmpty())) {
            val withIds = parsed.actions.mapIndexed { idx, act ->
                act.copy(id = act.id.ifBlank { "act_${System.currentTimeMillis()}_$idx" }, selected = true)
            }
            return parsed.copy(actions = withIds)
        }
        // Si le JSON est illisible : afficher le texte nettoyé sans blocs <think>
        return AssistantStructuredReply(message = cleanedDisplay.ifBlank { rawText.trim() }, actions = emptyList())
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
        val trimmed = stripReasoningTags(raw)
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
        val trimmed = stripReasoningTags(raw)
        val fenceRegex = Regex("```(?:json)?\\s*(\\[[\\s\\S]*\\])\\s*```", RegexOption.IGNORE_CASE)
        fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.trim() }
        val start = trimmed.indexOf('[')
        val end = trimmed.lastIndexOf(']')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return null
    }

    companion object {
        private val CLOSED_THINK_REGEX = Regex("<(?:think|thought)>[\\s\\S]*?</(?:think|thought)>", RegexOption.IGNORE_CASE)
        private val UNCLOSED_THINK_REGEX = Regex("^\\s*<(?:think|thought)>[\\s\\S]*$", RegexOption.IGNORE_CASE)

        /** Supprime les balises internes <think>/<thought> émises par certains modèles locaux (DeepSeek/Qwen/PrivateLM). */
        fun stripReasoningTags(raw: String): String {
            val withoutClosed = CLOSED_THINK_REGEX.replace(raw, "").trim()
            if (withoutClosed.isEmpty()) return raw.trim()
            return UNCLOSED_THINK_REGEX.replace(withoutClosed, "").trim().ifEmpty { withoutClosed }
        }
        /** Garde les échanges les plus récents dans une limite de caractères pour respecter la fenêtre de contexte. */
        fun trimHistoryToBudget(turns: List<ChatTurn>, maxChars: Int = 6000, maxTurns: Int = 10): List<ChatTurn> {
            if (turns.isEmpty() || maxChars <= 0 || maxTurns <= 0) return emptyList()
            val chosen = mutableListOf<ChatTurn>()
            var total = 0
            for (turn in turns.takeLast(maxTurns).asReversed()) {
                val cleaned = turn.content.trim()
                if (cleaned.isEmpty()) continue
                val clipped = if (cleaned.length > maxChars / 2) cleaned.take(maxChars / 2) + "…" else cleaned
                if (total + clipped.length > maxChars && chosen.isNotEmpty()) break
                chosen.add(ChatTurn(role = turn.role, content = clipped))
                total += clipped.length
            }
            return chosen.asReversed()
        }
    }
}
