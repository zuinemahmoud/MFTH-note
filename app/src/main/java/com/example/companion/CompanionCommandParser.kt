package com.example.companion

import com.example.data.i18n.label
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import java.text.Normalizer

enum class MusicControlAction {
    PAUSE,
    RESUME,
    NEXT,
    PREVIOUS,
    STOP,
    SHUFFLE,
}

sealed interface CompanionIntent {
    data class OpenApp(val query: String) : CompanionIntent
    data class OpenUrl(val urlOrQuery: String) : CompanionIntent
    data class PlayMusic(val query: String? = null) : CompanionIntent
    data class ControlMusic(val action: MusicControlAction) : CompanionIntent
    data class SetSleepTimer(val minutes: Int) : CompanionIntent
    data class Navigate(val route: CompanionCommandNavigation, val labelFr: String) : CompanionIntent {
        fun label(lang: AppLanguage): String = when (lang.resolve()) {
            AppLanguage.EN -> when (route) {
                CompanionCommandNavigation.Home -> "Home & projects"
                CompanionCommandNavigation.Clipboard -> "Clipboard"
                CompanionCommandNavigation.Providers -> "AI Providers"
                CompanionCommandNavigation.Settings -> "Settings"
                CompanionCommandNavigation.Templates -> "Templates"
                CompanionCommandNavigation.Wiki -> "Offline Wiki"
                CompanionCommandNavigation.Trash -> "Trash"
                CompanionCommandNavigation.About -> "About & diagnostic"
                CompanionCommandNavigation.AiActions -> "AI Actions & Presets"
                CompanionCommandNavigation.Companion -> "Companion"
                CompanionCommandNavigation.ScanDownloads -> "Scan Download folder"
            }
            AppLanguage.AR -> when (route) {
                CompanionCommandNavigation.Home -> "الرئيسية والمشاريع"
                CompanionCommandNavigation.Clipboard -> "الحافظة"
                CompanionCommandNavigation.Providers -> "مزودو الذكاء"
                CompanionCommandNavigation.Settings -> "الإعدادات"
                CompanionCommandNavigation.Templates -> "القوالب"
                CompanionCommandNavigation.Wiki -> "الدليل"
                CompanionCommandNavigation.Trash -> "سلة المهملات"
                CompanionCommandNavigation.About -> "حول والتشخيص"
                CompanionCommandNavigation.AiActions -> "إجراءات وقوالب الذكاء"
                CompanionCommandNavigation.Companion -> "الرفيق"
                CompanionCommandNavigation.ScanDownloads -> "فحص مجلد التنزيلات"
            }
            else -> labelFr
        }
    }
    data class SetTheme(val mode: ThemeMode? = null, val palette: ThemePalette? = null) : CompanionIntent
    data class CreateNoteBlock(val content: String) : CompanionIntent
    data object StartDictation : CompanionIntent
    data object StopDictation : CompanionIntent
    data object ScanDownloads : CompanionIntent
    data object ReadNotifications : CompanionIntent
    data object ReadClipboard : CompanionIntent
    data object CleanClipboard : CompanionIntent
    data object PasteClipboardToProject : CompanionIntent
    data object SummarizeProjects : CompanionIntent
    data object TellTime : CompanionIntent
    data object RunDiagnostic : CompanionIntent
    data object ConnectPrivateLm : CompanionIntent
    data class ToggleBubble(val enable: Boolean) : CompanionIntent
    data object Silence : CompanionIntent
    data object SurpriseMe : CompanionIntent
    data class Chat(val text: String) : CompanionIntent
}

/**
 * Analyseur d'intentions naturelles trilingue FR / EN / AR (100 % hors ligne & testable JVM)
 * permettant au Compagnon d'exécuter instantanément des actions concrètes dans l'app et sur Android.
 */
object CompanionCommandParser {

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val ARABIC_TASHKEEL = Regex("[\u064B-\u065F\u0670]")
    private val URL_REGEX = Regex("""(?:https?://|www\.)[^\s]+|[a-z0-9-]+\.[a-z]{2,}(?:/[^\s]*)?""", RegexOption.IGNORE_CASE)
    private val TIMER_REGEX = Regex("""(?:minuteur|minuterie|sleep timer|timer|arrete.*dans|coupe.*dans|pause.*dans|مؤقت|موقت)\s+(?:de\s+|for\s+|sur\s+)?(\d{1,3})""", RegexOption.IGNORE_CASE)

