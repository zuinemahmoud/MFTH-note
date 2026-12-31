package com.example.data.ai

object UrlUtils {
    private val RFC1918_172_REGEX = Regex("""^172\.(1[6-9]|2\d|3[0-1])\.""")
    private val TAILSCALE_CGNAT_REGEX = Regex("""^100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.""")
    private val LINK_LOCAL_REGEX = Regex("""^169\.254\.""")
    private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val HOSTNAME_LABEL_REGEX = Regex("""^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$""")

    /**
     * Nettoie l'URL de base d'un fournisseur IA :
     * - supprime les espaces et guillemets
     * - retire query string / fragment
     * - compresse les doubles slashes hors schéma
     * - retire /chat/completions, /api/chat, /api/tags, /api/ps, /api/generate, /completions, /messages, /models ou /props en trop
     */
    fun cleanBaseUrl(raw: String): String {
        var url = raw.trim().trim('"', '\'')
        val qIdx = url.indexOf('?')
        if (qIdx >= 0) url = url.substring(0, qIdx)
        val hIdx = url.indexOf('#')
        if (hIdx >= 0) url = url.substring(0, hIdx)
        url = url.trim()
        val schemeSplit = url.indexOf("://")
        if (schemeSplit >= 0) {
            val scheme = url.substring(0, schemeSplit + 3)
            val rest = url.substring(schemeSplit + 3).replace(Regex("/+"), "/")
            url = scheme + rest
        }
        while (url.endsWith("/")) {
            url = url.dropLast(1)
        }
        val suffixes = listOf(
            "/chat/completions",
            "/completions",
            "/api/v1/model",
            "/api/generate",
            "/api/chat",
            "/api/tags",
            "/api/ps",
            "/messages",
            "/models",
            "/props",
        )
        var stripped: Boolean
        do {
            stripped = false
            val lower = url.lowercase()
            for (suffix in suffixes) {
                if (lower.endsWith(suffix)) {
                    url = url.dropLast(suffix.length).trimEnd('/')
                    stripped = true
                    break
                }
            }
        } while (stripped)
        return url
    }

    /**
     * Extrait l'hôte (IPv4, IPv6 sans crochets, ou nom DNS) d'une URL avec ou sans schéma.
     */
    fun extractHost(url: String): String {
        val trimmed = url.trim().lowercase()
        if (trimmed.isEmpty()) return ""
        val afterScheme = trimmed.substringAfter("://", trimmed)
        val authority = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        val withoutUserInfo = authority.substringAfterLast("@")
        return if (withoutUserInfo.startsWith("[")) {
            val closeIdx = withoutUserInfo.indexOf(']')
            if (closeIdx > 1) withoutUserInfo.substring(1, closeIdx) else withoutUserInfo.removePrefix("[")
        } else {
            withoutUserInfo.substringBefore(":")
        }
    }

    /**
     * Extrait le port explicite si présent, sinon null.
     */
    fun extractPort(url: String): Int? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val afterScheme = trimmed.substringAfter("://", trimmed)
        val authority = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        val withoutUserInfo = authority.substringAfterLast("@")
        val portStr = if (withoutUserInfo.startsWith("[")) {
            val closeIdx = withoutUserInfo.indexOf(']')
            if (closeIdx >= 0 && closeIdx + 1 < withoutUserInfo.length && withoutUserInfo[closeIdx + 1] == ':') {
                withoutUserInfo.substring(closeIdx + 2)
            } else {
                ""
            }
        } else if (':' in withoutUserInfo) {
            withoutUserInfo.substringAfterLast(':')
        } else {
            ""
        }
        return portStr.toIntOrNull()?.takeIf { it in 1..65535 }
    }

    /**
     * Retire un segment /v1, /v1beta, etc. en fin d'URL pour accéder aux endpoints racine (ex: Ollama /api/tags, llama.cpp /props).
     */
    fun stripVersionSegment(url: String): String {
        val cleaned = cleanBaseUrl(url)
        return cleaned.replace(Regex("""/v\d+(?:beta\d*)?(/openai)?$""", RegexOption.IGNORE_CASE), "").trimEnd('/')
    }

    fun normalizeWithScheme(raw: String): String {
        val cleaned = cleanBaseUrl(raw)
        if (cleaned.isBlank()) return ""
        val lower = cleaned.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return cleaned
        val host = extractHost(lower)
        val isLocal = isLocalHost(host)
        return (if (isLocal) "http://" else "https://") + cleaned
    }

    fun isCleartextHttp(url: String): Boolean {
        return url.trim().lowercase().startsWith("http://")
    }

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val afterScheme = lower.substringAfter("://")
        if (afterScheme.isBlank() || afterScheme.any { it.isWhitespace() }) return false
        val authority = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        if (authority.isBlank()) return false
        val withoutUserInfo = authority.substringAfterLast("@")
        val host = extractHost(lower)
        if (host.isBlank()) return false

        // Validation du port optionnel
        if (withoutUserInfo.startsWith("[")) {
            val closeIdx = withoutUserInfo.indexOf(']')
            if (closeIdx <= 1) return false
            if (closeIdx + 1 < withoutUserInfo.length) {
                if (withoutUserInfo[closeIdx + 1] != ':') return false
                val port = withoutUserInfo.substring(closeIdx + 2).toIntOrNull() ?: return false
                if (port !in 1..65535) return false
            }
            // IPv6 literal (ex: ::1, fe80::1, 2001:db8::1)
            return host.contains(':') && host.all { it.isDigit() || it in 'a'..'f' || it == ':' || it == '.' || it == '%' }
        }

        if (':' in withoutUserInfo) {
            val portStr = withoutUserInfo.substringAfterLast(':')
            if (portStr.isEmpty() || portStr.toIntOrNull()?.let { it in 1..65535 } != true) return false
        }

        if (IPV4_REGEX.matches(host)) {
            return host.split('.').all { it.toIntOrNull()?.let { octet -> octet in 0..255 } == true }
        }

        // Accepte localhost, les noms de domaine complets ET les noms d'hôtes LAN simples (ex: http://ollama:11434/v1)
        return host.split('.').all { label -> HOSTNAME_LABEL_REGEX.matches(label) }
    }

    fun hasV1Segment(url: String): Boolean {
        val lower = cleanBaseUrl(url).lowercase()
        return lower.endsWith("/v1") || lower.contains("/v1/") || lower.contains("/v1beta")
    }

    private fun isLocalHost(host: String): Boolean {
        if (host.isBlank()) return false
        if (host == "localhost" ||
            host == "0.0.0.0" ||
            host == "10.0.2.2" ||
            host == "::1" ||
            host == "0:0:0:0:0:0:0:1" ||
            host.startsWith("fe80:") ||
            host.startsWith("fc") && host.contains(':') ||
            host.startsWith("fd") && host.contains(':') ||
            host.startsWith("127.") ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.endsWith(".local") ||
            host.endsWith(".lan") ||
            host.endsWith(".home.arpa") ||
            host.endsWith(".ts.net") ||
            RFC1918_172_REGEX.containsMatchIn(host) ||
            TAILSCALE_CGNAT_REGEX.containsMatchIn(host) ||
            LINK_LOCAL_REGEX.containsMatchIn(host)
        ) {
            return true
        }
        // Nom d'hôte LAN court sans point (ex: "ollama", "termux", "mon-pc", "server")
        return !host.contains('.') && !host.contains(':')
    }

    fun isLocalEndpoint(url: String): Boolean = isLocalHost(extractHost(url))
}
