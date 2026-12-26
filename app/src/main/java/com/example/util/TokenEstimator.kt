package com.example.util

/**
 * Estimation pragmatique du nombre de tokens pour le français/anglais/code (~3.6 car/token).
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

    fun formatStats(text: String): String {
        val chars = text.length
        val tokens = estimateTokens(text)
        return "$chars car. · ~$tokens tokens"
    }

    fun autoTitleFromText(text: String, maxLen: Int = 56): String {
        val firstLine = text.lineSequence()
            .map { it.trim().removePrefix("#").removePrefix("-").removePrefix("*").trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: "Nouveau bloc"
        return if (firstLine.length <= maxLen) firstLine
        else firstLine.take(maxLen - 1).trimEnd() + "…"
    }
}
