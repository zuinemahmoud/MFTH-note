package com.example.data.ai

object UrlUtils {
    /**
     * Nettoie l'URL de base d'un fournisseur IA :
     * - supprime les espaces
     * - supprime les « / » finaux
     * - retire /chat/completions, /messages ou /models en trop
     */
    fun cleanBaseUrl(raw: String): String {
        var url = raw.trim().trim('"', '\'')
        // Retire query string / fragment éventuels copiés par erreur
        val qIdx = url.indexOf('?')
        if (qIdx >= 0) url = url.substring(0, qIdx)
        val hIdx = url.indexOf('#')
        if (hIdx >= 0) url = url.substring(0, hIdx)
        url = url.trim()
        // Compresse les doubles slashes hors schéma (ex: https://host/v1//models)
        val schemeSplit = url.indexOf("://")
        if (schemeSplit >= 0) {
            val scheme = url.substring(0, schemeSplit + 3)
            val rest = url.substring(schemeSplit + 3).replace(Regex("/+"), "/")
            url = scheme + rest
        }
        while (url.endsWith("/")) {
            url = url.dropLast(1)
        }
        val suffixes = listOf("/chat/completions", "/api/chat", "/messages", "/models")
        var stripped: Boolean
        do {
            stripped = false
            for (suffix in suffixes) {
                if (url.lowercase().endsWith(suffix)) {
                    url = url.dropLast(suffix.length).trimEnd('/')
                    stripped = true
                }
            }
        } while (stripped)
        return url
    }

    fun normalizeWithScheme(raw: String): String {
        val cleaned = cleanBaseUrl(raw)
        if (cleaned.isBlank()) return ""
        val lower = cleaned.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return cleaned
        val isLocal = lower.startsWith("localhost") ||
            lower.startsWith("127.") ||
            lower.startsWith("10.") ||
            lower.startsWith("192.168.") ||
            Regex("""^172\.(1[6-9]|2\d|3[0-1])\.""").containsMatchIn(lower)
        return (if (isLocal) "http://" else "https://") + cleaned
    }

    fun isCleartextHttp(url: String): Boolean {
        return url.trim().lowercase().startsWith("http://")
    }

    fun isValidHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val afterScheme = lower.substringAfter("://")
        return afterScheme.isNotBlank() && !afterScheme.contains(" ") && afterScheme.contains(".").or(afterScheme.startsWith("localhost"))
    }

    fun hasV1Segment(url: String): Boolean {
        val lower = cleanBaseUrl(url).lowercase()
        return lower.endsWith("/v1") || lower.contains("/v1/") || lower.contains("/v1beta")
    }

    fun isLocalEndpoint(url: String): Boolean {
        val lower = url.trim().lowercase()
        val host = lower.substringAfter("://", lower).substringBefore("/").substringBefore(":")
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host == "10.0.2.2" ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.endsWith(".local") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\.").containsMatchIn(host)
    }
}


