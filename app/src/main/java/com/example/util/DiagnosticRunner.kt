package com.example.util

import android.content.Context
import android.os.Build
import com.example.AppContainer
import com.example.data.ai.PrivateLmStatus
import com.example.data.prefs.UserPrefs
import com.example.data.security.CryptoManager
import com.example.service.MfthAccessibilityService
import com.example.service.OverlayFloatingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.system.measureTimeMillis

enum class DiagnosticState(val labelFr: String) {
    PASS("OK"),
    WARN("Info"),
    FAIL("Échec"),
}

data class DiagnosticCheck(
    val name: String,
    val state: DiagnosticState,
    val detail: String,
    val durationMs: Long,
)

data class DiagnosticReport(
    val checks: List<DiagnosticCheck>,
    val totalMs: Long,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Exécute des auto-tests rapides et non destructifs hors du thread principal
 * pour diagnostiquer stockage, chiffrement, réseau, voix et PrivateLM.
 */
object DiagnosticRunner {

    suspend fun runAll(context: Context, container: AppContainer): DiagnosticReport =
        withContext(Dispatchers.IO) {
            val checks = mutableListOf<DiagnosticCheck>()
            val totalMs = measureTimeMillis {
                val prefs = runCatching { container.prefs.prefsFlow.first() }.getOrElse { UserPrefs() }

                // 1. Base locale Room
                checks += runCheck("Stockage Room (SQLite)") {
                    val projects = container.plannerRepository.projectSummaries.first()
                    val providers = container.aiSettingsRepository.getProvidersOnce()
                    val models = container.aiSettingsRepository.getModelsOnce()
                    val enabledModels = models.count { it.isEnabled }
                    DiagnosticState.PASS to "${projects.size} projet(s), ${providers.size} fournisseur(s), $enabledModels/${models.size} modèle(s) actif(s)."
                }

                // 2. Chiffrement Android Keystore AES-256-GCM
                checks += runCheck("Chiffrement Keystore (AES-256)") {
                    val sample = "mfth_diag_check_ok"
                    val encrypted = CryptoManager.encrypt(sample)
                    val decrypted = if (encrypted.isNotBlank()) CryptoManager.decrypt(encrypted) else ""
                    if (decrypted == sample) {
                        DiagnosticState.PASS to "Chiffrement et déchiffrement vérifiés."
                    } else {
                        DiagnosticState.FAIL to "Cycle Keystore invalide — vérifiez les droits du trousseau système."
                    }
                }

                // 3. Connectivité réseau
                checks += runCheck("Réseau & connectivité") {
                    val online = container.networkMonitor.isCurrentlyOnline()
                    if (online) {
                        DiagnosticState.PASS to "Connexion Internet détectée."
                    } else {
                        DiagnosticState.WARN to "Hors ligne : projets, Wiki et modèles locaux restent utilisables."
                    }
                }

                // 4. Synthèse & dictée vocales natives
                checks += runCheck("Voix native Android (TTS / STT)") {
                    val sttReady = container.sttController.isRecognitionAvailable()
                    val ttsState = if (prefs.ttsEnabled) "TTS activé (x${"%.2f".format(prefs.ttsSpeechRate)})" else "TTS coupé"
                    if (sttReady) {
                        DiagnosticState.PASS to "$ttsState · Dictée STT disponible."
                    } else {
                        DiagnosticState.WARN to "$ttsState · Reconnaissance vocale absente sur cet appareil."
                    }
                }

                // 5. Détection PrivateLM locale
                checks += runCheck("Serveur PrivateLM local") {
                    when (val lm = container.privateLmAutoConnector.tryAutoConnect(force = true)) {
                        is PrivateLmStatus.Connected ->
                            DiagnosticState.PASS to "Connecté sur ${lm.baseUrl} (${lm.modelCount} modèle(s))."
                        is PrivateLmStatus.NeedsApiKey ->
                            DiagnosticState.WARN to "Serveur détecté sur ${lm.baseUrl} mais clé API requise."
                        is PrivateLmStatus.Offline ->
                            DiagnosticState.WARN to lm.detail
                        PrivateLmStatus.Checking, PrivateLmStatus.Idle ->
                            DiagnosticState.WARN to "Sonde PrivateLM non finalisée."
                    }
                }

                // 6. Bulle flottante & accessibilité
                checks += runCheck("Bulle flottante & injection") {
                    val overlayPerm = AppWindowHelper.hasOverlayPermission(context)
                    val bubbleRunning = OverlayFloatingService.isRunning.value
                    val a11yRunning = MfthAccessibilityService.isConnected()
                    when {
                        bubbleRunning && a11yRunning ->
                            DiagnosticState.PASS to "Bulle active + service d'injection connecté."
                        bubbleRunning ->
                            DiagnosticState.PASS to "Bulle active (service d'accessibilité désactivé)."
                        overlayPerm ->
                            DiagnosticState.WARN to "Permission superposition prête ; bulle en veille."
                        else ->
                            DiagnosticState.WARN to "Superposition non autorisée (optionnelle)."
                    }
                }
            }

            val failures = checks.count { it.state == DiagnosticState.FAIL }
            AppErrorLog.record(
                tag = "DiagnosticRunner",
                message = "Auto-diagnostic exécuté en ${totalMs} ms (${checks.size - failures}/${checks.size} sains).",
                severity = if (failures > 0) ErrorSeverity.WARNING else ErrorSeverity.INFO,
            )

            DiagnosticReport(checks = checks, totalMs = totalMs)
        }

    fun buildEnvironmentSummary(
        context: Context,
        container: AppContainer,
        prefs: UserPrefs,
    ): String {
        val online = if (container.networkMonitor.isCurrentlyOnline()) "en ligne" else "hors ligne"
        val bubble = if (OverlayFloatingService.isRunning.value) "active" else "inactive"
        val a11y = if (MfthAccessibilityService.isConnected()) "connecté" else "inactif"
        val stt = if (container.sttController.isRecognitionAvailable()) "dispo" else "absent"
        val lm = when (val s = container.privateLmAutoConnector.status.value) {
            is PrivateLmStatus.Connected -> "connecté (${s.modelCount} mod.)"
            is PrivateLmStatus.NeedsApiKey -> "clé requise"
            is PrivateLmStatus.Offline -> "hors ligne"
            else -> "en veille"
        }
        val eco = if (prefs.batterySaverMode) "activé" else "désactivé"
        return "Android SDK ${Build.VERSION.SDK_INT} · Réseau: $online · Éco batterie: $eco · " +
            "Bulle: $bubble (accessibilité: $a11y) · STT: $stt · PrivateLM: $lm"
    }

    private suspend fun runCheck(
        name: String,
        block: suspend () -> Pair<DiagnosticState, String>,
    ): DiagnosticCheck {
        var result: Pair<DiagnosticState, String> = DiagnosticState.FAIL to "Erreur inattendue"
        val ms = measureTimeMillis {
            result = runCatching { block() }.getOrElse { err ->
                DiagnosticState.FAIL to (err.localizedMessage ?: err::class.java.simpleName)
            }
        }
        return DiagnosticCheck(
            name = name,
            state = result.first,
            detail = result.second,
            durationMs = ms,
        )
    }
}
