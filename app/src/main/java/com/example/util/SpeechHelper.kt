package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.AppLanguage
import com.example.data.prefs.UserPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Utilitaires purs (testables JVM) pour la synthèse (TTS) et la dictée (STT) natives Android.
 */
object SpeechTextUtils {
    val SUPPORTED_LANGUAGES: List<Pair<String, String>> = listOf(
        "" to "Auto",
        "fr-FR" to "Français",
        "en-US" to "English (US)",
        "en-GB" to "English (UK)",
        "ar-SA" to "العربية",
        "es-ES" to "Español",
        "de-DE" to "Deutsch",
    )

    private val FENCED_CODE_REGEX = Regex("```[a-zA-Z0-9_-]*\\s*[\\s\\S]*?```")
    private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
    private val MD_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val MD_HEADING_REGEX = Regex("(?m)^#{1,6}\\s+")
    private val MD_BULLET_REGEX = Regex("(?m)^\\s*[-*+]\\s+")
    private val MD_STYLE_REGEX = Regex("(\\*\\*|__|~~|\\*|_)")
    private val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")
    private val MULTI_NEWLINE_REGEX = Regex("\\n{3,}")

    fun resolveVoiceTag(explicitTag: String, appLanguage: AppLanguage): String {
        val clean = explicitTag.trim()
        if (clean.isNotEmpty()) return clean
        return when (appLanguage.resolve()) {
            AppLanguage.EN -> "en-US"
            AppLanguage.AR -> "ar-SA"
            else -> "fr-FR"
        }
    }

    fun stripMarkdownForSpeech(raw: String, lang: AppLanguage = AppLanguage.FR): String {
        if (raw.isBlank()) return ""
        val codeLabel = when (lang.resolve()) {
            AppLanguage.EN -> " Code block. "
            AppLanguage.AR -> " كتلة كود. "
            else -> " Bloc de code. "
        }
        var text = raw.replace("\r\n", "\n")
        text = FENCED_CODE_REGEX.replace(text, codeLabel)
        text = MD_LINK_REGEX.replace(text, "$1")
        text = INLINE_CODE_REGEX.replace(text, "$1")
        text = MD_HEADING_REGEX.replace(text, "")
        text = MD_BULLET_REGEX.replace(text, "")
        text = MD_STYLE_REGEX.replace(text, "")
        text = MULTI_SPACE_REGEX.replace(text, " ")
        text = MULTI_NEWLINE_REGEX.replace(text, "\n\n")
        return text.trim()
    }

    fun combineDictation(existing: String, spoken: String, append: Boolean): String {
        val cleanSpoken = spoken.trim()
        if (cleanSpoken.isEmpty()) return existing
        if (!append || existing.isBlank()) return cleanSpoken
        val sep = if (existing.endsWith(" ") || existing.endsWith("\n")) "" else " "
        return existing + sep + cleanSpoken
    }

