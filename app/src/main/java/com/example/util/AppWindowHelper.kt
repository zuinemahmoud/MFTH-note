package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import java.net.URI
import java.util.LinkedHashMap

data class LaunchableAppInfo(
    val packageName: String,
    val label: String,
)

/**
 * Utilitaire léger pour la bulle flottante : gestion des sites web/favoris,
 * permission d'affichage au-dessus des autres apps, liste d'applications mise en cache
 * sans retenir de gros Drawables en mémoire vive, et mise au premier plan rapide.
 */
object AppWindowHelper {

    private const val MAX_ICON_CACHE_ENTRIES = 48
    private const val ICON_SIZE_DP = 32
    private const val APP_LIST_CACHE_TTL_MS = 120_000L

    private val urlRegex = Regex("""https?://[^\s<>"')\]]+""", RegexOption.IGNORE_CASE)
    private val wwwRegex = Regex("""\bwww\.[a-z0-9-]+(\.[a-z0-9-]+)+(/[^\s<>"')\]]*)?""", RegexOption.IGNORE_CASE)
    private val bareDomainRegex = Regex("""^[a-z0-9-]+(\.[a-z0-9-]+)+(/.*)?$""", RegexOption.IGNORE_CASE)

    // Cache LRU thread-safe de petites icônes Bitmap (environ ~4 Ko chacune → < 250 Ko au total)
    private val iconCacheLock = Any()
    private val iconCache = object : LinkedHashMap<String, Bitmap>(MAX_ICON_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > MAX_ICON_CACHE_ENTRIES
        }
    }

    @Volatile
    private var cachedAppList: List<LaunchableAppInfo> = emptyList()

    @Volatile
    private var cachedAppListTimestamp: Long = 0L

    fun clearMemoryCaches() {
        synchronized(iconCacheLock) { iconCache.clear() }
        cachedAppList = emptyList()
        cachedAppListTimestamp = 0L
    }

    fun clearIconCache() {
        synchronized(iconCacheLock) { iconCache.clear() }
    }

    fun extractNormalizedUrl(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val candidate = urlRegex.find(text)?.value
            ?: wwwRegex.find(text)?.value?.let { "https://$it" }
            ?: run {
                val bare = text.lines().firstOrNull()?.trim().orEmpty()
                if (!bare.contains(' ') && bare.contains('.') && bare.length in 4..200 &&
                    bareDomainRegex.matches(bare)
                ) {
                    "https://$bare"
                } else {
                    null
                }
            }
            ?: return null

        val cleaned = candidate.trimEnd('.', ',', ';', ':', '!', '?', ')')
        return runCatching {
            val uri = URI(cleaned)
            val scheme = uri.scheme?.lowercase()
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                cleaned
            } else {
                null
            }
        }.getOrNull()
    }

    fun deriveWebsiteTitle(url: String): String {
        return runCatching {
            val uri = URI(url)
            val host = uri.host?.removePrefix("www.").orEmpty()
            val path = uri.path?.trimEnd('/').orEmpty()
            when {
                host.isBlank() -> url.take(48)
                path.isNotBlank() && path != "/" -> "$host${path.take(24)}".take(52)
                else -> host.take(48)
            }
        }.getOrElse { url.take(48) }
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.onFailure {
            AppErrorLog.record("AppWindowHelper", "Impossible d'ouvrir le réglage de superposition", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        return runCatching {
            val expectedComponentName = ComponentName(context, "com.example.service.MfthAccessibilityService").flattenToString()
            val expectedShortName = "${context.packageName}/.service.MfthAccessibilityService"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val colonSplitter = TextUtils.SimpleStringSplitter(':')
            colonSplitter.setString(enabledServices)
            while (colonSplitter.hasNext()) {
                val componentName = colonSplitter.next()
                if (componentName.equals(expectedComponentName, ignoreCase = true) ||
                    componentName.equals(expectedShortName, ignoreCase = true) ||
                    componentName.contains("MfthAccessibilityService", ignoreCase = true)
                ) {
                    return true
                }
            }
            false
        }.getOrDefault(false)
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            AppErrorLog.record("AppWindowHelper", "Impossible d'ouvrir les réglages d'accessibilité", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }

    /**
     * Liste uniquement les métadonnées légères (package + libellé), mises en cache temporairement
     * pour éviter de solliciter le PackageManager à chaque ouverture du panneau.
     */
    fun listLaunchableApps(context: Context, forceRefresh: Boolean = false): List<LaunchableAppInfo> {
        val now = System.currentTimeMillis()
        val cached = cachedAppList
        if (!forceRefresh && cached.isNotEmpty() && (now - cachedAppListTimestamp) < APP_LIST_CACHE_TTL_MS) {
            return cached
        }
        return runCatching {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            val apps = resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                    LaunchableAppInfo(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            cachedAppList = apps
            cachedAppListTimestamp = now
            apps
        }.onFailure {
            AppErrorLog.record("AppWindowHelper", "Lecture des applications installées impossible", it, ErrorSeverity.WARNING)
        }.getOrDefault(cached)
    }

    fun getCachedAppIcon(packageName: String): Bitmap? = synchronized(iconCacheLock) { iconCache[packageName] }

    /**
     * Charge une miniature d'icône (32dp max) à la demande et la stocke dans un cache LRU borné.
     * Évite de maintenir des dizaines de mégaoctets d'AdaptiveIconDrawables en RAM.
     */
    fun loadSmallAppIcon(context: Context, packageName: String): Bitmap? {
        getCachedAppIcon(packageName)?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val sizePx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt().coerceIn(24, 128)
            val bitmap = drawableToScaledBitmap(drawable, sizePx)
            synchronized(iconCacheLock) { iconCache[packageName] = bitmap }
            bitmap
        }.getOrNull()
    }

    private fun drawableToScaledBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= sizePx && src.height <= sizePx) {
                return src
            }
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun bringAppToForeground(context: Context, packageName: String): Boolean {
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return@runCatching false
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            context.startActivity(launchIntent)
            true
        }.onFailure {
            AppErrorLog.record("AppWindowHelper", "Ouverture app impossible ($packageName)", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }

    fun openUrlInBrowser(context: Context, rawUrl: String): Boolean {
        val url = extractNormalizedUrl(rawUrl) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            AppErrorLog.record("AppWindowHelper", "Ouverture URL impossible", it, ErrorSeverity.WARNING)
        }.getOrDefault(false)
    }
}
