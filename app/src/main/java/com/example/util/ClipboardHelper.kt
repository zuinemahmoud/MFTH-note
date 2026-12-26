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

    fun copyText(context: Context, label: String, text: String, vibrate: Boolean = true) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        lastInternalCopyText = text.trim()
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        if (vibrate) vibrateLight(context)
    }

    fun isInternalCopy(text: String): Boolean =
        lastInternalCopyText != null && lastInternalCopyText == text.trim()

    fun readText(context: Context): String? = readClipSnapshot(context)?.text

    fun readClipSnapshot(context: Context): ClipSnapshot? {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip ?: return@runCatching null
            if (clip.itemCount == 0) return@runCatching null
            val text = clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
                ?: return@runCatching null
            val desc = clip.description
            val label = desc?.label?.toString().orEmpty()
            val isSensitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            } else {
                desc?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
            }
            ClipSnapshot(text = text, label = label, isOsSensitive = isSensitive)
        }.getOrNull()
    }

    fun vibrateLight(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(25L)
            }
        }
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Partager"))
    }
}