    /** Découpe un texte long pour respecter la limite interne de TextToSpeech (~4000 car.). */
    fun splitForTtsChunks(text: String, maxLen: Int = 3200): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (maxLen <= 0 || trimmed.length <= maxLen) return listOf(trimmed)
        val chunks = mutableListOf<String>()
        var remaining = trimmed
        while (remaining.length > maxLen) {
            val window = remaining.substring(0, maxLen)
            val splitAt = maxOf(
                window.lastIndexOf(". "),
                window.lastIndexOf("! "),
                window.lastIndexOf("? "),
                window.lastIndexOf("؟ "),
                window.lastIndexOf("\n"),
                window.lastIndexOf(" "),
            )
            val cut = if (splitAt >= maxLen / 2) splitAt + 1 else maxLen
            chunks.add(remaining.substring(0, cut).trim())
            remaining = remaining.substring(cut).trimStart()
        }
        if (remaining.isNotEmpty()) chunks.add(remaining)
        return chunks.filter { it.isNotEmpty() }
    }

    fun resolveSpeechErrorMessage(errorCode: Int, appLanguage: AppLanguage = AppLanguage.FR): String {
        return when (appLanguage.resolve()) {
            AppLanguage.EN -> when (errorCode) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio error: check your microphone."
                SpeechRecognizer.ERROR_CLIENT -> "Dictation interrupted."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required for dictation."
                SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout for dictation."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Speak closer to the mic."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service busy. Try again shortly."
                SpeechRecognizer.ERROR_SERVER -> "Android speech service error."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice detected."
                else -> "Voice dictation unavailable (code $errorCode)."
            }
            AppLanguage.AR -> when (errorCode) {
                SpeechRecognizer.ERROR_AUDIO -> "خطأ في الصوت: تحقق من الميكروفون."
                SpeechRecognizer.ERROR_CLIENT -> "توقف الإملاء الصوتي."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مطلوب إذن الميكروفون للإملاء الصوتي."
                SpeechRecognizer.ERROR_NETWORK -> "خطأ في الشبكة أثناء التعرف على الصوت."
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "انتهت مهلة الشبكة للإملاء الصوتي."
                SpeechRecognizer.ERROR_NO_MATCH -> "لم يتم التعرف على كلام. حاول الاقتراب من الميكروفون."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة الصوت مشغولة. حاول بعد لحظة."
                SpeechRecognizer.ERROR_SERVER -> "خطأ في خدمة الصوت من أندرويد."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم يتم التقاط أي صوت."
                else -> "الإملاء الصوتي غير متاح (الرمز $errorCode)."
            }
            else -> when (errorCode) {
                SpeechRecognizer.ERROR_AUDIO -> "Erreur audio : vérifiez le microphone."
                SpeechRecognizer.ERROR_CLIENT -> "Dictée interrompue."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission micro requise pour la dictée."
                SpeechRecognizer.ERROR_NETWORK -> "Erreur réseau lors de la reconnaissance vocale."
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Délai réseau dépassé pour la dictée."
                SpeechRecognizer.ERROR_NO_MATCH -> "Aucune parole reconnue. Réessayez plus près du micro."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Service vocal occupé. Réessayez dans un instant."
                SpeechRecognizer.ERROR_SERVER -> "Erreur du service vocal Android."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Aucune voix détectée."
                else -> "Dictée vocale indisponible (code $errorCode)."
            }
        }
    }

    fun languageLabelFor(tag: String, appLanguage: AppLanguage = AppLanguage.FR): String {
        if (tag.isBlank()) {
            return when (appLanguage.resolve()) {
                AppLanguage.EN -> "Auto (app language)"
                AppLanguage.AR -> "تلقائي (لغة التطبيق)"
                else -> "Auto (langue de l'app)"
            }
        }
        return SUPPORTED_LANGUAGES.firstOrNull { it.first == tag }?.second ?: tag
    }
}

/**
 * Contrôleur natif Android TextToSpeech initialisé paresseusement (zéro impact au démarrage).
 */
