package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class OverlayFloatingService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: OverlayPanelView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isPanelOpen = false
    private var isPanelFocusable = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var latestClips: List<ClipboardEntryEntity> = emptyList()
    private var latestSites: List<SavedWebsite> = emptyList()
    private var latestFavoriteApps: Set<String> = emptySet()
    private var latestRecentApps: List<String> = emptyList()
    private var installedApps: List<LaunchableAppInfo> = emptyList()
    private var vibrateEnabled: Boolean = true
    private var soundEnabled: Boolean = true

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

        attachBubbleView()
        observeDataStreams()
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
        snapBubbleWithinBounds()
        if (isPanelOpen) {
            closePanel()
            openPanel()
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        closePanel()
        detachBubbleView()
        scope.cancel()
        super.onDestroy()
    }

    private fun observeDataStreams() {
        val app = application as? MfthApplication ?: return
        val container = app.container

        scope.launch {
            installedApps = withContext(Dispatchers.IO) {
                AppWindowHelper.listLaunchableApps(this@OverlayFloatingService)
            }
            panelView?.updateApps(installedApps, latestFavoriteApps, latestRecentApps)
        }

        scope.launch {
            container.clipboardRepository.entries.collect { clips ->
                latestClips = clips.filter { !it.isArchived }.take(40)
                panelView?.updateClips(latestClips)
            }
        }

        scope.launch {
            container.prefs.prefsFlow.collect { prefs ->
                latestSites = prefs.savedWebsites
                latestFavoriteApps = prefs.favoriteAppPackages
                latestRecentApps = prefs.recentAppPackages
                vibrateEnabled = prefs.vibrateOnCopy
                soundEnabled = prefs.soundFeedbackEnabled
                panelView?.updateWebsites(latestSites)
                panelView?.updateApps(installedApps, latestFavoriteApps, latestRecentApps)
            }
        }

        scope.launch {
            MfthAccessibilityService.isServiceBound.collect { bound ->
                panelView?.updateAccessibilityState(
                    isActive = bound,
                    foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
                    windowTitle = MfthAccessibilityService.currentWindowTitle.value,
                )
            }
        }

        scope.launch {
            MfthAccessibilityService.currentForegroundPackage.collect { pkg ->
                panelView?.updateAccessibilityState(
                    isActive = MfthAccessibilityService.isConnected(),
                    foregroundPkg = pkg,
                    windowTitle = MfthAccessibilityService.currentWindowTitle.value,
                )
            }
        }

        scope.launch {
            MfthAccessibilityService.currentWindowTitle.collect { title ->
                panelView?.updateAccessibilityState(
                    isActive = MfthAccessibilityService.isConnected(),
                    foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
                    windowTitle = title,
                )
            }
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

        val sizePx = dp(52)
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
            x = metrics.widthPixels - sizePx - dp(10)
            y = (metrics.heightPixels * 0.42f).toInt()
        }

        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2B3A67"))
                setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
            }
            elevation = dp(8).toFloat()
            contentDescription = "Bulle flottante MFTH : copier-coller, sites et fenêtres"
        }

        val glyph = TextView(this).apply {
            text = "⚡"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        container.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        var downX = 0f
        var downY = 0f
        var startParamX = 0
        var startParamY = 0
        var moved = false

        container.setOnTouchListener { _, event ->
            val p = bubbleParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startParamX = p.x
                    startParamY = p.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        val m = resources.displayMetrics
                        p.x = (startParamX + dx).coerceIn(dp(6), (m.widthPixels - p.width - dp(6)).coerceAtLeast(dp(6)))
                        p.y = (startParamY + dy).coerceIn(dp(36), (m.heightPixels - p.height - dp(48)).coerceAtLeast(dp(36)))
                        runCatching { wm.updateViewLayout(container, p) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        SoundFeedbackHelper.play(this, soundEnabled, SoundFeedbackHelper.SoundKind.TAP)
                        if (isPanelOpen) closePanel() else openPanel()
                    } else {
                        snapBubbleWithinBounds()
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
        p.x = if (p.x + p.width / 2 < mid) dp(8) else (m.widthPixels - p.width - dp(8)).coerceAtLeast(dp(8))
        p.y = p.y.coerceIn(dp(36), (m.heightPixels - p.height - dp(48)).coerceAtLeast(dp(36)))
        runCatching { wm.updateViewLayout(bv, p) }
    }

    private fun detachBubbleView() {
        val wm = windowManager
        val bv = bubbleView
        if (wm != null && bv != null) {
            runCatching { wm.removeView(bv) }
        }
        bubbleView = null
        bubbleParams = null
    }

    private fun openPanel() {
        val wm = windowManager ?: return
        if (isPanelOpen) return
        val m = resources.displayMetrics
        val panelWidth = minOf(m.widthPixels - dp(24), dp(356)).coerceAtLeast(dp(260))
        val panelMaxHeight = (m.heightPixels * 0.76f).toInt().coerceAtLeast(dp(320))
        val container = (application as MfthApplication).container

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
                scope.launch(Dispatchers.IO) {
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
                // Bascule brièvement en mode focusable sur Android 10+ si besoin, puis lit le presse-papiers
                setPanelFocusable(true)
                panelView?.postDelayed({
                    val snap = ClipboardHelper.readClipSnapshot(this)
                    if (snap != null && snap.text.isNotBlank()) {
                        onRead(snap.text)
                        scope.launch(Dispatchers.IO) {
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
                }, 80L)
            },
            onOpenWebsite = { site ->
                val ok = AppWindowHelper.openUrlInBrowser(this, site.url)
                if (ok) {
                    scope.launch(Dispatchers.IO) {
                        container.prefs.upsertWebsite(rawUrl = site.url, customTitle = site.title, incrementVisit = true)
                    }
                    closePanel()
                } else {
                    Toast.makeText(this, "Impossible d'ouvrir ce lien.", Toast.LENGTH_SHORT).show()
                }
            },
            onAddWebsite = { rawUrl, fav ->
                scope.launch(Dispatchers.IO) {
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
                scope.launch(Dispatchers.IO) { container.prefs.toggleWebsiteFavorite(siteId) }
            },
            onRemoveWebsite = { siteId ->
                scope.launch(Dispatchers.IO) { container.prefs.removeWebsite(siteId) }
            },
            onLaunchApp = { pkg ->
                val ok = AppWindowHelper.bringAppToForeground(this, pkg)
                if (ok) {
                    scope.launch(Dispatchers.IO) { container.prefs.recordLaunchedApp(pkg) }
                    closePanel()
                } else {
                    Toast.makeText(this, "Fenêtre indisponible.", Toast.LENGTH_SHORT).show()
                }
            },
            onToggleAppFavorite = { pkg ->
                scope.launch(Dispatchers.IO) { container.prefs.toggleFavoriteApp(pkg) }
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
            onInjectText = { text ->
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
                        val injected = withContext(Dispatchers.Main) {
                            MfthAccessibilityService.injectTextIntoFocusedInput(text)
                        }
                        withContext(Dispatchers.Main) {
                            if (injected) {
                                SoundFeedbackHelper.play(this@OverlayFloatingService, soundEnabled, SoundFeedbackHelper.SoundKind.SUCCESS)
                                Toast.makeText(this@OverlayFloatingService, "✓ Injecté dans la case !", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@OverlayFloatingService, "Copié dans le presse-papiers (case non ciblée, collez directement).", Toast.LENGTH_SHORT).show()
                            }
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

        val view = OverlayPanelView(this, panelMaxHeight, callbacks)
        view.updateClips(latestClips)
        view.updateWebsites(latestSites)
        view.updateApps(installedApps, latestFavoriteApps, latestRecentApps)
        view.updateAccessibilityState(
            isActive = MfthAccessibilityService.isConnected(),
            foregroundPkg = MfthAccessibilityService.currentForegroundPackage.value,
            windowTitle = MfthAccessibilityService.currentWindowTitle.value,
        )

        val params = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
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
        val wm = windowManager
        val pv = panelView
        if (wm != null && pv != null) {
            runCatching { wm.removeView(pv) }
        }
        panelView = null
        panelParams = null
        isPanelOpen = false
        isPanelFocusable = false
    }

    private fun stopSelfAndDisablePref() {
        val app = application as? MfthApplication
        if (app != null) {
            CoroutineScope(Dispatchers.IO).launch {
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

    private fun overlayType(): Int = overlayWindowType()

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val CHANNEL_ID = "mfth_overlay_channel"
        private const val NOTIF_ID = 4401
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
                start(context)
            } else if (!enabled && _isRunning.value) {
                stop(context)
            }
        }
    }
}
