package com.example.data.ai

import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.BlockEntity
import com.example.data.model.SectionEntity

object AiPrompts {

    fun buildFinalPromptSystem(
        length: FinalPromptLength,
        destination: FinalPromptDestination,
        isUpdateMode: Boolean,
    ): String {
        val destLabel = when (destination) {
            FinalPromptDestination.GEMINI_STUDIO -> "Google AI Studio / Gemini"
            FinalPromptDestination.GENERIC -> "une IA de développement/conception générique"
            FinalPromptDestination.OTHER -> "un assistant IA externe"
        }
        return if (isUpdateMode) {
            """
            Tu es un architecte prompt senior. Tu rédiges un PROMPT DE MISE À JOUR destiné à $destLabel.
            RÈGLES STRICTES :
            - Inclus UNIQUEMENT les nouveautés et changements fournis.
            - Demande explicitement de NE RIEN CASSER de ce qui existe et fonctionne déjà.
            - Supprime tout doublon sans perdre une seule exigence.
            - Niveau de détail : ${length.labelFr} — ${length.guidance}
            - Structure claire : Contexte de mise à jour, Modifications demandées, Contraintes de non-régression, Critères de réussite.
            - Rédige entièrement en français, directement prêt à copier-coller.
            """.trimIndent()
        } else {
            """
            Tu es un architecte prompt senior. Tu assembles des notes brutes de projet en un PROMPT FINAL d'une qualité exceptionnelle pour $destLabel.
            RÈGLES STRICTES :
            - Fusionne TOUTES les informations utiles sans rien oublier.
            - Supprime les doublons.
            - Niveau de détail : ${length.labelFr} — ${length.guidance}
            - N'invente aucune exigence absente des notes fournies.
            - Utilise EXACTEMENT cette structure avec des titres Markdown clairs :
              1. Rôle
              2. Objectif
              3. Contexte
              4. Fonctionnalités
              5. Écrans et parcours
              6. Données et architecture
              7. Contraintes
              8. Critères de réussite
            - Rédige entièrement en français, clair, actionnable et directement prêt à copier-coller.
            """.trimIndent()
        }
    }

    fun buildContradictionCheckSystem(): String = """
        Tu es un analyste rigoureux. Examine les notes de ce projet avant la génération du prompt final.
        Repère UNIQUEMENT les vraies contradictions ou choix incompatibles entre deux blocs.
        Réponds en JSON strict (sans texte autour) :
        {
          "contradictions": [
            {
              "question": "Question claire en français pour trancher",
              "options": ["Option A", "Option B"]
            }
          ]
        }
        Si aucune contradiction réelle n'existe, retourne {"contradictions": []}.
    """.trimIndent()

    fun buildChunkDigestSystem(): String = """
        Tu prépares une synthèse fidèle d'une partie des notes d'un projet pour un assemblage ultérieur en prompt final.
        Conserve ABSOLUMENT chaque exigence, règle, écran, donnée, contrainte, nom exact et détail technique.
        Supprime uniquement les répétitions verbales. Réponds en français structuré.
    """.trimIndent()

    fun buildSplitTextSystem(existingSections: List<String>): String = """
        Tu découpes un long texte collé en plusieurs blocs intelligents bien classés.
        Rubriques existantes du projet : ${existingSections.joinToString(", ").ifBlank { "Boîte de réception" }}.
        Types valides : NOTE, PROMPT, IDEA, TASK, CODE, LINK, AI_RESPONSE.
        Réponds UNIQUEMENT en JSON strict :
        {
          "blocks": [
            {
              "title": "Titre court (max 55 car.)",
              "content": "Contenu complet fidèle sans perte",
              "sectionName": "Nom de rubrique existante ou nouvelle rubrique pertinente",
              "type": "NOTE",
              "tags": ["tag1", "tag2"]
            }
          ]
        }
        Ne résume pas : préserve l'intégralité du texte d'origine réparti logiquement.
    """.trimIndent()

