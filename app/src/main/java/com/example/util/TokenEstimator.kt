package com.example.util

import com.example.data.model.AppLanguage

/**
 * Estimation pragmatique du nombre de tokens pour le français/anglais/arabe/code (~3.7 car/token).
 */
object TokenEstimator {
    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        val chars = text.length
        val words = text.trim().split(Regex("\\s+")).size
        val byChars = (chars / 3.7).toInt()
        val byWords = (words * 1.32).toInt()
        return maxOf(1, (byChars + byWords) / 2)
    }

    fun formatStats(text: String, lang: AppLanguage = AppLanguage.FR): String {
        val chars = text.length
        val tokens = estimateTokens(text)
        return when (lang.resolve()) {
            AppLanguage.EN -> "$chars chars · ~$tokens tokens"
            AppLanguage.AR -> "$chars حرف · ~$tokens رمز"
            else -> "$chars car. · ~$tokens tokens"
        }
    }

    fun autoTitleFromText(text: String, maxLen: Int = 56, lang: AppLanguage = AppLanguage.FR): String {
        val fallback = when (lang.resolve()) {
            AppLanguage.EN -> "New block"
            AppLanguage.AR -> "بطاقة جديدة"
            else -> "Nouveau bloc"
        }
        val firstLine = text.lineSequence()
            .map { it.trim().removePrefix("#").removePrefix("-").removePrefix("*").trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: fallback
        return if (firstLine.length <= maxLen) firstLine
        else firstLine.take(maxLen - 1).trimEnd() + "…"
    }
}
