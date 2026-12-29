package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.MfthApplication
import com.example.R
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.SavedWebsite
import com.example.util.AppErrorLog
import com.example.util.AppWindowHelper
import com.example.util.ClipboardHelper
import com.example.util.ErrorSeverity
import com.example.util.LaunchableAppInfo
import com.example.util.SoundFeedbackHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class OverlayFloatingService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: FrameLayout? = null
    private var bubbleVisualView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: OverlayPanelView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isPanelOpen = false
    private var isPanelFocusable = false
    private var isBubbleAutoHidden = false
    private var isBubbleDocked = false
    private var isDockedLeft = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var prefsLightWatcherJob: Job? = null
    private var hiddenAppsWatcherJob: Job? = null
    private var dockTimerJob: Job? = null
    private var panelObserversJob: Job? = null
    private var appsLoadJob: Job? = null
    private var pendingClipboardReadRunnable: Runnable? = null

    private var latestClips: List<ClipboardEntryEntity> = emptyList()
    private var latestSites: List<SavedWebsite> = emptyList()
    private var latestFavoriteApps: Set<String> = emptySet()
    private var latestRecentApps: List<String> = emptyList()
    private var latestHiddenBubbleApps: Set<String> = emptySet()
    private var injectAppendMode: Boolean = false
    private var bubbleSizeDp: Int = 50
    private var bubbleOpacity: Float = 0.95f
    private var bubbleEdgeDockEnabled: Boolean = true
    private var installedApps: List<LaunchableAppInfo> = emptyList()
    private var vibrateEnabled: Boolean = true
    private var soundEnabled: Boolean = true
    private var isLoadingApps = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        createNotificationChannel()
        startForegroundSafely()

        if (!AppWindowHelper.hasOverlayPermission(this)) {
            AppErrorLog.record(
                "OverlayService",
                "Permission de superposition manquante, arrêt propre de la bulle.",
                severity = ErrorSeverity.WARNING,
            )
            stopSelfAndDisablePref()
            return
        }

        // Mode ultra-léger au repos : aucune observation de base de données ni chargement d'apps
        // tant que le panneau n'est pas ouvert. Seule la liste d'exclusions active un micro-écouteur.
        attachBubbleView()
        startLightBubblePrefsWatcher()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfAndDisablePref()
                return START_NOT_STICKY
            }
            ACTION_OPEN_PANEL -> {
                if (bubbleView == null && AppWindowHelper.hasOverlayPermission(this)) {
                    attachBubbleView()
                }
                if (!isPanelOpen) openPanel()
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyBubbleTheme()
        snapBubbleWithinBounds()
        // Met simplement à jour les dimensions et le thème du panneau sans perdre le texte en cours
        val wm = windowManager ?: return
        val pv = panelView ?: return
        val pp = panelParams ?: return
        if (isPanelOpen) {
            pv.applySystemTheme(isSystemDarkMode())
            val m = resources.displayMetrics
            pp.width = minOf(m.widthPixels - dp(24), dp(356)).coerceAtLeast(dp(260))
            val newMaxH = (m.heightPixels * 0.76f).toInt().coerceAtLeast(dp(300))
            pv.updateMaxHeight(newMaxH)
            runCatching { wm.updateViewLayout(pv, pp) }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            AppWindowHelper.clearIconCache()
            if (!isPanelOpen) {
                latestClips = emptyList()
                latestSites = emptyList()
                installedApps = emptyList()
                AppWindowHelper.clearMemoryCaches()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AppWindowHelper.clearMemoryCaches()
        if (!isPanelOpen) {
            latestClips = emptyList()
            latestSites = emptyList()
            installedApps = emptyList()
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        dockTimerJob?.cancel()
        dockTimerJob = null
        hiddenAppsWatcherJob?.cancel()
        hiddenAppsWatcherJob = null
        prefsLightWatcherJob?.cancel()
        prefsLightWatcherJob = null
        closePanel()
        detachBubbleView()
        scope.cancel()
        super.onDestroy()
    }

    private fun isSystemDarkMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private data class BubbleLightPrefs(
        val hiddenApps: Set<String>,
        val appendMode: Boolean,
        val vibrate: Boolean,
        val sound: Boolean,
        val sizeDp: Int,
        val opacity: Float,
        val edgeDock: Boolean,
    )

    /**
     * Surveille uniquement les réglages minuscules de la bulle (apps exclues, mode d'injection,
     * taille/opacité/ancrage et retour tactile/sonore). Ne lit jamais la base Room panneau fermé.
     */
    private fun startLightBubblePrefsWatcher() {
        val app = application as? MfthApplication ?: return
        prefsLightWatcherJob?.cancel()
        prefsLightWatcherJob = scope.launch {
            app.container.prefs.prefsFlow
                .map { prefs ->
                    BubbleLightPrefs(
                        hiddenApps = prefs.hiddenBubbleAppPackages,
                        appendMode = prefs.bubbleInjectAppendMode,
                        vibrate = prefs.vibrateOnCopy,
                        sound = prefs.soundFeedbackEnabled,
                        sizeDp = prefs.bubbleSizeDp,
                        opacity = prefs.bubbleOpacity,
                        edgeDock = prefs.bubbleEdgeDockEnabled,
                    )
                }
                .distinctUntilChanged()
                .collect { light ->
                    latestHiddenBubbleApps = light.hiddenApps
                    injectAppendMode = light.appendMode
                    vibrateEnabled = light.vibrate
                    soundEnabled = light.sound
                    val sizeChanged = bubbleSizeDp != light.sizeDp
                    bubbleSizeDp = light.sizeDp
                    bubbleOpacity = light.opacity
                    bubbleEdgeDockEnabled = light.edgeDock
                    syncHiddenAppsWatcher(light.hiddenApps)
                    panelView?.updateInjectAppendMode(light.appendMode)
                    if (sizeChanged) {
                        applyBubbleSize()
                    }
                    if (!bubbleEdgeDockEnabled) {
                        cancelDockAndRestore()
                    } else if (!isPanelOpen) {
                        applyBubbleVisualRestState()
                        scheduleEdgeDock()
                    } else {
                        cancelDockAndRestore()
                    }
                }
        }
    }

    private fun applyBubbleSize() {
        val wm = windowManager ?: return
        val bv = bubbleView ?: return
        val p = bubbleParams ?: return
        val newSizePx = dp(bubbleSizeDp)
        if (p.width == newSizePx && p.height == newSizePx) return
        p.width = newSizePx
        p.height = newSizePx
        val m = resources.displayMetrics
        p.x = if (isDockedLeft) dp(4) else (m.widthPixels - newSizePx - dp(4)).coerceAtLeast(dp(4))
        p.y = p.y.coerceIn(dp(36), (m.heightPixels - newSizePx - dp(48)).coerceAtLeast(dp(36)))
        runCatching { wm.updateViewLayout(bv, p) }
    }

    private fun applyBubbleTheme() {
        val vis = bubbleVisualView ?: return
        val dark = isSystemDarkMode()
        vis.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (dark) Color.parseColor("#3B4F8A") else Color.parseColor("#2B3A67"))
            setStroke(dp(2), if (dark) Color.parseColor("#CCCBD5E1") else Color.parseColor("#E6FFFFFF"))
        }
    }

    private fun applyBubbleVisualRestState() {
        val vis = bubbleVisualView ?: return
        if (isBubbleDocked && bubbleEdgeDockEnabled && !isPanelOpen) {
            val shiftPx = vis.width.takeIf { it > 0 }?.let { it * 0.36f } ?: (dp(bubbleSizeDp) * 0.36f)
            val targetTx = if (isDockedLeft) -shiftPx else shiftPx
            vis.animate()
                .translationX(targetTx)
                .alpha((bubbleOpacity * 0.62f).coerceAtLeast(0.30f))
                .setDuration(200L)
                .start()
        } else {
            vis.animate()
                .translationX(0f)
                .alpha(bubbleOpacity)
                .setDuration(140L)
                .start()
        }
    }

    private fun scheduleEdgeDock() {
        dockTimerJob?.cancel()
        if (!bubbleEdgeDockEnabled || isPanelOpen || isBubbleAutoHidden) return
        dockTimerJob = scope.launch {
            delay(EDGE_DOCK_DELAY_MS)
            if (bubbleEdgeDockEnabled && !isPanelOpen && !isBubbleAutoHidden) {
                isBubbleDocked = true
                applyBubbleVisualRestState()
            }
        }
    }

    private fun cancelDockAndRestore() {
        dockTimerJob?.cancel()
        dockTimerJob = null
        isBubbleDocked = false
        applyBubbleVisualRestState()
    }

    private fun syncHiddenAppsWatcher(hiddenApps: Set<String>) {
        if (hiddenApps.isEmpty()) {
            hiddenAppsWatcherJob?.cancel()
            hiddenAppsWatcherJob = null
            applyBubbleHiddenState(shouldHide = false)
            return
        }
        // Vérification immédiate sur le package déjà connu
        applyBubbleHiddenState(shouldHide = MfthAccessibilityService.currentForegroundPackage.value in hiddenApps)
        if (hiddenAppsWatcherJob?.isActive == true) return
        hiddenAppsWatcherJob = scope.launch {
            MfthAccessibilityService.currentForegroundPackage.collect { pkg ->
                val shouldHide = pkg != null && pkg in latestHiddenBubbleApps
                applyBubbleHiddenState(shouldHide)
            }
        }
    }

    private fun applyBubbleHiddenState(shouldHide: Boolean) {
        if (isBubbleAutoHidden == shouldHide) return
        isBubbleAutoHidden = shouldHide
        if (shouldHide) {
            dockTimerJob?.cancel()
            if (isPanelOpen) closePanel()
        } else if (bubbleEdgeDockEnabled && !isPanelOpen) {
            scheduleEdgeDock()
        }
        runCatching {
            bubbleView?.visibility = if (shouldHide) View.GONE else View.VISIBLE
        }
    }

    private fun mergeRecentPackages(liveRecents: List<String>, launchedRecents: List<String>): List<String> {
        if (liveRecents.isEmpty()) return launchedRecents
        return buildList {
            liveRecents.forEach { if (it.isNotBlank() && it != packageName && it !in this) add(it) }
            launchedRecents.forEach { if (it.isNotBlank() && it != packageName && it !in this) add(it) }
        }.take(12)
    }

    private fun startPanelObservers() {
        stopPanelObservers()
        val app = application as? MfthApplication ?: return
        val container = app.container

        panelObserversJob = scope.launch {
            launch {
                container.clipboardRepository.entries
                    .map { clips -> clips.filter { !it.isArchived }.take(35) }
                    .distinctUntilChanged()
                    .collect { clips ->
                        latestClips = clips
                        panelView?.updateClips(latestClips)
                    }
            }

            launch {
                container.prefs.prefsFlow.collect { prefs ->
                    latestSites = prefs.savedWebsites
                    latestFavoriteApps = prefs.favoriteAppPackages
                    latestRecentApps = prefs.recentAppPackages
                    latestHiddenBubbleApps = prefs.hiddenBubbleAppPackages
                    injectAppendMode = prefs.bubbleInjectAppendMode
                    vibrateEnabled = prefs.vibrateOnCopy
                    soundEnabled = prefs.soundFeedbackEnabled
                    panelView?.updateWebsites(latestSites)
                    panelView?.updateInjectAppendMode(injectAppendMode)
                    if (installedApps.isNotEmpty()) {
                        panelView?.updateApps(
                            apps = installedApps,
                            favorites = latestFavoriteApps,
                            recents = mergeRecentPackages(MfthAccessibilityService.recentForegroundPackages.value, latestRecentApps),
                            hiddenApps = latestHiddenBubbleApps,
                        )
                    }
                }
            }

            launch {
                MfthAccessibilityService.isServiceBound.collect { bound ->
                    panelView?.updateAccessibilityState(
                        isActive = bound,
                        foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
                        windowTitle = MfthAccessibilityService.currentWindowTitle.value,
                        previousPkg = MfthAccessibilityService.previousForegroundPackage.value,
                    )
                }
            }

            launch {
                MfthAccessibilityService.currentForegroundPackage.collect { pkg ->
                    panelView?.updateAccessibilityState(
                        isActive = MfthAccessibilityService.isConnected(),
                        foregroundPkg = pkg,
                        windowTitle = MfthAccessibilityService.currentWindowTitle.value,
                        previousPkg = MfthAccessibilityService.previousForegroundPackage.value,
                    )
                }
            }

            launch {
                MfthAccessibilityService.currentWindowTitle.collect { title ->
                    panelView?.updateAccessibilityState(
                        isActive = MfthAccessibilityService.isConnected(),
                        foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
                        windowTitle = title,
                        previousPkg = MfthAccessibilityService.previousForegroundPackage.value,
                    )
                }
            }

            launch {
                MfthAccessibilityService.recentForegroundPackages.collect { liveRecents ->
                    if (installedApps.isNotEmpty()) {
                        panelView?.updateApps(
                            apps = installedApps,
                            favorites = latestFavoriteApps,
                            recents = mergeRecentPackages(liveRecents, latestRecentApps),
                            hiddenApps = latestHiddenBubbleApps,
                        )
                    }
                }
            }
        }
    }

    private fun stopPanelObservers() {
        panelObserversJob?.cancel()
        panelObserversJob = null
        appsLoadJob?.cancel()
        appsLoadJob = null
        isLoadingApps = false
    }

    private fun ensureAppsLoaded(forceRefresh: Boolean = false) {
        if (isLoadingApps) return
        if (!forceRefresh && installedApps.isNotEmpty()) {
            panelView?.updateApps(
                apps = installedApps,
                favorites = latestFavoriteApps,
                recents = mergeRecentPackages(MfthAccessibilityService.recentForegroundPackages.value, latestRecentApps),
                hiddenApps = latestHiddenBubbleApps,
            )
            return
        }
        isLoadingApps = true
        appsLoadJob?.cancel()
        appsLoadJob = scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                AppWindowHelper.listLaunchableApps(this@OverlayFloatingService, forceRefresh = forceRefresh)
            }
            installedApps = loaded
            isLoadingApps = false
            panelView?.updateApps(
                apps = installedApps,
                favorites = latestFavoriteApps,
                recents = mergeRecentPackages(MfthAccessibilityService.recentForegroundPackages.value, latestRecentApps),
                hiddenApps = latestHiddenBubbleApps,
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, OverlayFloatingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.overlay_notif_open), openAppIntent)
            .addAction(0, getString(R.string.overlay_notif_stop), stopIntent)
            .build()
    }

    private fun startForegroundSafely() {
        val notif = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIF_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIF_ID, notif)
            }
        }.onFailure {
            AppErrorLog.record("OverlayService", "Démarrage premier plan impossible", it)
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleView() {
        val wm = windowManager ?: return
        if (bubbleView != null) return

        val sizePx = dp(bubbleSizeDp)
        val metrics = resources.displayMetrics
        val overlayType = overlayWindowType()

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - sizePx - dp(4)).coerceAtLeast(dp(4))
            y = (metrics.heightPixels * 0.42f).toInt()
        }
        isDockedLeft = false

        val container = FrameLayout(this).apply {
            contentDescription = "Bulle flottante MFTH : copier-coller, sites et fenêtres"
            visibility = if (isBubbleAutoHidden) View.GONE else View.VISIBLE
            clipChildren = false
            clipToPadding = false
        }

        val visual = FrameLayout(this).apply {
            elevation = dp(3).toFloat()
            alpha = bubbleOpacity
        }
        val glyph = TextView(this).apply {
            text = "⚡"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        visual.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        container.addView(
            visual,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        bubbleVisualView = visual
        applyBubbleTheme()

        var downX = 0f
        var downY = 0f
        var startParamX = 0
        var startParamY = 0
        var moved = false
        var lastLayoutUpdateMs = 0L
        val dragSlop = dp(6)

        container.setOnTouchListener { _, event ->
            val p = bubbleParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    cancelDockAndRestore()
                    downX = event.rawX
                    downY = event.rawY
                    startParamX = p.x
                    startParamY = p.y
                    moved = false
                    lastLayoutUpdateMs = 0L
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (!moved && (abs(dx) > dragSlop || abs(dy) > dragSlop)) {
                        moved = true
                    }
                    if (moved) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastLayoutUpdateMs >= DRAG_UPDATE_INTERVAL_MS) {
                            val m = resources.displayMetrics
                            val nextX = (startParamX + dx).coerceIn(dp(4), (m.widthPixels - p.width - dp(4)).coerceAtLeast(dp(4)))
                            val nextY = (startParamY + dy).coerceIn(dp(36), (m.heightPixels - p.height - dp(48)).coerceAtLeast(dp(36)))
                            if (nextX != p.x || nextY != p.y) {
                                p.x = nextX
                                p.y = nextY
                                lastLayoutUpdateMs = now
                                runCatching { wm.updateViewLayout(container, p) }
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        SoundFeedbackHelper.play(this, soundEnabled, SoundFeedbackHelper.SoundKind.TAP)
                        if (isPanelOpen) closePanel() else openPanel()
                    } else if (moved) {
                        snapBubbleWithinBounds()
                        scheduleEdgeDock()
                    } else {
                        scheduleEdgeDock()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, params)
            bubbleView = container
            bubbleParams = params
            scheduleEdgeDock()
        }.onFailure {
            AppErrorLog.record("OverlayService", "Impossible d'afficher la bulle flottante", it)
            stopSelfAndDisablePref()
        }
    }

    private fun snapBubbleWithinBounds() {
        val wm = windowManager ?: return
        val bv = bubbleView ?: return
        val p = bubbleParams ?: return
        val m = resources.displayMetrics
        val mid = m.widthPixels / 2
        isDockedLeft = (p.x + p.width / 2) < mid
        val targetX = if (isDockedLeft) dp(4) else (m.widthPixels - p.width - dp(4)).coerceAtLeast(dp(4))
        val targetY = p.y.coerceIn(dp(36), (m.heightPixels - p.height - dp(48)).coerceAtLeast(dp(36)))
        if (targetX != p.x || targetY != p.y) {
            p.x = targetX
            p.y = targetY
            runCatching { wm.updateViewLayout(bv, p) }
        }
    }

    private fun detachBubbleView() {
        val wm = windowManager
        val bv = bubbleView
        if (wm != null && bv != null) {
            runCatching { wm.removeView(bv) }
        }
        bubbleView = null
        bubbleVisualView = null
        bubbleParams = null
    }

    private fun openPanel() {
        val wm = windowManager ?: return
        if (isPanelOpen) return
        cancelDockAndRestore()
        val app = application as? MfthApplication ?: return
        val container = app.container
        val m = resources.displayMetrics
        val panelWidth = minOf(m.widthPixels - dp(24), dp(356)).coerceAtLeast(dp(260))
        val panelMaxHeight = (m.heightPixels * 0.76f).toInt().coerceAtLeast(dp(300))

        val callbacks = OverlayPanelCallbacks(
            onCopyText = { text, closeAfter ->
                ClipboardHelper.copyText(
                    context = this,
                    label = "Bulle MFTH",
                    text = text,
                    vibrate = vibrateEnabled,
                    playSound = soundEnabled,
                )
                Toast.makeText(this, "Copié ! Prêt à coller dans la case.", Toast.LENGTH_SHORT).show()
                if (closeAfter) closePanel()
            },
            onSaveClip = { text ->
                app.container.appScope.launch {
                    container.clipboardRepository.captureText(
                        rawText = text,
                        sourceLabel = "Bulle MFTH",
                        bypassAutoFlag = true,
                    )
                    withContext(Dispatchers.Main) {
                        SoundFeedbackHelper.play(this@OverlayFloatingService, soundEnabled, SoundFeedbackHelper.SoundKind.SUCCESS)
                        Toast.makeText(this@OverlayFloatingService, "Extrait enregistré dans MFTH.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSendToMfth = { text ->
                closePanel()
                val sendIntent = Intent(this, MainActivity::class.java).apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                runCatching { startActivity(sendIntent) }
            },
            onReadSystemClipboard = { onRead ->
                val pv = panelView ?: return@OverlayPanelCallbacks
                pendingClipboardReadRunnable?.let { pv.removeCallbacks(it) }
                setPanelFocusable(true)
                val task = Runnable {
                    pendingClipboardReadRunnable = null
                    if (!isPanelOpen) return@Runnable
                    val snap = ClipboardHelper.readClipSnapshot(this)
                    setPanelFocusable(false)
                    if (snap != null && snap.text.isNotBlank()) {
                        onRead(snap.text)
                        app.container.appScope.launch {
                            container.clipboardRepository.captureText(
                                rawText = snap.text,
                                sourceLabel = snap.label,
                                isOsSensitive = snap.isOsSensitive,
                                bypassAutoFlag = true,
                            )
                        }
                    } else {
                        Toast.makeText(
                            this,
                            "Presse-papiers vide ou inaccessible hors focus.",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                pendingClipboardReadRunnable = task
                pv.postDelayed(task, 80L)
            },
            onOpenWebsite = { site ->
                val ok = AppWindowHelper.openUrlInBrowser(this, site.url)
                if (ok) {
                    app.container.appScope.launch {
                        container.prefs.upsertWebsite(rawUrl = site.url, customTitle = site.title, incrementVisit = true)
                    }
                    closePanel()
                } else {
                    Toast.makeText(this, "Impossible d'ouvrir ce lien.", Toast.LENGTH_SHORT).show()
                }
            },
            onAddWebsite = { rawUrl, fav ->
                app.container.appScope.launch {
                    val saved = container.prefs.upsertWebsite(rawUrl = rawUrl, favorite = fav, incrementVisit = false)
                    withContext(Dispatchers.Main) {
                        if (saved != null) {
                            Toast.makeText(this@OverlayFloatingService, "Site enregistré : ${saved.title}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@OverlayFloatingService, "Adresse web invalide (ex. https://exemple.com).", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onToggleWebsiteFavorite = { siteId ->
                app.container.appScope.launch { container.prefs.toggleWebsiteFavorite(siteId) }
            },
            onRemoveWebsite = { siteId ->
                app.container.appScope.launch { container.prefs.removeWebsite(siteId) }
            },
            onLaunchApp = { pkg ->
                val ok = AppWindowHelper.bringAppToForeground(this, pkg)
                if (ok) {
                    app.container.appScope.launch { container.prefs.recordLaunchedApp(pkg) }
                    closePanel()
                } else {
                    Toast.makeText(this, "Fenêtre indisponible.", Toast.LENGTH_SHORT).show()
                }
            },
            onSwitchPreviousWindow = {
                val prev = MfthAccessibilityService.previousForegroundPackage.value
                    ?: mergeRecentPackages(MfthAccessibilityService.recentForegroundPackages.value, latestRecentApps)
                        .firstOrNull { it != MfthAccessibilityService.currentForegroundPackage.value }
                if (!prev.isNullOrBlank() && AppWindowHelper.bringAppToForeground(this, prev)) {
                    app.container.appScope.launch { container.prefs.recordLaunchedApp(prev) }
                    closePanel()
                } else if (MfthAccessibilityService.isConnected()) {
                    closePanel()
                    MfthAccessibilityService.performRecents()
                } else {
                    Toast.makeText(this, "Aucune fenêtre précédente mémorisée.", Toast.LENGTH_SHORT).show()
                }
            },
            onToggleAppFavorite = { pkg ->
                app.container.appScope.launch { container.prefs.toggleFavoriteApp(pkg) }
            },
            onToggleHiddenBubbleApp = { pkg ->
                app.container.appScope.launch {
                    val willHide = pkg !in latestHiddenBubbleApps
                    container.prefs.toggleHiddenBubbleApp(pkg)
                    withContext(Dispatchers.Main) {
                        val msg = if (willHide) {
                            "Bulle masquée dans cette application."
                        } else {
                            "Bulle réactivée dans cette application."
                        }
                        Toast.makeText(this@OverlayFloatingService, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onToggleInjectMode = { append ->
                injectAppendMode = append
                app.container.appScope.launch {
                    container.prefs.setBubbleInjectAppendMode(append)
                }
            },
            onRequestAppsLoad = {
                ensureAppsLoaded(forceRefresh = false)
            },
            onLoadAppIcon = { pkg, onLoaded ->
                val cached = AppWindowHelper.getCachedAppIcon(pkg)
                if (cached != null) {
                    onLoaded(cached)
                } else {
                    scope.launch {
                        val bmp: Bitmap? = withContext(Dispatchers.IO) {
                            AppWindowHelper.loadSmallAppIcon(this@OverlayFloatingService, pkg)
                        }
                        if (bmp != null && isPanelOpen) {
                            onLoaded(bmp)
                        }
                    }
                }
            },
            onRequestKeyboardFocus = { focusable ->
                setPanelFocusable(focusable)
            },
            onOpenMfthHome = {
                closePanel()
                AppWindowHelper.bringAppToForeground(this, packageName)
            },
            onCollapse = { closePanel() },
            onStopService = { stopSelfAndDisablePref() },
            onInjectText = { text, append ->
                ClipboardHelper.copyText(
                    context = this,
                    label = "Bulle MFTH",
                    text = text,
                    vibrate = vibrateEnabled,
                    playSound = false,
                )
                if (!MfthAccessibilityService.isConnected()) {
                    Toast.makeText(
                        this,
                        "Copié. Activez le service d'accessibilité pour injecter directement dans la case.",
                        Toast.LENGTH_LONG,
                    ).show()
                    closePanel()
                    AppWindowHelper.openAccessibilitySettings(this)
                } else {
                    closePanel()
                    scope.launch {
                        delay(180L)
                        val injected = withContext(Dispatchers.Default) {
                            MfthAccessibilityService.injectTextIntoFocusedInput(text, append = append)
                        }
                        if (injected) {
                            SoundFeedbackHelper.play(this@OverlayFloatingService, soundEnabled, SoundFeedbackHelper.SoundKind.SUCCESS)
                            val okMsg = if (append) "✓ Ajouté dans la case !" else "✓ Remplacé dans la case !"
                            Toast.makeText(this@OverlayFloatingService, okMsg, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@OverlayFloatingService, "Copié dans le presse-papiers (case non ciblée, collez directement).", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onTriggerRecents = {
                closePanel()
                if (MfthAccessibilityService.isConnected()) {
                    MfthAccessibilityService.performRecents()
                } else {
                    Toast.makeText(this, "Activez le service d'accessibilité pour l'aperçu des fenêtres.", Toast.LENGTH_SHORT).show()
                    AppWindowHelper.openAccessibilitySettings(this)
                }
            },
            onTriggerBack = {
                closePanel()
                if (MfthAccessibilityService.isConnected()) {
                    MfthAccessibilityService.performBack()
                } else {
                    AppWindowHelper.openAccessibilitySettings(this)
                }
            },
            onTriggerHome = {
                closePanel()
                if (MfthAccessibilityService.isConnected()) {
                    MfthAccessibilityService.performHome()
                } else {
                    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { startActivity(homeIntent) }
                }
            },
            onOpenAccessibilitySettings = {
                closePanel()
                AppWindowHelper.openAccessibilitySettings(this)
            },
        )

        val view = OverlayPanelView(this, panelMaxHeight, isSystemDarkMode(), callbacks)
        view.updateInjectAppendMode(injectAppendMode)
        view.updateClips(latestClips)
        view.updateWebsites(latestSites)
        view.updateAccessibilityState(
            isActive = MfthAccessibilityService.isConnected(),
            foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
            windowTitle = MfthAccessibilityService.currentWindowTitle.value,
            previousPkg = MfthAccessibilityService.previousForegroundPackage.value,
        )

        val params = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        runCatching {
            wm.addView(view, params)
            panelView = view
            panelParams = params
            isPanelOpen = true
            isPanelFocusable = false
            startPanelObservers()
        }.onFailure {
            AppErrorLog.record("OverlayService", "Erreur affichage panneau flottant", it)
        }
    }

    private fun setPanelFocusable(focusable: Boolean) {
        val wm = windowManager ?: return
        val pv = panelView ?: return
        val pp = panelParams ?: return
        if (isPanelFocusable == focusable) return
        pp.flags = if (focusable) {
            pp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            pp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        isPanelFocusable = focusable
        runCatching { wm.updateViewLayout(pv, pp) }
    }

    private fun closePanel() {
        stopPanelObservers()
        val wm = windowManager
        val pv = panelView
        if (pv != null) {
            pendingClipboardReadRunnable?.let { pv.removeCallbacks(it) }
            pendingClipboardReadRunnable = null
            pv.clearTransientState()
        }
        if (wm != null && pv != null) {
            runCatching { wm.removeView(pv) }
        }
        panelView = null
        panelParams = null
        isPanelOpen = false
        isPanelFocusable = false
        scheduleEdgeDock()
    }

    private fun stopSelfAndDisablePref() {
        val app = application as? MfthApplication
        if (app != null) {
            app.container.appScope.launch {
                app.container.prefs.setSystemOverlayEnabled(false)
            }
        }
        stopSelf()
    }

    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val CHANNEL_ID = "mfth_overlay_channel"
        private const val NOTIF_ID = 4401
        private const val DRAG_UPDATE_INTERVAL_MS = 16L
        private const val EDGE_DOCK_DELAY_MS = 2500L
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        const val ACTION_OPEN_PANEL = "com.example.overlay.ACTION_OPEN_PANEL"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context, openPanelImmediately: Boolean = false): Boolean {
            if (!AppWindowHelper.hasOverlayPermission(context)) return false
            return runCatching {
                val intent = Intent(context, OverlayFloatingService::class.java).apply {
                    if (openPanelImmediately) action = ACTION_OPEN_PANEL
                }
                ContextCompat.startForegroundService(context, intent)
                true
            }.onFailure {
                AppErrorLog.record("OverlayService", "Démarrage service bulle impossible", it, ErrorSeverity.WARNING)
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, OverlayFloatingService::class.java))
            }
        }

        suspend fun syncWithPrefs(context: Context) {
            val app = context.applicationContext as? MfthApplication ?: return
            val enabled = app.container.prefs.prefsFlow.first().systemOverlayEnabled
            if (enabled && AppWindowHelper.hasOverlayPermission(context)) {
                if (!_isRunning.value) {
                    start(context)
                }
            } else if (!enabled && _isRunning.value) {
                stop(context)
            }
        }
    }
}
