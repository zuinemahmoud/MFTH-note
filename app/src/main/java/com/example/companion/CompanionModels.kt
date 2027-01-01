package com.example.companion

import kotlinx.serialization.Serializable

@Serializable
enum class CompanionPersonality(
    val labelFr: String,
    val taglineFr: String,
) {
    WARM_FRIEND("Ami chaleureux", "Bienveillant, spontané et attentif à ton rythme"),
    COACH("Coach dynamique", "Motivant, orienté action et focus"),
    ZEN("Calme & zen", "Doux, apaisant et minimaliste"),
    TECH_GEEK("Complice tech", "Curieux, malin et passionné d'outils"),
}

enum class CompanionMood(val labelFr: String) {
    HAPPY("Joyeux"),
    CURIOUS("Curieux"),
    FOCUSED("Concentré"),
    EXCITED("Enthousiaste"),
    CHILL("Détendu"),
    ALERT("Vigilant"),
}

@Serializable
enum class MusicRepeatMode(val labelFr: String) {
    OFF("Pas de répétition"),
    ALL("Répéter la liste"),
    ONE("Répéter la piste"),
}

enum class AmbientSoundPreset(
    val id: String,
    val titleFr: String,
    val subtitleFr: String,
) {
    RAIN_SOFT("ambient_rain", "Pluie douce", "Ambiance naturelle apaisante"),
    LOFI_FOCUS("ambient_lofi", "Focus Lo-Fi", "Ondes chaudes pour travailler"),
    WARM_DRONE("ambient_zen", "Halo Zen", "Résonance harmonique calme"),
    NIGHT_CHIMES("ambient_night", "Nuit étoilée", "Tintements doux et lents"),
}

@Serializable
data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String = "Piste locale",
    val uriString: String = "",
    val durationMs: Long = 0L,
    val ambientPresetName: String? = null,
) {
    val isAmbient: Boolean get() = !ambientPresetName.isNullOrBlank()
}

enum class CompanionActionKind {
    NONE,
    OPEN_APPS,
    OPEN_MUSIC,
    TOGGLE_MUSIC,
    NEXT_TRACK,
    OPEN_CLIPBOARD,
    OPEN_PROVIDERS,
    OPEN_PROJECTS,
    OPEN_TEMPLATES,
    OPEN_AI_ACTIONS,
    OPEN_SETTINGS,
    OPEN_DIAGNOSTIC,
    READ_NOTIFICATIONS,
    CONNECT_PRIVATELM,
    PAUSE_AUTONOMOUS,
}

data class CompanionThought(
    val id: String,
    val text: String,
    val mood: CompanionMood,
    val categoryLabel: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionLabel: String? = null,
    val actionKind: CompanionActionKind = CompanionActionKind.NONE,
)

data class CompanionChatMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val executedActionSummary: String? = null,
)

data class CompanionActivityEntry(
    val id: String,
    val title: String,
    val detail: String,
    val category: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface CompanionCommandNavigation {
    data object Home : CompanionCommandNavigation
    data object Clipboard : CompanionCommandNavigation
    data object Providers : CompanionCommandNavigation
    data object Settings : CompanionCommandNavigation
    data object Templates : CompanionCommandNavigation
    data object Wiki : CompanionCommandNavigation
    data object Trash : CompanionCommandNavigation
    data object About : CompanionCommandNavigation
    data object AiActions : CompanionCommandNavigation
    data object Companion : CompanionCommandNavigation
    data object ScanDownloads : CompanionCommandNavigation
}

sealed interface DictationState {
    data object Idle : DictationState
    data class Recording(val segments: List<String>) : DictationState {
        val fullText: String get() = segments.joinToString("\n").trim()
        val wordCount: Int
            get() = fullText.split(Regex("\\s+")).count { it.isNotBlank() }
    }
    data class AwaitingTitle(
        val content: String,
        val suggestedTitle: String,
        val rawContent: String = content,
        val aiCleaned: Boolean = false,
    ) : DictationState
}

@Serializable
data class CompanionMemoryEntry(
    val id: String,
    val text: String,
    val category: String = "pref",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class MusicPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
)
