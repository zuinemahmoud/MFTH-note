package com.example.util

import android.content.Context
import android.os.Build
import com.example.AppContainer
import com.example.data.ai.PrivateLmStatus
import com.example.data.model.AppLanguage
import com.example.data.prefs.UserPrefs
import com.example.data.security.CryptoManager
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
                val lang = prefs.appLanguage.resolve()

                // 1. Base locale Room
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "Room Storage (SQLite)"
                        AppLanguage.AR -> "تخزين Room المحلي (SQLite)"
                        else -> "Stockage Room (SQLite)"
                    }
                ) {
                    val projects = container.plannerRepository.projectSummaries.first()
                    val providers = container.aiSettingsRepository.getProvidersOnce()
                    val models = container.aiSettingsRepository.getModelsOnce()
                    val enabledModels = models.count { it.isEnabled }
                    val detail = when (lang) {
                        AppLanguage.EN -> "${projects.size} project(s), ${providers.size} provider(s), $enabledModels/${models.size} active model(s)."
                        AppLanguage.AR -> "${projects.size} مشروع، ${providers.size} مزود، $enabledModels/${models.size} نموذج نشط."
                        else -> "${projects.size} projet(s), ${providers.size} fournisseur(s), $enabledModels/${models.size} modèle(s) actif(s)."
                    }
                    DiagnosticState.PASS to detail
                }

                // 2. Chiffrement Android Keystore AES-256-GCM
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "Keystore Encryption (AES-256)"
                        AppLanguage.AR -> "تشفير Keystore (AES-256)"
                        else -> "Chiffrement Keystore (AES-256)"
                    }
                ) {
                    val sample = "mfth_diag_check_ok"
                    val encrypted = CryptoManager.encrypt(sample)
                    val decrypted = if (encrypted.isNotBlank()) CryptoManager.decrypt(encrypted) else ""
                    if (decrypted == sample) {
                        DiagnosticState.PASS to when (lang) {
                            AppLanguage.EN -> "Encryption and decryption verified."
                            AppLanguage.AR -> "تم التحقق من التشفير وفك التشفير بنجاح."
                            else -> "Chiffrement et déchiffrement vérifiés."
                        }
                    } else {
                        DiagnosticState.FAIL to when (lang) {
                            AppLanguage.EN -> "Invalid Keystore cycle — check system keystore permissions."
                            AppLanguage.AR -> "فشل دورة Keystore — تحقق من صلاحيات التشفير."
                            else -> "Cycle Keystore invalide — vérifiez les droits du trousseau système."
                        }
                    }
                }

                // 3. Connectivité réseau
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "Network & connectivity"
                        AppLanguage.AR -> "الشبكة والاتصال"
                        else -> "Réseau & connectivité"
                    }
                ) {
                    val online = container.networkMonitor.isCurrentlyOnline()
                    if (online) {
                        DiagnosticState.PASS to when (lang) {
                            AppLanguage.EN -> "Internet connection detected."
                            AppLanguage.AR -> "تم اكتشاف اتصال بالإنترنت."
                            else -> "Connexion Internet détectée."
                        }
                    } else {
                        DiagnosticState.WARN to when (lang) {
                            AppLanguage.EN -> "Offline: projects, Wiki, and local models remain usable."
                            AppLanguage.AR -> "دون إنترنت: المشاريع والدليل والنماذج المحلية متاحة بالكامل."
                            else -> "Hors ligne : projets, Wiki et modèles locaux restent utilisables."
                        }
                    }
                }

                // 4. Synthèse & dictée vocales natives
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "Android Native Voice (TTS / STT)"
                        AppLanguage.AR -> "الصوت الأصلي (TTS / STT)"
                        else -> "Voix native Android (TTS / STT)"
                    }
                ) {
                    val sttReady = container.sttController.isRecognitionAvailable()
                    val rateText = "x${"%.2f".format(prefs.ttsSpeechRate)}"
                    val detail = when (lang) {
                        AppLanguage.EN -> {
                            val ttsState = if (prefs.ttsEnabled) "TTS on ($rateText)" else "TTS muted"
                            if (sttReady) "$ttsState · STT dictation ready." else "$ttsState · Speech recognizer unavailable."
                        }
                        AppLanguage.AR -> {
                            val ttsState = if (prefs.ttsEnabled) "النطق مفعّل ($rateText)" else "النطق متوقف"
                            if (sttReady) "$ttsState · الإملاء الصوتي متاح." else "$ttsState · خدمة الإملاء غير متوفرة على الجهاز."
                        }
                        else -> {
                            val ttsState = if (prefs.ttsEnabled) "TTS activé ($rateText)" else "TTS coupé"
                            if (sttReady) "$ttsState · Dictée STT disponible." else "$ttsState · Reconnaissance vocale absente sur cet appareil."
                        }
                    }
                    if (sttReady) DiagnosticState.PASS to detail else DiagnosticState.WARN to detail
                }

                // 5. Détection PrivateLM locale
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "Local PrivateLM Server"
                        AppLanguage.AR -> "خادم PrivateLM المحلي"
                        else -> "Serveur PrivateLM local"
                    }
                ) {
                    when (val lm = container.privateLmAutoConnector.tryAutoConnect(force = true)) {
                        is PrivateLmStatus.Connected ->
                            DiagnosticState.PASS to when (lang) {
                                AppLanguage.EN -> "Connected to ${lm.baseUrl} (${lm.modelCount} model(s))."
                                AppLanguage.AR -> "متصل على ${lm.baseUrl} (${lm.modelCount} نموذج)."
                                else -> "Connecté sur ${lm.baseUrl} (${lm.modelCount} modèle(s))."
                            }
                        is PrivateLmStatus.NeedsApiKey ->
                            DiagnosticState.WARN to when (lang) {
                                AppLanguage.EN -> "Server detected at ${lm.baseUrl} but API key required."
                                AppLanguage.AR -> "تم العثور على الخادم ${lm.baseUrl} لكنه يتطلب مفتاح API."
                                else -> "Serveur détecté sur ${lm.baseUrl} mais clé API requise."
                            }
                        is PrivateLmStatus.Offline -> DiagnosticState.WARN to lm.detail
                        PrivateLmStatus.Checking, PrivateLmStatus.Idle ->
                            DiagnosticState.WARN to when (lang) {
                                AppLanguage.EN -> "PrivateLM probe not finished."
                                AppLanguage.AR -> "لم يكتمل فحص PrivateLM."
                                else -> "Sonde PrivateLM non finalisée."
                            }
                    }
                }

                // 6. Hub flottant interne (zéro permission spéciale)
                checks += runCheck(
                    when (lang) {
                        AppLanguage.EN -> "In-app floating hub & safety"
                        AppLanguage.AR -> "الزر العائم الداخلي والأمان"
                        else -> "Bouton flottant interne & sécurité"
                    }
                ) {
                    val hubActive = prefs.floatingMenuEnabled
                    if (hubActive) {
                        DiagnosticState.PASS to when (lang) {
                            AppLanguage.EN -> "In-app floating quick hub active (${prefs.bubbleSizeDp} dp, zero system permission)."
                            AppLanguage.AR -> "الزر العائم الداخلي نشط (${prefs.bubbleSizeDp} dp، دون أذونات حساسة)."
                            else -> "Bouton flottant interne actif (${prefs.bubbleSizeDp} dp, sans permission sensible)."
                        }
                    } else {
                        DiagnosticState.WARN to when (lang) {
                            AppLanguage.EN -> "In-app floating quick hub is hidden (optional in Settings)."
                            AppLanguage.AR -> "الزر العائم الداخلي مخفي (اختياري في الإعدادات)."
                            else -> "Bouton flottant interne masqué (optionnel dans Réglages)."
                        }
                    }
                }
            }

            val failures = checks.count { it.state == DiagnosticState.FAIL }
            AppErrorLog.record(
                tag = "DiagnosticRunner",
                message = "Diagnostic ${totalMs}ms (${checks.size - failures}/${checks.size} ok).",
                severity = if (failures > 0) ErrorSeverity.WARNING else ErrorSeverity.INFO,
            )

            DiagnosticReport(checks = checks, totalMs = totalMs)
        }

    fun buildEnvironmentSummary(
        context: Context,
        container: AppContainer,
        prefs: UserPrefs,
    ): String {
        val lang = prefs.appLanguage.resolve()
        val isOnline = container.networkMonitor.isCurrentlyOnline()
        val bubbleActive = prefs.floatingMenuEnabled
        val sttOk = container.sttController.isRecognitionAvailable()
        val lmStatus = container.privateLmAutoConnector.status.value

        return when (lang) {
            AppLanguage.EN -> {
                val net = if (isOnline) "online" else "offline"
                val bub = if (bubbleActive) "on" else "off"
                val stt = if (sttOk) "ready" else "missing"
                val lm = when (lmStatus) {
                    is PrivateLmStatus.Connected -> "connected (${lmStatus.modelCount} mod.)"
                    is PrivateLmStatus.NeedsApiKey -> "key needed"
                    is PrivateLmStatus.Offline -> "offline"
                    else -> "idle"
                }
                val eco = if (prefs.batterySaverMode) "on" else "off"
                "Android SDK ${Build.VERSION.SDK_INT} · Network: $net · Battery saver: $eco · " +
                    "Quick hub: $bub · STT: $stt · PrivateLM: $lm"
            }
            AppLanguage.AR -> {
                val net = if (isOnline) "متصل" else "دون إنترنت"
                val bub = if (bubbleActive) "نشط" else "مخفي"
                val stt = if (sttOk) "متاح" else "غير متاح"
                val lm = when (lmStatus) {
                    is PrivateLmStatus.Connected -> "متصل (${lmStatus.modelCount} نموذج)"
                    is PrivateLmStatus.NeedsApiKey -> "يتطلب مفتاحاً"
                    is PrivateLmStatus.Offline -> "غير متصل"
                    else -> "في الانتظار"
                }
                val eco = if (prefs.batterySaverMode) "مفعّل" else "معطل"
                "Android SDK ${Build.VERSION.SDK_INT} · الشبكة: $net · توفير الطاقة: $eco · " +
                    "الزر العائم: $bub · الإملاء: $stt · PrivateLM: $lm"
            }
            else -> {
                val net = if (isOnline) "en ligne" else "hors ligne"
                val bub = if (bubbleActive) "actif" else "masqué"
                val stt = if (sttOk) "dispo" else "absent"
                val lm = when (lmStatus) {
                    is PrivateLmStatus.Connected -> "connecté (${lmStatus.modelCount} mod.)"
                    is PrivateLmStatus.NeedsApiKey -> "clé requise"
                    is PrivateLmStatus.Offline -> "hors ligne"
                    else -> "en veille"
                }
                val eco = if (prefs.batterySaverMode) "activé" else "désactivé"
                "Android SDK ${Build.VERSION.SDK_INT} · Réseau: $net · Éco batterie: $eco · " +
                    "Hub flottant: $bub · STT: $stt · PrivateLM: $lm"
            }
        }
    }

    private suspend fun runCheck(
        name: String,
        block: suspend () -> Pair<DiagnosticState, String>,
    ): DiagnosticCheck {
        var result: Pair<DiagnosticState, String> = DiagnosticState.FAIL to "Error"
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
