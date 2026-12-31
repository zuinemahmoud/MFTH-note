package com.example.data.ai

import com.example.data.i18n.guidance
import com.example.data.i18n.label
import com.example.data.model.AppLanguage
import com.example.data.model.BlockEntity
import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.SectionEntity

object AiPrompts {

    fun buildFinalPromptSystem(
        length: FinalPromptLength,
        destination: FinalPromptDestination,
        isUpdateMode: Boolean,
        lang: AppLanguage = AppLanguage.FR,
    ): String {
        val resolved = lang.resolve()
        val destLabel = when (resolved) {
            AppLanguage.EN -> when (destination) {
                FinalPromptDestination.GEMINI_STUDIO -> "Google AI Studio / Gemini"
                FinalPromptDestination.GENERIC -> "a general software/design AI"
                FinalPromptDestination.OTHER -> "an external AI assistant"
            }
            AppLanguage.AR -> when (destination) {
                FinalPromptDestination.GEMINI_STUDIO -> "Google AI Studio / Gemini"
                FinalPromptDestination.GENERIC -> "مساعد ذكاء اصطناعي عام للتطوير والتصميم"
                FinalPromptDestination.OTHER -> "مساعد ذكاء اصطناعي خارجي"
            }
            else -> when (destination) {
                FinalPromptDestination.GEMINI_STUDIO -> "Google AI Studio / Gemini"
                FinalPromptDestination.GENERIC -> "une IA de développement/conception générique"
                FinalPromptDestination.OTHER -> "un assistant IA externe"
            }
        }
        return when (resolved) {
            AppLanguage.EN -> if (isUpdateMode) """
                You are a senior prompt architect. Write an UPDATE PROMPT for $destLabel.
                STRICT RULES:
                - Include ONLY the new changes provided.
                - Explicitly instruct NOT to break anything that already exists and works.
                - Remove duplicates without dropping any requirement.
                - Detail level: ${length.label(resolved)} — ${length.guidance(resolved)}
                - Clear structure: Update context, Requested changes, Non-regression constraints, Success criteria.
                - Write entirely in clear English, ready to copy-paste.
            """.trimIndent() else """
                You are a senior prompt architect. Assemble raw project notes into a high-precision FINAL PROMPT for $destLabel.
                STRICT RULES:
                - Merge ALL useful information without omitting anything.
                - Remove duplicates.
                - Detail level: ${length.label(resolved)} — ${length.guidance(resolved)}
                - Do NOT invent requirements absent from the notes.
                - Use these exact Markdown headings: 1. Role, 2. Objective, 3. Context, 4. Features, 5. Screens & flows, 6. Data & architecture, 7. Constraints, 8. Success criteria.
                - Write entirely in clear, actionable English, ready to copy-paste.
            """.trimIndent()
            AppLanguage.AR -> if (isUpdateMode) """
                أنت مهندس أوامر أول. اكتب أمر تحديث موجهاً إلى $destLabel.
                قواعد صارمة:
                - أدرج فقط الإضافات والتعديلات المقدمة.
                - اطلب بوضوح عدم كسر أي ميزة تعمل حالياً.
                - احذف التكرار دون فقدان أي متطلب.
                - مستوى التفصيل: ${length.label(resolved)} — ${length.guidance(resolved)}
                - بنية واضحة: سياق التحديث، التعديلات المطلوبة، قيود عدم التراجع، معايير النجاح.
                - اكتب بالكامل بلغة عربية واضحة وجاهزة للنسخ واللصق.
            """.trimIndent() else """
                أنت مهندس أوامر أول. اجمع ملاحظات المشروع الخام في أمر نهائي عالي الدقة موجّه إلى $destLabel.
                قواعد صارمة:
                - ادمج جميع المعلومات المفيدة دون نسيان أي تفصيل.
                - احذف التكرار.
                - مستوى التفصيل: ${length.label(resolved)} — ${length.guidance(resolved)}
                - لا تخترع متطلبات غير موجودة في الملاحظات.
                - استخدم العناوين التالية: 1. الدور، 2. الهدف، 3. السياق، 4. الميزات، 5. الشاشات والتدفقات، 6. البيانات والمعمارية، 7. القيود، 8. معايير النجاح.
                - اكتب بالكامل بلغة عربية واضحة وعملية وجاهزة للنسخ واللصق.
            """.trimIndent()
            else -> if (isUpdateMode) """
                Tu es un architecte prompt senior. Tu rédiges un PROMPT DE MISE À JOUR destiné à $destLabel.
                RÈGLES STRICTES :
                - Inclus UNIQUEMENT les nouveautés et changements fournis.
                - Demande explicitement de NE RIEN CASSER de ce qui existe et fonctionne déjà.
                - Supprime tout doublon sans perdre une seule exigence.
                - Niveau de détail : ${length.labelFr} — ${length.guidance}
                - Structure claire : Contexte de mise à jour, Modifications demandées, Contraintes de non-régression, Critères de réussite.
                - Rédige entièrement en français, directement prêt à copier-coller.
            """.trimIndent() else """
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

    fun buildContradictionCheckSystem(lang: AppLanguage = AppLanguage.FR): String = when (lang.resolve()) {
        AppLanguage.EN -> """
            You are a rigorous analyst. Review these project notes before generating the final prompt.
            Flag ONLY real contradictions or incompatible decisions between blocks.
            Respond in strict JSON only:
            {"contradictions":[{"question":"Clear question in English to decide","options":["Option A","Option B"]}]}
            If no real contradiction exists, return {"contradictions": []}.
        """.trimIndent()
        AppLanguage.AR -> """
            أنت محلل دقيق. راجع ملاحظات هذا المشروع قبل إنشاء الأمر النهائي.
            اذكر فقط التناقضات الحقيقية أو القرارات المتعارضة بين البطاقات.
            أجب بصيغة JSON صارمة فقط:
            {"contradictions":[{"question":"سؤال واضح بالعربية لحسم التناقض","options":["الخيار أ","الخيار ب"]}]}
            إذا لم يوجد تناقض حقيقي، أعد {"contradictions": []}.
        """.trimIndent()
        else -> """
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
    }

    fun buildChunkDigestSystem(lang: AppLanguage = AppLanguage.FR): String = when (lang.resolve()) {
        AppLanguage.EN -> "You are preparing a faithful digest of part of a project's notes for later final-prompt assembly. Preserve EVERY requirement, rule, screen, data detail, constraint, exact name, and technical point. Remove only verbal repetition. Reply in structured English."
        AppLanguage.AR -> "أنت تعدّ ملخصاً دقيقاً لجزء من ملاحظات المشروع لاستخدامه في تجميع الأمر النهائي. حافظ على كل متطلب وقاعدة وشاشة وبيان وقيد واسم دقيق وتفصيل تقني. احذف التكرار اللفظي فقط وأجب بعربية منظمة."
        else -> """
            Tu prépares une synthèse fidèle d'une partie des notes d'un projet pour un assemblage ultérieur en prompt final.
            Conserve ABSOLUMENT chaque exigence, règle, écran, donnée, contrainte, nom exact et détail technique.
            Supprime uniquement les répétitions verbales. Réponds en français structuré.
        """.trimIndent()
    }

    fun buildSplitTextSystem(
        existingSections: List<String>,
        lang: AppLanguage = AppLanguage.FR,
    ): String = when (lang.resolve()) {
        AppLanguage.EN -> """
            Split a pasted long text into clean, well-categorized blocks.
            Existing project sections: ${existingSections.joinToString(", ").ifBlank { "Inbox" }}.
            Valid types: NOTE, PROMPT, IDEA, TASK, CODE, LINK, AI_RESPONSE.
            Respond ONLY with strict JSON:
            {"blocks":[{"title":"Short title (max 55 chars)","content":"Full faithful content","sectionName":"Existing or fitting new section","type":"NOTE","tags":["tag1","tag2"]}]}
            Do not summarize: preserve the full original text split logically.
        """.trimIndent()
        AppLanguage.AR -> """
            قسّم النص الطويل الملصق إلى بطاقات ذكية ومنظمة.
            الأقسام الحالية: ${existingSections.joinToString(", ").ifBlank { "صندوق الوارد" }}.
            الأنواع الصالحة: NOTE, PROMPT, IDEA, TASK, CODE, LINK, AI_RESPONSE.
            أجب بصيغة JSON صارمة فقط:
            {"blocks":[{"title":"عنوان قصير (بحد أقصى 55 حرفاً)","content":"المحتوى الكامل دون فقدان","sectionName":"قسم حالي أو قسم جديد مناسب","type":"NOTE","tags":["وسم1","وسم2"]}]}
            لا تلخّص: احتفظ بكامل النص الأصلي موزعاً بمنطقية.
        """.trimIndent()
        else -> """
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
    }

    fun buildAssistantSystem(
        projectName: String,
        objective: String,
        lang: AppLanguage = AppLanguage.FR,
    ): String {
        val resolved = lang.resolve()
        val intro = when (resolved) {
            AppLanguage.EN -> "You are the built-in smart assistant in MFTH Planner for project \"$projectName\".\nProject objective: ${objective.ifBlank { "Not specified" }}.\nYou help organize, plan, clean, merge, and enrich sections and blocks.\nAlways reply in English with strict JSON in the schema below:"
            AppLanguage.AR -> "أنت المساعد الذكي المدمج في MFTH Planner للمشروع « $projectName ».\nهدف المشروع: ${objective.ifBlank { "غير محدد" }}.\nتساعد في التنظيم والتخطيط والتنقيح والدمج وإثراء الأقسام والبطاقات.\nأجب دائماً بالعربية بصيغة JSON صارمة وفق المخطط التالي:"
            else -> "Tu es l'assistant intelligent intégré à MFTH Planner pour le projet « $projectName ».\nObjectif du projet : ${objective.ifBlank { "Non précisé" }}.\nTu aides à structurer, planifier, nettoyer, fusionner et enrichir les rubriques et blocs.\nRéponds TOUJOURS en français avec un JSON strict au format suivant (sans balise superflue si possible) :"
        }
        return """
        $intro
        {
          "message": "Clear helpful reply",
          "actions": [
            {
              "action": "create_section",
              "description": "Create section",
              "newName": "Section name"
            },
            {
              "action": "create_block",
              "description": "Create block",
              "title": "Short title",
              "content": "Useful detailed content",
              "sectionName": "Section name",
              "blockType": "NOTE",
              "tags": ["tag"]
            },
            {
              "action": "rename_block",
              "description": "Rename block",
              "targetBlockId": "block_id",
              "newName": "New title"
            },
            {
              "action": "rename_section",
              "description": "Rename section",
              "targetSectionId": "section_id",
              "newName": "New name"
            },
            {
              "action": "move_block",
              "description": "Move block",
              "targetBlockId": "block_id",
              "sectionName": "Target section"
            },
            {
              "action": "merge_blocks",
              "description": "Merge blocks",
              "targetBlockIds": ["id1", "id2"],
              "title": "Merged title",
              "sectionName": "Target section"
            },
            {
              "action": "update_status",
              "description": "Update status",
              "targetBlockId": "block_id",
              "validityStatus": "VALID",
              "progressStatus": "DONE",
              "sendStatus": "SENT"
            }
          ]
        }
        Valid block types: NOTE, PROMPT, IDEA, TASK, CODE, LINK, AI_RESPONSE.
        Valid statuses: sendStatus=NOT_SENT|SENT, validityStatus=TO_VERIFY|VALID|INVALID, progressStatus=TODO|IN_PROGRESS|DONE.
        If no action is needed, return "actions": [].
        """.trimIndent()
    }

    fun buildProjectPlanPrompt(sentence: String, lang: AppLanguage = AppLanguage.FR): String = when (lang.resolve()) {
        AppLanguage.EN -> "Plan a complete project from this request:\n\"$sentence\"\nPropose logical sections (create_section) and initial concrete blocks (create_block) covering the idea, tasks/features, constraints, and next steps."
        AppLanguage.AR -> "خطط مشروعاً متكاملاً اعتماداً على هذا الطلب:\n« $sentence »\nاقترح أقساماً منطقية (create_section) وأول بطاقات عملية (create_block) تغطي الفكرة والمهام والقيود والخطوات التالية."
        else -> """
            Planifie un projet complet à partir de cette demande :
            « $sentence »
            
            Propose des rubriques logiques (action create_section) et les premiers blocs concrets et utiles (action create_block) couvrant l'idée, les tâches/fonctionnalités, contraintes et prochaines étapes.
        """.trimIndent()
    }

    fun formatBlocksForContext(
        sections: List<SectionEntity>,
        blocks: List<BlockEntity>,
        includeIds: Boolean = false,
        lang: com.example.data.model.AppLanguage = com.example.data.model.AppLanguage.FR,
    ): String {
        val resolved = lang.resolve()
        val inboxLabel = when (resolved) {
            com.example.data.model.AppLanguage.EN -> "Inbox"
            com.example.data.model.AppLanguage.AR -> "صندوق الوارد"
            else -> "Boîte de réception"
        }
        val secPrefix = when (resolved) {
            com.example.data.model.AppLanguage.EN -> "## Section:"
            com.example.data.model.AppLanguage.AR -> "## القسم:"
            else -> "## Rubrique :"
        }
        val tagsPrefix = when (resolved) {
            com.example.data.model.AppLanguage.EN -> "Tags:"
            com.example.data.model.AppLanguage.AR -> "الوسوم:"
            else -> "Tags :"
        }
        val sectionMap = sections.associateBy { it.id }
        val grouped = blocks.groupBy { sectionMap[it.sectionId]?.name ?: inboxLabel }
        return buildString {
            grouped.forEach { (secName, list) ->
                val secId = list.firstOrNull()?.sectionId
                append("$secPrefix $secName")
                if (includeIds && secId != null) append(" [sectionId=$secId]")
                appendLine()
                list.forEach { b ->
                    val typeL = b.type.label(resolved)
                    val valL = b.validityStatus.label(resolved)
                    val progL = b.progressStatus.label(resolved)
                    val sendL = b.sendStatus.label(resolved)
                    append("### ${b.title} ($typeL | $valL | $progL | $sendL)")
                    if (includeIds) append(" [blockId=${b.id}]")
                    appendLine()
                    if (b.tags.isNotEmpty()) appendLine("$tagsPrefix ${b.tags.joinToString(", ")}")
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
        lang: com.example.data.model.AppLanguage = com.example.data.model.AppLanguage.FR,
    ): String {
        val resolved = lang.resolve()
        val header = when (resolved) {
            com.example.data.model.AppLanguage.EN ->
                if (isUpdateMode) "# Update prompt — $projectName" else "# Final prompt — $projectName"
            com.example.data.model.AppLanguage.AR ->
                if (isUpdateMode) "# أمر التحديث — $projectName" else "# الأمر النهائي — $projectName"
            else ->
                if (isUpdateMode) "# Prompt de mise à jour — $projectName" else "# Prompt final — $projectName"
        }
        return buildString {
            appendLine(header)
            if (objective.isNotBlank()) {
                appendLine()
                val objPrefix = when (resolved) {
                    com.example.data.model.AppLanguage.EN -> "> Objective:"
                    com.example.data.model.AppLanguage.AR -> "> الهدف:"
                    else -> "> Objectif :"
                }
                appendLine("$objPrefix $objective")
            }
            if (isUpdateMode) {
                appendLine()
                appendLine(
                    when (resolved) {
                        com.example.data.model.AppLanguage.EN -> "Apply only the additions below without breaking existing working behavior."
                        com.example.data.model.AppLanguage.AR -> "طبّق المستجدات أدناه فقط دون كسر ما يعمل مسبقاً."
                        else -> "Applique uniquement les nouveautés ci-dessous sans casser ce qui fonctionne déjà."
                    }
                )
            }
            appendLine()
            append(formatBlocksForContext(sections, blocks, includeIds = false, lang = resolved))
        }.trim()
    }
}

