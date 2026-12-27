package com.example.data.model

import kotlinx.serialization.Serializable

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
enum class ThemeMode(val labelFr: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre"),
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