class NativeTtsController(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean = false
    @Volatile private var pendingRequest: Pair<String, UserPrefs>? = null
    @Volatile private var activeUtteranceCount: Int = 0
    @Volatile private var lastLang: AppLanguage = AppLanguage.FR

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun speak(rawText: String, prefs: UserPrefs) {
        val uiLang = prefs.appLanguage.resolve()
        lastLang = uiLang
        if (!prefs.ttsEnabled) {
            _statusMessage.value = when (uiLang) {
                AppLanguage.EN -> "Text-to-speech is disabled in Settings."
                AppLanguage.AR -> "النطق الصوتي معطل في الإعدادات."
                else -> "La synthèse vocale est désactivée dans Réglages."
            }
            return
        }
        val prepared = if (prefs.ttsStripMarkdown) {
            SpeechTextUtils.stripMarkdownForSpeech(rawText, uiLang)
        } else {
            rawText.trim()
        }
        if (prepared.isEmpty()) {
            _statusMessage.value = when (uiLang) {
                AppLanguage.EN -> "Nothing to read aloud."
                AppLanguage.AR -> "لا يوجد نص للقراءة."
                else -> "Aucun texte à lire."
            }
            return
        }
        val existing = tts
        if (existing == null) {
            pendingRequest = prepared to prefs
            initTts()
            return
        }
        if (!ready) {
            pendingRequest = prepared to prefs
            return
        }
        dispatchSpeech(existing, prepared, prefs)
    }

    fun testVoice(prefs: UserPrefs) {
        val effectiveTag = SpeechTextUtils.resolveVoiceTag(prefs.ttsLanguageTag, prefs.appLanguage)
        val sample = when {
            effectiveTag.startsWith("en") -> "Hello, native Android text to speech is ready in MFTH Planner."
            effectiveTag.startsWith("ar") -> "مرحباً، تحويل النص إلى كلام جاهز الآن في التطبيق."
            effectiveTag.startsWith("es") -> "Hola, la síntesis de voz nativa de Android está lista."
            effectiveTag.startsWith("de") -> "Hallo, die native Android-Sprachausgabe ist bereit."
            else -> "Bonjour, la synthèse vocale native Android est prête dans MFTH Planner."
        }
        speak(sample, prefs.copy(ttsEnabled = true))
    }

    fun stop() {
        pendingRequest = null
        activeUtteranceCount = 0
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun release() {
        pendingRequest = null
        activeUtteranceCount = 0
        _isSpeaking.value = false
        ready = false
        val engine = tts
        tts = null
        runCatching {
            engine?.stop()
            engine?.shutdown()
        }
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
                            if (activeUtteranceCount == 0) {
                                _isSpeaking.value = false
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            activeUtteranceCount = 0
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            activeUtteranceCount = 0
                            _isSpeaking.value = false
                            _statusMessage.value = when (lastLang) {
                                AppLanguage.EN -> "Speech playback error (code $errorCode)."
                                AppLanguage.AR -> "خطأ في القراءة الصوتية (رمز $errorCode)."
                                else -> "Erreur de lecture vocale (code $errorCode)."
                            }
                        }
                    })
                    pendingRequest?.let { (text, prefs) ->
                        pendingRequest = null
                        tts?.let { dispatchSpeech(it, text, prefs) }
                    }
                } else {
                    ready = false
                    pendingRequest = null
                    _isSpeaking.value = false
                    _statusMessage.value = when (lastLang) {
                        AppLanguage.EN -> "Android TTS engine unavailable on this device."
                        AppLanguage.AR -> "محرك النطق الصوتي غير متوفر على هذا الجهاز."
                        else -> "Moteur TTS Android indisponible sur cet appareil."
                    }
                }
            }
        }.onFailure {
            ready = false
            pendingRequest = null
            _isSpeaking.value = false
            _statusMessage.value = when (lastLang) {
                AppLanguage.EN -> "Unable to initialize Android speech engine."
                AppLanguage.AR -> "تعذر تشغيل محرك النطق الصوتي."
                else -> "Impossible d'initialiser la synthèse vocale Android."
            }
        }
    }

    private fun dispatchSpeech(engine: TextToSpeech, text: String, prefs: UserPrefs) {
        val uiLang = prefs.appLanguage.resolve()
        val effectiveTag = SpeechTextUtils.resolveVoiceTag(prefs.ttsLanguageTag, uiLang)
        val targetLocale = Locale.forLanguageTag(effectiveTag)
        val langResult = runCatching { engine.setLanguage(targetLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            runCatching { engine.setLanguage(Locale.getDefault()) }
            if (prefs.ttsLanguageTag.isNotBlank()) {
                _statusMessage.value = when (uiLang) {
                    AppLanguage.EN -> "Voice \"$effectiveTag\" missing — using system voice."
                    AppLanguage.AR -> "حزمة الصوت «$effectiveTag» غير مثبتة — تم استخدام صوت النظام."
                    else -> "Langue « $effectiveTag » absente — langue système utilisée."
                }
            }
        }
        engine.setSpeechRate(prefs.ttsSpeechRate.coerceIn(0.6f, 1.8f))
        engine.setPitch(prefs.ttsPitch.coerceIn(0.6f, 1.5f))

        val chunks = SpeechTextUtils.splitForTtsChunks(text)
        if (chunks.isEmpty()) return
        activeUtteranceCount = chunks.size
        _isSpeaking.value = true
        chunks.forEachIndexed { idx, chunk ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = "mfth_tts_${UUID.randomUUID()}_$idx"
            val code = engine.speak(chunk, mode, null, id)
            if (code == TextToSpeech.ERROR) {
                activeUtteranceCount = 0
                _isSpeaking.value = false
                _statusMessage.value = when (uiLang) {
                    AppLanguage.EN -> "Unable to start speech playback."
                    AppLanguage.AR -> "تعذر بدء القراءة الصوتية."
                    else -> "Impossible de démarrer la lecture vocale."
                }
                return
            }
        }
    }
}

/**
 * Contrôleur natif Android SpeechRecognizer (avec construction d'Intent de secours).
 * Ne conserve aucune référence d'Activity et libère systématiquement le micro.
 */