    fun normalize(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS.replace(decomposed, "")
            .replace(ARABIC_TASHKEEL, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ئ', 'ي')
            .replace('ؤ', 'و')
            .replace(Regex("\\s+"), " ")
    }

    fun parse(rawInput: String): CompanionIntent {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return CompanionIntent.Chat("")
        val norm = normalize(raw)

        // 1. Silence / Stop speech immediately (FR / EN / AR)
        if (norm in setOf(
                "silence", "tais toi", "chut", "arrete de parler", "stop voix", "stop lecture", "muet",
                "be quiet", "shut up", "stop talking", "stop speaking", "mute", "quiet",
                "صمت", "اسكت", "توقف عن الكلام", "اوقف الصوت", "كتم",
            )
        ) {
            return CompanionIntent.Silence
        }

        // 2. Spontaneous surprise / initiative (FR / EN / AR)
        if (norm.contains("surprends") || norm.contains("fais quelque chose") || norm.contains("initiative") || norm.contains("fais un truc") ||
            norm.contains("surprise me") || norm.contains("do something") ||
            norm.contains("فاجيني") || norm.contains("افعل شيا")
        ) {
            return CompanionIntent.SurpriseMe
        }

        // 2b. Stop dictation (check BEFORE StartDictation so "arrete dicter" never triggers StartDictation)
        if (isStopDictationPhrase(norm)) {
            return CompanionIntent.StopDictation
        }

        // 2c. Start continuous dictation mode (FR / EN / AR)
        if (norm in setOf(
                "dicter", "dicte", "mode dictee", "demarre la dictee", "commence la dictee",
                "commence a dicter", "enregistre ce que je dis", "lance la dictee",
                "dictate", "start dictation", "start dictating", "dictation mode",
                "املاء", "ابدا الاملاء", "وضع الاملاء", "سجل ما اقول",
            ) || norm.startsWith("commence a dicter") || norm.startsWith("demarre la dictee") ||
            norm.startsWith("start dictat")
        ) {
            return CompanionIntent.StartDictation
        }

        // 2d. Scan Download / music folder via zero-permission SAF picker (FR / EN / AR)
        if (norm.contains("scan download") || norm.contains("scanner download") ||
            norm.contains("scanne download") || norm.contains("scanne le dossier") ||
            norm.contains("scanner le dossier") || norm.contains("scanne mon dossier") ||
            norm.contains("scanner mon dossier") || norm.contains("scanner telechargement") ||
            norm.contains("scanne telechargement") || norm.contains("scanne ma musique") ||
            norm.contains("scanner ma musique") || norm.contains("scan downloads") ||
            norm.contains("scan my downloads") || norm.contains("scan music folder") ||
            norm.contains("scan my music") || norm.contains("scanne") && norm.contains("download") ||
            norm.contains("scanner") && norm.contains("download") ||
            norm.contains("افحص التنزيلات") || norm.contains("مسح مجلد التنزيلات") ||
            norm.contains("فحص مجلد التنزيلات") || norm.contains("افحص مجلد الموسيقي")
        ) {
            return CompanionIntent.ScanDownloads
        }

        // 3. Voice notifications (FR / EN / AR)
        if (((norm.contains("notif") || norm.contains("alerte") || norm.contains("rappel")) &&
                (norm.contains("dis") || norm.contains("lis") || norm.contains("annonce") || norm.contains("quels") || norm.contains("montre") || norm.contains("resume") ||
                    norm.contains("read") || norm.contains("tell") || norm.contains("show") || norm.contains("say"))) ||
            norm in setOf("notifications", "lire les notifications", "dire les notifications", "read notifications", "read notifs") ||
            norm.contains("الاشعارات") || norm.contains("اشعارات") && (norm.contains("اقرا") || norm.contains("قل") || norm.contains("عرض"))
        ) {
            return CompanionIntent.ReadNotifications
        }

        // 4. Music sleep timer (FR / EN / AR)
        TIMER_REGEX.find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { mins ->
            if (mins in 1..180) return CompanionIntent.SetSleepTimer(mins)
        }

        // 5. Music playback controls (FR / EN / AR)
        when {
            norm.contains("piste suivante") || norm.contains("musique suivante") || norm.contains("morceau suivant") || norm == "suivant" ||
                norm.contains("next track") || norm.contains("next song") || norm == "next" || norm == "skip" ||
                norm.contains("المقطع التالي") || norm.contains("الاغنية التالية") || norm == "التالي" ->
                return CompanionIntent.ControlMusic(MusicControlAction.NEXT)
            norm.contains("piste precedente") || norm.contains("musique precedente") || norm.contains("morceau precedent") || norm == "precedent" ||
                norm.contains("previous track") || norm.contains("previous song") || norm == "previous" || norm == "prev" ||
                norm.contains("المقطع السابق") || norm == "السابق" ->
                return CompanionIntent.ControlMusic(MusicControlAction.PREVIOUS)
            norm.contains("pause musique") || norm.contains("mets en pause") || norm.contains("arrete la musique") || norm == "pause" ||
                norm.contains("pause music") || norm.contains("pause the music") ||
                norm.contains("ايقاف موقت") || norm.contains("اوقف الموسيقي") ->
                return CompanionIntent.ControlMusic(MusicControlAction.PAUSE)
            norm.contains("stoppe la musique") || norm == "stop musique" || norm == "stop music" ||
                norm.contains("ايقاف الموسيقي") ->
                return CompanionIntent.ControlMusic(MusicControlAction.STOP)
            norm.contains("reprends la musique") || norm == "play" || norm == "resume music" || norm == "resume" ||
                norm.contains("استيناف الموسيقي") || norm.contains("اكمل الموسيقي") ->
                return CompanionIntent.ControlMusic(MusicControlAction.RESUME)
            norm.contains("mode aleatoire") || norm.contains("shuffle") || norm.contains("تشغيل عشوايي") ->
                return CompanionIntent.ControlMusic(MusicControlAction.SHUFFLE)
        }

        // 6. Play music / built-in ambiance (FR / EN / AR)
        if (norm.startsWith("joue") || norm.startsWith("mets de la musique") || norm.startsWith("lance la musique") ||
            norm.startsWith("mets la musique") || norm.startsWith("mets du") || norm.startsWith("mets de la") ||
            norm.contains("joue de la musique") || norm.contains("ambiance sonore") ||
            norm.startsWith("play ") || norm == "play music" || norm.contains("play some ") ||
            norm.startsWith("شغل موسيقي") || norm.startsWith("شغل اغنية") || norm.startsWith("تشغيل موسيقي") ||
            norm.contains("pluie douce") || norm.contains("soft rain") || norm.contains("مطر هادئ") ||
            norm.contains("lo-fi") || norm.contains("lofi")
        ) {
            val cleanedQuery = norm
                .removePrefix("joue moi ").removePrefix("joue ")
                .removePrefix("mets moi ").removePrefix("mets ").removePrefix("lance ")
                .removePrefix("de la musique ").removePrefix("de la musique")
                .removePrefix("la musique ").removePrefix("la musique")
                .removePrefix("de la ").removePrefix("du ")
                .removePrefix("play some ").removePrefix("play music ").removePrefix("play ")
                .removePrefix("شغل موسيقي ").removePrefix("شغل موسيقي")
                .removePrefix("تشغيل موسيقي ").removePrefix("تشغيل موسيقي")
                .trim()
                .takeIf { it.isNotBlank() && it !in setOf("musique", "music", "موسيقي") }
            return CompanionIntent.PlayMusic(cleanedQuery)
        }

        // 7. Create a note / block (FR / EN / AR)
        val notePrefixes = listOf(
            "note que ", "note ", "cree un bloc ", "ajoute un bloc ", "rappelle moi de ", "ecris ",
            "take a note ", "note that ", "add note ", "remember to ", "create block ", "write ",
            "سجل ملاحظة ", "اكتب ملاحظة ", "ملاحظة ", "اضف بطاقة ", "تذكر ان ",
        )
        for (prefix in notePrefixes) {
            val normPrefix = normalize(prefix)
            if (norm.startsWith(normPrefix)) {
                val offset = raw.indexOf(' ').let { firstSpace ->
                    // Extract cleanly after prefix word count so Arabic/accent lengths stay exact
                    val wordsInPrefix = prefix.trim().split(' ').size
                    val rawWords = raw.split(Regex("\\s+"))
                    if (rawWords.size > wordsInPrefix) rawWords.drop(wordsInPrefix).joinToString(" ").trim()
                    else if (firstSpace >= 0) raw.substring(firstSpace + 1).trim() else ""
                }
                if (offset.isNotBlank()) return CompanionIntent.CreateNoteBlock(offset)
            }
        }

        // 8. Clipboard actions (FR / EN / AR)
        if (norm.contains("presse papier") || norm.contains("presse-papier") || norm.contains("copie") ||
            norm.contains("clipboard") || norm.contains("الحافظة")
        ) {
            if (norm.contains("nettoie") || norm.contains("clean") || norm.contains("نظف")) {
                return CompanionIntent.CleanClipboard
            }
            if (norm.contains("colle") || norm.contains("enregistre") || norm.contains("paste") || norm.contains("save") || norm.contains("الصق")) {
                return CompanionIntent.PasteClipboardToProject
            }
            if (norm.contains("lis") || norm.contains("qu'y a") || norm.contains("contenu") || norm.contains("dis") ||
                norm.contains("read") || norm.contains("what") || norm.contains("show") ||
                norm.contains("اقرا") || norm.contains("ماذا") || norm.contains("محتوي")
            ) {
                return CompanionIntent.ReadClipboard
            }
        }

        // 9. Themes & dark/light mode (FR / EN / AR)
        if (norm.contains("mode sombre") || norm.contains("theme sombre") ||
            norm.contains("dark mode") || norm.contains("dark theme") ||
            norm.contains("الوضع الداكن") || norm.contains("الوضع الليلي")
        ) {
            return CompanionIntent.SetTheme(mode = ThemeMode.DARK)
        }
        if (norm.contains("mode clair") || norm.contains("theme clair") ||
            norm.contains("light mode") || norm.contains("light theme") ||
            norm.contains("الوضع الفاتح") || norm.contains("الوضع النهاري")
        ) {
            return CompanionIntent.SetTheme(mode = ThemeMode.LIGHT)
        }
        if (norm.contains("theme ") || norm.contains("palette ") || norm.contains("المظهر ")) {
            val matchedPalette = ThemePalette.entries.firstOrNull { pal ->
                val frKey = normalize(pal.labelFr).substringBefore(" ")
                val enKey = normalize(pal.label(AppLanguage.EN)).substringBefore(" ")
                val arKey = normalize(pal.label(AppLanguage.AR)).substringBefore(" ")
                norm.contains(frKey) || norm.contains(enKey) || norm.contains(arKey)
            }
            if (matchedPalette != null) return CompanionIntent.SetTheme(palette = matchedPalette)
        }

        // 10. Floating bubble toggle (FR / EN / AR)
        if (norm.contains("bulle") || norm.contains("bubble") || norm.contains("الفقاعة") || norm.contains("فقاعة")) {
            if (norm.contains("arrete") || norm.contains("desactive") || norm.contains("ferme") || norm.contains("cache") ||
                norm.contains("stop") || norm.contains("disable") || norm.contains("hide") || norm.contains("off") ||
                norm.contains("اوقف") || norm.contains("عطل") || norm.contains("اخف")
            ) {
                return CompanionIntent.ToggleBubble(false)
            }
            if (norm.contains("active") || norm.contains("lance") || norm.contains("allume") || norm.contains("ouvre") ||
                norm.contains("enable") || norm.contains("start") || norm.contains("open") || norm.contains("show") || norm.contains("on") ||
                norm.contains("فعل") || norm.contains("شغل") || norm.contains("افتح") || norm.contains("اظهر")
            ) {
                return CompanionIntent.ToggleBubble(true)
            }
        }

        // 11. Diagnostic, PrivateLM, Time, Project summary (FR / EN / AR)
        if (norm.contains("diagnostic") || norm.contains("auto-test") || norm.contains("etat systeme") ||
            norm.contains("run diagnostic") || norm.contains("system check") ||
            norm.contains("تشخيص") || norm.contains("فحص النظام")
        ) {
            return CompanionIntent.RunDiagnostic
        }
        if (norm.contains("privatelm") || norm.contains("connecte ia locale") || norm.contains("serveur local") ||
            norm.contains("connect local ai") || norm.contains("local server") ||
            norm.contains("الخادم المحلي") || norm.contains("ذكاء محلي")
        ) {
            return CompanionIntent.ConnectPrivateLm
        }
        if (norm.contains("quelle heure") || norm == "heure" || norm == "l'heure" ||
            norm.contains("what time") || norm == "time" ||
            norm.contains("كم الساعة") || norm == "الساعة" || norm == "الوقت"
        ) {
            return CompanionIntent.TellTime
        }
        if ((norm.contains("resume") || norm.contains("summarize") || norm.contains("summary") || norm.contains("لخص") || norm.contains("ملخص")) &&
            (norm.contains("projet") || norm.contains("journee") || norm.contains("bloc") || norm.contains("tache") ||
                norm.contains("project") || norm.contains("block") || norm.contains("task") ||
                norm.contains("مشاريع") || norm.contains("مشروع") || norm.contains("بطاقة"))
        ) {
            return CompanionIntent.SummarizeProjects
        }

        // 12. Open module, website, or installed app (FR / EN / AR)
        val openPrefixes = listOf(
            "ouvre ", "lance ", "va sur ", "affiche ",
            "open ", "launch ", "go to ", "show ",
            "افتح ", "شغل ", "اذهب الي ", "اعرض ",
        )
        val matchedOpenPrefix = openPrefixes.firstOrNull { norm.startsWith(it) }
        if (matchedOpenPrefix != null) {
            val target = norm
                .removePrefix(matchedOpenPrefix)
                .removePrefix("l'application ").removePrefix("l'app ")
                .removePrefix("application ").removePrefix("app ")
                .removePrefix("the app ").removePrefix("the ")
                .removePrefix("تطبيق ")
                .removePrefix("le ").removePrefix("la ").removePrefix("les ")
                .trim()

            when {
                target.contains("projet") || target.contains("accueil") || target.contains("project") || target.contains("home") ||
                    target.contains("المشاريع") || target.contains("الرئيسية") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Home, "Accueil & projets")
                target.contains("presse") || target.contains("clipboard") || target.contains("الحافظة") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Clipboard, "Presse-papiers")
                target.contains("fournisseur") || target.contains("modele ia") || target == "ia" ||
                    target.contains("provider") || target == "ai" || target.contains("مزود") || target.contains("الذكاء") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Providers, "Fournisseurs IA")
                (target.contains("reglage") || target.contains("parametre") || target.contains("setting") || target.contains("اعدادات")) &&
                    !norm.contains("telephone") && !norm.contains("android") && !norm.contains("phone") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Settings, "Réglages")
                target.contains("wiki") || target.contains("guide") || target.contains("aide") ||
                    target.contains("help") || target.contains("الدليل") || target.contains("مساعدة") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Wiki, "Wiki hors ligne")
                target.contains("corbeille") || target.contains("trash") || target.contains("المهملات") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Trash, "Corbeille")
                target.contains("modele") || target.contains("template") || target.contains("قوالب") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Templates, "Modèles")
                target.contains("action ia") || target.contains("preset") || target.contains("اجراءات") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.AiActions, "Actions & Presets IA")
                target.contains("propos") || target.contains("about") || target.contains("حول") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.About, "À propos & diagnostic")
            }

            URL_REGEX.find(target)?.value?.let { url ->
                return CompanionIntent.OpenUrl(url)
            }

            if (target.isNotBlank()) {
                return CompanionIntent.OpenApp(target)
            }
        }

        // Quick web search (FR / EN / AR)
        val searchPrefixes = listOf("cherche ", "search ", "google ", "ابحث عن ", "ابحث ")
        for (sp in searchPrefixes) {
            if (norm.startsWith(sp) && norm.length > sp.length) {
                val words = sp.trim().split(' ').size
                val q = raw.split(Regex("\\s+")).drop(words).joinToString(" ").trim()
                if (q.isNotBlank()) {
                    return CompanionIntent.OpenUrl("https://www.google.com/search?q=${q.replace(" ", "+")}")
                }
            }
        }

        return CompanionIntent.Chat(raw)
    }

    fun isStopDictationPhrase(rawOrNorm: String): Boolean {
        val norm = normalize(rawOrNorm)
        return norm.contains("arrete dicter") ||
            norm.contains("arrete de dicter") ||
            norm.contains("arrete la dictee") ||
            norm.contains("arreter dicter") ||
            norm.contains("arreter la dictee") ||
            norm.contains("stop dicter") ||
            norm.contains("stop dictee") ||
            norm.contains("stop dictating") ||
            norm.contains("stop dictation") ||
            norm.contains("end dictation") ||
            norm.contains("finish dictation") ||
            norm.contains("termine la dictee") ||
            norm.contains("fin de dictee") ||
            norm.contains("توقف عن الاملاء") ||
            norm.contains("انهي الاملاء") ||
            norm.contains("ايقاف الاملاء") ||
            norm.contains("اوقف الاملاء")
    }
}
