package com.example.data.model

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
enum class AppLanguage(
    val tag: String,
    val nativeLabel: String,
    val isRtl: Boolean,
) {
    SYSTEM("", "Auto (Système)", false),
    FR("fr", "Français", false),
    EN("en", "English", false),
    AR("ar", "العربية", true);

    fun resolve(systemLanguage: String = Locale.getDefault().language): AppLanguage = when (this) {
        SYSTEM -> when (systemLanguage.lowercase()) {
            "ar" -> AR
            "en" -> EN
            else -> FR
        }
        else -> this
    }

    companion object {
        fun fromTag(tag: String?): AppLanguage = when (tag?.lowercase()?.take(2)) {
            "ar" -> AR
            "en" -> EN
            "fr" -> FR
            else -> SYSTEM
        }
    }
}

@Serializable
enum class BlockType(val labelFr: String) {
    NOTE("Note"),
    PROMPT("Prompt"),
    IDEA("Idée"),
    TASK("Tâche"),
    CODE("Code"),
    LINK("Lien"),
    AI_RESPONSE("Réponse IA"),
}

@Serializable
enum class SendStatus(val labelFr: String) {
    NOT_SENT("Pas envoyé"),
    SENT("Envoyé"),
}

@Serializable
enum class SendDestination(val labelFr: String) {
    GEMINI_STUDIO("Gemini Studio"),
    CHATGPT("ChatGPT"),
    CLAUDE("Claude"),
    OTHER("Autre"),
}

@Serializable
enum class ValidityStatus(val labelFr: String) {
    TO_VERIFY("À vérifier"),
    VALID("Valide"),
    INVALID("Non valide"),
}

@Serializable
enum class ProgressStatus(val labelFr: String) {
    TODO("À faire"),
    IN_PROGRESS("En cours"),
    DONE("Fait"),
}

@Serializable
enum class ProviderType(val labelFr: String) {
    OPENAI_COMPATIBLE("Compatible OpenAI"),
    ANTHROPIC("Anthropic (Messages)"),
}

@Serializable
enum class AiRoutingMode(val labelFr: String, val subtitleFr: String) {
    AUTO_CLOUD_FIRST("Auto (API → Local)", "Mode A d'abord, puis bascule auto vers Mode B"),
    LOCAL_FIRST("Local d'abord (Mode B)", "Modèles locaux d'abord, puis API perso"),
    CLOUD_ONLY("Mode A uniquement", "API personnalisée distante uniquement"),
    LOCAL_ONLY("Mode B uniquement", "Serveurs locaux sur téléphone/LAN uniquement"),
}

@Serializable
enum class ThemeMode(val labelFr: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre"),
}

@Serializable
enum class TextScaleOption(val labelFr: String, val factor: Float) {
    COMPACT("Compact (90 %)", 0.90f),
    NORMAL("Normal (100 %)", 1.00f),
    LARGE("Grand (115 %)", 1.15f),
    XLARGE("Très grand (130 %)", 1.30f),
}

@Serializable
enum class ThemePalette(
    val labelFr: String,
    val previewHex: Long,
    val subtitleFr: String,
    val previewSecondaryHex: Long = previewHex,
    val previewTertiaryHex: Long = previewHex,
) {
    INDIGO("Indigo Éditorial", 0xFF2B3A67L, "Papier chaud & indigo", 0xFF0E7C7BL, 0xFFC27A1EL),
    FOREST("Forêt Sauge", 0xFF1F6A52L, "Vert apaisant & minéral", 0xFF47725CL, 0xFFA86F23L),
    OCEAN("Océan Profond", 0xFF0E6480L, "Bleu pétrole & cyan", 0xFF2876A3L, 0xFFCE6A36L),
    AMBER("Ambre Studio", 0xFFB85D19L, "Sable chaud & terre cuite", 0xFF7D5D3BL, 0xFF1D7A74L),
    PLUM("Prune Nocturne", 0xFF5E3F8CL, "Violet ardoise & or doux", 0xFF8C4C78L, 0xFFB8791EL),
    MONO("Mono Carbone", 0xFF2E333CL, "Contraste sobre & net", 0xFF4E5664L, 0xFF0E7C7BL),
    CORAL("Corail Atelier", 0xFFBA4A4FL, "Rosé terre & crème", 0xFF7A5659L, 0xFF8C6226L),
    LAGOON("Lagune Menthe", 0xFF0B7A75L, "Turquoise vif & ardoise", 0xFF3A6A74L, 0xFFB56A2EL),
    SUNSET("Coucher d'ambre", 0xFFC4512DL, "Terre cuite & or rose", 0xFF8C5362L, 0xFFB57A1FL),
    NORD("Nordique Ardoise", 0xFF3E6487L, "Bleu givre & sauge", 0xFF4F7A70L, 0xFF9C6942L),
    EMERALD("Émeraude Jade", 0xFF047857L, "Jade vif & or mat", 0xFF0F766EL, 0xFFB45309L),
    ROSE("Quartz Rosé", 0xFFBE185DL, "Framboise & ardoise", 0xFF6D28D9L, 0xFFD97706L),
    SAPPHIRE("Saphir Royal", 0xFF1D4ED8L, "Bleu profond & or clair", 0xFF0284C7L, 0xFFD97706L),
    MOCHA("Moka Velours", 0xFF6D4C41L, "Brun chaud & ambre doux", 0xFF8D6E63L, 0xFFC57B27L),
    MIDNIGHT_GOLD("Or & Ébène", 0xFFB8860BL, "Obsidienne & or chaleureux", 0xFF1F3A52L, 0xFFD4AF37L),
    TERRACOTTA("Terracotta Soleil", 0xFFB84A27L, "Argile chaude & sauge", 0xFF4F6D5AL, 0xFFD9822BL),
    LAVENDER("Lavande Brume", 0xFF6B5B95L, "Violet doux & ardoise", 0xFF4B6B7EL, 0xFF9A6A4CL),
    PETROL_COPPER("Pétrole & Cuivre", 0xFF0F4C5CL, "Bleu canard & cuivre chaud", 0xFF5F6C5CL, 0xFFB56534L),
    BALTIC_SAND("Baltique & Sable", 0xFF2B5B6CL, "Mer du Nord & lin chaud", 0xFF6A6F5CL, 0xFFB08968L),
    CRIMSON_SLATE("Bordeaux & Ardoise", 0xFF7A2338L, "Bordeaux sobre & gris bleu", 0xFF3E4E5EL, 0xFFAE7C3CL),
    FJORD_PINE("Fjord & Pin", 0xFF1E5266L, "Bleu fjord & pin boréal", 0xFF3D6E5EL, 0xFFB8864BL),
    GRAPHITE_CITRUS("Graphite & Agrume", 0xFF374151L, "Ardoise mate & agrume doux", 0xFF0E7490L, 0xFFD97706L),
    AURORA_BOREALIS("Aurore Boréale", 0xFF059669L, "Vert boréal & bleu nuit", 0xFF0284C7L, 0xFF8B5CF6L),
    COPPER_DUSK("Crépuscule Cuivré", 0xFF9A3412L, "Cuivre profond & indigo", 0xFF4338CAL, 0xFFD97706L),
}