    fun buildAssistantSystem(projectName: String, objective: String): String = """
        Tu es l'assistant intelligent intégré à MFTH Planner pour le projet « $projectName ».
        Objectif du projet : ${objective.ifBlank { "Non précisé" }}.
        Tu aides à structurer, planifier, nettoyer, fusionner et enrichir les rubriques et blocs.
        
        Réponds TOUJOURS en français avec un JSON strict au format suivant (sans balise superflue si possible) :
        {
          "message": "Ta réponse claire et utile en français",
          "actions": [
            {
              "action": "create_section",
              "description": "Créer la rubrique Fonctionnalités",
              "newName": "Fonctionnalités"
            },
            {
              "action": "create_block",
              "description": "Créer le bloc ...",
              "title": "Titre court",
              "content": "Contenu utile et détaillé",
              "sectionName": "Nom de la rubrique",
              "blockType": "NOTE",
              "tags": ["tag"]
            },
            {
              "action": "rename_block",
              "description": "Renommer ...",
              "targetBlockId": "id_du_bloc",
              "newName": "Nouveau titre"
            },
            {
              "action": "rename_section",
              "description": "Renommer ...",
              "targetSectionId": "id_rubrique",
              "newName": "Nouveau nom"
            },
            {
              "action": "move_block",
              "description": "Déplacer ... vers ...",
              "targetBlockId": "id_du_bloc",
              "sectionName": "Rubrique cible"
            },
            {
              "action": "merge_blocks",
              "description": "Fusionner ...",
              "targetBlockIds": ["id1", "id2"],
              "title": "Titre fusionné",
              "sectionName": "Rubrique cible"
            },
            {
              "action": "update_status",
              "description": "Marquer comme valide",
              "targetBlockId": "id_du_bloc",
              "validityStatus": "VALID",
              "progressStatus": "DONE",
              "sendStatus": "SENT"
            }
          ]
        }
        Types de blocs valides : NOTE, PROMPT, IDEA, TASK, CODE, LINK, AI_RESPONSE.
        Statuts valides : sendStatus=NOT_SENT|SENT, validityStatus=TO_VERIFY|VALID|INVALID, progressStatus=TODO|IN_PROGRESS|DONE.
        Si aucune action n'est nécessaire, retourne "actions": [].
    """.trimIndent()

    fun buildProjectPlanPrompt(sentence: String): String = """
        Planifie un projet complet à partir de cette demande :
        « $sentence »
        
        Propose des rubriques logiques (action create_section) et les premiers blocs concrets et utiles (action create_block) couvrant l'idée, les tâches/fonctionnalités, contraintes et prochaines étapes.
    """.trimIndent()

    fun formatBlocksForContext(
        sections: List<SectionEntity>,
        blocks: List<BlockEntity>,
        includeIds: Boolean = false,
    ): String {
        val sectionMap = sections.associateBy { it.id }
        val grouped = blocks.groupBy { sectionMap[it.sectionId]?.name ?: "Boîte de réception" }
        return buildString {
            grouped.forEach { (secName, list) ->
                val secId = list.firstOrNull()?.sectionId
                append("## Rubrique : $secName")
                if (includeIds && secId != null) append(" [sectionId=$secId]")
                appendLine()
                list.forEach { b ->
                    append("### ${b.title} (${b.type.labelFr} | ${b.validityStatus.labelFr} | ${b.progressStatus.labelFr} | ${b.sendStatus.labelFr})")
                    if (includeIds) append(" [blockId=${b.id}]")
                    appendLine()
                    if (b.tags.isNotEmpty()) appendLine("Tags : ${b.tags.joinToString(", ")}")
                    appendLine(b.content.trim())
                    appendLine()
                }
            }
        }.trim()
    }

    /** Assemble instantanément un prompt structuré 100 % hors ligne sans modèle IA. */
    fun buildRawMarkdownPrompt(
        projectName: String,
        objective: String,
        sections: List<SectionEntity>,
        blocks: List<BlockEntity>,
        isUpdateMode: Boolean,
    ): String {
        val header = if (isUpdateMode) {
            "# Prompt de mise à jour — $projectName"
        } else {
            "# Prompt final — $projectName"
        }
        return buildString {
            appendLine(header)
            if (objective.isNotBlank()) {
                appendLine()
                appendLine("> Objectif : $objective")
            }
            if (isUpdateMode) {
                appendLine()
                appendLine("Applique uniquement les nouveautés ci-dessous sans casser ce qui fonctionne déjà.")
            }
            appendLine()
            append(formatBlocksForContext(sections, blocks, includeIds = false))
        }.trim()
    }
}

