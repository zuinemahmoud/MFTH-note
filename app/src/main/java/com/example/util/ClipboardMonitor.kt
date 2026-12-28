package com.example.util

import android.content.ClipboardManager
import android.content.Context
import com.example.data.model.ClipboardEntryEntity
import com.example.data.repository.CaptureOutcome
import com.example.data.repository.ClipboardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ClipboardCaptureEvent(
    val entry: ClipboardEntryEntity,
    val isDuplicate: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
)

/**
 * Écouteur de presse-papiers conforme aux restrictions Android 10+ et Play Store :
 * zéro permission spéciale, capture automatique dès que l'app est active ou reprend le focus.
 */
class ClipboardMonitor(
    context: Context,
    private val repository: ClipboardRepository,
) {
    private val appContext = context.applicationContext
    private val clipboardManager: ClipboardManager? =
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastObservedHash: String? = null

    @Volatile
    private var lastCheckElapsedMs: Long = 0L

    @Volatile
    private var isRegistered: Boolean = false

    private val _latestEvent = MutableStateFlow<ClipboardCaptureEvent?>(null)
    val latestEvent: StateFlow<ClipboardCaptureEvent?> = _latestEvent.asStateFlow()

    private val _lastSkippedSensitiveAt = MutableStateFlow<Long?>(null)
    val lastSkippedSensitiveAt: StateFlow<Long?> = _lastSkippedSensitiveAt.asStateFlow()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        checkClipboardNow(bypassAutoFlag = false, emitBanner = true)
    }

    fun startListening() {
        val cm = clipboardManager ?: return
        if (!isRegistered) {
            runCatching {
                cm.addPrimaryClipChangedListener(clipListener)
                isRegistered = true
            }.onFailure {
                AppErrorLog.record("ClipboardMonitor", "Échec abonnement presse-papiers", it, ErrorSeverity.WARNING)
            }
        }
    }

    fun stopListening() {
        val cm = clipboardManager ?: return
        if (isRegistered) {
            runCatching {
                cm.removePrimaryClipChangedListener(clipListener)
            }
            isRegistered = false
        }
    }

    fun checkClipboardNow(
        bypassAutoFlag: Boolean = false,
        emitBanner: Boolean = true,
        onResult: ((CaptureOutcome) -> Unit)? = null,
    ) {
        val now = android.os.SystemClock.uptimeMillis()
        if (!bypassAutoFlag && (now - lastCheckElapsedMs) < CHECK_THROTTLE_MS) {
            onResult?.invoke(CaptureOutcome.SkippedEmpty)
            return
        }
        lastCheckElapsedMs = now

        val snapshot = ClipboardHelper.readClipSnapshot(appContext)
        if (snapshot == null) {
            onResult?.invoke(CaptureOutcome.SkippedEmpty)
            return
        }
        if (!bypassAutoFlag && ClipboardHelper.isInternalCopy(snapshot.text)) {
            onResult?.invoke(CaptureOutcome.SkippedEmpty)
            return
        }

        scope.launch {
            runCatching {
                val hash = ClipboardClassifier.sha256Normalized(snapshot.text)
                if (!bypassAutoFlag && hash == lastObservedHash) {
                    onResult?.invoke(CaptureOutcome.SkippedEmpty)
                    return@launch
                }
                lastObservedHash = hash

                val outcome = repository.captureText(
                    rawText = snapshot.text,
                    sourceLabel = snapshot.label,
                    isOsSensitive = snapshot.isOsSensitive,
                    bypassAutoFlag = bypassAutoFlag,
                )
                when (outcome) {
                    is CaptureOutcome.Added -> {
                        if (emitBanner) {
                            _latestEvent.value = ClipboardCaptureEvent(outcome.entry, isDuplicate = false)
                        }
                    }
                    is CaptureOutcome.UpdatedDuplicate -> {
                        if (emitBanner) {
                            _latestEvent.value = ClipboardCaptureEvent(outcome.entry, isDuplicate = true)
                        }
                    }
                    CaptureOutcome.SkippedSensitive -> {
                        _lastSkippedSensitiveAt.value = System.currentTimeMillis()
                    }
                    CaptureOutcome.SkippedDisabled -> {
                        lastObservedHash = null
                    }
                    CaptureOutcome.SkippedEmpty -> Unit
                }
                onResult?.invoke(outcome)
            }.onFailure {
                AppErrorLog.record("ClipboardMonitor", "Erreur traitement capture presse-papiers", it)
                onResult?.invoke(CaptureOutcome.SkippedEmpty)
            }
        }
    }

    fun dismissBanner() {
        _latestEvent.value = null
    }

    fun dismissSensitiveNotice() {
        _lastSkippedSensitiveAt.value = null
    }

    private companion object {
        const val CHECK_THROTTLE_MS = 600L
    }
}
