package com.example.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ErrorSeverity(val labelFr: String) {
    INFO("Info"),
    WARNING("Avertissement"),
    ERROR("Erreur"),
}

data class AppErrorEntry(
    val id: Long,
    val timestampMs: Long,
    val tag: String,
    val message: String,
    val details: String = "",
    val severity: ErrorSeverity = ErrorSeverity.ERROR,
)

/**
 * Journal interne circulaire en mémoire (max 150 entrées).
 * Masque automatiquement tout motif ressemblant à une clé API ou un jeton Bearer.
 */
object AppErrorLog {
    private const val MAX_ENTRIES = 150
    private val lock = Any()
    private var nextId = 1L
    private val entriesList = ArrayDeque<AppErrorEntry>()

    private val _entries = MutableStateFlow<List<AppErrorEntry>>(emptyList())
    val entries: StateFlow<List<AppErrorEntry>> = _entries.asStateFlow()

    private val secretPatterns = listOf(
        Regex("""-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----""") to "•••CLE_PRIVEE_MASQUEE•••",
        Regex("""(Bearer\s+)[A-Za-z0-9\-._~+/]+=*""", RegexOption.IGNORE_CASE) to "$1•••",
        Regex("""(x-api-key["'\s:=]+)[A-Za-z0-9\-._]+""", RegexOption.IGNORE_CASE) to "$1•••",
        Regex("""\b(sk-[A-Za-z0-9\-_]{8,}|gsk_[A-Za-z0-9]{8,}|AIza[A-Za-z0-9\-_]{10,}|ghp_[A-Za-z0-9]{16,}|github_pat_[A-Za-z0-9_]{16,}|glpat-[A-Za-z0-9\-_]{16,}|hf_[A-Za-z0-9]{16,}|xox[baprs]-[A-Za-z0-9\-]{10,}|AKIA[0-9A-Z]{16})\b""") to "•••CLE_MASQUEE•••",
        Regex("""\beyJ[a-zA-Z0-9_\-]{15,}\.eyJ[a-zA-Z0-9_\-]{15,}\.[a-zA-Z0-9_\-]{10,}""") to "•••JETON_JWT_MASQUE•••",
    )

    fun sanitizeSecrets(raw: String): String {
        var out = raw
        secretPatterns.forEach { (regex, replacement) ->
            out = out.replace(regex, replacement)
        }
        return out
    }

    fun record(
        tag: String,
        message: String,
        throwable: Throwable? = null,
        severity: ErrorSeverity = ErrorSeverity.ERROR,
    ) {
        val safeMsg = sanitizeSecrets(message.trim().ifBlank { "Événement sans message" }).take(400)
        val rawDetail = throwable?.let {
            "${it::class.java.simpleName}: ${it.localizedMessage ?: "sans détail"}"
        }.orEmpty()
        val safeDetails = sanitizeSecrets(rawDetail).take(400)

        synchronized(lock) {
            val entry = AppErrorEntry(
                id = nextId++,
                timestampMs = System.currentTimeMillis(),
                tag = tag.take(36),
                message = safeMsg,
                details = safeDetails,
                severity = severity,
            )
            entriesList.addFirst(entry)
            while (entriesList.size > MAX_ENTRIES) {
                entriesList.removeLast()
            }
            _entries.value = entriesList.toList()
        }
    }

    fun filter(severity: ErrorSeverity?): List<AppErrorEntry> {
        val snapshot = synchronized(lock) { entriesList.toList() }
        return if (severity == null) snapshot else snapshot.filter { it.severity == severity }
    }

    fun clear() {
        synchronized(lock) {
            entriesList.clear()
            _entries.value = emptyList()
        }
    }

    fun exportTextReport(appVersion: String, deviceSummary: String = ""): String {
        val snapshot = synchronized(lock) { entriesList.toList() }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.FRANCE)
        return buildString {
            appendLine("=== Journal technique MFTH Planner ($appVersion) ===")
            appendLine("Généré le : ${fmt.format(Date())}")
            if (deviceSummary.isNotBlank()) {
                appendLine(sanitizeSecrets(deviceSummary.trim()))
            }
            appendLine("Entrées : ${snapshot.size}")
            appendLine()
            if (snapshot.isEmpty()) {
                appendLine("Aucune erreur ou alerte enregistrée durant cette session.")
            } else {
                snapshot.forEach { e ->
                    appendLine("[${fmt.format(Date(e.timestampMs))}] [${e.severity.labelFr}] [${e.tag}] ${e.message}")
                    if (e.details.isNotBlank()) {
                        appendLine("  Détail : ${e.details}")
                    }
                }
            }
        }.trim()
    }
}
