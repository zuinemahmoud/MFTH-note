package com.example.util

import com.example.data.model.ClipboardCategory
import java.net.URI
import java.security.MessageDigest

data class ClipboardClassification(
    val title: String,
    val category: ClipboardCategory,
    val autoTags: List<String>,
    val normalizedHash: String,
    val isLikelySensitive: Boolean,
)

/**
 * Moteur local 100 % hors ligne de classification et d'organisation du presse-papiers.
 * N'envoie ni ne journalise jamais le contenu copié.
 */
object ClipboardClassifier {

    private val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val wwwRegex = Regex("""\bwww\.[a-z0-9-]+(\.[a-z0-9-]+)+(/[^\s]*)?""", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("""[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}""")
    private val phoneRegex = Regex("""(?<!\d)(?:\+?\d{1,3}[\s.\-]?)?(?:\(?\d{2,3}\)?[\s.\-]?){3,5}\d{2}(?!\d)""")
    private val ibanRegex = Regex("""\b[A-Z]{2}\d{2}[\s]?([A-Z0-9]{4}[\s]?){2,7}[A-Z0-9]{1,4}\b""")
    private val priceOrDataRegex = Regex("""(?:€|\$|£|CHF|EUR|USD)\s*\d|\d+[.,]\d{2}\s*(?:€|\$|£|EUR|USD)|\b\d{1,2}/\d{1,2}/\d{2,4}\b""")

    private val sensitivePatterns = listOf(
        Regex("""-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----"""),
        Regex("""\bsk-[a-zA-Z0-9_\-]{20,}"""),
        Regex("""\bsk-ant-[a-zA-Z0-9_\-]{16,}"""),
        Regex("""\bAIza[0-9A-Za-z\-_]{25,}"""),
        Regex("""\bghp_[0-9A-Za-z]{25,}"""),
        Regex("""\bgithub_pat_[0-9A-Za-z_]{20,}"""),
        Regex("""\bglpat-[0-9A-Za-z\-_]{20,}"""),
        Regex("""\bhf_[0-9A-Za-z]{20,}"""),
        Regex("""\bnpm_[0-9A-Za-z]{20,}"""),
        Regex("""\bxox[baprs]-[0-9A-Za-z\-]{12,}"""),
        Regex("""\bgsk_[0-9A-Za-z]{20,}"""),
        Regex("""\beyJ[a-zA-Z0-9_\-]{15,}\.eyJ[a-zA-Z0-9_\-]{15,}\.[a-zA-Z0-9_\-]{10,}"""),
        Regex("""\bAKIA[0-9A-Z]{16}\b"""),
    )

    private val promptHints = listOf(
        "agis comme", "tu es un", "tu es une", "act as ", "you are a ",
        "rôle :", "role:", "objectif :", "contraintes :", "instructions :",
        "format de sortie", "output format", "réponds uniquement", "step by step",
        "en tant que", "prompt :", "génère un", "résume ce", "traduis ce",
    )

    private val taskLineRegex = Regex("""^\s*(?:[-*•]\s*\[[ xX]\]|[-*•]\s+(?:à faire|todo|fix|corriger|ajouter|vérifier|envoyer)|\[\s?[xX ]?\s?\]|\d+[.)]\s+(?:à faire|todo))""", RegexOption.IGNORE_CASE)

    fun classify(rawText: String, isOsSensitive: Boolean = false): ClipboardClassification {
        val text = rawText.trim()
        val lower = text.lowercase()
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val sensitive = isOsSensitive || sensitivePatterns.any { it.containsMatchIn(text) }

        val category = detectCategory(text, lower, lines)
        val tags = extractTags(text, lower, category)
        val title = buildTitle(text, lines, category)
        val hash = sha256Normalized(text)

        return ClipboardClassification(
            title = title,
            category = category,
            autoTags = tags,
            normalizedHash = hash,
            isLikelySensitive = sensitive,
        )
    }

    private fun detectCategory(text: String, lower: String, lines: List<String>): ClipboardCategory {
        // 1. Lien unique ou principalement URL
        val urlMatch = urlRegex.find(text) ?: wwwRegex.find(text)
        if (urlMatch != null && (text.length < 240 && urlMatch.value.length >= text.length * 0.55 || lines.size == 1 && urlMatch.value == text)) {
            return ClipboardCategory.LINK
        }

        // 2. Contact court (email ou téléphone)
        val hasEmail = emailRegex.containsMatchIn(text)
        val hasPhone = phoneRegex.containsMatchIn(text)
        if ((hasEmail || hasPhone) && text.length <= 220 && lines.size <= 4) {
            return ClipboardCategory.CONTACT
        }

        // 3. Code (JSON, XML, HTML, snippets, commandes terminal, SQL)
        if (looksLikeCode(text, lower, lines)) {
            return ClipboardCategory.CODE
        }

        // 4. Prompt IA structuré
        val promptHits = promptHints.count { lower.contains(it) }
        val hasMarkdownSections = lines.count { it.startsWith("#") } >= 2
        if (promptHits >= 2 || (promptHits >= 1 && text.length >= 90) || (hasMarkdownSections && promptHits >= 1)) {
            return ClipboardCategory.PROMPT
        }

        // 5. Liste de tâches / checklist
        val taskLineCount = lines.count { taskLineRegex.containsMatchIn(it) }
        val bulletLineCount = lines.count { it.startsWith("- ") || it.startsWith("• ") || it.startsWith("* ") }
        if (taskLineCount >= 1 || (bulletLineCount >= 3 && lines.size >= 3 && text.length <= 1200)) {
            return ClipboardCategory.TASK
        }

        // 6. Données chiffrées / codes / IBAN / dates / montants courts
        if (text.length <= 140 && lines.size <= 3 && (ibanRegex.containsMatchIn(text) || priceOrDataRegex.containsMatchIn(text) || text.all { it.isDigit() || it in " +-./,:()" })) {
            return ClipboardCategory.DATA
        }

        // 7. Lien présent dans un texte court
        if (urlMatch != null && text.length <= 160) {
            return ClipboardCategory.LINK
        }

        return ClipboardCategory.NOTE
    }

    private fun looksLikeCode(text: String, lower: String, lines: List<String>): Boolean {
        val trimmed = text.trim()
        // JSON objet ou tableau
        if (((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) && trimmed.contains(":") && trimmed.contains("\"")) {
            return true
        }
        // HTML / XML
        if (Regex("""<[a-zA-Z][\w\-]*(\s+[^>]*)?>.*</[a-zA-Z][\w\-]*>""", setOf(RegexOption.DOT_MATCHES_ALL)).containsMatchIn(trimmed)) {
            return true
        }
        // Bloc de code Markdown
        if (trimmed.contains("```")) return true
        // Mots-clés programmation / SQL / Shell
        var score = 0
        if (Regex("""\b(fun |val |var |class |interface |data class |import |package |override |suspend )\b""").containsMatchIn(text)) score += 2
        if (Regex("""\b(function |const |let |export |async |await |return |console\.log)\b""").containsMatchIn(text)) score += 2
        if (Regex("""\b(def |from .+ import |elif |print\(|lambda )\b""").containsMatchIn(text)) score += 2
        if (Regex("""\b(SELECT .+ FROM |INSERT INTO |UPDATE .+ SET |CREATE TABLE |DELETE FROM )\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) score += 3
        if (Regex("""^\s*(?:\$|git |npm |./gradlew |docker |curl |pip |adb |ssh |mkdir |chmod )""", RegexOption.MULTILINE).containsMatchIn(text)) score += 2
        if (text.contains("{") && text.contains("}")) score += 1
        if (text.contains("=>") || text.contains("->") || text.contains("===") || text.contains("!=")) score += 1
        if (lines.count { it.endsWith(";") } >= 2) score += 2
        if (lower.contains("exception") && lower.contains("at ")) score += 2
        return score >= 2
    }

    private fun extractTags(text: String, lower: String, category: ClipboardCategory): List<String> {
        val tags = mutableListOf<String>()
        when (category) {
            ClipboardCategory.LINK -> {
                val url = urlRegex.find(text)?.value ?: wwwRegex.find(text)?.value?.let { "https://$it" }
                url?.let { raw ->
                    runCatching { URI(raw).host?.removePrefix("www.")?.lowercase() }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { tags.add(it) }
                }
                tags.add("lien")
            }
            ClipboardCategory.CODE -> {
                when {
                    text.trim().startsWith("{") || text.trim().startsWith("[") -> tags.add("json")
                    lower.contains("select ") && lower.contains("from ") -> tags.add("sql")
                    Regex("""\b(fun |data class |@Composable|modifier\s*=)\b""").containsMatchIn(text) -> tags.add("kotlin")
                    Regex("""\b(const |let |function |=>)\b""").containsMatchIn(text) -> tags.add("js")
                    Regex("""\b(def |import |elif )\b""").containsMatchIn(text) -> tags.add("python")
                    lower.contains("<div") || lower.contains("<html") || lower.contains("<xml") -> tags.add("markup")
                    Regex("""^\s*(?:git |./gradlew |npm |docker |curl )""", RegexOption.MULTILINE).containsMatchIn(text) -> tags.add("cli")
                }
                tags.add("code")
            }
            ClipboardCategory.PROMPT -> tags.add("prompt")
            ClipboardCategory.CONTACT -> {
                if (emailRegex.containsMatchIn(text)) tags.add("email")
                if (phoneRegex.containsMatchIn(text)) tags.add("téléphone")
            }
            ClipboardCategory.TASK -> tags.add("liste")
            ClipboardCategory.DATA -> {
                if (ibanRegex.containsMatchIn(text)) tags.add("iban")
                if (priceOrDataRegex.containsMatchIn(text)) tags.add("montant/date")
                else tags.add("donnée")
            }
            ClipboardCategory.NOTE -> {
                if (text.length > 500) tags.add("long")
            }
        }
        return tags.distinct().take(4)
    }

    private fun buildTitle(text: String, lines: List<String>, category: ClipboardCategory): String {
        if (category == ClipboardCategory.LINK) {
            val url = urlRegex.find(text)?.value ?: wwwRegex.find(text)?.value?.let { "https://$it" }
            if (url != null) {
                val uri = runCatching { URI(url) }.getOrNull()
                val host = uri?.host?.removePrefix("www.").orEmpty()
                val path = uri?.path?.trimEnd('/').orEmpty()
                if (host.isNotBlank()) {
                    val label = if (path.isNotBlank() && path != "/") "$host${path.take(28)}" else host
                    return label.take(56)
                }
            }
        }
        if (category == ClipboardCategory.CONTACT) {
            emailRegex.find(text)?.value?.let { return it.take(56) }
            phoneRegex.find(text)?.value?.trim()?.let { return "Tél. $it".take(56) }
        }
        if (category == ClipboardCategory.CODE) {
            val meaningful = lines.firstOrNull { !it.startsWith("```") && it.length > 2 } ?: lines.firstOrNull().orEmpty()
            if (meaningful.isNotBlank()) return TokenEstimator.autoTitleFromText(meaningful, 52)
        }
        return TokenEstimator.autoTitleFromText(text, 56)
    }

    fun sha256Normalized(text: String): String {
        val normalized = text.trim().lowercase().replace(Regex("\\s+"), " ")
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
