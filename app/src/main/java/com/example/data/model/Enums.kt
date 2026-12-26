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
