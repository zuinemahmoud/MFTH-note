package com.example.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

data class ClipSnapshot(
    val text: String,
    val label: String,
    val isOsSensitive: Boolean,
)

object ClipboardHelper {
    @Volatile
    private var lastInternalCopyText: String? = null

    fun copyText(
        context: Context,
        label: String,
        text: String,
        vibrate: Boolean = true,
        playSound: Boolean = false,
    ): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            lastInternalCopyText = text.trim()
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            if (vibrate) vibrateLight(context)
            if (playSound) SoundFeedbackHelper.play(context, true, SoundFeedbackHelper.SoundKind.SUCCESS)
            true
        }.onFailure {
            AppErrorLog.record("ClipboardHelper", "Impossible de copier dans le presse-papiers", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }

    fun cleanClipText(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Encapsule le texte dans un bloc de code Markdown (```), ou retire les délimiteurs
     * s'il est déjà encapsulé.
     */
    fun toggleCodeBlock(raw: String): String {
        val normalized = raw.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return ""
        val lines = normalized.lines()
        if (lines.size >= 2 && lines.first().trimStart().startsWith("```") && lines.last().trim() == "```") {
            return lines.subList(1, lines.lastIndex).joinToString("\n").trimEnd()
        }
        return "```\n$normalized\n```"
    }

    fun isInternalCopy(text: String): Boolean =
        lastInternalCopyText != null && lastInternalCopyText == text.trim()

    fun readText(context: Context): String? = readClipSnapshot(context)?.text

    const val MAX_CLIP_LENGTH = 100_000

    fun readClipSnapshot(context: Context): ClipSnapshot? {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return@runCatching null
            val clip = clipboard.primaryClip ?: return@runCatching null
            if (clip.itemCount == 0) return@runCatching null
            val rawSeq = clip.getItemAt(0).coerceToText(context) ?: return@runCatching null
            val text = (if (rawSeq.length > MAX_CLIP_LENGTH) rawSeq.subSequence(0, MAX_CLIP_LENGTH).toString() else rawSeq.toString())
                .takeIf { it.isNotBlank() }
                ?: return@runCatching null
            val desc = clip.description
            val label = desc?.label?.toString().orEmpty()
            val isSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            } else {
                desc?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
            }
            ClipSnapshot(text = text, label = label, isOsSensitive = isSensitive)
        }.onFailure {
            AppErrorLog.record("ClipboardHelper", "Erreur de lecture du presse-papiers", it, ErrorSeverity.WARNING)
        }.getOrNull()
    }

    fun vibrateLight(context: Context) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(22L)
            }
        }
    }

    fun shareText(context: Context, title: String, text: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(intent, "Partager")
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.onFailure {
            AppErrorLog.record("ClipboardHelper", "Aucune application disponible pour partager le texte", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }
}
