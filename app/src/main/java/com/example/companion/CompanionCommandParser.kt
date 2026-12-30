package com.example.companion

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
    data class Navigate(val route: CompanionCommandNavigation, val labelFr: String) : CompanionIntent
    data class SetTheme(val mode: ThemeMode? = null, val palette: ThemePalette? = null) : CompanionIntent
    data class CreateNoteBlock(val content: String) : CompanionIntent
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
 * Analyseur d'intentions naturelles en français (100 % hors ligne & testable JVM)
 * permettant au Compagnon d'exécuter instantanément des actions concrètes dans l'app et sur Android.
 */
object CompanionCommandParser {

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val URL_REGEX = Regex("""(?:https?://|www\.)[^\s]+|[a-z0-9-]+\.[a-z]{2,}(?:/[^\s]*)?""", RegexOption.IGNORE_CASE)
    private val TIMER_REGEX = Regex("""(?:minuteur|timer|arrete.*dans|coupe.*dans|pause.*dans)\s+(\d{1,3})""", RegexOption.IGNORE_CASE)

    fun normalize(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS.replace(decomposed, "").replace(Regex("\\s+"), " ")
    }

    fun parse(rawInput: String): CompanionIntent {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return CompanionIntent.Chat("")
        val norm = normalize(raw)

        // 1. Silence / arrêt vocal immédiat
        if (norm in setOf("silence", "tais toi", "chut", "arrete de parler", "stop voix", "stop lecture", "muet")) {
            return CompanionIntent.Silence
        }

        // 2. Initiative spontanée sur demande
        if (norm.contains("surprends") || norm.contains("fais quelque chose") || norm.contains("initiative") || norm.contains("fais un truc")) {
            return CompanionIntent.SurpriseMe
        }

        // 3. Notifications vocales
        if ((norm.contains("notif") || norm.contains("alerte") || norm.contains("rappel")) &&
            (norm.contains("dis") || norm.contains("lis") || norm.contains("annonce") || norm.contains("quels") || norm.contains("montre") || norm.contains("resume"))
        ) {
            return CompanionIntent.ReadNotifications
        }
        if (norm == "notifications" || norm == "lire les notifications" || norm == "dire les notifications") {
            return CompanionIntent.ReadNotifications
        }

        // 4. Minuterie musicale
        TIMER_REGEX.find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { mins ->
            if (mins in 1..180) return CompanionIntent.SetSleepTimer(mins)
        }

        // 5. Contrôles de lecture musicale
        when {
            norm.contains("piste suivante") || norm.contains("musique suivante") || norm.contains("morceau suivant") || norm == "suivant" ->
                return CompanionIntent.ControlMusic(MusicControlAction.NEXT)
            norm.contains("piste precedente") || norm.contains("musique precedente") || norm.contains("morceau precedent") || norm == "precedent" ->
                return CompanionIntent.ControlMusic(MusicControlAction.PREVIOUS)
            norm.contains("pause musique") || norm.contains("mets en pause") || norm.contains("arrete la musique") || norm == "pause" ->
                return CompanionIntent.ControlMusic(MusicControlAction.PAUSE)
            norm.contains("stoppe la musique") || norm == "stop musique" ->
                return CompanionIntent.ControlMusic(MusicControlAction.STOP)
            norm.contains("reprends la musique") || norm == "play" ->
                return CompanionIntent.ControlMusic(MusicControlAction.RESUME)
            norm.contains("mode aleatoire") || norm.contains("shuffle") ->
                return CompanionIntent.ControlMusic(MusicControlAction.SHUFFLE)
        }

        // 6. Jouer de la musique / ambiance
        if (norm.startsWith("joue") || norm.startsWith("mets de la musique") || norm.startsWith("lance la musique") ||
            norm.startsWith("mets la musique") || norm.startsWith("mets du") || norm.startsWith("mets de la") ||
            norm.contains("joue de la musique") || norm.contains("ambiance sonore") ||
            norm.contains("pluie douce") || norm.contains("lo-fi") || norm.contains("lofi")
        ) {
            val cleanedQuery = norm
                .removePrefix("joue moi ")
                .removePrefix("joue ")
                .removePrefix("mets moi ")
                .removePrefix("mets ")
                .removePrefix("lance ")
                .removePrefix("de la musique ")
                .removePrefix("de la musique")
                .removePrefix("la musique ")
                .removePrefix("la musique")
                .removePrefix("de la ")
                .removePrefix("du ")
                .trim()
                .takeIf { it.isNotBlank() && it != "musique" }
            return CompanionIntent.PlayMusic(cleanedQuery)
        }

        // 7. Créer un bloc / prendre une note
        val notePrefixes = listOf("note que ", "note ", "cree un bloc ", "ajoute un bloc ", "rappelle moi de ", "ecris ")
        for (prefix in notePrefixes) {
            if (norm.startsWith(prefix) && raw.length > prefix.length) {
                val content = raw.substring(prefix.length).trim()
                if (content.isNotBlank()) return CompanionIntent.CreateNoteBlock(content)
            }
        }

        // 8. Presse-papiers
        if (norm.contains("presse papier") || norm.contains("presse-papier") || norm.contains("copie")) {
            if (norm.contains("nettoie")) return CompanionIntent.CleanClipboard
            if (norm.contains("colle") || norm.contains("enregistre")) return CompanionIntent.PasteClipboardToProject
            if (norm.contains("lis") || norm.contains("qu'y a") || norm.contains("contenu") || norm.contains("dis")) {
                return CompanionIntent.ReadClipboard
            }
        }

        // 9. Thèmes & apparence
        if (norm.contains("mode sombre") || norm.contains("theme sombre")) {
            return CompanionIntent.SetTheme(mode = ThemeMode.DARK)
        }
        if (norm.contains("mode clair") || norm.contains("theme clair")) {
            return CompanionIntent.SetTheme(mode = ThemeMode.LIGHT)
        }
        if (norm.contains("theme ")) {
            val matchedPalette = ThemePalette.entries.firstOrNull {
                norm.contains(normalize(it.labelFr).substringBefore(" "))
            }
            if (matchedPalette != null) return CompanionIntent.SetTheme(palette = matchedPalette)
        }

        // 10. Bulle flottante
        if (norm.contains("bulle")) {
            if (norm.contains("arrete") || norm.contains("desactive") || norm.contains("ferme") || norm.contains("cache")) {
                return CompanionIntent.ToggleBubble(false)
            }
            if (norm.contains("active") || norm.contains("lance") || norm.contains("allume") || norm.contains("ouvre")) {
                return CompanionIntent.ToggleBubble(true)
            }
        }

        // 11. Diagnostic & PrivateLM & Projets & Heure
        if (norm.contains("diagnostic") || norm.contains("auto-test") || norm.contains("etat systeme")) {
            return CompanionIntent.RunDiagnostic
        }
        if (norm.contains("privatelm") || norm.contains("connecte ia locale") || norm.contains("serveur local")) {
            return CompanionIntent.ConnectPrivateLm
        }
        if (norm.contains("quelle heure") || norm == "heure" || norm == "l'heure") {
            return CompanionIntent.TellTime
        }
        if (norm.contains("resume") && (norm.contains("projet") || norm.contains("journee") || norm.contains("bloc") || norm.contains("tache"))) {
            return CompanionIntent.SummarizeProjects
        }

        // 12. Ouvrir un module interne ou un site web ou une application installée
        if (norm.startsWith("ouvre ") || norm.startsWith("lance ") || norm.startsWith("va sur ") || norm.startsWith("affiche ")) {
            val target = norm
                .removePrefix("ouvre ")
                .removePrefix("lance ")
                .removePrefix("va sur ")
                .removePrefix("affiche ")
                .removePrefix("l'application ")
                .removePrefix("l'app ")
                .removePrefix("application ")
                .removePrefix("app ")
                .removePrefix("le ")
                .removePrefix("la ")
                .removePrefix("les ")
                .trim()

            when {
                target.contains("projet") || target.contains("accueil") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Home, "Accueil & projets")
                target.contains("presse") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Clipboard, "Presse-papiers")
                target.contains("fournisseur") || target.contains("modele ia") || target == "ia" ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Providers, "Fournisseurs IA")
                target.contains("reglage") || target.contains("parametre") && !norm.contains("telephone") && !norm.contains("android") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Settings, "Réglages")
                target.contains("wiki") || target.contains("guide") || target.contains("aide") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Wiki, "Wiki hors ligne")
                target.contains("corbeille") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Trash, "Corbeille")
                target.contains("modele") || target.contains("template") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.Templates, "Modèles")
                target.contains("action ia") || target.contains("preset") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.AiActions, "Actions & Presets IA")
                target.contains("propos") ->
                    return CompanionIntent.Navigate(CompanionCommandNavigation.About, "À propos & diagnostic")
            }

            URL_REGEX.find(target)?.value?.let { url ->
                return CompanionIntent.OpenUrl(url)
            }

            if (target.isNotBlank()) {
                return CompanionIntent.OpenApp(target)
            }
        }

        // Recherche web rapide ("cherche ...")
        if (norm.startsWith("cherche ") && raw.length > 8) {
            val q = raw.substring(8).trim()
            if (q.isNotBlank()) {
                return CompanionIntent.OpenUrl("https://www.google.com/search?q=${q.replace(" ", "+")}")
            }
        }

        return CompanionIntent.Chat(raw)
    }
}