class NativeSttController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile
    private var continuousActive: Boolean = false
    private var continuousRestartRunnable: Runnable? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isContinuousMode = MutableStateFlow(false)
    val isContinuousMode: StateFlow<Boolean> = _isContinuousMode.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isRecognitionAvailable(): Boolean {
        val hasIntentActivity = runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.resolveActivity(appContext.packageManager) != null
        }.getOrDefault(false)
        return hasIntentActivity || runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun startListening(
        languageTag: String,
        preferOffline: Boolean,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit = {},
    ): Boolean {
        stopListening()
        if (!isRecognitionAvailable()) {
            return false
        }
        val intent = buildRecognizerIntent(languageTag, preferOffline, appLanguage)
        return runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialText.value = ""
                    _errorMessage.value = null
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    val msg = SpeechTextUtils.resolveSpeechErrorMessage(error, appLanguage)
                    _isListening.value = false
                    _partialText.value = ""
                    _errorMessage.value = msg
                    cleanupRecognizer()
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    _isListening.value = false
                    _partialText.value = ""
                    cleanupRecognizer()
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        _partialText.value = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer = sr
            _isListening.value = true
            sr.startListening(intent)
            true
        }.getOrElse {
            _isListening.value = false
            cleanupRecognizer()
            false
        }
    }

    /**
     * Démarre une boucle d'écoute continue mains libres (nécessite RECORD_AUDIO).
     * Retourner `false` depuis [onSegment] arrête immédiatement la boucle (ex: « arrête dicter »).
     */
    fun startContinuousListening(
        languageTag: String,
        preferOffline: Boolean,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
        onSegment: (String) -> Boolean,
        onFatalError: (String) -> Unit = {},
    ): Boolean {
        stopListening()
        if (!runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)) {
            return false
        }
        continuousActive = true
        _isContinuousMode.value = true
        _errorMessage.value = null
        launchContinuousCycle(languageTag, preferOffline, appLanguage, onSegment, onFatalError)
        return true
    }

    private fun launchContinuousCycle(
        languageTag: String,
        preferOffline: Boolean,
        appLanguage: AppLanguage,
        onSegment: (String) -> Boolean,
        onFatalError: (String) -> Unit,
    ) {
        if (!continuousActive) return
        val intent = buildRecognizerIntent(languageTag, preferOffline, appLanguage)
        val ok = runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialText.value = ""
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _partialText.value = ""
                    cleanupRecognizer()
                    val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    if (continuousActive && recoverable) {
                        scheduleContinuousRestart(
                            delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 650L else 220L,
                            languageTag = languageTag,
                            preferOffline = preferOffline,
                            appLanguage = appLanguage,
                            onSegment = onSegment,
                            onFatalError = onFatalError,
                        )
                    } else if (continuousActive) {
                        val msg = SpeechTextUtils.resolveSpeechErrorMessage(error, appLanguage)
                        _errorMessage.value = msg
                        stopContinuousListening()
                        onFatalError(msg)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    _isListening.value = false
                    _partialText.value = ""
                    cleanupRecognizer()
                    var keepGoing = continuousActive
                    if (text.isNotEmpty() && continuousActive) {
                        keepGoing = onSegment(text)
                    }
                    if (keepGoing && continuousActive) {
                        scheduleContinuousRestart(
                            delayMs = 180L,
                            languageTag = languageTag,
                            preferOffline = preferOffline,
                            appLanguage = appLanguage,
                            onSegment = onSegment,
                            onFatalError = onFatalError,
                        )
                    } else {
                        stopContinuousListening()
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        _partialText.value = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer = sr
            _isListening.value = true
            sr.startListening(intent)
            true
        }.getOrDefault(false)
        if (!ok) {
            stopContinuousListening()
            onFatalError(SpeechTextUtils.resolveSpeechErrorMessage(SpeechRecognizer.ERROR_CLIENT, appLanguage))
        }
    }

    private fun scheduleContinuousRestart(
        delayMs: Long,
        languageTag: String,
        preferOffline: Boolean,
        appLanguage: AppLanguage,
        onSegment: (String) -> Boolean,
        onFatalError: (String) -> Unit,
    ) {
        continuousRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (continuousActive) {
                launchContinuousCycle(languageTag, preferOffline, appLanguage, onSegment, onFatalError)
            }
        }
        continuousRestartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    fun stopContinuousListening() {
        continuousActive = false
        _isContinuousMode.value = false
        continuousRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        continuousRestartRunnable = null
        cleanupRecognizer()
        _isListening.value = false
        _partialText.value = ""
    }

    fun stopListening() {
        continuousActive = false
        _isContinuousMode.value = false
        continuousRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        continuousRestartRunnable = null
        val sr = recognizer
        _isListening.value = false
        _partialText.value = ""
        if (sr != null) {
            runCatching { sr.stopListening() }
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
            recognizer = null
        }
    }

    private fun cleanupRecognizer() {
        val sr = recognizer ?: return
        recognizer = null
        runCatching { sr.destroy() }
    }

    fun buildRecognizerIntent(
        languageTag: String,
        preferOffline: Boolean,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
    ): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            val resolvedTag = if (languageTag.isNotBlank()) {
                languageTag
            } else if (appLanguage != AppLanguage.SYSTEM) {
                SpeechTextUtils.resolveVoiceTag("", appLanguage)
            } else {
                Locale.getDefault().toLanguageTag()
            }
            if (resolvedTag.isNotBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedTag)
            }
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
    }
}
