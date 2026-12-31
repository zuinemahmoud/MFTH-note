package com.example.util

import com.example.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateFormatHelper {
    private val french = Locale.FRANCE
    private val english = Locale.US
    private val arabic = Locale.forLanguageTag("ar")

    private fun localeFor(lang: AppLanguage): Locale = when (lang.resolve()) {
        AppLanguage.EN -> english
        AppLanguage.AR -> arabic
        else -> french
    }

    fun formatShort(timestamp: Long, lang: AppLanguage = AppLanguage.SYSTEM): String {
        val loc = localeFor(lang)
        return SimpleDateFormat("dd/MM HH:mm", loc).format(Date(timestamp))
    }

    fun formatRelative(timestamp: Long, lang: AppLanguage = AppLanguage.SYSTEM): String {
        val resolved = lang.resolve()
        val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        return when (resolved) {
            AppLanguage.EN -> when {
                minutes < 1 -> "Just now"
                minutes < 60 -> "${minutes}m ago"
                minutes < 60 * 24 -> "${minutes / 60}h ago"
                minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}d ago"
                else -> SimpleDateFormat("dd MMM", english).format(Date(timestamp))
            }
            AppLanguage.AR -> when {
                minutes < 1 -> "الآن"
                minutes < 60 -> "منذ ${minutes} د"
                minutes < 60 * 24 -> "منذ ${minutes / 60} س"
                minutes < 60 * 24 * 7 -> "منذ ${minutes / (60 * 24)} ي"
                else -> SimpleDateFormat("dd MMM", arabic).format(Date(timestamp))
            }
            else -> when {
                minutes < 1 -> "À l'instant"
                minutes < 60 -> "Il y a ${minutes} min"
                minutes < 60 * 24 -> "Il y a ${minutes / 60} h"
                minutes < 60 * 24 * 7 -> "Il y a ${minutes / (60 * 24)} j"
                else -> SimpleDateFormat("dd MMM", french).format(Date(timestamp))
            }
        }
    }
}
