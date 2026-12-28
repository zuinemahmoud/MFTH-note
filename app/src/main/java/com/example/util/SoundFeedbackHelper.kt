package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Retour sonore discret et sécurisé pour les actions rapides et la copie.
 * Utilise un exécuteur mono-fil dédié et libère systématiquement ToneGenerator après lecture.
 */
object SoundFeedbackHelper {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "mfth-sound").apply { isDaemon = true }
    }
    private val lastPlayedMs = AtomicLong(0L)

    enum class SoundKind(val toneType: Int, val durationMs: Int, val volume: Int) {
        TAP(ToneGenerator.TONE_PROP_BEEP, 28, 22),
        SUCCESS(ToneGenerator.TONE_PROP_ACK, 55, 28),
        UNDO(ToneGenerator.TONE_PROP_BEEP2, 45, 24),
        WARNING(ToneGenerator.TONE_PROP_NACK, 65, 26),
    }

    fun play(context: Context, enabled: Boolean, kind: SoundKind = SoundKind.TAP) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs.get()
        if (now - prev < 90L || !lastPlayedMs.compareAndSet(prev, now)) return

        val appCtx = context.applicationContext
        runCatching {
            executor.execute {
                playSync(appCtx, kind)
            }
        }
    }

    internal fun playSync(context: Context, kind: SoundKind): Boolean {
        return runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching false
            if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return@runCatching false
            }
            var generator: ToneGenerator? = null
            try {
                generator = ToneGenerator(AudioManager.STREAM_SYSTEM, kind.volume)
                generator.startTone(kind.toneType, kind.durationMs)
                Thread.sleep((kind.durationMs + 25).toLong())
                true
            } finally {
                runCatching { generator?.stopTone() }
                runCatching { generator?.release() }
            }
        }.onFailure {
            AppErrorLog.record("SoundFeedback", "Retour sonore indisponible sur cet appareil", it, ErrorSeverity.INFO)
        }.getOrDefault(false)
    }
}
