package com.example.companion

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.PrivateLmAutoConnector
import com.example.data.ai.PrivateLmStatus
import com.example.data.i18n.label
import com.example.data.model.AiActionSlot
import com.example.data.model.AppLanguage
import com.example.data.model.BlockType
import com.example.data.model.ChatTurn
import com.example.data.model.ProjectSummary
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.UserPrefs
import com.example.data.repository.PlannerRepository
import com.example.util.AppErrorLog
import com.example.util.AppWindowHelper
import com.example.util.ClipboardHelper
import com.example.util.ClipboardMonitor
import com.example.util.DiagnosticRunner
import com.example.util.ErrorSeverity
import com.example.util.NativeTtsController
import com.example.util.NetworkMonitor
import com.example.util.TokenEstimator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Cerveau vivant et autonome du Compagnon MFTH :
 * observe en douceur le presse-papiers, le réseau, PrivateLM, le lecteur audio, les projets,
 * l'heure et la batterie pour réagir tout seul, parler avec la voix native Android,
 * exécuter des micro-actions utiles et dialoguer comme un ami attentionné.
 */
class CompanionEngine(
    context: Context,
    private val prefs: AppPreferences,
    private val plannerRepository: PlannerRepository,
    private val clipboardMonitor: ClipboardMonitor,
    private val networkMonitor: NetworkMonitor,
    private val privateLmAutoConnector: PrivateLmAutoConnector,
    private val aiOrchestrator: AiOrchestrator,
    private val ttsController: NativeTtsController,
    private val musicPlayer: MusicPlayerController,
    private val notificationHelper: CompanionNotificationHelper,
    private val scope: CoroutineScope,
) {
    companion object {
        fun cleanDictationLocally(raw: String): String {
            val fillerRegex = Regex("\\b(euh+|hum+|hm+|uh+|um+)\\b", RegexOption.IGNORE_CASE)
            val lines = raw.lines()
                .map { line ->
                    line.replace(fillerRegex, " ")
                        .replace(Regex("\\s+"), " ")
                        .replace(Regex("\\s+([,.!?;:])"), "$1")
                        .replace(Regex("([,;:])([^\\s])"), "$1 $2")
                        .trim()
                }
                .filter { it.isNotBlank() }
            if (lines.isEmpty()) return ""
            return lines.joinToString("\n") { line ->
                val cap = line.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
                if (cap.last() in charArrayOf('.', '!', '?', ':', '…', '؟')) cap else "$cap."
            }
        }

        fun parseAiCleanedDictation(
            rawAiOutput: String,
            fallbackText: String,
            fallbackTitle: String,
        ): Pair<String, String> {
            val cleaned = AiOrchestrator.stripReasoningTags(rawAiOutput).trim()
            if (cleaned.isBlank()) return fallbackTitle to fallbackText
            val lines = cleaned.lines().map { it.trimEnd() }
            val titleLine = lines.firstOrNull {
                it.startsWith("TITLE:", ignoreCase = true) || it.startsWith("TITRE:", ignoreCase = true)
            }
            val parsedTitle = titleLine
                ?.substringAfter(':')
                ?.trim()
                ?.trim('"', '«', '»', '*')
                ?.take(60)
                ?.takeIf { it.isNotBlank() }
                ?: fallbackTitle
            val bodyStartIdx = lines.indexOfFirst {
                it.startsWith("TEXT:", ignoreCase = true) || it.startsWith("TEXTE:", ignoreCase = true)
            }
            val parsedBody = if (bodyStartIdx >= 0) {
                val firstPart = lines[bodyStartIdx].substringAfter(':').trim()
                val rest = lines.drop(bodyStartIdx + 1).joinToString("\n").trim()
                listOf(firstPart, rest).filter { it.isNotBlank() }.joinToString("\n")
            } else {
                lines.filterNot { it == titleLine }.joinToString("\n").trim()
            }.ifBlank { fallbackText }
            return parsedTitle to parsedBody
        }
    }

    private val appContext = context.applicationContext

    private val _mood = MutableStateFlow(CompanionMood.HAPPY)
    val mood: StateFlow<CompanionMood> = _mood.asStateFlow()

    private val _currentThought = MutableStateFlow(CompanionCopy.bootThought(AppLanguage.SYSTEM, "Dove"))
    val currentThought: StateFlow<CompanionThought> = _currentThought.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<CompanionChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<CompanionChatMessage>> = _chatMessages.asStateFlow()

    private val _activityLog = MutableStateFlow<List<CompanionActivityEntry>>(emptyList())
    val activityLog: StateFlow<List<CompanionActivityEntry>> = _activityLog.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _navigationEvents = MutableSharedFlow<CompanionCommandNavigation>(extraBufferCapacity = 6)
    val navigationEvents: SharedFlow<CompanionCommandNavigation> = _navigationEvents.asSharedFlow()

    private val _statusToast = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val statusToast: SharedFlow<String> = _statusToast.asSharedFlow()

    private val _dictationState = MutableStateFlow<DictationState>(DictationState.Idle)
    val dictationState: StateFlow<DictationState> = _dictationState.asStateFlow()

    private val _lastVoiceReply = MutableStateFlow("")
    val lastVoiceReply: StateFlow<String> = _lastVoiceReply.asStateFlow()

    private val _lastVoiceActionLabel = MutableStateFlow<String?>(null)
    val lastVoiceActionLabel: StateFlow<String?> = _lastVoiceActionLabel.asStateFlow()

    private val sessionStartMs: Long = System.currentTimeMillis()
    @Volatile
    private var lastAutoSpeechMs: Long = 0L
    @Volatile
    private var lastSystemNotifMs: Long = 0L
    @Volatile
    private var lastProjectReactionMs: Long = 0L
    @Volatile
    private var heartbeatStep: Int = 0
    @Volatile
    private var greetingSent: Boolean = false
    @Volatile
    private var lastClipboardSeenText: String = ""
    @Volatile
    private var lastPrivateLmConnected: Boolean = false
    @Volatile
    private var lastLowBatteryWarned: Boolean = false
    @Volatile
    private var lastChargingState: Boolean? = null
    @Volatile
    private var prevProjectsSnapshot: Map<String, ProjectSummary>? = null

    private var heartbeatJob: Job? = null

    init {
        observeSubsystems()
        startAutonomousHeartbeat()
    }

    private fun observeSubsystems() {
        // 0. Mettre à jour la pensée d'accueil si la langue change
        scope.launch {
            var lastLang: AppLanguage? = null
            prefs.prefsFlow.collect { p ->
                val resolved = p.appLanguage.resolve()
                if (lastLang != null && lastLang != resolved && _currentThought.value.id == "boot") {
                    _currentThought.value = CompanionCopy.bootThought(resolved, p.companionName)
                }
                lastLang = resolved
            }
        }

        // 1. Baisse automatiquement la musique quand le Compagnon parle (ducking doux)
        scope.launch {
            ttsController.isSpeaking.collect { speaking ->
                val curPrefs = prefs.prefsFlow.first()
                musicPlayer.setSpeechDucking(speaking && curPrefs.musicAutoDuckOnSpeech)
            }
        }

        // 2. Réaction dynamique au presse-papiers
        scope.launch {
            clipboardMonitor.latestEvent.collect { event ->
                if (event == null) return@collect
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled || !curPrefs.companionNotifyClipboard) return@collect
                if (event.entry.content == lastClipboardSeenText) return@collect
                lastClipboardSeenText = event.entry.content

                val lang = curPrefs.appLanguage.resolve()
                val cat = event.entry.category
                val reaction = CompanionCopy.clipboardReaction(
                    lang = lang,
                    hasUrl = AppWindowHelper.extractNormalizedUrl(event.entry.content) != null,
                    isCode = cat.name == "CODE",
                    isDup = event.isDuplicate,
                    cat = cat,
                    preview = event.entry.content,
                )
                emitThought(
                    text = reaction,
                    mood = CompanionMood.CURIOUS,
                    category = CompanionCopy.t(lang, "Presse-papiers", "Clipboard", "الحافظة"),
                    actionLabel = CompanionCopy.t(lang, "Ouvrir presse-papiers", "Open clipboard", "فتح الحافظة"),
                    actionKind = CompanionActionKind.OPEN_CLIPBOARD,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled && event.entry.content.length > 18,
                    prefs = curPrefs,
                )
                logActivity(
                    CompanionCopy.t(lang, "Réaction presse-papiers", "Clipboard reaction", "تفاعل الحافظة"),
                    reaction,
                    CompanionCopy.t(lang, "Veille", "Watch", "مراقبة"),
                )
            }
        }

        // 3. Réaction au réseau (hors ligne / retour en ligne)
        scope.launch {
            networkMonitor.isOnlineFlow.drop(1).collect { online ->
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled || !curPrefs.companionNotifySystem) return@collect
                val lang = curPrefs.appLanguage.resolve()
                val msg = if (online) {
                    CompanionCopy.t(
                        lang,
                        "Connexion Internet retrouvée ! Tous tes modèles Mode A et recherches web sont disponibles.",
                        "Internet connection restored! All Mode A models and web search are available.",
                        "تمت استعادة الاتصال بالإنترنت! جميع نماذج الوضع A والبحث متاحة الآن.",
                    )
                } else {
                    CompanionCopy.t(
                        lang,
                        "Plus de connexion détectée. Pas de panique : tes projets, ton lecteur et le mode local restent 100 % prêts.",
                        "No internet detected. Don't worry: your projects, music player, and local models stay 100% ready.",
                        "انقطع الاتصال بالإنترنت. لا تقلق: مشاريعك ومشغل الصوت والوضع المحلي جاهزة بالكامل.",
                    )
                }
                val netLabel = CompanionCopy.t(lang, "Réseau", "Network", "الشبكة")
                emitThought(
                    text = msg,
                    mood = if (online) CompanionMood.HAPPY else CompanionMood.FOCUSED,
                    category = netLabel,
                    actionLabel = if (!online) CompanionCopy.t(lang, "Vérifier PrivateLM", "Check PrivateLM", "فحص PrivateLM") else null,
                    actionKind = if (!online) CompanionActionKind.CONNECT_PRIVATELM else CompanionActionKind.NONE,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications,
                    prefs = curPrefs,
                )
                if (curPrefs.companionSpeakNotifications && shouldPostSystemNotif()) {
                    notificationHelper.postCompanionNotification(
                        title = "${curPrefs.companionName} · $netLabel",
                        body = msg,
                        category = netLabel,
                    )
                }
                logActivity(netLabel, msg, CompanionCopy.t(lang, "Système", "System", "النظام"))
            }
        }

        // 4. Réaction quand PrivateLM se connecte tout seul
        scope.launch {
            privateLmAutoConnector.status.collect { st ->
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled) return@collect
                val lang = curPrefs.appLanguage.resolve()
                val isNowConnected = st is PrivateLmStatus.Connected
                if (isNowConnected && !lastPrivateLmConnected) {
                    lastPrivateLmConnected = true
                    val msg = CompanionCopy.t(
                        lang,
                        "Super nouvelle : ${st.label} est en ligne avec ${st.modelCount} modèle(s) local !",
                        "Great news: ${st.label} is online with ${st.modelCount} local model(s)!",
                        "خبر رائع: ${st.label} متصل الآن مع ${st.modelCount} نموذج محلي!",
                    )
                    emitThought(
                        text = msg,
                        mood = CompanionMood.EXCITED,
                        category = "PrivateLM",
                        actionLabel = CompanionCopy.t(lang, "Fournisseurs IA", "AI Providers", "مزودو الذكاء"),
                        actionKind = CompanionActionKind.OPEN_PROVIDERS,
                        speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                        prefs = curPrefs,
                    )
                    logActivity("PrivateLM", msg, "PrivateLM")
                } else if (!isNowConnected) {
                    lastPrivateLmConnected = false
                }
            }
        }

        // 5. Réaction quand la musique change ou quand la minuterie s'arrête
        scope.launch {
            musicPlayer.events.collect { event ->
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled) return@collect
                val lang = curPrefs.appLanguage.resolve()
                val musicCat = CompanionCopy.t(lang, "Musique", "Music", "الموسيقى")
                when (event) {
                    is MusicPlayerEvent.TrackStarted -> {
                        val msg = if (event.track.isAmbient) {
                            CompanionCopy.t(
                                lang,
                                "Ambiance « ${event.track.title} » lancée. Installe-toi bien !",
                                "Ambiance \"${event.track.title}\" started. Make yourself comfortable!",
                                "تم تشغيل أجواء «${event.track.title}». استمتع بالهدوء!",
                            )
                        } else {
                            CompanionCopy.t(
                                lang,
                                "Lecture en cours : « ${event.track.title} ».",
                                "Now playing: \"${event.track.title}\".",
                                "قيد التشغيل الآن: «${event.track.title}».",
                            )
                        }
                        _mood.value = CompanionMood.CHILL
                        _currentThought.value = CompanionThought(
                            id = UUID.randomUUID().toString(),
                            text = msg,
                            mood = CompanionMood.CHILL,
                            categoryLabel = musicCat,
                            actionLabel = CompanionCopy.t(lang, "Lecteur", "Player", "المشغل"),
                            actionKind = CompanionActionKind.OPEN_MUSIC,
                        )
                        logActivity(musicCat, msg, musicCat)
                    }
                    MusicPlayerEvent.SleepTimerFinished -> {
                        val msg = CompanionCopy.t(
                            lang,
                            "Minuterie musicale terminée ! J'ai mis la lecture en pause tout en douceur.",
                            "Music sleep timer finished! I gently paused playback.",
                            "انتهى مؤقت النوم للموسيقى! أوقفت التشغيل بهدوء.",
                        )
                        emitThought(
                            text = msg,
                            mood = CompanionMood.CHILL,
                            category = CompanionCopy.t(lang, "Minuteur", "Timer", "المؤقت"),
                            speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                            prefs = curPrefs,
                        )
                        notificationHelper.postCompanionNotification(
                            title = "${curPrefs.companionName} · $musicCat",
                            body = msg,
                            category = musicCat,
                        )
                        logActivity(musicCat, msg, musicCat)
                    }
                    is MusicPlayerEvent.Error -> {
                        logActivity(musicCat, event.message, musicCat)
                    }
                }
            }
        }

        // 6. Réaction autonome vivante aux progrès des projets (création, blocs terminés, zéro « À vérifier »)
        scope.launch {
            plannerRepository.projectSummaries.collect { summaries ->
                val currentMap = summaries.filter { !it.project.isArchived }.associateBy { it.project.id }
                val prevMap = prevProjectsSnapshot
                prevProjectsSnapshot = currentMap
                if (prevMap == null) return@collect

                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled || !curPrefs.companionProactiveEnabled) return@collect
                val now = System.currentTimeMillis()
                if (now - lastProjectReactionMs < 8_000L) return@collect

                val lang = curPrefs.appLanguage.resolve()
                val name = curPrefs.companionName.ifBlank { "Dove" }

                val created = currentMap.values.firstOrNull { it.project.id !in prevMap.keys }
                val clearedVerify = currentMap.values.firstOrNull { s ->
                    val p = prevMap[s.project.id]
                    p != null && p.toVerifyBlocks > 0 && s.toVerifyBlocks == 0
                }
                val completedPair = currentMap.values.firstNotNullOfOrNull { s ->
                    val p = prevMap[s.project.id] ?: return@firstNotNullOfOrNull null
                    val delta = s.doneBlocks - p.doneBlocks
                    if (delta > 0) s to delta else null
                }
                val addedPair = currentMap.values.firstNotNullOfOrNull { s ->
                    val p = prevMap[s.project.id] ?: return@firstNotNullOfOrNull null
                    val delta = s.totalBlocks - p.totalBlocks
                    if (delta > 0) s to delta else null
                }

                val reactionText: String
                val reactionMood: CompanionMood
                val actionKind: CompanionActionKind
                val actionLabel: String
                when {
                    created != null -> {
                        reactionText = CompanionCopy.projectReaction(lang, name, created.project.name, 0, true, 0, false)
                        reactionMood = CompanionMood.EXCITED
                        actionKind = CompanionActionKind.OPEN_TEMPLATES
                        actionLabel = CompanionCopy.t(lang, "Modèles", "Templates", "القوالب")
                    }
                    clearedVerify != null -> {
                        reactionText = CompanionCopy.projectReaction(lang, name, clearedVerify.project.name, 0, false, 0, true)
                        reactionMood = CompanionMood.EXCITED
                        actionKind = CompanionActionKind.OPEN_PROJECTS
                        actionLabel = CompanionCopy.t(lang, "Projets", "Projects", "المشاريع")
                    }
                    completedPair != null -> {
                        reactionText = CompanionCopy.projectReaction(lang, name, completedPair.first.project.name, completedPair.second, false, 0, false)
                        reactionMood = CompanionMood.HAPPY
                        actionKind = CompanionActionKind.OPEN_PROJECTS
                        actionLabel = CompanionCopy.t(lang, "Voir projets", "View projects", "عرض المشاريع")
                    }
                    addedPair != null -> {
                        reactionText = CompanionCopy.projectReaction(lang, name, addedPair.first.project.name, 0, false, addedPair.second, false)
                        reactionMood = CompanionMood.CURIOUS
                        actionKind = CompanionActionKind.OPEN_AI_ACTIONS
                        actionLabel = CompanionCopy.t(lang, "Actions IA", "AI Actions", "إجراءات الذكاء")
                    }
                    else -> return@collect
                }
                if (reactionText.isBlank()) return@collect
                lastProjectReactionMs = now
                emitThought(
                    text = reactionText,
                    mood = reactionMood,
                    category = CompanionCopy.t(lang, "Projets", "Projects", "المشاريع"),
                    actionLabel = actionLabel,
                    actionKind = actionKind,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                    prefs = curPrefs,
                )
                logActivity(CompanionCopy.t(lang, "Réaction projet", "Project reaction", "تفاعل مشروع"), reactionText, "Projects")
            }
        }
    }

    private fun startAutonomousHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            delay(3500L)
            while (isActive) {
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled) {
                    delay(12_000L)
                    continue
                }

                if (!greetingSent) {
                    greetingSent = true
                    runGreetingAndBootGreeting(curPrefs)
                }

                val baseDelayMs = (curPrefs.companionIntervalSec.coerceIn(15, 300) * 1000L)
                val effectiveDelay = if (curPrefs.batterySaverMode) maxOf(baseDelayMs, 90_000L) else baseDelayMs
                delay(effectiveDelay)

                val latestPrefs = prefs.prefsFlow.first()
                if (latestPrefs.companionEnabled && latestPrefs.companionProactiveEnabled) {
                    performAutonomousInitiative(latestPrefs, forcedByUser = false)
                }
            }
        }
    }

    private suspend fun runGreetingAndBootGreeting(curPrefs: UserPrefs) {
        val lang = curPrefs.appLanguage.resolve()
        val projects = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val musicSt = musicPlayer.state.value
        val greeting = CompanionCopy.greeting(curPrefs, projects, musicSt.isPlaying, musicSt.currentTrack?.title)
        _chatMessages.value = listOf(
            CompanionChatMessage(
                id = UUID.randomUUID().toString(),
                isFromUser = false,
                text = greeting,
            )
        )
        emitThought(
            text = greeting,
            mood = CompanionMood.HAPPY,
            category = CompanionCopy.t(lang, "Accueil", "Home", "الرئيسية"),
            actionLabel = CompanionCopy.t(lang, "Résumer projets", "Summarize projects", "تلخيص المشاريع"),
            actionKind = CompanionActionKind.OPEN_PROJECTS,
            speakIfAuto = curPrefs.companionAutoSpeakEnabled,
            prefs = curPrefs,
        )
    }

    fun triggerInitiativeNow() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            performAutonomousInitiative(curPrefs, forcedByUser = true)
        }
    }

    private suspend fun performAutonomousInitiative(curPrefs: UserPrefs, forcedByUser: Boolean) {
        val lang = curPrefs.appLanguage.resolve()
        val summaries = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val totalBlocks = summaries.sumOf { it.totalBlocks }
        val toVerify = summaries.sumOf { it.toVerifyBlocks }
        val unsent = summaries.sumOf { it.unsentBlocks }
        val trashCount = runCatching { plannerRepository.trashCount.first() }.getOrDefault(0)
        val (batteryPct, isCharging) = readBatteryStatus()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val musicPlaying = musicPlayer.state.value.isPlaying
        val sessionMinutes = ((System.currentTimeMillis() - sessionStartMs) / 60_000L).coerceAtLeast(0L)

        // Réaction au branchement du chargeur
        val prevCharging = lastChargingState
        lastChargingState = isCharging
        if (prevCharging != null && !prevCharging && isCharging && curPrefs.companionNotifySystem) {
            val chgMsg = CompanionCopy.batteryReaction(lang, curPrefs.companionName, batteryPct, charging = true)
            if (chgMsg.isNotBlank()) {
                emitThought(
                    text = chgMsg,
                    mood = CompanionMood.HAPPY,
                    category = CompanionCopy.t(lang, "Batterie", "Battery", "البطارية"),
                    actionLabel = CompanionCopy.t(lang, "Modèles IA", "AI Models", "نماذج الذكاء"),
                    actionKind = CompanionActionKind.OPEN_PROVIDERS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications,
                    prefs = curPrefs,
                )
                logActivity(CompanionCopy.t(lang, "Charge détectée", "Charging", "شحن البطارية"), chgMsg, "System")
                return
            }
        }

        if (batteryPct in 1..18 && !isCharging && !lastLowBatteryWarned && curPrefs.companionNotifySystem) {
            lastLowBatteryWarned = true
            val msg = CompanionCopy.batteryReaction(lang, curPrefs.companionName, batteryPct, charging = false)
            emitThought(
                text = msg,
                mood = CompanionMood.ALERT,
                category = CompanionCopy.t(lang, "Batterie", "Battery", "البطارية"),
                actionLabel = CompanionCopy.t(lang, "Réglages", "Settings", "الإعدادات"),
                actionKind = CompanionActionKind.OPEN_SETTINGS,
                speakIfAuto = curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications,
                prefs = curPrefs,
            )
            notificationHelper.postCompanionNotification(
                title = "${curPrefs.companionName} · $batteryPct%",
                body = msg,
                category = CompanionCopy.t(lang, "Batterie", "Battery", "البطارية"),
            )
            logActivity(CompanionCopy.t(lang, "Veille batterie", "Battery watch", "مراقبة البطارية"), msg, "System")
            return
        } else if (batteryPct > 25 || isCharging) {
            lastLowBatteryWarned = false
        }

        val step = heartbeatStep++ % 6
        // Pensée spontanée IA (quand l'utilisateur clique "Réagir / Surprends-moi" ou tous les 3 battements hors économie batterie)
        if ((forcedByUser || (!curPrefs.batterySaverMode && step == 5)) && !_isThinking.value) {
            val aiThought = runCatching {
                val sys = CompanionCopy.autonomousThoughtSystemPrompt(
                    curPrefs = curPrefs,
                    projects = summaries,
                    playing = musicPlaying,
                    trackTitle = musicPlayer.state.value.currentTrack?.title,
                    batteryPct = batteryPct,
                    isCharging = isCharging,
                    sessionMinutes = sessionMinutes,
                    lastClipHint = lastClipboardSeenText.take(40),
                )
                val res = aiOrchestrator.runWithFallback(
                    slot = AiActionSlot.ASSISTANT,
                    systemPrompt = sys,
                    userPrompt = when (lang) {
                        AppLanguage.EN -> "Share a fresh, spontaneous, friend-like thought right now."
                        AppLanguage.AR -> "شارك فكرة عفوية وودودة تتفاعل مع اللحظة الحالية."
                        else -> "Lance une pensée spontanée et complice adaptée à ce moment précis."
                    },
                    maxTokens = 140,
                )
                if (res.errorFr == null && res.text.isNotBlank()) {
                    AiOrchestrator.stripReasoningTags(res.text).trim()
                } else null
            }.getOrNull()
            if (!aiThought.isNullOrBlank()) {
                emitThought(
                    text = aiThought,
                    mood = CompanionMood.EXCITED,
                    category = curPrefs.companionName.ifBlank { "Dove" },
                    actionLabel = if (summaries.any { it.toVerifyBlocks > 0 }) {
                        CompanionCopy.t(lang, "Voir projets", "View projects", "عرض المشاريع")
                    } else {
                        CompanionCopy.t(lang, "Actions IA", "AI Actions", "إجراءات الذكاء")
                    },
                    actionKind = if (summaries.any { it.toVerifyBlocks > 0 }) CompanionActionKind.OPEN_PROJECTS else CompanionActionKind.OPEN_AI_ACTIONS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                    forceManual = forcedByUser,
                )
                logActivity(curPrefs.companionName.ifBlank { "Dove" }, aiThought, "AI")
                return
            }
        }

        when (step) {
            0 -> {
                if (curPrefs.companionAutoExecuteEnabled && curPrefs.privateLmAutoConnect &&
                    privateLmAutoConnector.status.value !is PrivateLmStatus.Connected
                ) {
                    val status = privateLmAutoConnector.tryAutoConnect(force = forcedByUser)
                    if (status is PrivateLmStatus.Connected) {
                        val msg = CompanionCopy.t(
                            lang,
                            "J'ai reconnecté ton serveur local ${status.label} tout seul !",
                            "I automatically reconnected your local server ${status.label}!",
                            "أعدت الاتصال بخادمك المحلي ${status.label} تلقائياً!",
                        )
                        emitThought(
                            text = msg,
                            mood = CompanionMood.EXCITED,
                            category = "PrivateLM",
                            actionLabel = CompanionCopy.t(lang, "Modèles IA", "AI Models", "نماذج الذكاء"),
                            actionKind = CompanionActionKind.OPEN_PROVIDERS,
                            speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                            prefs = curPrefs,
                        )
                        logActivity("PrivateLM", msg, "Auto")
                        return
                    }
                }
                val msg = when {
                    toVerify > 0 -> CompanionCopy.t(
                        lang,
                        "Tu as $toVerify bloc(s) « À vérifier » dans tes projets. On les trie ensemble quand tu veux !",
                        "You have $toVerify block(s) marked To verify. Ready to review them together anytime!",
                        "لديك $toVerify بطاقة بحاجة للمراجعة في مشاريعك. يمكننا ترتيبها متى أردت!",
                    )
                    totalBlocks > 0 && unsent == 0 -> CompanionCopy.t(
                        lang,
                        "Tous tes blocs actuels ont été envoyés ou traités ! Tu avances super bien.",
                        "All your current blocks have been sent or handled! Great progress.",
                        "جميع بطاقاتك الحالية أُرسلت أو أُنجزت! تقدم رائع.",
                    )
                    else -> CompanionCopy.t(
                        lang,
                        "Je suis là en toile de fond. Dis « joue de la pluie », « ouvre YouTube » ou « note que… » dès que tu veux.",
                        "I'm right here in the background. Say \"play soft rain\", \"open YouTube\", or \"note that...\" anytime.",
                        "أنا هنا بجانبك. قل «شغل موسيقى»، «افتح يوتيوب» أو «سجل ملاحظة...» متى تشاء.",
                    )
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.CURIOUS,
                    category = CompanionCopy.t(lang, "Projets", "Projects", "المشاريع"),
                    actionLabel = CompanionCopy.t(lang, "Voir projets", "View projects", "عرض المشاريع"),
                    actionKind = CompanionActionKind.OPEN_PROJECTS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity(CompanionCopy.t(lang, "Bilan spontané", "Quick check", "ملخص تلقائي"), msg, "Projects")
            }
            1 -> {
                val msg = if (!musicPlaying && (hour >= 21 || hour <= 6)) {
                    CompanionCopy.t(
                        lang,
                        "Il est tard — je peux te lancer « Nuit étoilée » ou « Pluie douce » dans mon lecteur intégré.",
                        "It's late—I can start \"Starry Night\" or \"Soft Rain\" in my built-in player.",
                        "الوقت متأخر — يمكنني تشغيل «ليلة مرصعة» أو «مطر هادئ» في المشغل المدمج.",
                    )
                } else if (!musicPlaying) {
                    CompanionCopy.t(
                        lang,
                        "Envie d'une ambiance sonore pour rester concentré ? Touche pour lancer Focus Lo-Fi !",
                        "Need focus ambiance to stay in flow? Tap to start Lo-Fi Focus!",
                        "هل ترغب بأجواء هادئة للتركيز؟ اضغط لتشغيل «تركيز Lo-Fi»!",
                    )
                } else {
                    CompanionCopy.t(
                        lang,
                        "La musique tourne en douceur (${musicPlayer.state.value.currentTrack?.title ?: ""}). Tu veux passer à la suivante ?",
                        "Music is playing smoothly (${musicPlayer.state.value.currentTrack?.title ?: ""}). Skip to next track?",
                        "الموسيقى تعمل بهدوء (${musicPlayer.state.value.currentTrack?.title ?: ""}). هل ننتقل للمقطع التالي؟",
                    )
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.CHILL,
                    category = CompanionCopy.t(lang, "Ambiance", "Ambiance", "الأجواء"),
                    actionLabel = if (!musicPlaying) CompanionCopy.t(lang, "Lancer musique", "Play music", "تشغيل الموسيقى")
                    else CompanionCopy.t(lang, "Piste suivante", "Next track", "التالي"),
                    actionKind = if (!musicPlaying) CompanionActionKind.TOGGLE_MUSIC else CompanionActionKind.NEXT_TRACK,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity(CompanionCopy.t(lang, "Suggestion musicale", "Music suggestion", "اقتراح موسيقي"), msg, "Music")
            }
            2 -> {
                val msg = if (curPrefs.companionAutoExecuteEnabled) {
                    val clip = ClipboardHelper.readClipSnapshot(appContext)
                    if (clip != null && !clip.isOsSensitive && clip.text != lastClipboardSeenText && clip.text.length in 6..4000) {
                        lastClipboardSeenText = clip.text
                        CompanionCopy.t(
                            lang,
                            "J'ai jeté un œil au presse-papiers : je garde ton dernier extrait prêt si tu veux l'importer.",
                            "Checked the clipboard: I'm keeping your latest snippet ready to import.",
                            "ألقيت نظرة على الحافظة: أحتفظ بآخر مقتطف جاهزاً للاستيراد.",
                        )
                    } else {
                        CompanionCopy.checkIn(curPrefs, hour, summaries, sessionMinutes)
                    }
                } else {
                    CompanionCopy.checkIn(curPrefs, hour, summaries, sessionMinutes)
                }
                val shouldPost = forcedByUser || (curPrefs.companionSpeakNotifications && shouldPostSystemNotif())
                if (shouldPost) {
                    notificationHelper.postCompanionNotification(
                        title = "${curPrefs.companionName} · ${CompanionCopy.t(lang, "Petit coucou", "Check-in", "تحية")}",
                        body = msg,
                        category = CompanionCopy.t(lang, "Compagnon", "Companion", "الرفيق"),
                        postSystemBanner = true,
                    )
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.HAPPY,
                    category = CompanionCopy.t(lang, "Notification", "Notification", "إشعار"),
                    actionLabel = CompanionCopy.t(lang, "Lire notifs", "Read notifs", "قراءة الإشعارات"),
                    actionKind = CompanionActionKind.READ_NOTIFICATIONS,
                    speakIfAuto = (curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications) || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Check-in", msg, "Companion")
            }
            3 -> {
                val activeApps = runCatching { AppWindowHelper.listLaunchableApps(appContext).size }.getOrDefault(0)
                val msg = if (trashCount >= 5) {
                    CompanionCopy.t(
                        lang,
                        "Ta corbeille contient $trashCount éléments supprimés — je te le signale au cas où tu voudrais faire le tri.",
                        "Your trash holds $trashCount deleted items—just letting you know if you'd like to clean up.",
                        "سلة المهملات تحتوي على $trashCount عناصر محذوفة — أخبرك فقط إذا أردت تنظيفها.",
                    )
                } else {
                    CompanionCopy.t(
                        lang,
                        "Je peux ouvrir n'importe laquelle de tes $activeApps applications ou un site web juste en me le demandant.",
                        "I can launch any of your $activeApps apps or open a website whenever you ask.",
                        "يمكنني فتح أي تطبيق من تطبيقاتك الـ $activeApps أو أي موقع ويب بمجرد طلبك.",
                    )
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.FOCUSED,
                    category = CompanionCopy.t(lang, "Lanceur", "Launcher", "المشغّل"),
                    actionLabel = CompanionCopy.t(lang, "Ouvrir une app", "Open an app", "فتح تطبيق"),
                    actionKind = CompanionActionKind.OPEN_APPS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Launcher", msg, "Launcher")
            }
            4 -> {
                val msg = CompanionCopy.t(
                    lang,
                    "Envie de gagner du temps ? Ta bibliothèque propose 18 modèles de projets et 26 actions IA prêtes à lancer.",
                    "Want a quick head start? Your library packs 18 project templates and 26 ready-to-run AI actions.",
                    "هل تريد بداية سريعة؟ مكتبتك تحتوي على 18 قالب مشروع و26 إجراء ذكاء جاهزاً.",
                )
                emitThought(
                    text = msg,
                    mood = CompanionMood.CURIOUS,
                    category = CompanionCopy.t(lang, "Bibliothèque", "Library", "المكتبة"),
                    actionLabel = CompanionCopy.t(lang, "Modèles", "Templates", "القوالب"),
                    actionKind = CompanionActionKind.OPEN_TEMPLATES,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Library", msg, "Templates")
            }
            else -> {
                val msg = CompanionCopy.tip(curPrefs, batteryPct, summaries)
                emitThought(
                    text = msg,
                    mood = CompanionMood.HAPPY,
                    category = CompanionCopy.t(lang, "Ami", "Friend", "صديق"),
                    actionLabel = CompanionCopy.t(lang, "Auto-diagnostic", "Diagnostic", "تشخيص"),
                    actionKind = CompanionActionKind.OPEN_DIAGNOSTIC,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Tip", msg, "Companion")
            }
        }
    }

    fun sendUserMessage(rawInput: String, spokenViaVoice: Boolean = false) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        appendChatMessage(isFromUser = true, text = text)
        scope.launch {
            _isThinking.value = true
            try {
                val curPrefs = prefs.prefsFlow.first()
                val lang = curPrefs.appLanguage.resolve()

                // 1. Mode dictée continue : on enregistre chaque phrase jusqu'à « arrête dicter »
                val currentDictation = _dictationState.value
                if (currentDictation is DictationState.Recording) {
                    if (CompanionCommandParser.isStopDictationPhrase(text)) {
                        val (replyText, actionTag, newMood) = finishDictationAndAskTitle(currentDictation, lang)
                        publishVoiceAndChatReply(replyText, actionTag, newMood, lang, curPrefs, spokenViaVoice, forceSpeak = true)
                    } else {
                        val updated = currentDictation.copy(segments = currentDictation.segments + text)
                        _dictationState.value = updated
                        val ack = CompanionCopy.t(
                            lang,
                            "Enregistré (${updated.wordCount} mot(s)). Continue, ou dis « arrête dicter » quand tu as fini.",
                            "Recorded (${updated.wordCount} word(s)). Keep speaking, or say \"stop dictating\" when done.",
                            "تم التسجيل (${updated.wordCount} كلمة). واصل الإملاء أو قل «توقف عن الإملاء» عند الانتهاء.",
                        )
                        val tag = CompanionCopy.t(lang, "Dictée en cours", "Dictating", "جاري الإملاء")
                        _mood.value = CompanionMood.FOCUSED
                        _lastVoiceReply.value = ack
                        _lastVoiceActionLabel.value = tag
                        _currentThought.value = CompanionThought(
                            id = UUID.randomUUID().toString(),
                            text = ack,
                            mood = CompanionMood.FOCUSED,
                            categoryLabel = tag,
                        )
                        // Pendant la dictée continue, éviter de parler trop longuement si dicté au micro
                        if (!spokenViaVoice && curPrefs.companionAutoSpeakEnabled) {
                            speakCompanionText(ack, curPrefs, forceManual = false)
                        }
                    }
                    return@launch
                }

                // 2. Attente du nom de la dictée : si l'utilisateur répond par la voix/texte, enregistrer sous ce nom !
                if (currentDictation is DictationState.AwaitingTitle) {
                    val norm = CompanionCommandParser.normalize(text)
                    val isCancel = norm in setOf("annule", "annuler", "supprime", "laisse tomber", "cancel", "discard", "الغاء", "احذف")
                    if (isCancel) {
                        discardDictation()
                        val msg = CompanionCopy.t(lang, "Dictée annulée.", "Dictation discarded.", "تم إلغاء الإملاء.")
                        publishVoiceAndChatReply(msg, CompanionCopy.t(lang, "Annulé", "Cancelled", "ملغى"), CompanionMood.CHILL, lang, curPrefs, spokenViaVoice, forceSpeak = true)
                    } else {
                        val savedTitle = if (norm in setOf("oui", "ok", "parfait", "garde", "valide", "yes", "keep", "save", "نعم", "حسنا", "موافق")) {
                            currentDictation.suggestedTitle
                        } else {
                            text.take(80)
                        }
                        val ok = saveDictationInternal(savedTitle, projectId = null, copyToClipboard = false, curPrefs = curPrefs)
                        val msg = if (ok) {
                            CompanionCopy.t(
                                lang,
                                "Parfait ! J'ai enregistré ta dictée sous le nom « $savedTitle ».",
                                "Done! Saved your dictation as \"$savedTitle\".",
                                "تم! حفظتُ إملاءك باسم «$savedTitle».",
                            )
                        } else {
                            CompanionCopy.t(
                                lang,
                                "Crée d'abord un projet à l'accueil pour enregistrer « $savedTitle ».",
                                "Create a project on Home first to save \"$savedTitle\".",
                                "أنشئ مشروعاً أولاً في الرئيسية لحفظ «$savedTitle».",
                            )
                        }
                        publishVoiceAndChatReply(msg, CompanionCopy.t(lang, "Dictée enregistrée", "Dictation saved", "تم حفظ الإملاء"), CompanionMood.HAPPY, lang, curPrefs, spokenViaVoice, forceSpeak = true)
                    }
                    return@launch
                }

                // 3. Flux normal avec multitâche (ex: « mets du lo-fi et note acheter du café »)
                val intents = CompanionCommandParser.parseAll(text)
                val results = intents.map { intent ->
                    executeIntent(intent, curPrefs, spokenViaVoice = spokenViaVoice)
                }
                val combinedReply = if (results.size == 1) {
                    results.first().first
                } else {
                    results.map { it.first }.filter { it.isNotBlank() }.joinToString(" ")
                }
                val combinedTag = results.mapNotNull { it.second }.distinct().take(3).joinToString(" · ").ifBlank { null }
                val finalMood = results.lastOrNull()?.third ?: CompanionMood.HAPPY
                val isOnlySilence = intents.size == 1 && intents.first() is CompanionIntent.Silence
                publishVoiceAndChatReply(
                    replyText = combinedReply,
                    actionTag = combinedTag,
                    newMood = finalMood,
                    lang = lang,
                    curPrefs = curPrefs,
                    spokenViaVoice = spokenViaVoice,
                    forceSpeak = !isOnlySilence &&
                        (curPrefs.ttsAutoReadReplies || curPrefs.companionAutoSpeakEnabled || spokenViaVoice),
                    allowSpeech = !isOnlySilence,
                )
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun noteLastMessage() {
        scope.launch {
            _isThinking.value = true
            try {
                val curPrefs = prefs.prefsFlow.first()
                val lang = curPrefs.appLanguage.resolve()
                val (reply, tag, mood) = executeIntent(CompanionIntent.NoteLastMessage, curPrefs, spokenViaVoice = true)
                publishVoiceAndChatReply(
                    replyText = reply,
                    actionTag = tag,
                    newMood = mood,
                    lang = lang,
                    curPrefs = curPrefs,
                    spokenViaVoice = true,
                    forceSpeak = curPrefs.ttsEnabled,
                )
            } finally {
                _isThinking.value = false
            }
        }
    }

    private fun publishVoiceAndChatReply(
        replyText: String,
        actionTag: String?,
        newMood: CompanionMood,
        lang: AppLanguage,
        curPrefs: UserPrefs,
        spokenViaVoice: Boolean,
        forceSpeak: Boolean,
        allowSpeech: Boolean = true,
    ) {
        _mood.value = newMood
        _lastVoiceReply.value = replyText
        _lastVoiceActionLabel.value = actionTag
        appendChatMessage(
            isFromUser = false,
            text = replyText,
            executedAction = actionTag,
        )
        _currentThought.value = CompanionThought(
            id = UUID.randomUUID().toString(),
            text = replyText,
            mood = newMood,
            categoryLabel = actionTag ?: CompanionCopy.t(lang, "Réponse", "Reply", "رد"),
        )
        if (allowSpeech && forceSpeak) {
            speakCompanionText(replyText, curPrefs, forceManual = spokenViaVoice || forceSpeak)
        }
    }

    fun startDictation() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            val lang = curPrefs.appLanguage.resolve()
            _dictationState.value = DictationState.Recording(emptyList())
            val msg = CompanionCopy.t(
                lang,
                "Mode dictée activé ! Dis tout ce que tu veux, je l'enregistre. Dis « arrête dicter » quand tu as fini.",
                "Dictation mode started! Say anything and I'll record it. Say \"stop dictating\" when you're done.",
                "تم تفعيل وضع الإملاء! قل ما تريد وسأسجله كله. قل «توقف عن الإملاء» عند الانتهاء.",
            )
            publishVoiceAndChatReply(
                replyText = msg,
                actionTag = CompanionCopy.t(lang, "Dictée active", "Dictation on", "الإملاء نشط"),
                newMood = CompanionMood.FOCUSED,
                lang = lang,
                curPrefs = curPrefs,
                spokenViaVoice = true,
                forceSpeak = true,
            )
        }
    }

    fun stopDictation() {
        scope.launch {
            val cur = _dictationState.value
            val curPrefs = prefs.prefsFlow.first()
            val lang = curPrefs.appLanguage.resolve()
            if (cur is DictationState.Recording) {
                val (msg, tag, mood) = finishDictationAndAskTitle(cur, lang)
                publishVoiceAndChatReply(msg, tag, mood, lang, curPrefs, spokenViaVoice = true, forceSpeak = true)
            }
        }
    }

    private suspend fun finishDictationAndAskTitle(
        recording: DictationState.Recording,
        lang: AppLanguage,
    ): Triple<String, String?, CompanionMood> {
        val rawText = recording.fullText
        if (rawText.isBlank()) {
            _dictationState.value = DictationState.Idle
            return Triple(
                CompanionCopy.t(
                    lang,
                    "Dictée arrêtée — aucun texte n'a été capturé.",
                    "Dictation stopped—no text was captured.",
                    "توقف الإملاء — لم يتم التقاط أي نص.",
                ),
                CompanionCopy.t(lang, "Dictée vide", "Empty dictation", "إملاء فارغ"),
                CompanionMood.CHILL,
            )
        }

        val curPrefs = prefs.prefsFlow.first()
        val localCleaned = cleanDictationLocally(rawText)
        val localTitle = TokenEstimator.autoTitleFromText(localCleaned, maxLen = 48, lang = lang)
            .ifBlank {
                CompanionCopy.t(lang, "Dictée vocale", "Voice dictation", "إملاء صوتي")
            }

        var finalTitle = localTitle
        var finalContent = localCleaned
        var aiCleaned = false

        if (curPrefs.dictationAiCleanup) {
            val aiRes = runCatching {
                val sys = when (lang) {
                    AppLanguage.EN -> "Clean up this voice dictation: fix punctuation, capitalization, filler words, and flow while keeping every fact. Reply EXACTLY as:\nTITLE: <short 3-6 word title>\nTEXT: <cleaned text>"
                    AppLanguage.AR -> "نظّف هذا الإملاء الصوتي: صحّح علامات الترقيم والأسلوب مع الحفاظ على كل معلومة. أجب تماماً بهذا التنسيق:\nTITLE: <عنوان قصير من 3-6 كلمات>\nTEXT: <النص المنظف>"
                    else -> "Nettoie cette dictée vocale : corrige ponctuation, majuscules, répétitions et fluidité tout en gardant chaque idée. Réponds EXACTEMENT au format :\nTITLE: <titre court de 3 à 6 mots>\nTEXT: <texte nettoyé>"
                }
                aiOrchestrator.runWithFallback(
                    slot = AiActionSlot.ASSISTANT,
                    systemPrompt = sys,
                    userPrompt = rawText,
                    maxTokens = 700,
                )
            }.getOrNull()
            if (aiRes != null && aiRes.errorFr == null && aiRes.text.isNotBlank()) {
                val (parsedTitle, parsedBody) = parseAiCleanedDictation(aiRes.text, localCleaned, localTitle)
                finalTitle = parsedTitle
                finalContent = parsedBody
                aiCleaned = true
            }
        }

        _dictationState.value = DictationState.AwaitingTitle(
            content = finalContent,
            suggestedTitle = finalTitle,
            rawContent = rawText,
            aiCleaned = aiCleaned,
        )
        val cleanBadge = if (aiCleaned) {
            CompanionCopy.t(lang, " (nettoyée par IA)", " (AI cleaned)", " (منظّف بالذكاء)")
        } else {
            CompanionCopy.t(lang, " (nettoyée)", " (cleaned)", " (منظّف)")
        }
        val msg = CompanionCopy.t(
            lang,
            "Dictée terminée (${recording.wordCount} mot(s))$cleanBadge ! Sous quel nom veux-tu l'enregistrer ? (Suggestion : « $finalTitle »)",
            "Dictation finished (${recording.wordCount} word(s))$cleanBadge! What name should I save it under? (Suggestion: \"$finalTitle\")",
            "انتهى الإملاء (${recording.wordCount} كلمة)$cleanBadge! بأي اسم تريد حفظه؟ (اقتراح: «$finalTitle»)",
        )
        return Triple(msg, CompanionCopy.t(lang, "Nommer la dictée", "Name dictation", "تسمية الإملاء"), CompanionMood.CURIOUS)
    }

    fun saveDictation(
        title: String,
        projectId: String?,
        copyToClipboard: Boolean = false,
        onDone: (Boolean) -> Unit = {},
    ) {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            val lang = curPrefs.appLanguage.resolve()
            val shouldCopy = copyToClipboard || curPrefs.dictationAutoCopy
            val ok = saveDictationInternal(title, projectId, shouldCopy, curPrefs)
            val finalTitle = title.trim().ifBlank { CompanionCopy.t(lang, "Dictée vocale", "Voice dictation", "إملاء صوتي") }
            val msg = if (ok) {
                CompanionCopy.t(
                    lang,
                    "C'est enregistré sous « $finalTitle »" + if (shouldCopy) " et copié !" else " !",
                    "Saved as \"$finalTitle\"" + if (shouldCopy) " and copied!" else "!",
                    "تم الحفظ باسم «$finalTitle»" + if (shouldCopy) " وتم النسخ!" else "!",
                )
            } else {
                CompanionCopy.t(
                    lang,
                    "Impossible d'enregistrer la dictée pour le moment.",
                    "Unable to save dictation right now.",
                    "تعذر حفظ الإملاء حالياً.",
                )
            }
            _lastVoiceReply.value = msg
            _lastVoiceActionLabel.value = CompanionCopy.t(lang, "Dictée enregistrée", "Dictation saved", "تم حفظ الإملاء")
            appendChatMessage(isFromUser = false, text = msg, executedAction = _lastVoiceActionLabel.value)
            if (ok && curPrefs.ttsEnabled) {
                speakCompanionText(msg, curPrefs, forceManual = true)
            }
            onDone(ok)
        }
    }

    private suspend fun resolveOrCreateDictationProject(
        preferredProjectId: String?,
        curPrefs: UserPrefs,
    ): String? {
        val active = plannerRepository.projectSummaries.first().filter { !it.project.isArchived }
        val explicit = preferredProjectId?.takeIf { id -> active.any { it.project.id == id } }
        if (explicit != null) return explicit

        val configured = curPrefs.dictationTargetProjectId?.takeIf { id -> active.any { it.project.id == id } }
        if (configured != null) return configured

        val lang = curPrefs.appLanguage.resolve()
        val dedicatedName = CompanionCopy.t(
            lang,
            "Dictées vocales Dove",
            "Dove Voice Dictations",
            "إملاءات Dove الصوتية",
        )
        val existingDedicated = active.firstOrNull {
            it.project.name.equals(dedicatedName, ignoreCase = true) ||
                it.project.name.contains("dict", ignoreCase = true) && it.project.name.contains("dove", ignoreCase = true)
        }?.project?.id
        if (existingDedicated != null) {
            prefs.setDictationTargetProjectId(existingDedicated)
            return existingDedicated
        }

        val createdId = runCatching {
            plannerRepository.createProject(
                name = dedicatedName,
                objective = CompanionCopy.t(
                    lang,
                    "Notes et idées dictées à Dove en continu",
                    "Notes and ideas dictated to Dove continuously",
                    "ملاحظات وأفكار مُملاة لـ Dove بشكل متواصل",
                ),
                iconKey = "mic",
                colorHex = 0xFF4F46E5L,
                template = null,
            ).id
        }.getOrNull()
        if (!createdId.isNullOrBlank()) {
            prefs.setDictationTargetProjectId(createdId)
            return createdId
        }
        return curPrefs.lastProjectId?.takeIf { id -> active.any { it.project.id == id } }
            ?: active.firstOrNull()?.project?.id
    }

    private suspend fun saveDictationInternal(
        title: String,
        projectId: String?,
        copyToClipboard: Boolean,
        curPrefs: UserPrefs,
    ): Boolean {
        val awaiting = _dictationState.value as? DictationState.AwaitingTitle ?: return false
        val content = awaiting.content.trim()
        if (content.isBlank()) {
            _dictationState.value = DictationState.Idle
            return false
        }
        val lang = curPrefs.appLanguage.resolve()
        val finalTitle = title.trim().ifBlank { awaiting.suggestedTitle }
        if (copyToClipboard || curPrefs.dictationAutoCopy) {
            ClipboardHelper.copyText(appContext, finalTitle, content, vibrate = curPrefs.vibrateOnCopy)
        }
        val targetProjectId = resolveOrCreateDictationProject(projectId, curPrefs) ?: return false
        plannerRepository.createBlock(
            projectId = targetProjectId,
            sectionId = null,
            title = finalTitle,
            content = content,
            type = BlockType.NOTE,
        )
        _dictationState.value = DictationState.Idle
        logActivity(
            CompanionCopy.t(lang, "Dictée enregistrée", "Dictation saved", "حفظ الإملاء"),
            finalTitle,
            "Dictation",
        )
        return true
    }

    fun discardDictation() {
        _dictationState.value = DictationState.Idle
    }

    fun addMemory(rawFact: String, category: String = "pref") {
        val clean = rawFact.trim().take(200)
        if (clean.isBlank()) return
        scope.launch {
            val cur = prefs.prefsFlow.first().companionMemories
            if (cur.any { it.text.equals(clean, ignoreCase = true) }) return@launch
            val entry = CompanionMemoryEntry(
                id = "mem_${UUID.randomUUID()}",
                text = clean,
                category = category,
            )
            prefs.setCompanionMemories(listOf(entry) + cur)
            logActivity("Memory", clean.take(60), "Dove")
        }
    }

    fun deleteMemory(memoryId: String) {
        scope.launch {
            val updated = prefs.prefsFlow.first().companionMemories.filterNot { it.id == memoryId }
            prefs.setCompanionMemories(updated)
        }
    }

    fun clearMemories() {
        scope.launch { prefs.setCompanionMemories(emptyList()) }
    }

    fun executeQuickAction(kind: CompanionActionKind) {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            when (kind) {
                CompanionActionKind.NONE -> Unit
                CompanionActionKind.OPEN_APPS -> _navigationEvents.tryEmit(CompanionCommandNavigation.Companion)
                CompanionActionKind.OPEN_MUSIC -> _navigationEvents.tryEmit(CompanionCommandNavigation.Companion)
                CompanionActionKind.TOGGLE_MUSIC -> musicPlayer.togglePlayPause()
                CompanionActionKind.NEXT_TRACK -> musicPlayer.next()
                CompanionActionKind.OPEN_CLIPBOARD -> _navigationEvents.tryEmit(CompanionCommandNavigation.Clipboard)
                CompanionActionKind.OPEN_PROVIDERS -> _navigationEvents.tryEmit(CompanionCommandNavigation.Providers)
                CompanionActionKind.OPEN_PROJECTS -> _navigationEvents.tryEmit(CompanionCommandNavigation.Home)
                CompanionActionKind.OPEN_TEMPLATES -> _navigationEvents.tryEmit(CompanionCommandNavigation.Templates)
                CompanionActionKind.OPEN_AI_ACTIONS -> _navigationEvents.tryEmit(CompanionCommandNavigation.AiActions)
                CompanionActionKind.OPEN_SETTINGS -> _navigationEvents.tryEmit(CompanionCommandNavigation.Settings)
                CompanionActionKind.OPEN_DIAGNOSTIC -> _navigationEvents.tryEmit(CompanionCommandNavigation.About)
                CompanionActionKind.READ_NOTIFICATIONS -> announceNotificationsNow()
                CompanionActionKind.CONNECT_PRIVATELM -> {
                    val lang = curPrefs.appLanguage.resolve()
                    val res = privateLmAutoConnector.tryAutoConnect(force = true)
                    val msg = when (res) {
                        is PrivateLmStatus.Connected -> CompanionCopy.t(
                            lang,
                            "PrivateLM connecté sur ${res.baseUrl} (${res.modelCount} modèle(s)).",
                            "PrivateLM connected at ${res.baseUrl} (${res.modelCount} model(s)).",
                            "تم الاتصال بـ PrivateLM على ${res.baseUrl} (${res.modelCount} نموذج).",
                        )
                        is PrivateLmStatus.NeedsApiKey -> CompanionCopy.t(
                            lang,
                            "PrivateLM détecté mais demande une clé API.",
                            "PrivateLM detected but requires an API key.",
                            "تم اكتشاف PrivateLM لكنه يتطلب مفتاح API.",
                        )
                        else -> CompanionCopy.t(
                            lang,
                            "PrivateLM non détecté pour le moment.",
                            "PrivateLM not detected right now.",
                            "لم يتم العثور على PrivateLM حالياً.",
                        )
                    }
                    _statusToast.tryEmit(msg)
                    emitThought(msg, CompanionMood.FOCUSED, "PrivateLM", speakIfAuto = true, prefs = curPrefs)
                }
                CompanionActionKind.PAUSE_AUTONOMOUS -> {
                    prefs.setCompanionAutoSpeakEnabled(!curPrefs.companionAutoSpeakEnabled)
                    if (curPrefs.companionAutoSpeakEnabled) ttsController.stop()
                }
            }
        }
    }

    fun announceNotificationsNow() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            val lang = curPrefs.appLanguage.resolve()
            val summary = notificationHelper.buildUnreadSummarySpeech(curPrefs.companionName, lang)
            appendChatMessage(isFromUser = false, text = summary, executedAction = "Notifications")
            emitThought(
                text = summary,
                mood = CompanionMood.ALERT,
                category = CompanionCopy.t(lang, "Notifications", "Notifications", "الإشعارات"),
                speakIfAuto = true,
                prefs = curPrefs,
                forceManual = true,
            )
            logActivity("Notifications", summary, "Notifications")
        }
    }

    fun emitSampleNotificationAndSpeak() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            val lang = curPrefs.appLanguage.resolve()
            val summaries = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
            val pending = summaries.sumOf { it.toVerifyBlocks }
            val body = if (pending > 0) {
                CompanionCopy.t(
                    lang,
                    "Petit rappel amical : $pending bloc(s) sont marqués À vérifier, et je reste dispo si tu veux écouter de la musique.",
                    "Friendly reminder: $pending block(s) are marked To verify, and I'm right here if you want some music.",
                    "تذكير لطيف: هناك $pending بطاقة بحاجة للمراجعة، وأنا جاهز إن رغبت في الاستماع للموسيقى.",
                )
            } else {
                CompanionCopy.t(
                    lang,
                    "Coucou ! Tout est en ordre côté projets et système. Profite bien de ta session !",
                    "Hey! Everything looks great across your projects and system. Enjoy your session!",
                    "مرحباً! كل شيء منظم في مشاريعك والنظام. استمتع بوقتك وإنجازك!",
                )
            }
            val titleLabel = "${curPrefs.companionName} · ${CompanionCopy.t(lang, "Rappel vocal", "Voice reminder", "تذكير صوتي")}"
            notificationHelper.postCompanionNotification(
                title = titleLabel,
                body = body,
                category = "Voice",
                postSystemBanner = true,
            )
            speakCompanionText("${curPrefs.companionName}: $body", curPrefs, forceManual = true)
            appendChatMessage(isFromUser = false, text = body, executedAction = titleLabel)
            logActivity(titleLabel, body, "Notifications")
        }
    }

    fun speakCurrentThought() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            speakCompanionText(_currentThought.value.text, curPrefs, forceManual = true)
        }
    }

    fun silenceVoice() {
        ttsController.stop()
    }

    fun launchInstalledApp(packageName: String, label: String): Boolean {
        val ok = AppWindowHelper.bringAppToForeground(appContext, packageName)
        if (ok) {
            scope.launch {
                prefs.recordLaunchedApp(packageName)
                val lang = prefs.prefsFlow.first().appLanguage.resolve()
                val msg = CompanionCopy.t(
                    lang,
                    "J'ai ouvert $label pour toi !",
                    "I opened $label for you!",
                    "فتحتُ تطبيق $label لك!",
                )
                _mood.value = CompanionMood.EXCITED
                _currentThought.value = CompanionThought(
                    id = UUID.randomUUID().toString(),
                    text = msg,
                    mood = CompanionMood.EXCITED,
                    categoryLabel = CompanionCopy.t(lang, "Lanceur", "Launcher", "المشغّل"),
                )
                logActivity("App", label, "Launcher")
            }
        } else {
            scope.launch {
                val lang = prefs.prefsFlow.first().appLanguage.resolve()
                _statusToast.tryEmit(
                    CompanionCopy.t(lang, "Impossible d'ouvrir $label", "Unable to open $label", "تعذر فتح $label")
                )
            }
        }
        return ok
    }

    private suspend fun executeIntent(
        intent: CompanionIntent,
        curPrefs: UserPrefs,
        spokenViaVoice: Boolean = false,
    ): Triple<String, String?, CompanionMood> {
        val lang = curPrefs.appLanguage.resolve()
        return when (intent) {
            is CompanionIntent.Silence -> {
                ttsController.stop()
                Triple(
                    CompanionCopy.t(
                        lang,
                        "D'accord, je me mets en silence. Fais-moi signe quand tu veux !",
                        "Alright, going quiet. Ping me whenever you need me!",
                        "حسناً، سألتزم الصمت الآن. نادِني متى أردت!",
                    ),
                    CompanionCopy.t(lang, "Silence", "Muted", "صمت"),
                    CompanionMood.CHILL,
                )
            }
            is CompanionIntent.SurpriseMe -> {
                performAutonomousInitiative(curPrefs, forcedByUser = true)
                Triple(_currentThought.value.text, CompanionCopy.t(lang, "Initiative", "Surprise", "مبادرة"), _mood.value)
            }
            is CompanionIntent.ReadNotifications -> {
                val summary = notificationHelper.buildUnreadSummarySpeech(curPrefs.companionName, lang)
                logActivity("Notifications", summary, "Notifications")
                Triple(summary, CompanionCopy.t(lang, "Notifications", "Notifications", "الإشعارات"), CompanionMood.ALERT)
            }
            is CompanionIntent.SetSleepTimer -> {
                musicPlayer.setSleepTimerMinutes(intent.minutes)
                val msg = CompanionCopy.t(
                    lang,
                    "Parfait, j'ai réglé la minuterie musicale sur ${intent.minutes} minute(s).",
                    "Got it! I set the music sleep timer for ${intent.minutes} minute(s).",
                    "تم! ضبطتُ مؤقت إيقاف الموسيقى على ${intent.minutes} دقيقة.",
                )
                logActivity("Timer", msg, "Music")
                Triple(msg, "${intent.minutes} min", CompanionMood.CHILL)
            }
            is CompanionIntent.ControlMusic -> {
                when (intent.action) {
                    MusicControlAction.PAUSE -> {
                        musicPlayer.pause()
                        Triple(
                            CompanionCopy.t(lang, "Musique mise en pause.", "Music paused.", "تم إيقاف الموسيقى مؤقتاً."),
                            CompanionCopy.t(lang, "Pause", "Paused", "إيقاف"),
                            CompanionMood.CHILL,
                        )
                    }
                    MusicControlAction.STOP -> {
                        musicPlayer.stop()
                        Triple(
                            CompanionCopy.t(lang, "Lecteur arrêté.", "Player stopped.", "تم إيقاف المشغل."),
                            CompanionCopy.t(lang, "Stop", "Stopped", "توقف"),
                            CompanionMood.CHILL,
                        )
                    }
                    MusicControlAction.RESUME -> {
                        musicPlayer.playDefaultOrResume()
                        val t = musicPlayer.state.value.currentTrack?.title ?: ""
                        Triple(
                            CompanionCopy.t(lang, "C'est reparti avec « $t » !", "Resuming \"$t\"!", "نستكمل التشغيل مع «$t»!"),
                            CompanionCopy.t(lang, "Lecture", "Playing", "تشغيل"),
                            CompanionMood.HAPPY,
                        )
                    }
                    MusicControlAction.NEXT -> {
                        musicPlayer.next()
                        val t = musicPlayer.state.value.currentTrack?.title ?: ""
                        Triple(
                            CompanionCopy.t(lang, "On passe à « $t » !", "Skipping to \"$t\"!", "انتقال إلى «$t»!"),
                            CompanionCopy.t(lang, "Suivant", "Next", "التالي"),
                            CompanionMood.HAPPY,
                        )
                    }
                    MusicControlAction.PREVIOUS -> {
                        musicPlayer.previous()
                        val t = musicPlayer.state.value.currentTrack?.title ?: ""
                        Triple(
                            CompanionCopy.t(lang, "Retour sur « $t ».", "Back to \"$t\".", "العودة إلى «$t»."),
                            CompanionCopy.t(lang, "Précédent", "Previous", "السابق"),
                            CompanionMood.HAPPY,
                        )
                    }
                    MusicControlAction.SHUFFLE -> {
                        musicPlayer.toggleShuffle()
                        val active = musicPlayer.state.value.shuffle
                        val msg = if (active) {
                            CompanionCopy.t(lang, "Aléatoire activé.", "Shuffle on.", "التشغيل العشوائي مفعّل.")
                        } else {
                            CompanionCopy.t(lang, "Aléatoire coupé.", "Shuffle off.", "التشغيل العشوائي متوقف.")
                        }
                        Triple(msg, CompanionCopy.t(lang, "Aléatoire", "Shuffle", "عشوائي"), CompanionMood.HAPPY)
                    }
                    MusicControlAction.VOLUME_UP -> {
                        val pct = musicPlayer.adjustVolume(0.15f)
                        Triple(
                            CompanionCopy.t(lang, "Volume monté à $pct %.", "Volume up to $pct%.", "رفعتُ الصوت إلى $pct%."),
                            "Vol $pct%",
                            CompanionMood.HAPPY,
                        )
                    }
                    MusicControlAction.VOLUME_DOWN -> {
                        val pct = musicPlayer.adjustVolume(-0.15f)
                        Triple(
                            CompanionCopy.t(lang, "Volume baissé à $pct %.", "Volume down to $pct%.", "خفضتُ الصوت إلى $pct%."),
                            "Vol $pct%",
                            CompanionMood.CHILL,
                        )
                    }
                    MusicControlAction.MUTE -> {
                        val muted = musicPlayer.toggleMute()
                        val msg = if (muted) {
                            CompanionCopy.t(lang, "Son coupé.", "Muted.", "تم كتم الصوت.")
                        } else {
                            CompanionCopy.t(lang, "Son rétabli.", "Unmuted.", "تمت إعادة الصوت.")
                        }
                        Triple(msg, CompanionCopy.t(lang, "Volume", "Volume", "الصوت"), CompanionMood.CHILL)
                    }
                    MusicControlAction.REPEAT -> {
                        musicPlayer.cycleRepeatMode()
                        val modeLabel = musicPlayer.state.value.repeatMode.label(lang)
                        Triple(
                            CompanionCopy.t(lang, "Répétition : $modeLabel.", "Repeat: $modeLabel.", "التكرار: $modeLabel."),
                            modeLabel,
                            CompanionMood.HAPPY,
                        )
                    }
                    MusicControlAction.RESTART -> {
                        musicPlayer.restartCurrent()
                        val t = musicPlayer.state.value.currentTrack?.title.orEmpty()
                        Triple(
                            CompanionCopy.t(lang, "Je reprends « $t » depuis le début.", "Restarting \"$t\".", "أعيد «$t» من البداية."),
                            CompanionCopy.t(lang, "Reprise", "Restart", "إعادة"),
                            CompanionMood.HAPPY,
                        )
                    }
                }
            }
            is CompanionIntent.SetMusicVolume -> {
                val pct = intent.percent.coerceIn(0, 100)
                musicPlayer.setVolume(pct / 100f)
                Triple(
                    CompanionCopy.t(lang, "Volume calé à $pct %.", "Volume set to $pct%.", "ضبطتُ الصوت على $pct%."),
                    "Vol $pct%",
                    CompanionMood.HAPPY,
                )
            }
            is CompanionIntent.SeekMusic -> {
                musicPlayer.seekRelative(intent.deltaSeconds * 1000L)
                val absSec = kotlin.math.abs(intent.deltaSeconds)
                val msg = if (intent.deltaSeconds >= 0) {
                    CompanionCopy.t(lang, "J'avance de $absSec secondes.", "Skipped ahead $absSec seconds.", "تقدمتُ $absSec ثانية.")
                } else {
                    CompanionCopy.t(lang, "Je recule de $absSec secondes.", "Rewound $absSec seconds.", "رجعتُ $absSec ثانية.")
                }
                Triple(msg, "${if (intent.deltaSeconds >= 0) "+" else "-"}${absSec}s", CompanionMood.HAPPY)
            }
            is CompanionIntent.PlayMusic -> {
                val q = intent.query?.lowercase().orEmpty()
                if (q.isNotBlank()) {
                    val matchedPlaylist = musicPlayer.playPlaylistByQuery(q)
                    if (matchedPlaylist != null) {
                        return Triple(
                            CompanionCopy.t(
                                lang,
                                "C'est parti pour ta playlist « ${matchedPlaylist.name} » !",
                                "Playing your \"${matchedPlaylist.name}\" playlist!",
                                "شغّلتُ قائمة «${matchedPlaylist.name}»!",
                            ),
                            matchedPlaylist.name,
                            CompanionMood.EXCITED,
                        )
                    }
                }
                val queue = musicPlayer.state.value.queue
                val matched = when {
                    q.contains("pluie") || q.contains("rain") || q.contains("مطر") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.RAIN_SOFT.name }
                    q.contains("lofi") || q.contains("lo-fi") || q.contains("focus") || q.contains("travail") || q.contains("تركيز") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.LOFI_FOCUS.name }
                    q.contains("zen") || q.contains("calme") || q.contains("medit") || q.contains("هادئ") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.WARM_DRONE.name }
                    q.contains("nuit") || q.contains("dors") || q.contains("etoile") || q.contains("night") || q.contains("ليل") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.NIGHT_CHIMES.name }
                    q.isNotBlank() ->
                        queue.firstOrNull { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
                    else -> null
                }
                if (matched != null) {
                    musicPlayer.playTrack(matched)
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Je te lance « ${matched.title} ».",
                            "Putting on \"${matched.title}\".",
                            "شغّلتُ «${matched.title}».",
                        ),
                        matched.title,
                        CompanionMood.CHILL,
                    )
                } else {
                    musicPlayer.playDefaultOrResume()
                    val t = musicPlayer.state.value.currentTrack?.title ?: ""
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "C'est parti avec « $t ».",
                            "Rolling with \"$t\".",
                            "بدأ التشغيل مع «$t».",
                        ),
                        t,
                        CompanionMood.CHILL,
                    )
                }
            }
            is CompanionIntent.OpenApp -> {
                val apps = AppWindowHelper.listLaunchableApps(appContext)
                val qNorm = CompanionCommandParser.normalize(intent.query)
                val match = apps.firstOrNull { CompanionCommandParser.normalize(it.label) == qNorm }
                    ?: apps.firstOrNull { CompanionCommandParser.normalize(it.label).contains(qNorm) }
                    ?: apps.firstOrNull { CompanionCommandParser.normalize(it.packageName).contains(qNorm) }

                if (match != null) {
                    val ok = launchInstalledApp(match.packageName, match.label)
                    if (ok) {
                        Triple(
                            CompanionCopy.t(lang, "C'est parti, j'ouvre ${match.label} !", "Opening ${match.label}!", "تم، سأفتح ${match.label}!"),
                            match.label,
                            CompanionMood.EXCITED,
                        )
                    } else {
                        Triple(
                            CompanionCopy.t(
                                lang,
                                "J'ai trouvé ${match.label}, mais Android a bloqué son ouverture directe.",
                                "Found ${match.label}, but Android blocked direct launch.",
                                "تم العثور على ${match.label}، لكن النظام منع فتحه مباشرة.",
                            ),
                            null,
                            CompanionMood.ALERT,
                        )
                    }
                } else {
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Je n'ai pas trouvé d'application nommée « ${intent.query} ». Tu peux la lancer depuis l'onglet Apps ci-contre !",
                            "I couldn't find an app named \"${intent.query}\". Try picking it in the Apps & Web tab!",
                            "لم أجد تطبيقاً باسم «${intent.query}». يمكنك فتحه من تبويب التطبيقات!",
                        ),
                        null,
                        CompanionMood.CURIOUS,
                    )
                }
            }
            is CompanionIntent.OpenUrl -> {
                val ok = AppWindowHelper.openUrlInBrowser(appContext, intent.urlOrQuery)
                if (ok) {
                    logActivity("Web", intent.urlOrQuery, "Web")
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "J'ai ouvert ${intent.urlOrQuery} dans ton navigateur !",
                            "Opened ${intent.urlOrQuery} in your browser!",
                            "تم فتح ${intent.urlOrQuery} في المتصفح!",
                        ),
                        "Web",
                        CompanionMood.HAPPY,
                    )
                } else {
                    Triple(
                        CompanionCopy.t(lang, "Impossible d'ouvrir ce lien (${intent.urlOrQuery}).", "Could not open ${intent.urlOrQuery}.", "تعذر فتح الرابط (${intent.urlOrQuery})."),
                        null,
                        CompanionMood.ALERT,
                    )
                }
            }
            is CompanionIntent.Navigate -> {
                val destLabel = intent.label(lang)
                _navigationEvents.tryEmit(intent.route)
                logActivity("Navigation", destLabel, "Module")
                Triple(
                    CompanionCopy.t(lang, "Je t'emmène vers $destLabel !", "Taking you to $destLabel!", "ننتقل الآن إلى $destLabel!"),
                    destLabel,
                    CompanionMood.HAPPY,
                )
            }
            is CompanionIntent.SetTheme -> {
                intent.mode?.let { prefs.setThemeMode(it) }
                intent.palette?.let { prefs.setThemePalette(it) }
                val label = intent.palette?.label(lang) ?: intent.mode?.label(lang) ?: "Theme"
                logActivity("Theme", label, "Theme")
                Triple(
                    CompanionCopy.t(lang, "Et voilà ! J'ai activé le style « $label ».", "Done! Switched to \"$label\".", "تم! فعّلتُ مظهر «$label»."),
                    label,
                    CompanionMood.HAPPY,
                )
            }
            is CompanionIntent.CreateNoteBlock -> {
                val content = intent.content.trim()
                val targetId = resolveOrCreateDictationProject(curPrefs.lastProjectId, curPrefs)
                if (targetId == null) {
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Impossible de créer la note pour l'instant.",
                            "Could not save that note right now.",
                            "تعذر حفظ الملاحظة حالياً.",
                        ),
                        null,
                        CompanionMood.ALERT,
                    )
                } else {
                    val autoTitle = TokenEstimator.autoTitleFromText(content, maxLen = 42, lang = lang)
                        .ifBlank { CompanionCopy.t(lang, "Note rapide", "Quick note", "ملاحظة سريعة") }
                    plannerRepository.createBlock(
                        projectId = targetId,
                        sectionId = null,
                        title = autoTitle,
                        content = content,
                        type = BlockType.NOTE,
                    )
                    if (curPrefs.dictationAutoCopy) {
                        ClipboardHelper.copyText(appContext, autoTitle, content, vibrate = curPrefs.vibrateOnCopy)
                    }
                    logActivity("Note", content.take(80), "Projects")
                    val ack = CompanionCopy.pickVariant(
                        "note_ok_$lang",
                        when (lang) {
                            AppLanguage.EN -> listOf(
                                "Got it, noted « $autoTitle ».",
                                "Saved « $autoTitle »—keep going, I'm listening.",
                            )
                            AppLanguage.AR -> listOf(
                                "تم، سجلتُ «$autoTitle».",
                                "حفظتُ «$autoTitle» — كمّل وأنا أسمعك.",
                            )
                            else -> listOf(
                                "C'est noté : « $autoTitle ».",
                                "Parfait, j'ai gardé « $autoTitle » — continue, je t'écoute.",
                            )
                        },
                    )
                    Triple(
                        ack,
                        CompanionCopy.t(lang, "Noté", "Noted", "تم التدوين"),
                        CompanionMood.FOCUSED,
                    )
                }
            }
            is CompanionIntent.NoteLastMessage -> {
                val lastMeaningful = _chatMessages.value
                    .dropLast(1)
                    .lastOrNull { msg ->
                        msg.text.isNotBlank() &&
                            CompanionCommandParser.parse(msg.text) !is CompanionIntent.NoteLastMessage &&
                            CompanionCommandParser.parse(msg.text) !is CompanionIntent.Silence
                    }
                    ?.text
                    ?.trim()
                if (lastMeaningful.isNullOrBlank()) {
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Dis-moi juste ce que tu veux que je note, je l'enregistre direct !",
                            "Just tell me what to jot down and I'll save it right away!",
                            "قل لي ما تريد تدوينه وسأحفظه فوراً!",
                        ),
                        null,
                        CompanionMood.CURIOUS,
                    )
                } else {
                    val targetId = resolveOrCreateDictationProject(curPrefs.lastProjectId, curPrefs)
                    if (targetId == null) {
                        Triple(
                            CompanionCopy.t(lang, "Impossible d'enregistrer ça maintenant.", "Couldn't save that right now.", "تعذر الحفظ الآن."),
                            null,
                            CompanionMood.ALERT,
                        )
                    } else {
                        val autoTitle = TokenEstimator.autoTitleFromText(lastMeaningful, maxLen = 42, lang = lang)
                            .ifBlank { CompanionCopy.t(lang, "Note rapide", "Quick note", "ملاحظة سريعة") }
                        plannerRepository.createBlock(
                            projectId = targetId,
                            sectionId = null,
                            title = autoTitle,
                            content = lastMeaningful,
                            type = BlockType.NOTE,
                        )
                        if (curPrefs.dictationAutoCopy) {
                            ClipboardHelper.copyText(appContext, autoTitle, lastMeaningful, vibrate = curPrefs.vibrateOnCopy)
                        }
                        logActivity("Note", lastMeaningful.take(80), "Projects")
                        Triple(
                            CompanionCopy.t(
                                lang,
                                "C'est noté : « $autoTitle » ! On enchaîne ?",
                                "Saved that as \"$autoTitle\"! What's next?",
                                "تم حفظ «$autoTitle»! ما التالي؟",
                            ),
                            CompanionCopy.t(lang, "Noté", "Noted", "تم التدوين"),
                            CompanionMood.HAPPY,
                        )
                    }
                }
            }
            is CompanionIntent.StartDictation -> {
                _dictationState.value = DictationState.Recording(emptyList())
                Triple(
                    CompanionCopy.t(
                        lang,
                        "Je t'écoute ! Dicte tout ce que tu veux, j'enregistre. Dis « arrête dicter » quand tu as fini.",
                        "I'm listening! Dictate freely and I'll record it all. Say \"stop dictating\" when finished.",
                        "أنا أستمع! أملِ ما تريد وسأسجل كل شيء. قل «توقف عن الإملاء» عند الانتهاء.",
                    ),
                    CompanionCopy.t(lang, "Dictée active", "Dictation on", "الإملاء نشط"),
                    CompanionMood.FOCUSED,
                )
            }
            is CompanionIntent.StopDictation -> {
                val cur = _dictationState.value
                if (cur is DictationState.Recording) {
                    finishDictationAndAskTitle(cur, lang)
                } else {
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Aucune dictée n'est en cours. Dis « dicter » pour commencer !",
                            "No dictation is active right now. Say \"dictate\" to start!",
                            "لا يوجد إملاء نشط حالياً. قل «إملاء» للبدء!",
                        ),
                        null,
                        CompanionMood.CURIOUS,
                    )
                }
            }
            is CompanionIntent.ScanDownloads -> {
                _navigationEvents.tryEmit(CompanionCommandNavigation.ScanDownloads)
                logActivity("Music", "Scan Download folder", "Scanner")
                Triple(
                    CompanionCopy.t(
                        lang,
                        "J'ouvre le sélecteur de dossier ! Choisis « Download » (ou ton dossier musique) pour importer automatiquement tous tes fichiers audio.",
                        "Opening the folder picker! Select \"Download\" (or your music folder) to scan and import all your audio files.",
                        "أفتح منتقي المجلدات الآن! اختر مجلد «Download» أو مجلد الموسيقى لاستيراد جميع الملفات الصوتية تلقائياً.",
                    ),
                    CompanionCopy.t(lang, "Scanner Download", "Scan Download", "فحص التنزيلات"),
                    CompanionMood.EXCITED,
                )
            }
            is CompanionIntent.RememberFact -> {
                val fact = intent.fact.trim().take(200)
                val existing = curPrefs.companionMemories
                if (existing.none { it.text.equals(fact, ignoreCase = true) }) {
                    val entry = CompanionMemoryEntry(
                        id = "mem_${UUID.randomUUID()}",
                        text = fact,
                        category = "voice",
                    )
                    prefs.setCompanionMemories(listOf(entry) + existing)
                    logActivity("Memory", fact.take(60), "Dove")
                }
                Triple(
                    CompanionCopy.t(
                        lang,
                        "C'est gravé dans ma mémoire locale : « $fact » !",
                        "Saved to my local memory: \"$fact\"!",
                        "حفظتُ ذلك في ذاكرتي المحلية: «$fact»!",
                    ),
                    CompanionCopy.t(lang, "Mémoire", "Memory", "ذاكرة"),
                    CompanionMood.HAPPY,
                )
            }
            is CompanionIntent.ListMemories -> {
                val list = curPrefs.companionMemories
                val msg = if (list.isEmpty()) {
                    CompanionCopy.t(
                        lang,
                        "Ma mémoire locale est encore vide. Dis « souviens-toi que… » pour m'apprendre tes habitudes !",
                        "My local memory is empty so far. Say \"remember that…\" to teach me your preferences!",
                        "ذاكرتي المحلية فارغة حالياً. قل «تذكر أن...» لأحفظ عاداتك وتفضيلاتك!",
                    )
                } else {
                    val bullets = list.take(8).joinToString("\n• ", prefix = "• ") { it.text }
                    CompanionCopy.t(
                        lang,
                        "Voici ce que je retiens (${list.size}) :\n$bullets",
                        "Here is what I remember (${list.size}):\n$bullets",
                        "هذا ما أتذكره (${list.size}):\n$bullets",
                    )
                }
                Triple(msg, CompanionCopy.t(lang, "Mémoire", "Memory", "ذاكرة"), CompanionMood.CURIOUS)
            }
            is CompanionIntent.ForgetFact -> {
                val qNorm = CompanionCommandParser.normalize(intent.query)
                val existing = curPrefs.companionMemories
                val remaining = existing.filterNot { CompanionCommandParser.normalize(it.text).contains(qNorm) }
                val removed = existing.size - remaining.size
                if (removed > 0) {
                    prefs.setCompanionMemories(remaining)
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "J'ai oublié $removed souvenir(s) lié(s) à « ${intent.query} ».",
                            "Forgot $removed memory item(s) matching \"${intent.query}\".",
                            "تم حذف $removed عنصر من الذاكرة يطابق «${intent.query}».",
                        ),
                        CompanionCopy.t(lang, "Mémoire", "Memory", "ذاكرة"),
                        CompanionMood.CHILL,
                    )
                } else {
                    Triple(
                        CompanionCopy.t(
                            lang,
                            "Je n'ai rien trouvé en mémoire contenant « ${intent.query} ».",
                            "I didn't find any saved memory matching \"${intent.query}\".",
                            "لم أجد شيئاً في الذاكرة يطابق «${intent.query}».",
                        ),
                        null,
                        CompanionMood.CURIOUS,
                    )
                }
            }
            is CompanionIntent.ReadClipboard -> {
                val clip = ClipboardHelper.readText(appContext)
                if (clip.isNullOrBlank()) {
                    Triple(
                        CompanionCopy.t(lang, "Ton presse-papiers est actuellement vide.", "Your clipboard is currently empty.", "الحافظة فارغة حالياً."),
                        null,
                        CompanionMood.CURIOUS,
                    )
                } else {
                    Triple(
                        CompanionCopy.t(lang, "Voici ce qui est copié actuellement : ${clip.take(260)}", "Here is your clipboard text: ${clip.take(260)}", "محتوى الحافظة الحالي: ${clip.take(260)}"),
                        CompanionCopy.t(lang, "Presse-papiers", "Clipboard", "الحافظة"),
                        CompanionMood.FOCUSED,
                    )
                }
            }
            is CompanionIntent.CleanClipboard -> {
                val clip = ClipboardHelper.readText(appContext)
                if (clip.isNullOrBlank()) {
                    Triple(
                        CompanionCopy.t(lang, "Rien à nettoyer, ton presse-papiers est vide.", "Nothing to clean—clipboard is empty.", "لا يوجد ما ينظف، الحافظة فارغة."),
                        null,
                        CompanionMood.CURIOUS,
                    )
                } else {
                    val cleaned = ClipboardHelper.cleanClipText(clip)
                    ClipboardHelper.copyText(appContext, curPrefs.companionName, cleaned, vibrate = curPrefs.vibrateOnCopy)
                    logActivity("Clipboard", "${cleaned.length} chars", "Tool")
                    Triple(
                        CompanionCopy.t(lang, "C'est tout propre ! J'ai nettoyé les espaces superflus dans ton presse-papiers.", "All clean! Extra whitespace removed from your clipboard.", "أصبح النص نظيفاً! أزلت المسافات الزائدة في الحافظة."),
                        CompanionCopy.t(lang, "Nettoyé", "Cleaned", "تم التنظيف"),
                        CompanionMood.HAPPY,
                    )
                }
            }
            is CompanionIntent.PasteClipboardToProject -> {
                val clip = ClipboardHelper.readText(appContext)
                val targetId = curPrefs.lastProjectId
                    ?: plannerRepository.projectSummaries.first().firstOrNull { !it.project.isArchived }?.project?.id
                when {
                    clip.isNullOrBlank() -> Triple(
                        CompanionCopy.t(lang, "Presse-papiers vide.", "Clipboard is empty.", "الحافظة فارغة."),
                        null,
                        CompanionMood.CURIOUS,
                    )
                    targetId == null -> Triple(
                        CompanionCopy.t(lang, "Crée d'abord un projet pour y coller cet extrait.", "Create a project first to paste this snippet.", "أنشئ مشروعاً أولاً للصق المقتطف فيه."),
                        null,
                        CompanionMood.CURIOUS,
                    )
                    else -> {
                        plannerRepository.createBlock(targetId, null, "", clip, BlockType.NOTE)
                        logActivity("Paste", clip.take(60), "Projects")
                        Triple(
                            CompanionCopy.t(lang, "Hop, ton presse-papiers est enregistré dans le projet !", "Done! Clipboard saved into your project.", "تم! حُفظ محتوى الحافظة في مشروعك."),
                            CompanionCopy.t(lang, "Collé", "Pasted", "تم اللصق"),
                            CompanionMood.HAPPY,
                        )
                    }
                }
            }
            is CompanionIntent.SummarizeProjects -> {
                val list = plannerRepository.projectSummaries.first().filter { !it.project.isArchived }
                if (list.isEmpty()) {
                    Triple(
                        CompanionCopy.t(lang, "Tu n'as aucun projet actif pour le moment. On en lance un ?", "You have no active projects right now. Ready to start one?", "لا توجد لديك مشاريع نشطة حالياً. هل نبدأ واحداً؟"),
                        null,
                        CompanionMood.CURIOUS,
                    )
                } else {
                    val total = list.sumOf { it.totalBlocks }
                    val done = list.sumOf { it.doneBlocks }
                    val toVerify = list.sumOf { it.toVerifyBlocks }
                    val topNames = list.take(3).joinToString(", ") { it.project.name }
                    val msg = CompanionCopy.t(
                        lang,
                        "Tu as ${list.size} projet(s) actif(s) ($topNames) avec $total bloc(s), dont $done terminé(s) et $toVerify à vérifier.",
                        "You have ${list.size} active project(s) ($topNames) with $total block(s): $done done and $toVerify to verify.",
                        "لديك ${list.size} مشروع نشط ($topNames) بإجمالي $total بطاقة: $done مكتمل و $toVerify بحاجة للمراجعة.",
                    )
                    Triple(msg, CompanionCopy.t(lang, "Bilan projets", "Projects summary", "ملخص المشاريع"), CompanionMood.FOCUSED)
                }
            }
            is CompanionIntent.TellTime -> {
                Triple(CompanionCopy.formatTimeReply(lang), CompanionCopy.t(lang, "Heure", "Time", "الوقت"), CompanionMood.HAPPY)
            }
            is CompanionIntent.RunDiagnostic -> {
                val report = DiagnosticRunner.runAll(appContext, (appContext as com.example.MfthApplication).container)
                val msg = CompanionCopy.formatDiagnosticReply(lang, report)
                logActivity("Diagnostic", "${report.totalMs} ms", "Diagnostic")
                Triple(msg, CompanionCopy.t(lang, "Diagnostic", "Diagnostic", "التشخيص"), CompanionMood.FOCUSED)
            }
            is CompanionIntent.ConnectPrivateLm -> {
                val status = privateLmAutoConnector.tryAutoConnect(force = true)
                val msg = when (status) {
                    is PrivateLmStatus.Connected -> CompanionCopy.t(
                        lang,
                        "Connecté à ${status.label} avec ${status.modelCount} modèle(s) !",
                        "Connected to ${status.label} with ${status.modelCount} model(s)!",
                        "تم الاتصال بـ ${status.label} مع ${status.modelCount} نموذج!",
                    )
                    is PrivateLmStatus.NeedsApiKey -> CompanionCopy.t(
                        lang,
                        "Serveur détecté sur ${status.baseUrl}, mais une clé API est requise.",
                        "Server detected at ${status.baseUrl}, but an API key is required.",
                        "تم العثور على الخادم ${status.baseUrl} لكنه يتطلب مفتاح API.",
                    )
                    else -> CompanionCopy.t(
                        lang,
                        "Aucun serveur PrivateLM détecté sur ${curPrefs.privateLmHost}:${curPrefs.privateLmPort}.",
                        "No PrivateLM server detected at ${curPrefs.privateLmHost}:${curPrefs.privateLmPort}.",
                        "لم يتم العثور على خادم PrivateLM على ${curPrefs.privateLmHost}:${curPrefs.privateLmPort}.",
                    )
                }
                Triple(msg, "PrivateLM", if (status is PrivateLmStatus.Connected) CompanionMood.EXCITED else CompanionMood.CURIOUS)
            }
            is CompanionIntent.ToggleBubble -> {
                prefs.setFloatingMenuEnabled(intent.enable)
                if (intent.enable) {
                    Triple(
                        CompanionCopy.t(lang, "J'ai affiché le bouton flottant interne !", "Turned on the in-app floating button!", "تم إظهار الزر العائم الداخلي!"),
                        CompanionCopy.t(lang, "Bouton actif", "Button on", "الزر نشط"),
                        CompanionMood.HAPPY,
                    )
                } else {
                    Triple(
                        CompanionCopy.t(lang, "Bouton flottant interne masqué.", "In-app floating button hidden.", "تم إخفاء الزر العائم الداخلي."),
                        CompanionCopy.t(lang, "Bouton masqué", "Button off", "الزر مخفي"),
                        CompanionMood.CHILL,
                    )
                }
            }
            is CompanionIntent.Chat -> {
                val reply = buildConversationalReply(intent.text, curPrefs, voiceLiveMode = spokenViaVoice)
                Triple(reply, null, CompanionMood.HAPPY)
            }
        }
    }

    private suspend fun buildConversationalReply(
        userText: String,
        curPrefs: UserPrefs,
        voiceLiveMode: Boolean = false,
    ): String {
        val projects = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val track = musicPlayer.state.value.currentTrack
        val playing = musicPlayer.state.value.isPlaying
        val (batteryPct, _) = readBatteryStatus()
        val sysPrompt = CompanionCopy.systemPromptForChat(
            curPrefs = curPrefs,
            projects = projects,
            playing = playing,
            trackTitle = track?.title,
            batteryPct = batteryPct,
            voiceLiveMode = voiceLiveMode,
        )
        // Drop the just-appended user message so it isn't sent twice (faster + sharper replies!)
        val recentTurns = _chatMessages.value.dropLast(1).takeLast(6).map {
            ChatTurn(role = if (it.isFromUser) "user" else "assistant", content = it.text)
        }
        val aiResult = aiOrchestrator.runWithFallback(
            slot = AiActionSlot.ASSISTANT,
            systemPrompt = sysPrompt,
            userPrompt = userText,
            maxTokens = if (voiceLiveMode) 200 else 360,
            historyTurns = recentTurns,
        )
        if (aiResult.errorFr == null && aiResult.text.isNotBlank()) {
            return CompanionCopy.cleanForLiveSpeech(AiOrchestrator.stripReasoningTags(aiResult.text))
        }

        return CompanionCopy.offlineReply(userText, curPrefs, projects, playing, track?.title)
    }

    private fun emitThought(
        text: String,
        mood: CompanionMood,
        category: String,
        actionLabel: String? = null,
        actionKind: CompanionActionKind = CompanionActionKind.NONE,
        speakIfAuto: Boolean,
        prefs: UserPrefs,
        forceManual: Boolean = false,
    ) {
        _mood.value = mood
        _currentThought.value = CompanionThought(
            id = UUID.randomUUID().toString(),
            text = text,
            mood = mood,
            categoryLabel = category,
            actionLabel = actionLabel,
            actionKind = actionKind,
        )
        if (speakIfAuto) {
            speakCompanionText(text, prefs, forceManual = forceManual)
        }
    }

    private fun speakCompanionText(text: String, prefs: UserPrefs, forceManual: Boolean) {
        if (!prefs.ttsEnabled) return
        val now = System.currentTimeMillis()
        if (!forceManual && (now - lastAutoSpeechMs < 18_000L || ttsController.isSpeaking.value)) {
            return
        }
        lastAutoSpeechMs = now
        val tunedRate = when (prefs.companionPersonality) {
            CompanionPersonality.COACH -> (prefs.ttsSpeechRate * 1.06f).coerceIn(0.6f, 1.8f)
            CompanionPersonality.ZEN -> (prefs.ttsSpeechRate * 0.92f).coerceIn(0.6f, 1.8f)
            else -> prefs.ttsSpeechRate
        }
        ttsController.speak(text, prefs.copy(ttsSpeechRate = tunedRate))
    }

    private fun appendChatMessage(
        isFromUser: Boolean,
        text: String,
        executedAction: String? = null,
    ) {
        val msg = CompanionChatMessage(
            id = UUID.randomUUID().toString(),
            isFromUser = isFromUser,
            text = text,
            executedActionSummary = executedAction,
        )
        _chatMessages.update { (it + msg).takeLast(60) }
    }

    private fun logActivity(title: String, detail: String, category: String) {
        val entry = CompanionActivityEntry(
            id = UUID.randomUUID().toString(),
            title = title,
            detail = detail,
            category = category,
        )
        _activityLog.update { (listOf(entry) + it).take(40) }
    }

    private fun shouldPostSystemNotif(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastSystemNotifMs < 120_000L) return false
        lastSystemNotifMs = now
        return true
    }

    private fun readBatteryStatus(): Pair<Int, Boolean> {
        return runCatching {
            val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return 100 to false
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        }.getOrDefault(100 to false)
    }

    fun shutdown() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }
}
