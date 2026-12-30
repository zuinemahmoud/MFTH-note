package com.example.companion

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.PrivateLmAutoConnector
import com.example.data.ai.PrivateLmStatus
import com.example.data.model.AiActionSlot
import com.example.data.model.BlockType
import com.example.data.model.ChatTurn
import com.example.data.model.ProjectSummary
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.UserPrefs
import com.example.data.repository.PlannerRepository
import com.example.service.OverlayFloatingService
import com.example.util.AppErrorLog
import com.example.util.AppWindowHelper
import com.example.util.ClipboardHelper
import com.example.util.ClipboardMonitor
import com.example.util.DiagnosticRunner
import com.example.util.ErrorSeverity
import com.example.util.NativeTtsController
import com.example.util.NetworkMonitor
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
    private val appContext = context.applicationContext

    private val _mood = MutableStateFlow(CompanionMood.HAPPY)
    val mood: StateFlow<CompanionMood> = _mood.asStateFlow()

    private val _currentThought = MutableStateFlow(
        CompanionThought(
            id = "boot",
            text = "Salut ! Je suis prêt à t'épauler aujourd'hui. Dis-moi quoi faire ou laisse-moi veiller en autonomie.",
            mood = CompanionMood.HAPPY,
            categoryLabel = "Compagnon",
            actionLabel = "Surprise",
            actionKind = CompanionActionKind.OPEN_APPS,
        )
    )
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

    @Volatile
    private var lastAutoSpeechMs: Long = 0L
    @Volatile
    private var lastSystemNotifMs: Long = 0L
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

    private var heartbeatJob: Job? = null

    init {
        observeSubsystems()
        startAutonomousHeartbeat()
    }

    private fun observeSubsystems() {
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

                val cat = event.entry.category
                val reaction = when {
                    AppWindowHelper.extractNormalizedUrl(event.entry.content) != null ->
                        "Oh, un nouveau lien copié ! Tu veux que je l'ouvre ou que je l'ajoute à tes projets ?"
                    cat.name == "CODE" ->
                        "J'ai repéré un extrait de code ! Je peux l'enregistrer dans un bloc ou le nettoyer."
                    event.isDuplicate ->
                        "Tu viens de recopier un extrait que j'avais déjà gardé au chaud."
                    else ->
                        "Nouvel extrait capturé (${cat.labelFr}). Touche pour le ranger quand tu veux !"
                }
                emitThought(
                    text = reaction,
                    mood = CompanionMood.CURIOUS,
                    category = "Presse-papiers",
                    actionLabel = "Ouvrir presse-papiers",
                    actionKind = CompanionActionKind.OPEN_CLIPBOARD,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled && event.entry.content.length > 18,
                    prefs = curPrefs,
                )
                logActivity("Réaction presse-papiers", reaction, "Veille")
            }
        }

        // 3. Réaction au réseau (hors ligne / retour en ligne)
        scope.launch {
            networkMonitor.isOnlineFlow.drop(1).collect { online ->
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled || !curPrefs.companionNotifySystem) return@collect
                val msg = if (online) {
                    "Connexion Internet retrouvée ! Tous tes modèles Mode A et recherches web sont disponibles."
                } else {
                    "Plus de connexion détectée. Pas de panique : tes projets, ton lecteur et le mode local restent 100 % prêts."
                }
                emitThought(
                    text = msg,
                    mood = if (online) CompanionMood.HAPPY else CompanionMood.FOCUSED,
                    category = "Réseau",
                    actionLabel = if (!online) "Vérifier PrivateLM" else null,
                    actionKind = if (!online) CompanionActionKind.CONNECT_PRIVATELM else CompanionActionKind.NONE,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications,
                    prefs = curPrefs,
                )
                if (curPrefs.companionSpeakNotifications && shouldPostSystemNotif()) {
                    notificationHelper.postCompanionNotification(
                        title = "${curPrefs.companionName} · Réseau",
                        body = msg,
                        category = "Réseau",
                    )
                }
                logActivity("État réseau", msg, "Système")
            }
        }

        // 4. Réaction quand PrivateLM se connecte tout seul
        scope.launch {
            privateLmAutoConnector.status.collect { st ->
                val curPrefs = prefs.prefsFlow.first()
                if (!curPrefs.companionEnabled) return@collect
                val isNowConnected = st is PrivateLmStatus.Connected
                if (isNowConnected && !lastPrivateLmConnected) {
                    lastPrivateLmConnected = true
                    val msg = "Super nouvelle : ${st.label} est en ligne avec ${st.modelCount} modèle(s) local !"
                    emitThought(
                        text = msg,
                        mood = CompanionMood.EXCITED,
                        category = "PrivateLM",
                        actionLabel = "Fournisseurs IA",
                        actionKind = CompanionActionKind.OPEN_PROVIDERS,
                        speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                        prefs = curPrefs,
                    )
                    logActivity("PrivateLM détecté", msg, "IA Locale")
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
                when (event) {
                    is MusicPlayerEvent.TrackStarted -> {
                        val msg = if (event.track.isAmbient) {
                            "Ambiance « ${event.track.title} » lancée. Installe-toi bien !"
                        } else {
                            "Lecture en cours : « ${event.track.title} »."
                        }
                        _mood.value = CompanionMood.CHILL
                        _currentThought.value = CompanionThought(
                            id = UUID.randomUUID().toString(),
                            text = msg,
                            mood = CompanionMood.CHILL,
                            categoryLabel = "Musique",
                            actionLabel = "Lecteur",
                            actionKind = CompanionActionKind.OPEN_MUSIC,
                        )
                        logActivity("Lecture audio", msg, "Musique")
                    }
                    MusicPlayerEvent.SleepTimerFinished -> {
                        val msg = "Minuterie musicale terminée ! J'ai mis la lecture en pause tout en douceur."
                        emitThought(
                            text = msg,
                            mood = CompanionMood.CHILL,
                            category = "Minuteur",
                            speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                            prefs = curPrefs,
                        )
                        notificationHelper.postCompanionNotification(
                            title = "${curPrefs.companionName} · Pause douce",
                            body = msg,
                            category = "Musique",
                        )
                        logActivity("Minuteur sommeil", msg, "Musique")
                    }
                    is MusicPlayerEvent.Error -> {
                        logActivity("Alerte audio", event.message, "Musique")
                    }
                }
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
        val projects = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val greeting = buildPersonalizedGreeting(curPrefs, projects)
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
            category = "Accueil",
            actionLabel = "Résumer projets",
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
        val summaries = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val totalBlocks = summaries.sumOf { it.totalBlocks }
        val toVerify = summaries.sumOf { it.toVerifyBlocks }
        val unsent = summaries.sumOf { it.unsentBlocks }
        val trashCount = runCatching { plannerRepository.trashCount.first() }.getOrDefault(0)
        val batteryPct = readBatteryPercent()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val musicPlaying = musicPlayer.state.value.isPlaying

        // Alerte batterie faible proactive
        if (batteryPct in 1..18 && !lastLowBatteryWarned && curPrefs.companionNotifySystem) {
            lastLowBatteryWarned = true
            val msg = "Ta batterie est à $batteryPct %. J'allège mon rythme et je te conseille le mode économie si besoin."
            emitThought(
                text = msg,
                mood = CompanionMood.ALERT,
                category = "Batterie",
                actionLabel = "Réglages",
                actionKind = CompanionActionKind.OPEN_SETTINGS,
                speakIfAuto = curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications,
                prefs = curPrefs,
            )
            notificationHelper.postCompanionNotification(
                title = "${curPrefs.companionName} · Batterie ($batteryPct %)",
                body = msg,
                category = "Batterie",
            )
            logActivity("Veille batterie", msg, "Système")
            return
        } else if (batteryPct > 25) {
            lastLowBatteryWarned = false
        }

        // Micro-actions autonomes réelles quand companionAutoExecuteEnabled est actif
        val step = heartbeatStep++ % 5
        when (step) {
            0 -> {
                if (curPrefs.companionAutoExecuteEnabled && curPrefs.privateLmAutoConnect &&
                    privateLmAutoConnector.status.value !is PrivateLmStatus.Connected
                ) {
                    val status = privateLmAutoConnector.tryAutoConnect(force = forcedByUser)
                    if (status is PrivateLmStatus.Connected) {
                        val msg = "J'ai reconnecté ton serveur local ${status.label} tout seul !"
                        emitThought(
                            text = msg,
                            mood = CompanionMood.EXCITED,
                            category = "Auto-action",
                            actionLabel = "Modèles IA",
                            actionKind = CompanionActionKind.OPEN_PROVIDERS,
                            speakIfAuto = curPrefs.companionAutoSpeakEnabled,
                            prefs = curPrefs,
                        )
                        logActivity("Auto-connexion PrivateLM", msg, "Autonomie")
                        return
                    }
                }
                val msg = when {
                    toVerify > 0 -> styleReply(
                        curPrefs.companionPersonality,
                        "Tu as $toVerify bloc(s) « À vérifier » dans tes projets. On les trie ensemble quand tu veux !",
                        "Action rapide : $toVerify bloc(s) attendent ta validation.",
                        "$toVerify blocs en attente… prends ton temps pour les valider sereinement.",
                        "$toVerify items en statut TO_VERIFY prêts pour revue.",
                    )
                    totalBlocks > 0 && unsent == 0 ->
                        "Tous tes blocs actuels ont été envoyés ou traités ! Tu avances super bien."
                    else ->
                        "Je suis là en toile de fond. Dis « joue de la pluie », « ouvre YouTube » ou « note que… » dès que tu veux."
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.CURIOUS,
                    category = "Projets",
                    actionLabel = "Voir projets",
                    actionKind = CompanionActionKind.OPEN_PROJECTS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Bilan spontané", msg, "Projets")
            }
            1 -> {
                val msg = if (!musicPlaying && (hour >= 21 || hour <= 6)) {
                    "Il est tard — je peux te lancer « Nuit étoilée » ou « Pluie douce » dans mon lecteur intégré."
                } else if (!musicPlaying) {
                    "Envie d'une ambiance sonore pour rester concentré ? Touche pour lancer Focus Lo-Fi !"
                } else {
                    "La musique tourne en douceur (${musicPlayer.state.value.currentTrack?.title ?: "lecture active"}). Tu veux passer à la suivante ?"
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.CHILL,
                    category = "Ambiance",
                    actionLabel = if (!musicPlaying) "Lancer musique" else "Piste suivante",
                    actionKind = if (!musicPlaying) CompanionActionKind.TOGGLE_MUSIC else CompanionActionKind.NEXT_TRACK,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Suggestion musicale", msg, "Musique")
            }
            2 -> {
                val msg = if (curPrefs.companionAutoExecuteEnabled) {
                    val clip = ClipboardHelper.readClipSnapshot(appContext)
                    if (clip != null && !clip.isOsSensitive && clip.text != lastClipboardSeenText && clip.text.length in 6..4000) {
                        lastClipboardSeenText = clip.text
                        "J'ai jeté un œil au presse-papiers : je garde ton dernier extrait prêt si tu veux l'importer."
                    } else {
                        pickFriendlyCheckIn(curPrefs, hour)
                    }
                } else {
                    pickFriendlyCheckIn(curPrefs, hour)
                }
                val notifTitle = "${curPrefs.companionName} · Petit coucou"
                val shouldPost = forcedByUser || (curPrefs.companionSpeakNotifications && shouldPostSystemNotif())
                if (shouldPost) {
                    notificationHelper.postCompanionNotification(
                        title = notifTitle,
                        body = msg,
                        category = "Compagnon",
                        postSystemBanner = true,
                    )
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.HAPPY,
                    category = "Notification",
                    actionLabel = "Lire notifs",
                    actionKind = CompanionActionKind.READ_NOTIFICATIONS,
                    speakIfAuto = (curPrefs.companionAutoSpeakEnabled && curPrefs.companionSpeakNotifications) || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Check-in autonome", msg, "Compagnon")
            }
            3 -> {
                val msg = if (trashCount >= 5) {
                    "Ta corbeille contient $trashCount éléments supprimés — je te le signale au cas où tu voudrais faire le tri."
                } else {
                    val activeApps = runCatching { AppWindowHelper.listLaunchableApps(appContext).size }.getOrDefault(0)
                    "Je peux ouvrir n'importe laquelle de tes $activeApps applications ou un site web juste en me le demandant."
                }
                emitThought(
                    text = msg,
                    mood = CompanionMood.FOCUSED,
                    category = "Lanceur",
                    actionLabel = "Ouvrir une app",
                    actionKind = CompanionActionKind.OPEN_APPS,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Rappel capacités", msg, "Lanceur")
            }
            else -> {
                val msg = pickFriendlyTip(curPrefs, batteryPct)
                emitThought(
                    text = msg,
                    mood = CompanionMood.HAPPY,
                    category = "Ami",
                    actionLabel = "Auto-diagnostic",
                    actionKind = CompanionActionKind.OPEN_DIAGNOSTIC,
                    speakIfAuto = curPrefs.companionAutoSpeakEnabled || forcedByUser,
                    prefs = curPrefs,
                )
                logActivity("Pensée spontanée", msg, "Compagnon")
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
                val intent = CompanionCommandParser.parse(text)
                val (replyText, actionTag, newMood) = executeIntent(intent, curPrefs)
                _mood.value = newMood
                appendChatMessage(
                    isFromUser = false,
                    text = replyText,
                    executedAction = actionTag,
                )
                _currentThought.value = CompanionThought(
                    id = UUID.randomUUID().toString(),
                    text = replyText,
                    mood = newMood,
                    categoryLabel = actionTag ?: "Réponse",
                )
                if (intent !is CompanionIntent.Silence &&
                    (curPrefs.ttsAutoReadReplies || curPrefs.companionAutoSpeakEnabled || spokenViaVoice)
                ) {
                    speakCompanionText(replyText, curPrefs, forceManual = spokenViaVoice)
                }
            } finally {
                _isThinking.value = false
            }
        }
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
                CompanionActionKind.OPEN_SETTINGS -> _navigationEvents.tryEmit(CompanionCommandNavigation.Settings)
                CompanionActionKind.OPEN_DIAGNOSTIC -> _navigationEvents.tryEmit(CompanionCommandNavigation.About)
                CompanionActionKind.READ_NOTIFICATIONS -> announceNotificationsNow()
                CompanionActionKind.CONNECT_PRIVATELM -> {
                    val res = privateLmAutoConnector.tryAutoConnect(force = true)
                    val msg = when (res) {
                        is PrivateLmStatus.Connected -> "PrivateLM connecté sur ${res.baseUrl} (${res.modelCount} modèle(s))."
                        is PrivateLmStatus.NeedsApiKey -> "PrivateLM détecté mais demande une clé API."
                        else -> "PrivateLM non détecté pour le moment."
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
            val summary = notificationHelper.buildUnreadSummarySpeech(curPrefs.companionName)
            appendChatMessage(isFromUser = false, text = summary, executedAction = "Notifications")
            emitThought(
                text = summary,
                mood = CompanionMood.ALERT,
                category = "Notifications",
                speakIfAuto = true,
                prefs = curPrefs,
                forceManual = true,
            )
            logActivity("Lecture notifications", summary, "Notifications")
        }
    }

    fun emitSampleNotificationAndSpeak() {
        scope.launch {
            val curPrefs = prefs.prefsFlow.first()
            val summaries = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
            val pending = summaries.sumOf { it.toVerifyBlocks }
            val body = if (pending > 0) {
                "Petit rappel amical : $pending bloc(s) sont marqués À vérifier, et je reste dispo si tu veux écouter de la musique."
            } else {
                "Coucou ! Tout est en ordre côté projets et système. Profite bien de ta session !"
            }
            notificationHelper.postCompanionNotification(
                title = "${curPrefs.companionName} · Rappel vocal",
                body = body,
                category = "Notification vocale",
                postSystemBanner = true,
            )
            speakCompanionText("Notification de ${curPrefs.companionName} : $body", curPrefs, forceManual = true)
            appendChatMessage(isFromUser = false, text = body, executedAction = "Notification vocale")
            logActivity("Notification vocale émise", body, "Notifications")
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
            scope.launch { prefs.recordLaunchedApp(packageName) }
            val msg = "J'ai ouvert $label pour toi !"
            _mood.value = CompanionMood.EXCITED
            _currentThought.value = CompanionThought(
                id = UUID.randomUUID().toString(),
                text = msg,
                mood = CompanionMood.EXCITED,
                categoryLabel = "Lanceur",
            )
            logActivity("Application ouverte", label, "Lanceur")
        } else {
            _statusToast.tryEmit("Impossible d'ouvrir $label.")
        }
        return ok
    }

    private suspend fun executeIntent(
        intent: CompanionIntent,
        curPrefs: UserPrefs,
    ): Triple<String, String?, CompanionMood> {
        return when (intent) {
            is CompanionIntent.Silence -> {
                ttsController.stop()
                Triple("D'accord, je me mets en silence. Fais-moi signe quand tu veux !", "Silence", CompanionMood.CHILL)
            }
            is CompanionIntent.SurpriseMe -> {
                performAutonomousInitiative(curPrefs, forcedByUser = true)
                Triple(_currentThought.value.text, "Initiative", _mood.value)
            }
            is CompanionIntent.ReadNotifications -> {
                val summary = notificationHelper.buildUnreadSummarySpeech(curPrefs.companionName)
                logActivity("Notifications lues", summary, "Notifications")
                Triple(summary, "Notifications", CompanionMood.ALERT)
            }
            is CompanionIntent.SetSleepTimer -> {
                musicPlayer.setSleepTimerMinutes(intent.minutes)
                val msg = "Parfait, j'ai réglé la minuterie musicale sur ${intent.minutes} minute(s)."
                logActivity("Minuteur musique", msg, "Musique")
                Triple(msg, "Minuteur ${intent.minutes} min", CompanionMood.CHILL)
            }
            is CompanionIntent.ControlMusic -> {
                when (intent.action) {
                    MusicControlAction.PAUSE -> {
                        musicPlayer.pause()
                        Triple("Musique mise en pause.", "Pause", CompanionMood.CHILL)
                    }
                    MusicControlAction.STOP -> {
                        musicPlayer.stop()
                        Triple("Lecteur arrêté.", "Stop", CompanionMood.CHILL)
                    }
                    MusicControlAction.RESUME -> {
                        musicPlayer.playDefaultOrResume()
                        val t = musicPlayer.state.value.currentTrack?.title ?: "lecture"
                        Triple("C'est reparti avec « $t » !", "Lecture", CompanionMood.HAPPY)
                    }
                    MusicControlAction.NEXT -> {
                        musicPlayer.next()
                        val t = musicPlayer.state.value.currentTrack?.title ?: "piste suivante"
                        Triple("On passe à « $t » !", "Suivant", CompanionMood.HAPPY)
                    }
                    MusicControlAction.PREVIOUS -> {
                        musicPlayer.previous()
                        val t = musicPlayer.state.value.currentTrack?.title ?: "piste précédente"
                        Triple("Retour sur « $t ».", "Précédent", CompanionMood.HAPPY)
                    }
                    MusicControlAction.SHUFFLE -> {
                        musicPlayer.toggleShuffle()
                        val active = musicPlayer.state.value.shuffle
                        Triple(
                            if (active) "Mode aléatoire activé !" else "Mode aléatoire désactivé.",
                            "Aléatoire",
                            CompanionMood.HAPPY,
                        )
                    }
                }
            }
            is CompanionIntent.PlayMusic -> {
                val q = intent.query?.lowercase().orEmpty()
                val queue = musicPlayer.state.value.queue
                val matched = when {
                    q.contains("pluie") || q.contains("rain") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.RAIN_SOFT.name }
                    q.contains("lofi") || q.contains("lo-fi") || q.contains("focus") || q.contains("travail") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.LOFI_FOCUS.name }
                    q.contains("zen") || q.contains("calme") || q.contains("medit") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.WARM_DRONE.name }
                    q.contains("nuit") || q.contains("dors") || q.contains("etoile") ->
                        queue.firstOrNull { it.ambientPresetName == AmbientSoundPreset.NIGHT_CHIMES.name }
                    q.isNotBlank() ->
                        queue.firstOrNull { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
                    else -> null
                }
                if (matched != null) {
                    musicPlayer.playTrack(matched)
                    Triple("Je lance « ${matched.title} » dans le lecteur intégré !", "Musique : ${matched.title}", CompanionMood.CHILL)
                } else {
                    musicPlayer.playDefaultOrResume()
                    val t = musicPlayer.state.value.currentTrack?.title ?: "Ambiance"
                    Triple("Musique lancée : « $t » ! Tu peux aussi importer tes MP3 depuis l'onglet Lecteur.", "Musique : $t", CompanionMood.CHILL)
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
                        Triple("C'est parti, j'ouvre ${match.label} !", "App : ${match.label}", CompanionMood.EXCITED)
                    } else {
                        Triple("J'ai trouvé ${match.label}, mais Android a bloqué son ouverture directe.", "Échec ouverture", CompanionMood.ALERT)
                    }
                } else {
                    Triple(
                        "Je n'ai pas trouvé d'application nommée « ${intent.query} ». Tu peux la lancer depuis l'onglet Applications ci-contre !",
                        "Introuvable",
                        CompanionMood.CURIOUS,
                    )
                }
            }
            is CompanionIntent.OpenUrl -> {
                val ok = AppWindowHelper.openUrlInBrowser(appContext, intent.urlOrQuery)
                if (ok) {
                    logActivity("Site ouvert", intent.urlOrQuery, "Web")
                    Triple("J'ai ouvert ${intent.urlOrQuery} dans ton navigateur !", "Web", CompanionMood.HAPPY)
                } else {
                    Triple("Impossible d'ouvrir ce lien (${intent.urlOrQuery}).", "Erreur web", CompanionMood.ALERT)
                }
            }
            is CompanionIntent.Navigate -> {
                _navigationEvents.tryEmit(intent.route)
                logActivity("Navigation", intent.labelFr, "Module")
                Triple("Je t'emmène vers ${intent.labelFr} !", intent.labelFr, CompanionMood.HAPPY)
            }
            is CompanionIntent.SetTheme -> {
                intent.mode?.let { prefs.setThemeMode(it) }
                intent.palette?.let { prefs.setThemePalette(it) }
                val label = intent.palette?.labelFr ?: intent.mode?.labelFr ?: "Thème"
                logActivity("Thème modifié", label, "Apparence")
                Triple("Et voilà ! J'ai activé le style « $label ».", label, CompanionMood.HAPPY)
            }
            is CompanionIntent.CreateNoteBlock -> {
                val targetId = curPrefs.lastProjectId
                    ?: plannerRepository.projectSummaries.first().firstOrNull { !it.project.isArchived }?.project?.id
                if (targetId == null) {
                    Triple("Tu n'as pas encore de projet actif pour enregistrer ce bloc ! Crée d'abord un projet à l'accueil.", null, CompanionMood.CURIOUS)
                } else {
                    plannerRepository.createBlock(
                        projectId = targetId,
                        sectionId = null,
                        title = "",
                        content = intent.content,
                        type = BlockType.NOTE,
                    )
                    logActivity("Bloc créé", intent.content.take(80), "Projets")
                    Triple("Noté ! J'ai créé un nouveau bloc dans ta Boîte de réception.", "Bloc créé", CompanionMood.FOCUSED)
                }
            }
            is CompanionIntent.ReadClipboard -> {
                val clip = ClipboardHelper.readText(appContext)
                if (clip.isNullOrBlank()) {
                    Triple("Ton presse-papiers est actuellement vide.", "Presse-papiers", CompanionMood.CURIOUS)
                } else {
                    Triple("Voici ce qui est copié actuellement : ${clip.take(260)}", "Presse-papiers", CompanionMood.FOCUSED)
                }
            }
            is CompanionIntent.CleanClipboard -> {
                val clip = ClipboardHelper.readText(appContext)
                if (clip.isNullOrBlank()) {
                    Triple("Rien à nettoyer, ton presse-papiers est vide.", null, CompanionMood.CURIOUS)
                } else {
                    val cleaned = ClipboardHelper.cleanClipText(clip)
                    ClipboardHelper.copyText(appContext, "Nettoyé par ${curPrefs.companionName}", cleaned, vibrate = curPrefs.vibrateOnCopy)
                    logActivity("Presse-papiers nettoyé", "${cleaned.length} car.", "Outil")
                    Triple("C'est tout propre ! J'ai nettoyé les espaces superflus dans ton presse-papiers.", "Nettoyé", CompanionMood.HAPPY)
                }
            }
            is CompanionIntent.PasteClipboardToProject -> {
                val clip = ClipboardHelper.readText(appContext)
                val targetId = curPrefs.lastProjectId
                    ?: plannerRepository.projectSummaries.first().firstOrNull { !it.project.isArchived }?.project?.id
                when {
                    clip.isNullOrBlank() -> Triple("Presse-papiers vide.", null, CompanionMood.CURIOUS)
                    targetId == null -> Triple("Crée d'abord un projet pour y coller cet extrait.", null, CompanionMood.CURIOUS)
                    else -> {
                        plannerRepository.createBlock(targetId, null, "", clip, BlockType.NOTE)
                        logActivity("Extrait collé", clip.take(60), "Projets")
                        Triple("Hop, ton presse-papiers est enregistré dans le projet !", "Collé", CompanionMood.HAPPY)
                    }
                }
            }
            is CompanionIntent.SummarizeProjects -> {
                val list = plannerRepository.projectSummaries.first().filter { !it.project.isArchived }
                if (list.isEmpty()) {
                    Triple("Tu n'as aucun projet actif pour le moment. On en lance un ?", "0 projet", CompanionMood.CURIOUS)
                } else {
                    val total = list.sumOf { it.totalBlocks }
                    val done = list.sumOf { it.doneBlocks }
                    val toVerify = list.sumOf { it.toVerifyBlocks }
                    val topNames = list.take(3).joinToString(", ") { it.project.name }
                    val msg = "Tu as ${list.size} projet(s) actif(s) ($topNames) avec $total bloc(s), dont $done terminé(s) et $toVerify à vérifier."
                    Triple(msg, "Bilan projets", CompanionMood.FOCUSED)
                }
            }
            is CompanionIntent.TellTime -> {
                val fmt = SimpleDateFormat("HH 'heures' mm", Locale.FRANCE)
                Triple("Il est actuellement ${fmt.format(Date())}.", "Heure", CompanionMood.HAPPY)
            }
            is CompanionIntent.RunDiagnostic -> {
                val report = DiagnosticRunner.runAll(appContext, (appContext as com.example.MfthApplication).container)
                val okCount = report.checks.count { it.state.name == "PASS" }
                val summary = report.checks.joinToString("\n") { "• ${it.name} : ${it.state.labelFr} (${it.detail})" }
                logActivity("Auto-diagnostic exécuté", "$okCount/${report.checks.size} sains en ${report.totalMs} ms", "Diagnostic")
                Triple("Diagnostic terminé en ${report.totalMs} ms ($okCount/${report.checks.size} OK) :\n$summary", "Diagnostic", CompanionMood.FOCUSED)
            }
            is CompanionIntent.ConnectPrivateLm -> {
                val status = privateLmAutoConnector.tryAutoConnect(force = true)
                val msg = when (status) {
                    is PrivateLmStatus.Connected -> "Connecté à ${status.label} avec ${status.modelCount} modèle(s) !"
                    is PrivateLmStatus.NeedsApiKey -> "Serveur détecté sur ${status.baseUrl}, mais une clé API est requise."
                    else -> "Aucun serveur PrivateLM détecté sur ${curPrefs.privateLmHost}:${curPrefs.privateLmPort}."
                }
                Triple(msg, "PrivateLM", if (status is PrivateLmStatus.Connected) CompanionMood.EXCITED else CompanionMood.CURIOUS)
            }
            is CompanionIntent.ToggleBubble -> {
                if (intent.enable) {
                    if (AppWindowHelper.hasOverlayPermission(appContext)) {
                        prefs.setSystemOverlayEnabled(true)
                        OverlayFloatingService.start(appContext)
                        Triple("J'ai allumé la bulle flottante en arrière-plan !", "Bulle active", CompanionMood.HAPPY)
                    } else {
                        _navigationEvents.tryEmit(CompanionCommandNavigation.Settings)
                        Triple("J'ai besoin de l'autorisation de superposition d'écran : je t'ouvre les Réglages.", "Permission", CompanionMood.CURIOUS)
                    }
                } else {
                    prefs.setSystemOverlayEnabled(false)
                    OverlayFloatingService.stop(appContext)
                    Triple("Bulle flottante mise en pause.", "Bulle coupée", CompanionMood.CHILL)
                }
            }
            is CompanionIntent.Chat -> {
                val reply = buildConversationalReply(intent.text, curPrefs)
                Triple(reply, null, CompanionMood.HAPPY)
            }
        }
    }

    private suspend fun buildConversationalReply(userText: String, curPrefs: UserPrefs): String {
        val projects = runCatching { plannerRepository.projectSummaries.first() }.getOrDefault(emptyList())
        val track = musicPlayer.state.value.currentTrack
        val playing = musicPlayer.state.value.isPlaying
        val timeStr = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())
        val sysPrompt = buildString {
            appendLine("Tu es ${curPrefs.companionName}, le compagnon fidèle, dynamique et chaleureux de l'utilisateur dans MFTH Planner.")
            appendLine("Personnalité actuelle : ${curPrefs.companionPersonality.labelFr} (${curPrefs.companionPersonality.taglineFr}).")
            appendLine("Réponds comme un véritable ami attentif en français naturel (2 à 4 phrases courtes, vivantes, pas de jargon technique lourd ni de liste à puces robotique sauf si utile).")
            appendLine("Contexte temps réel : heure $timeStr, ${projects.size} projet(s), lecteur musique ${if (playing) "en lecture (${track?.title})" else "en pause"}.")
            appendLine("Tu peux rappeler que tu sais ouvrir des apps (« ouvre Spotify »), jouer de la musique (« joue du lo-fi »), noter des idées (« note que… ») ou lire les notifications.")
        }
        val recentTurns = _chatMessages.value.takeLast(6).map {
            ChatTurn(role = if (it.isFromUser) "user" else "assistant", content = it.text)
        }
        val aiResult = aiOrchestrator.runWithFallback(
            slot = AiActionSlot.ASSISTANT,
            systemPrompt = sysPrompt,
            userPrompt = userText,
            maxTokens = 450,
            historyTurns = recentTurns,
        )
        if (aiResult.errorFr == null && aiResult.text.isNotBlank()) {
            return AiOrchestrator.stripReasoningTags(aiResult.text)
        }

        // Réponse amicale hors ligne si aucun modèle IA n'est joignable
        val low = CompanionCommandParser.normalize(userText)
        return when {
            low.contains("bonjour") || low.contains("salut") || low.contains("coucou") || low.contains("hello") ->
                buildPersonalizedGreeting(curPrefs, projects)
            low.contains("ca va") || low.contains("comment vas") ->
                styleReply(
                    curPrefs.companionPersonality,
                    "Je suis en pleine forme ! Je veille sur tes ${projects.size} projet(s) et je garde le lecteur prêt. Et toi, sur quoi tu avances ?",
                    "Au top et prêt à foncer ! On lance un chrono focus ou une piste musicale ?",
                    "Serein et attentif. Tout est calme et prêt ici pour t'accompagner.",
                    "Tous mes systèmes sont au vert ! PrivateLM, TTS et presse-papiers sous contrôle.",
                )
            low.contains("merci") ->
                "Avec plaisir ! Je suis toujours dans le coin si tu as besoin d'un coup de main ou d'un peu de musique."
            low.contains("qui es tu") || low.contains("tu fais quoi") ->
                "Je suis ${curPrefs.companionName}, ton compagnon intégré ! Je peux ouvrir tes apps, jouer tes MP3 ou des ambiances zen, lire tes notifications, noter tes idées à la volée et discuter avec toi même tout seul."
            else ->
                styleReply(
                    curPrefs.companionPersonality,
                    "Je t'écoute ! Tu peux me demander d'ouvrir une appli, de jouer du lo-fi, de noter une idée ou de brancher une IA locale/cloud dans Fournisseurs pour papoter sans limite.",
                    "Bien reçu ! Dis-moi une action (« ouvre… », « joue… », « note… ») ou connecte un modèle IA pour des réponses sur mesure.",
                    "Je garde ça en tête. N'hésite pas à me demander de la musique calme ou d'ouvrir un de tes projets.",
                    "Commande libre reçue hors ligne ! Configure PrivateLM ou une clé Mode A dans Fournisseurs pour activer mon cerveau conversationnel complet.",
                )
        }
    }

    private fun buildPersonalizedGreeting(prefs: UserPrefs, projects: List<ProjectSummary>): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val moment = when (hour) {
            in 5..11 -> "Bonjour"
            in 12..17 -> "Bon après-midi"
            in 18..22 -> "Bonsoir"
            else -> "Bonne nuit"
        }
        val activeCount = projects.count { !it.project.isArchived }
        return styleReply(
            prefs.companionPersonality,
            "$moment ! C'est ${prefs.companionName}. Je suis ravi de te retrouver : tu as $activeCount projet(s) actif(s) et je suis prêt à lancer ta musique ou tes applis !",
            "$moment ! ${prefs.companionName} au rapport : $activeCount projet(s) actif(s). On attaque ?",
            "$moment. Je veille paisiblement sur tes $activeCount projet(s). Respire et avance à ton rythme.",
            "$moment ! ${prefs.companionName} initialisé. $activeCount projet(s) en base, modules voix & audio opérationnels.",
        )
    }

    private fun pickFriendlyCheckIn(prefs: UserPrefs, hour: Int): String = when {
        hour in 12..14 -> "C'est le créneau de midi : pense à souffler deux minutes et à boire un verre d'eau !"
        hour >= 22 || hour < 5 -> "Il commence à se faire tard. Prends soin de tes yeux, je peux baisser le thème en mode sombre si tu veux."
        else -> styleReply(
            prefs.companionPersonality,
            "Tout roule ? Je garde un œil sur tes projets pendant que tu travailles.",
            "Petit point dynamique : tu avances bien ! Besoin d'un coup de boost musical ?",
            "Moment calme idéal pour relire une idée sans pression.",
            "Système fluide et silencieux. Prêt si tu veux lancer une app ou une commande vocale.",
        )
    }

    private fun pickFriendlyTip(prefs: UserPrefs, batteryPct: Int): String = when {
        batteryPct in 1..30 -> "Batterie à $batteryPct % : pense au mode économie batterie si tu bouges."
        else -> styleReply(
            prefs.companionPersonality,
            "Astuce d'ami : dis-moi « ouvre Chrome », « note que... » ou « joue de la pluie » quand tu veux !",
            "Tu peux me piloter à la voix avec le micro — je réagis au quart de tour.",
            "Tu peux importer tes morceaux MP3/FLAC dans mon lecteur et mettre un minuteur doux.",
            "Mon auto-diagnostic vérifie Room, Keystore, PrivateLM et la voix en 1 toucher.",
        )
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

    private fun readBatteryPercent(): Int {
        return runCatching {
            val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return 100
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) (level * 100) / scale else 100
        }.getOrDefault(100)
    }

    private fun styleReply(
        personality: CompanionPersonality,
        warm: String,
        coach: String,
        zen: String,
        geek: String,
    ): String = when (personality) {
        CompanionPersonality.WARM_FRIEND -> warm
        CompanionPersonality.COACH -> coach
        CompanionPersonality.ZEN -> zen
        CompanionPersonality.TECH_GEEK -> geek
    }

    fun shutdown() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }
}
