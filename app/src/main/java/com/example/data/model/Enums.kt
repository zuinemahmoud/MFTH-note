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
enum class ThemePalette(val labelFr: String, val previewHex: Long, val subtitleFr: String) {
    INDIGO("Indigo Éditorial", 0xFF2B3A67L, "Papier chaud & indigo"),
    FOREST("Forêt Sauge", 0xFF1F6A52L, "Vert apaisant & minéral"),
    OCEAN("Océan Profond", 0xFF0E6480L, "Bleu pétrole & cyan"),
    AMBER("Ambre Studio", 0xFFB85D19L, "Sable chaud & terre cuite"),
    PLUM("Prune Nocturne", 0xFF5E3F8CL, "Violet ardoise & or doux"),
    MONO("Mono Carbone", 0xFF2E333CL, "Contraste sobre & net"),
    CORAL("Corail Atelier", 0xFFBA4A4FL, "Rosé terre & crème"),
    LAGOON("Lagune Menthe", 0xFF0B7A75L, "Turquoise vif & ardoise"),
    SUNSET("Coucher d'ambre", 0xFFC4512DL, "Terre cuite & or rose"),
    NORD("Nordique Ardoise", 0xFF3E6487L, "Bleu givre & sauge"),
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

