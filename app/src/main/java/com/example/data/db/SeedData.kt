package com.example.data.db

import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.TemplateSectionDef
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Données de référence intégrées (modèles de projet et actions IA par défaut).
 * Aucun faux projet ni faux bloc n'est créé.
 */
object SeedData {
    private val json = Json

    val defaultTemplates: List<ProjectTemplateEntity> by lazy {
        listOf(
            ProjectTemplateEntity(
                id = "tpl_app",
                name = "Application / APK",
                description = "Concevoir une application mobile complète, de l'idée à la publication.",
                iconKey = "android",
                colorHex = 0xFF2B3A67L,
                isBuiltIn = true,
                sortOrder = 0,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Idée", 0xFF2B3A67L),
                        TemplateSectionDef("Fonctionnalités", 0xFF0E7C7BL),
                        TemplateSectionDef("Écrans et design", 0xFF6B4C9AL),
                        TemplateSectionDef("Données et API", 0xFF1565C0L),
                        TemplateSectionDef("Bugs et corrections", 0xFFC62828L),
                        TemplateSectionDef("Prompts finaux", 0xFFC96A1BL, isFinalPrompts = true),
                        TemplateSectionDef("Publication", 0xFF1E7E4AL),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_web",
                name = "Site web",
                description = "Architecture, pages, contenu, SEO et mise en ligne d'un site.",
                iconKey = "web",
                colorHex = 0xFF0E7C7BL,
                isBuiltIn = true,
                sortOrder = 1,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Vision & cible", 0xFF0E7C7BL),
                        TemplateSectionDef("Pages & parcours", 0xFF2B3A67L),
                        TemplateSectionDef("Design & marque", 0xFF6B4C9AL),
                        TemplateSectionDef("Contenu & SEO", 0xFFC96A1BL),
                        TemplateSectionDef("Technique & intégrations", 0xFF1565C0L),
                        TemplateSectionDef("Prompts finaux", 0xFF1E7E4AL, isFinalPrompts = true),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_event",
                name = "Événement",
                description = "Programme, logistique, invités, communication et budget.",
                iconKey = "event",
                colorHex = 0xFFC96A1BL,
                isBuiltIn = true,
                sortOrder = 2,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Concept & objectifs", 0xFFC96A1BL),
                        TemplateSectionDef("Programme", 0xFF2B3A67L),
                        TemplateSectionDef("Logistique & lieu", 0xFF0E7C7BL),
                        TemplateSectionDef("Invités & communication", 0xFF6B4C9AL),
                        TemplateSectionDef("Budget", 0xFF1E7E4AL),
                        TemplateSectionDef("Prompts finaux", 0xFF1565C0L, isFinalPrompts = true),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_trip",
                name = "Voyage",
                description = "Itinéraire, hébergements, transports, réservations et valise.",
                iconKey = "flight",
                colorHex = 0xFF1565C0L,
                isBuiltIn = true,
                sortOrder = 3,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Idées & envies", 0xFF1565C0L),
                        TemplateSectionDef("Itinéraire jour par jour", 0xFF0E7C7BL),
                        TemplateSectionDef("Transports & hébergements", 0xFF2B3A67L),
                        TemplateSectionDef("Activités & adresses", 0xFFC96A1BL),
                        TemplateSectionDef("Documents & valise", 0xFF1E7E4AL),
                        TemplateSectionDef("Prompts finaux", 0xFF6B4C9AL, isFinalPrompts = true),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_content",
                name = "Contenu",
                description = "Vidéos, articles, scripts, calendrier éditorial et publication.",
                iconKey = "edit",
                colorHex = 0xFF6B4C9AL,
                isBuiltIn = true,
                sortOrder = 4,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Idées & sujets", 0xFF6B4C9AL),
                        TemplateSectionDef("Recherches & sources", 0xFF1565C0L),
                        TemplateSectionDef("Plan & scripts", 0xFF2B3A67L),
                        TemplateSectionDef("Visuels & miniatures", 0xFFC96A1BL),
                        TemplateSectionDef("Diffusion & suivi", 0xFF1E7E4AL),
                        TemplateSectionDef("Prompts finaux", 0xFF0E7C7BL, isFinalPrompts = true),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_business",
                name = "Business",
                description = "Offre, marché, stratégie commerciale, finances et opérations.",
                iconKey = "business",
                colorHex = 0xFF1E7E4AL,
                isBuiltIn = true,
                sortOrder = 5,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Offre & proposition de valeur", 0xFF1E7E4AL),
                        TemplateSectionDef("Marché & concurrence", 0xFF2B3A67L),
                        TemplateSectionDef("Acquisition & ventes", 0xFFC96A1BL),
                        TemplateSectionDef("Finances & tarifs", 0xFF0E7C7BL),
                        TemplateSectionDef("Opérations & risques", 0xFFC62828L),
                        TemplateSectionDef("Prompts finaux", 0xFF1565C0L, isFinalPrompts = true),
                    )
                ),
            ),
            ProjectTemplateEntity(
                id = "tpl_free",
                name = "Projet libre",
                description = "Structure minimale prête à être personnalisée librement.",
                iconKey = "note",
                colorHex = 0xFF52606DL,
                isBuiltIn = true,
                sortOrder = 6,
                sectionsJson = json.encodeToString(
                    listOf(
                        TemplateSectionDef("Notes générales", 0xFF2B3A67L),
                        TemplateSectionDef("Idées", 0xFF0E7C7BL),
                        TemplateSectionDef("Prompts finaux", 0xFFC96A1BL, isFinalPrompts = true),
                    )
                ),
            ),
        )
    }

    val defaultActions: List<AiActionEntity> = listOf(
        AiActionEntity(
            id = "act_improve",
            name = "Améliorer",
            instruction = "Améliore la clarté, la structure et la précision du texte en français sans perdre aucune information ni idée importante. Retourne uniquement le texte amélioré.",
            iconKey = "auto_fix",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.DEFAULT.key,
            sortOrder = 0,
        ),
        AiActionEntity(
            id = "act_shorten",
            name = "Abréger",
            instruction = "Condense ce texte pour qu'il soit nettement plus court et percutant tout en gardant tous les faits essentiels et contraintes. Réponds en français.",
            iconKey = "compress",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 1,
        ),
        AiActionEntity(
            id = "act_summarize",
            name = "Résumer",
            instruction = "Fais un résumé clair en points clés (puces concises) en français.",
            iconKey = "summarize",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 2,
        ),
        AiActionEntity(
            id = "act_expand",
            name = "Développer",
            instruction = "Développe et enrichis ce texte en structurant les idées, en précisant les cas limites, détails pratiques et exemples pertinents en français.",
            iconKey = "unfold_more",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.DEFAULT.key,
            sortOrder = 3,
        ),
        AiActionEntity(
            id = "act_fix",
            name = "Corriger",
            instruction = "Corrige l'orthographe, la grammaire, la ponctuation et les formulations maladroites sans modifier le fond. Réponds uniquement avec le texte corrigé.",
            iconKey = "spellcheck",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 4,
        ),
        AiActionEntity(
            id = "act_prepare_prompt",
            name = "Préparer en prompt",
            instruction = "Transforme ce texte en un prompt clair, structuré et directement prêt à être collé dans une IA (rôle, objectif, contexte, contraintes, format de sortie attendu). Réponds en français.",
            iconKey = "terminal",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FINAL_PROMPT.key,
            sortOrder = 5,
        ),
        AiActionEntity(
            id = "act_translate_fr",
            name = "Traduire → Français",
            instruction = "Traduis fidèlement ce texte en français naturel et précis. Retourne uniquement la traduction.",
            iconKey = "translate",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 6,
        ),
        AiActionEntity(
            id = "act_translate_en",
            name = "Traduire → Anglais",
            instruction = "Translate this text faithfully into natural, clear English. Return only the translation.",
            iconKey = "translate",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 7,
        ),
        AiActionEntity(
            id = "act_translate_ar",
            name = "Traduire → Arabe",
            instruction = "ترجم هذا النص بدقة إلى لغة عربية طبيعية وواضحة. أعد الترجمة فقط.",
            iconKey = "translate",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 8,
        ),
        AiActionEntity(
            id = "act_to_tasks",
            name = "Liste de tâches",
            instruction = "Transforme ce texte en une liste de tâches concrètes et actionnables au format Markdown (- [ ] ...), ordonnées logiquement. Réponds en français.",
            iconKey = "checklist",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 9,
        ),
        AiActionEntity(
            id = "act_title_tags",
            name = "Titre et tags",
            instruction = "Propose exactement :\nTitre: <un titre court et précis (max 60 caractères)>\nTags: <3 à 5 tags courts séparés par des virgules>\nBasé uniquement sur ce texte, en français.",
            iconKey = "label",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FAST.key,
            sortOrder = 10,
        ),
        AiActionEntity(
            id = "act_audit",
            name = "Doublons / contradictions / manques",
            instruction = "Analyse attentivement ces notes et liste clairement en français :\n1. Doublons repérés\n2. Contradictions éventuelles\n3. Informations manquantes ou zones floues\n4. Recommandations prioritaires.",
            iconKey = "fact_check",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.FINAL_PROMPT.key,
            sortOrder = 11,
        ),
        AiActionEntity(
            id = "act_questions",
            name = "Me poser des questions",
            instruction = "Lis ce texte et pose-moi 5 à 8 questions précises, numérotées et pertinentes pour clarifier les ambiguïtés, décisions manquantes et priorités. Réponds en français.",
            iconKey = "help",
            isBuiltIn = true,
            preferredSlot = AiActionSlot.DEFAULT.key,
            sortOrder = 12,
        ),
    )
}
