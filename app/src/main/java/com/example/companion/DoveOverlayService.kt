package com.example.companion

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Bulle flottante système (SYSTEM_ALERT_WINDOW) de Dove :
 * - Reste visible par-dessus les autres applications tant que l'utilisateur l'active
 * - Déplaçable au doigt avec aimantage automatique au bord de l'écran
 * - Un appui ouvre instantanément le pop-up vocal Dove en mode écoute
 * - Un appui long masque proprement la bulle
 */
class DoveOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        }

        fun buildOverlaySettingsIntent(context: Context): Intent {
            return Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        fun start(context: Context): Boolean {
            if (!canDrawOverlays(context)) return false
            val intent = Intent(context.applicationContext, DoveOverlayService::class.java)
            return runCatching {
                context.applicationContext.startService(intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, DoveOverlayService::class.java)
                )
            }
            _isRunning.value = false
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        attachBubble()
        _isRunning.value = bubbleView != null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (bubbleView == null) {
            attachBubble()
            _isRunning.value = bubbleView != null
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubble() {
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        val sizePx = (56f * density).toInt()
        val padPx = (14f * density).toInt()
        val edgeMarginPx = (10f * density).toInt()
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop

        val container = FrameLayout(this).apply {
            contentDescription = "Dove"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4F46E5"))
                setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.argb(110, 255, 255, 255))
            }
            elevation = 10f * density
            val icon = ImageView(this@DoveOverlayService).apply {
                setImageResource(R.drawable.ic_dove_overlay_mic)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(padPx, padPx, padPx, padPx)
            }
            addView(
                icon,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - sizePx - edgeMarginPx).coerceAtLeast(0)
            y = (resources.displayMetrics.heightPixels * 0.58f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var moved = false
        var longPressHandled = false
        val longPressRunnable = Runnable {
            if (!moved) {
                longPressHandled = true
                Toast.makeText(
                    this,
                    "Bulle Dove masquée (réactive-la dans les réglages de Dove).",
                    Toast.LENGTH_SHORT,
                ).show()
                stopSelf()
            }
        }

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    moved = false
                    longPressHandled = false
                    container.postDelayed(longPressRunnable, 650L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchStartX
                    val dy = event.rawY - touchStartY
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        moved = true
                        container.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
                        val maxX = (resources.displayMetrics.widthPixels - sizePx).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - sizePx).coerceAtLeast(0)
                        params.x = (initialX + dx.toInt()).coerceIn(0, maxX)
                        params.y = (initialY + dy.toInt()).coerceIn(0, maxY)
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    container.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressHandled && event.actionMasked == MotionEvent.ACTION_UP) {
                        launchDoveVoice()
                    } else if (moved) {
                        val screenW = resources.displayMetrics.widthPixels
                        val mid = screenW / 2
                        params.x = if (params.x + sizePx / 2 < mid) {
                            edgeMarginPx
                        } else {
                            (screenW - sizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                        }
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, params)
            bubbleView = container
            layoutParams = params
        }.onFailure {
            bubbleView = null
            stopSelf()
        }
    }

    private fun launchDoveVoice() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_START_DOVE_VOICE
            putExtra(MainActivity.EXTRA_START_DOVE_VOICE, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        runCatching { startActivity(intent) }
    }

    override fun onDestroy() {
        super.onDestroy()
        bubbleView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        bubbleView = null
        layoutParams = null
        _isRunning.value = false
    }
}
