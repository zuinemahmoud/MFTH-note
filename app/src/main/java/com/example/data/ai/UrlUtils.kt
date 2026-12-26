package com.example.data.ai

object UrlUtils {
    /**
     * Nettoie l'URL de base d'un fournisseur IA :
     * - supprime les espaces
     * - supprime les « / » finaux
     * - retire /chat/completions, /messages ou /models en trop
     */
    fun cleanBaseUrl(raw: String): String {
        var url = raw.trim()
        while (url.endsWith("/")) {
            url = url.dropLast(1)
        }
        val suffixes = listOf("/chat/completions", "/messages", "/models")
        for (suffix in suffixes) {
            if (url.lowercase().endsWith(suffix)) {
                url = url.dropLast(suffix.length)
            }
        }
        while (url.endsWith("/")) {
            url = url.dropLast(1)
        }
        return url
    }

    fun isCleartextHttp(url: String): Boolean {
        return url.trim().lowercase().startsWith("http://")
    }

    fun isValidHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val afterScheme = lower.substringAfter("://")
        return afterScheme.isNotBlank() && !afterScheme.contains(" ")
    }

    fun hasV1Segment(url: String): Boolean {
        val lower = cleanBaseUrl(url).lowercase()
        return lower.endsWith("/v1") || lower.contains("/v1/") || lower.contains("/v1beta")
    }
}
