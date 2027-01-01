package com.example.companion

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class CompanionNotificationRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val category: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Gère les notifications propres du Compagnon MFTH (POST_NOTIFICATIONS)
 * et conserve un historique récent pour pouvoir les lire à voix haute sur demande ou en direct.
 */
class CompanionNotificationHelper(context: Context) {
    private val appContext = context.applicationContext

    private val _recentNotifications = MutableStateFlow<List<CompanionNotificationRecord>>(emptyList())
    val recentNotifications: StateFlow<List<CompanionNotificationRecord>> = _recentNotifications.asStateFlow()

    companion object {
        const val CHANNEL_ID = "mfth_companion_channel"
        private const val MAX_RECORDS = 30
        private var nextNotifId = 5100
        private const val VOICE_SHORTCUT_NOTIF_ID = 5099
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.companion_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = appContext.getString(R.string.companion_channel_desc)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    fun postCompanionNotification(
        title: String,
        body: String,
        category: String = "Compagnon",
        postSystemBanner: Boolean = true,
    ): CompanionNotificationRecord {
        val record = CompanionNotificationRecord(
            title = title.trim(),
            body = body.trim(),
            category = category,
        )
        _recentNotifications.value = (listOf(record) + _recentNotifications.value).take(MAX_RECORDS)

        if (!postSystemBanner || !hasNotificationPermission()) {
            return record
        }

        ensureChannel()
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_COMPANION
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(appContext, 881, openIntent, piFlags)

        val notif = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(record.title)
            .setContentText(record.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(record.body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            val id = synchronized(Companion) { nextNotifId++ }
            NotificationManagerCompat.from(appContext).notify(id, notif)
        }
        return record
    }

    /**
     * Affiche un raccourci de notification léger permettant de parler à Dove depuis
     * l'arrière-plan en un geste, sans permission SYSTEM_ALERT_WINDOW ni service de premier plan.
     */
    fun postQuickVoiceShortcutNotification(
        companionName: String,
        lang: AppLanguage = AppLanguage.FR,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannel()
        val voiceIntent = Intent(appContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_START_DOVE_VOICE
            putExtra(MainActivity.EXTRA_START_DOVE_VOICE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(appContext, 882, voiceIntent, piFlags)
        val resolved = lang.resolve()
        val title = when (resolved) {
            AppLanguage.EN -> "Talk to $companionName"
            AppLanguage.AR -> "تحدّث مع $companionName"
            else -> "Parler à $companionName"
        }
        val body = when (resolved) {
            AppLanguage.EN -> "Tap to listen immediately and get a popup + voice reply."
            AppLanguage.AR -> "اضغط للاستماع فوراً والرد في نافذة منبثقة وبالصوت."
            else -> "Appuie pour dicter une commande et recevoir la réponse en pop-up et en voix."
        }
        val notif = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pendingIntent)
            .setOngoing(false)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return runCatching {
            NotificationManagerCompat.from(appContext).notify(VOICE_SHORTCUT_NOTIF_ID, notif)
            true
        }.getOrDefault(false)
    }

    fun buildUnreadSummarySpeech(
        companionName: String,
        lang: AppLanguage = AppLanguage.FR,
    ): String {
        val resolved = lang.resolve()
        val list = _recentNotifications.value
        if (list.isEmpty()) {
            return when (resolved) {
                AppLanguage.EN -> "All clear—no new notifications right now. I am keeping watch!"
                AppLanguage.AR -> "كل شيء هادئ، لا توجد إشعارات جديدة حالياً. أنا أراقب لك!"
                else -> "Tout est calme, aucune nouvelle notification pour le moment. Je veille au grain !"
            }
        }
        val top = list.take(3)
        return buildString {
            when (resolved) {
                AppLanguage.EN -> {
                    append("$companionName sharing ")
                    append(if (top.size == 1) "your latest notification: " else "your ${top.size} latest notifications: ")
                    top.forEachIndexed { idx, item ->
                        if (idx > 0) append(". Next: ")
                        append("${item.title}. ${item.body}")
                    }
                }
                AppLanguage.AR -> {
                    append("يشاركك $companionName ")
                    append(if (top.size == 1) "آخر إشعار: " else "آخر ${top.size} إشعارات: ")
                    top.forEachIndexed { idx, item ->
                        if (idx > 0) append(". ثم: ")
                        append("${item.title}. ${item.body}")
                    }
                }
                else -> {
                    append("$companionName te partage ")
                    append(if (top.size == 1) "ta dernière notification : " else "tes ${top.size} dernières notifications : ")
                    top.forEachIndexed { idx, item ->
                        if (idx > 0) append(". Ensuite : ")
                        append("${item.title}. ${item.body}")
                    }
                }
            }
        }
    }
}
