package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.ai.ActiveStreamHandle
import com.example.data.i18n.label
import com.example.data.model.AiActionSlot
import com.example.data.wiki.WikiArticle
import com.example.data.wiki.WikiCategory
import com.example.data.wiki.WikiData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WikiUiState(
    val searchQuery: String = "",
    val selectedCategory: WikiCategory = WikiCategory.ALL,
    val articles: List<WikiArticle> = WikiData.articles,
    val question: String = "",
    val aiAnswer: String = "",
    val aiModelLabel: String = "",
    val isAsking: Boolean = false,
    val aiError: String? = null,
    val isUsedOfflineFallback: Boolean = false,
    val activeModelCount: Int = 0,
    val routingLabel: String = "",
    val vibrateOnCopy: Boolean = true,
    val soundFeedbackEnabled: Boolean = true,
)

class WikiViewModel(private val container: AppContainer) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow(WikiCategory.ALL)
    private val question = MutableStateFlow("")
    private val aiAnswer = MutableStateFlow("")
    private val aiModelLabel = MutableStateFlow("")
    private val isAsking = MutableStateFlow(false)
    private val aiError = MutableStateFlow<String?>(null)
    private val isUsedOfflineFallback = MutableStateFlow(false)

    private var activeHandle: ActiveStreamHandle? = null
    private var askJob: Job? = null

    private data class AskBundle(
        val q: String,
        val ans: String,
        val model: String,
        val asking: Boolean,
        val err: String?,
        val offlineFallback: Boolean,
    )

    private val askFlow = combine(
        question,
        aiAnswer,
        aiModelLabel,
        combine(isAsking, aiError, isUsedOfflineFallback) { asking, err, off -> Triple(asking, err, off) },
    ) { q, ans, model, meta ->
        AskBundle(q, ans, model, meta.first, meta.second, meta.third)
    }

    val uiState: StateFlow<WikiUiState> = combine(
        searchQuery,
        selectedCategory,
        askFlow,
        container.aiSettingsRepository.models,
        container.prefs.prefsFlow,
    ) { q, cat, ask, models, prefs ->
        val lang = prefs.appLanguage.resolve()
        WikiUiState(
            searchQuery = q,
            selectedCategory = cat,
            articles = WikiData.filterArticles(q, cat, lang),
            question = ask.q,
            aiAnswer = ask.ans,
            aiModelLabel = ask.model,
            isAsking = ask.asking,
            aiError = ask.err,
            isUsedOfflineFallback = ask.offlineFallback,
            activeModelCount = models.count { it.isEnabled },
            routingLabel = prefs.aiRoutingMode.label(lang),
            vibrateOnCopy = prefs.vibrateOnCopy,
            soundFeedbackEnabled = prefs.soundFeedbackEnabled,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WikiUiState())

    fun onSearchChange(value: String) {
        searchQuery.value = value
    }

    fun onSelectCategory(cat: WikiCategory) {
        selectedCategory.value = cat
    }

    fun onQuestionChange(value: String) {
        question.value = value
    }

    fun askWikiAssistant(overrideQuestion: String? = null) {
        val rawQ = (overrideQuestion ?: question.value).trim()
        if (rawQ.isBlank()) return
        question.value = rawQ

        stopAsk()
        val handle = ActiveStreamHandle()
        activeHandle = handle
        isAsking.value = true
        aiAnswer.value = ""
        aiModelLabel.value = ""
        aiError.value = null
        isUsedOfflineFallback.value = false

        askJob = viewModelScope.launch {
            val lang = container.prefs.prefsFlow.first().appLanguage.resolve()
            val res = container.aiOrchestrator.runWithFallback(
                slot = AiActionSlot.FAST,
                systemPrompt = WikiData.buildWikiContextForAi(lang),
                userPrompt = rawQ,
                maxTokens = 1024,
                handle = handle,
                onAttemptChanged = { label, _ -> aiModelLabel.value = label },
                onToken = { chunk -> aiAnswer.value += chunk },
                onResetPartial = { aiAnswer.value = "" },
            )
            isAsking.value = false
            if (res.cancelled) {
                if (aiAnswer.value.isBlank()) {
                    aiError.value = when (lang) {
                        com.example.data.model.AppLanguage.EN -> "Request cancelled."
                        com.example.data.model.AppLanguage.AR -> "تم إلغاء الطلب."
                        else -> "Requête annulée."
                    }
                }
                return@launch
            }
            if (res.text.isNotBlank()) {
                aiAnswer.value = res.text
                aiModelLabel.value = res.modelUsedLabel
                aiError.value = res.errorFr
            } else {
                // Bascule propre hors ligne : réponse instantanée par index local
                isUsedOfflineFallback.value = true
                aiError.value = res.errorFr
                aiAnswer.value = WikiData.buildOfflineAssistantAnswer(rawQ, lang)
            }
        }
    }

    fun stopAsk() {
        activeHandle?.cancel()
        askJob?.cancel()
        isAsking.value = false
    }

    fun clearAnswer() {
        stopAsk()
        aiAnswer.value = ""
        aiModelLabel.value = ""
        aiError.value = null
        isUsedOfflineFallback.value = false
    }

    override fun onCleared() {
        stopAsk()
        super.onCleared()
    }
}