@Serializable
enum class FinalPromptLength(val labelFr: String, val guidance: String) {
    CONCISE("Concis", "Va droit à l'essentiel, dense et directement exploitable."),
    DETAILED("Détaillé", "Couvre chaque point de façon complète, structurée et précise."),
    TITANIC("Titanesque", "Exhaustif au maximum, n'omet aucun détail, cas limite, contrainte ni nuance."),
}

@Serializable
enum class FinalPromptDestination(val labelFr: String) {
    GEMINI_STUDIO("Gemini Studio"),
    GENERIC("Générique"),
    OTHER("Autre"),
}

enum class AiActionSlot(val key: String, val labelFr: String) {
    DEFAULT("default", "Action par défaut"),
    FAST("fast", "Rapide (résumer, titres, tags)"),
    FINAL_PROMPT("final_prompt", "Prompt final (puissant)"),
    ASSISTANT("assistant", "Assistant projet"),
    SPLIT("split", "Découpage de texte"),
}

@Serializable
enum class ClipboardCategory(
    val labelFr: String,
    val colorHex: Long,
    val suggestedBlockType: BlockType,
) {
    LINK("Liens", 0xFF0E6480L, BlockType.LINK),
    CODE("Code", 0xFF5E3F8CL, BlockType.CODE),
    PROMPT("Prompts", 0xFF2B3A67L, BlockType.PROMPT),
    CONTACT("Contact", 0xFF0B7A75L, BlockType.NOTE),
    TASK("Tâches", 0xFFB85D19L, BlockType.TASK),
    DATA("Données", 0xFF1F6A52L, BlockType.NOTE),
    NOTE("Textes", 0xFF64748BL, BlockType.NOTE),
}

@Serializable
enum class HomeQuickAction(
    val id: String,
    val labelFr: String,
    val subtitleFr: String,
) {
    COMPANION("companion", "Compagnon", "Ami actif, musique & commandes"),
    QUICK_PASTE("quick_paste", "Coller ici", "Créer un bloc depuis le presse-papiers"),
    NEW_PROJECT("new_project", "Nouveau projet", "Créer depuis un modèle"),
    CLIPBOARD("clipboard", "Presse-papiers", "Extraits capturés et classés"),
    SMART_POPUP("smart_popup", "Popup IA", "Outils contextuels intelligents"),
    THEMES("themes", "Thèmes", "24 palettes clair / sombre"),
    PROVIDERS("providers", "IA Mode A/B", "API perso & serveurs locaux"),
    WIKI("wiki", "Wiki", "Guides hors ligne et aide"),
    TRASH("trash", "Corbeille", "Blocs supprimés récupérables"),
    SETTINGS("settings", "Réglages", "Sauvegarde JSON & options"),
    OVERLAY_HUB("overlay_hub", "Bouton flottant", "Hub rapide & partage interne"),
    TEMPLATES("templates", "Modèles", "18 modèles de projet prêts à l'emploi"),
    PROMPT_PRESETS("presets", "Presets IA", "26 préréglages de prompts utiles");

    companion object {
        val DEFAULT_ORDER: List<String> = listOf(
            COMPANION.id,
            QUICK_PASTE.id,
            CLIPBOARD.id,
            SMART_POPUP.id,
            OVERLAY_HUB.id,
            THEMES.id,
            PROVIDERS.id,
            WIKI.id,
        )

        fun fromId(id: String): HomeQuickAction? = entries.firstOrNull { it.id == id }
    }
}

@Serializable
enum class PromptPresetCategory(val labelFr: String) {
    WRITING("Rédaction"),
    CODING("Code & Tech"),
    ANALYSIS("Analyse & Audit"),
    PLANNING("Planification"),
    TRANSLATION("Traduction"),
}

