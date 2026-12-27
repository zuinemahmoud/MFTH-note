package com.example.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.DiscoverModelsResult
import com.example.data.model.DiscoveredModel
import com.example.data.model.ProviderType
import com.example.data.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class AiCallException(
    val messageFr: String,
    val httpCode: Int? = null,
    val isPartialCut: Boolean = false,
    val partialText: String = "",
) : Exception(messageFr)

class ActiveStreamHandle {
    @Volatile var call: Call? = null
    @Volatile var cancelled: Boolean = false
    fun cancel() {
        cancelled = true
        call?.cancel()
    }
}

class AiClient(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .build()

    private fun buildClient(timeoutSec: Int): OkHttpClient {
        val sec = timeoutSec.coerceIn(10, 300).toLong()
        return baseClient.newBuilder()
            .connectTimeout(minOf(sec, 25L), TimeUnit.SECONDS)
            .readTimeout(sec, TimeUnit.SECONDS)
            .writeTimeout(sec, TimeUnit.SECONDS)
            .callTimeout(sec * 2, TimeUnit.SECONDS)
            .build()
    }

    private fun isLocalHostUrl(url: String): Boolean {
        val lower = url.lowercase()
        val host = lower.substringAfter("://", lower).substringBefore("/").substringBefore(":")
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host == "10.0.2.2" ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.endsWith(".local") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\.").containsMatchIn(host)
    }

    fun isNetworkAvailable(baseUrl: String? = null): Boolean {
        if (!baseUrl.isNullOrBlank() && isLocalHostUrl(baseUrl)) return true
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun parseCustomHeaders(provider: AiProviderEntity): Map<String, String> {
        if (provider.customHeadersJson.isBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(provider.customHeadersJson)
        }.getOrDefault(emptyMap())
    }

    private fun applyHeaders(
        builder: Request.Builder,
        provider: AiProviderEntity,
        apiKey: String,
    ) {
        when (provider.type) {
            ProviderType.OPENAI_COMPATIBLE -> {
                if (apiKey.isNotBlank()) {
                    builder.header("Authorization", "Bearer $apiKey")
                }
            }
            ProviderType.ANTHROPIC -> {
                if (apiKey.isNotBlank()) {
                    builder.header("x-api-key", apiKey)
                }
                builder.header("anthropic-version", "2023-06-01")
            }
        }
        parseCustomHeaders(provider).forEach { (k, v) ->
            val cleanKey = k.replace(Regex("[\\r\\n\\u0000-\\u001F]"), "").trim()
            val cleanVal = v.replace(Regex("[\\r\\n\\u0000-\\u001F]"), "").trim()
            if (cleanKey.isNotEmpty() && cleanVal.isNotEmpty()) {
                runCatching { builder.header(cleanKey, cleanVal) }
            }
        }
    }

    suspend fun discoverModels(
        provider: AiProviderEntity,
        plainApiKeyOverride: String? = null,
        timeoutSec: Int = 30,
    ): DiscoverModelsResult = withContext(Dispatchers.IO) {
        val cleanUrl = UrlUtils.cleanBaseUrl(provider.baseUrl)
        if (!isNetworkAvailable(cleanUrl)) {
            return@withContext DiscoverModelsResult(
                models = emptyList(),
                errorFr = "Aucune connexion Internet. Vérifiez le mode avion ou le Wi-Fi.",
            )
        }
        if (!UrlUtils.isValidHttpUrl(cleanUrl)) {
            return@withContext DiscoverModelsResult(
                models = emptyList(),
                errorFr = "URL invalide. Elle doit commencer par http:// ou https://",
            )
        }
        val apiKey = plainApiKeyOverride ?: CryptoManager.decrypt(provider.encryptedApiKey)
        val client = buildClient(timeoutSec)

        suspend fun fetch(url: String): Pair<Int, String> {
            val req = Request.Builder().url(url).get().apply {
                applyHeaders(this, provider, apiKey)
            }.build()
            client.newCall(req).execute().use { resp ->
                return resp.code to (resp.body?.string().orEmpty())
            }
        }

        try {
            val firstResult = fetch("$cleanUrl/models")
            if (firstResult.first in 200..299) {
                val parsed = parseModelsJson(firstResult.second)
                return@withContext if (parsed.isEmpty()) {
                    DiscoverModelsResult(
                        models = emptyList(),
                        errorFr = "Le serveur a répondu mais aucun modèle n'a été retourné. Vous pouvez ajouter un identifiant manuellement.",
                    )
                } else {
                    DiscoverModelsResult(models = parsed)
                }
            }

            // Si 404 et URL sans /v1 -> tenter /v1/models et proposer la correction
            if (firstResult.first == 404 && !UrlUtils.hasV1Segment(cleanUrl)) {
                val fallbackUrl = "$cleanUrl/v1"
                val secondResult = fetch("$fallbackUrl/models")
                if (secondResult.first in 200..299) {
                    val parsed = parseModelsJson(secondResult.second)
                    return@withContext DiscoverModelsResult(
                        models = parsed,
                        usedFallbackV1 = true,
                        suggestedBaseUrl = fallbackUrl,
                    )
                }
            }

            DiscoverModelsResult(
                models = emptyList(),
                errorFr = explainHttpError(firstResult.first, firstResult.second),
            )
        } catch (e: Exception) {
            DiscoverModelsResult(models = emptyList(), errorFr = explainNetworkError(e))
        }
    }

    private fun parseModelsJson(body: String): List<DiscoveredModel> {
        return runCatching {
            val element = json.parseToJsonElement(body)
            val arr = when (element) {
                is JsonArray -> element
                is JsonObject -> element["data"]?.jsonArray ?: element["models"]?.jsonArray ?: JsonArray(emptyList())
                else -> JsonArray(emptyList())
            }
            arr.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.contentOrNull
                    ?: obj["name"]?.jsonPrimitive?.contentOrNull
                    ?: return@mapNotNull null
                val name = obj["display_name"]?.jsonPrimitive?.contentOrNull
                    ?: obj["name"]?.jsonPrimitive?.contentOrNull
                    ?: id
                DiscoveredModel(modelId = id, displayName = name)
            }.distinctBy { it.modelId }.sortedBy { it.modelId.lowercase() }
        }.getOrDefault(emptyList())
    }

    suspend fun testModel(
        provider: AiProviderEntity,
        model: AiModelEntity,
        timeoutSec: Int = 30,
    ): Pair<Boolean, Pair<Long, String>> = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable(provider.baseUrl)) {
            return@withContext false to (0L to "Hors ligne : activez Internet pour tester.")
        }
        val start = System.currentTimeMillis()
        try {
            val out = streamCompletion(
                provider = provider,
                modelId = model.modelId,
                systemPrompt = "Réponds brièvement en un mot : OK",
                userPrompt = "Test de connexion.",
                timeoutSec = timeoutSec,
                maxTokens = 128,
                temperature = 0.0f,
                handle = null,
                onToken = {},
            )
            val elapsed = System.currentTimeMillis() - start
            if (out.isBlank()) {
                false to (elapsed to "Réponse vide reçue du modèle.")
            } else {
                true to (elapsed to "Réussi en ${elapsed} ms")
            }
        } catch (e: AiCallException) {
            val elapsed = System.currentTimeMillis() - start
            false to (elapsed to e.messageFr)
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            false to (elapsed to explainNetworkError(e))
        }
    }

    suspend fun streamCompletion(
        provider: AiProviderEntity,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        timeoutSec: Int,
        maxTokens: Int = 4096,
        temperature: Float? = null,
        handle: ActiveStreamHandle?,
        onToken: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = UrlUtils.cleanBaseUrl(provider.baseUrl)
        if (!isNetworkAvailable(cleanUrl)) {
            throw AiCallException("Appareil hors ligne (mode avion ou sans réseau). Les fonctions locales restent disponibles.")
        }
        if (!UrlUtils.isValidHttpUrl(cleanUrl)) {
            throw AiCallException("URL du fournisseur invalide : $cleanUrl")
        }
        val apiKey = CryptoManager.decrypt(provider.encryptedApiKey)

        val endpoint = when (provider.type) {
            ProviderType.OPENAI_COMPATIBLE -> "$cleanUrl/chat/completions"
            ProviderType.ANTHROPIC -> "$cleanUrl/messages"
        }

        val payload = when (provider.type) {
            ProviderType.OPENAI_COMPATIBLE -> buildJsonObject {
                put("model", modelId)
                put("stream", true)
                put("max_tokens", maxTokens)
                if (temperature != null) put("temperature", temperature.toDouble())
                put("messages", buildJsonArray {
                    if (systemPrompt.isNotBlank()) {
                        add(buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                    }
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", userPrompt)
                    })
                })
            }
            ProviderType.ANTHROPIC -> buildJsonObject {
                put("model", modelId)
                put("stream", true)
                put("max_tokens", maxTokens)
                if (temperature != null) put("temperature", temperature.coerceIn(0f, 1f).toDouble())
                if (systemPrompt.isNotBlank()) {
                    put("system", systemPrompt)
                }
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", userPrompt)
                    })
                })
            }
        }

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .apply { applyHeaders(this, provider, apiKey) }
            .build()

        val client = buildClient(timeoutSec)
        val call = client.newCall(request)
        handle?.call = call

        val acc = StringBuilder()
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    throw AiCallException(
                        messageFr = explainHttpError(response.code, errBody),
                        httpCode = response.code,
                    )
                }
                val body = response.body ?: throw AiCallException("Réponse vide du serveur.")
                val contentType = response.header("Content-Type").orEmpty().lowercase()

                // Certains serveurs locaux renvoient du JSON non-streamé malgré stream=true
                if (!contentType.contains("event-stream")) {
                    val fullBody = body.string()
                    val maybeErr = extractEmbeddedError(fullBody)
                    if (maybeErr != null) {
                        throw AiCallException("Erreur renvoyée par le serveur : $maybeErr")
                    }
                    val text = extractNonStreamingText(fullBody, provider.type)
                    if (text.isBlank()) {
                        throw AiCallException("Réponse vide ou illisible du modèle.")
                    }
                    acc.append(text)
                    onToken(text)
                    return@withContext acc.toString()
                }

                BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                    var line: String?
                    val reasoningFallback = StringBuilder()
                    while (reader.readLine().also { line = it } != null) {
                        if (handle?.cancelled == true) break
                        val trimmed = line?.trim().orEmpty()
                        if (!trimmed.startsWith("data:")) continue
                        val data = trimmed.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isBlank()) continue

                        val sseErr = extractEmbeddedError(data)
                        if (sseErr != null) {
                            throw AiCallException("Erreur en cours de streaming : $sseErr")
                        }
                        if (provider.type == ProviderType.ANTHROPIC) {
                            val anthropicErr = extractAnthropicStreamError(data)
                            if (anthropicErr != null) {
                                throw AiCallException("Erreur en cours de streaming : $anthropicErr")
                            }
                        }
                        val chunk = extractStreamDelta(data, provider.type)
                        if (chunk.isNotEmpty()) {
                            acc.append(chunk)
                            onToken(chunk)
                        } else if (provider.type == ProviderType.OPENAI_COMPATIBLE) {
                            val rChunk = extractReasoningDelta(data)
                            if (rChunk.isNotEmpty()) reasoningFallback.append(rChunk)
                        }
                    }
                    if (acc.isBlank() && reasoningFallback.isNotEmpty() && handle?.cancelled != true) {
                        val fb = reasoningFallback.toString()
                        acc.append(fb)
                        onToken(fb)
                    }
                }
            }
        } catch (e: AiCallException) {
            throw e
        } catch (e: IOException) {
            if (handle?.cancelled == true) {
                return@withContext acc.toString()
            }
            if (acc.isNotEmpty()) {
                throw AiCallException(
                    messageFr = "Connexion interrompue en cours de réponse (${explainNetworkError(e)}). Le texte reçu a été conservé.",
                    isPartialCut = true,
                    partialText = acc.toString(),
                )
            }
            throw AiCallException(explainNetworkError(e))
        } catch (e: Exception) {
            if (handle?.cancelled == true) return@withContext acc.toString()
            if (acc.isNotEmpty()) {
                throw AiCallException(
                    messageFr = "Réponse interrompue (${e.localizedMessage ?: "erreur inconnue"}). Le texte reçu a été conservé.",
                    isPartialCut = true,
                    partialText = acc.toString(),
                )
            }
            throw AiCallException("Erreur inattendue : ${e.localizedMessage ?: "inconnue"}")
        }

        if (acc.isBlank() && handle?.cancelled != true) {
            throw AiCallException("Le modèle a retourné une réponse vide.")
        }
        return@withContext acc.toString()
    }

    private fun extractStreamDelta(data: String, type: ProviderType): String {
        return runCatching {
            val obj = json.parseToJsonElement(data).jsonObject
            when (type) {
                ProviderType.OPENAI_COMPATIBLE -> {
                    val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return ""
                    val delta = choice["delta"]?.jsonObject
                    delta?.get("content")?.jsonPrimitive?.contentOrNull
                        ?: choice["text"]?.jsonPrimitive?.contentOrNull
                        ?: ""
                }
                ProviderType.ANTHROPIC -> {
                    val evType = obj["type"]?.jsonPrimitive?.contentOrNull
                    if (evType == "content_block_delta") {
                        obj["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                    } else ""
                }
            }
        }.getOrDefault("")
    }

    private fun extractReasoningDelta(data: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(data).jsonObject
            val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return ""
            choice["delta"]?.jsonObject?.get("reasoning_content")?.jsonPrimitive?.contentOrNull.orEmpty()
        }.getOrDefault("")
    }

    private fun extractEmbeddedError(body: String): String? {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            val errObj = obj["error"] ?: return null
            when (errObj) {
                is JsonObject -> errObj["message"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> errObj.contentOrNull
                else -> null
            }?.takeIf { it.isNotBlank() }?.take(200)
        }.getOrNull()
    }

    private fun extractAnthropicStreamError(data: String): String? {
        return runCatching {
            val obj = json.parseToJsonElement(data).jsonObject
            if (obj["type"]?.jsonPrimitive?.contentOrNull != "error") return null
            val errObj = obj["error"]
            when (errObj) {
                is JsonObject -> errObj["message"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> errObj.contentOrNull
                else -> null
            }?.takeIf { it.isNotBlank() }?.take(200)
        }.getOrNull()
    }

    private fun extractNonStreamingText(body: String, type: ProviderType): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            when (type) {
                ProviderType.OPENAI_COMPATIBLE -> {
                    val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return ""
                    val msg = choice["message"]?.jsonObject
                    val contentEl = msg?.get("content")
                    val text = when (contentEl) {
                        is JsonPrimitive -> contentEl.contentOrNull.orEmpty()
                        is JsonArray -> contentEl.mapNotNull { part ->
                            (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                        }.joinToString("")
                        else -> ""
                    }
                    text.ifBlank {
                        msg?.get("reasoning_content")?.jsonPrimitive?.contentOrNull
                            ?: choice["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    }
                }
                ProviderType.ANTHROPIC -> {
                    obj["content"]?.jsonArray?.mapNotNull {
                        (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
                    }?.joinToString("") ?: ""
                }
            }
        }.getOrDefault("")
    }

    private fun explainHttpError(code: Int, body: String): String {
        val detail = runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            val errObj = obj["error"]
            when (errObj) {
                is JsonObject -> errObj["message"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> errObj.contentOrNull
                else -> obj["message"]?.jsonPrimitive?.contentOrNull
            }
        }.getOrNull()?.take(180)

        val base = when (code) {
            400 -> "Erreur 400 : requête refusée par le fournisseur."
            401 -> "Erreur 401 : clé API absente ou invalide."
            403 -> "Erreur 403 : accès refusé (vérifiez vos droits ou la clé)."
            404 -> "Erreur 404 : point d'accès ou modèle introuvable. Vérifiez l'URL (/v1) et l'identifiant du modèle."
            408 -> "Erreur 408 : délai dépassé côté serveur."
            429 -> "Erreur 429 : limite de requêtes ou quota dépassé."
            in 500..599 -> "Erreur serveur ($code) : le fournisseur rencontre un problème temporaire."
            else -> "Erreur HTTP $code."
        }
        return if (!detail.isNullOrBlank()) "$base ($detail)" else base
    }

    private fun explainNetworkError(e: Exception): String = when (e) {
        is UnknownHostException -> "Impossible de joindre le serveur (DNS/hors ligne)."
        is SocketTimeoutException -> "Délai d'attente dépassé. Augmentez le délai ou essayez un modèle plus rapide."
        is ConnectException -> "Connexion refusée. Si vous utilisez Ollama/LM Studio, vérifiez l'adresse IP, le port et le réseau local."
        is SSLException -> "Erreur de certificat TLS/HTTPS."
        else -> "Erreur réseau : ${e.localizedMessage ?: "inconnue"}"
    }
}
