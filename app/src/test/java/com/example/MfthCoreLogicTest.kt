package com.example

import com.example.companion.AmbientSoundPreset
import com.example.companion.CompanionCommandNavigation
import com.example.companion.CompanionCommandParser
import com.example.companion.CompanionIntent
import com.example.companion.CompanionMood
import com.example.companion.CompanionPersonality
import com.example.companion.MusicControlAction
import com.example.companion.MusicRepeatMode
import com.example.companion.MusicTrack
import com.example.data.ai.AiClient
import com.example.data.ai.AiContextBudgeter
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.AiPrompts
import com.example.data.ai.UrlUtils
import com.example.data.db.SeedData
import com.example.data.i18n.L10n
import com.example.data.i18n.SeedDataLocalized.localizedContent
import com.example.data.i18n.SeedDataLocalized.localizedDescription
import com.example.data.i18n.SeedDataLocalized.localizedInstruction
import com.example.data.i18n.SeedDataLocalized.localizedName
import com.example.data.i18n.SeedDataLocalized.localizedTitle
import com.example.data.i18n.displayLabel
import com.example.data.i18n.guidance
import com.example.data.i18n.label
import com.example.data.i18n.subtitle
import com.example.data.i18n.tagline
import com.example.data.i18n.title
import com.example.data.model.AiActionEntity
import com.example.data.model.AiActionSlot
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
import com.example.data.model.BackupPayload
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.ChatTurn
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.HomeQuickAction
import com.example.companion.CompanionCopy
import com.example.data.model.ProgressStatus
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectTemplateEntity
import com.example.data.prefs.UserPrefs
import com.example.data.model.PromptPreset
import com.example.data.model.PromptPresetCategory
import com.example.data.model.ProviderType
import com.example.data.model.SavedWebsite
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.SettingsBackup
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.model.ValidityStatus
import com.example.data.repository.BackupRepository
import com.example.data.repository.ClipboardRepository
import com.example.data.wiki.WikiCategory
import com.example.data.wiki.WikiData
import com.example.ui.viewmodel.ClipboardFilterMode
import com.example.util.AppErrorLog
import com.example.util.AppWindowHelper
import com.example.util.ClipboardClassifier
import com.example.util.ClipboardHelper
import com.example.util.DiagnosticState
import com.example.util.ErrorSeverity
import com.example.util.SpeechTextUtils
import com.example.util.TokenEstimator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MfthCoreLogicTest {

    @Before
    fun resetLog() {
        AppErrorLog.clear()
    }

    @Test
    fun `AppErrorLog masks sensitive tokens and caps entries`() {
        AppErrorLog.record(
            tag = "AiClient",
            message = "Authorization: Bearer sk-abcdefghijklmnopqrstuvwxyz12345 failed with AIzaSyDummySecretKey1234567890",
            throwable = IllegalStateException("x-api-key: gsk_secret_token_987654321098765432"),
            severity = ErrorSeverity.ERROR,
        )
        val logged = AppErrorLog.entries.value.first()
        assertFalse(logged.message.contains("sk-abcdefghijklmnopqrstuvwxyz12345"))
        assertFalse(logged.message.contains("AIzaSyDummySecretKey1234567890"))
        assertFalse(logged.details.contains("gsk_secret_token_987654321098765432"))

        val sanitizedExtended = AppErrorLog.sanitizeSecrets(
            "ghp_1234567890abcdef1234567890 github_pat_1234567890abcdef1234 glpat-1234567890abcdef1234 " +
                "hf_1234567890abcdef1234 xoxb-1234567890-abcdef AKIAIOSFODNN7EXAMPLE " +
                "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IlRlc3QifQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c " +
                "-----BEGIN RSA PRIVATE KEY-----\nMIIEowIBAAKCAQEA\n-----END RSA PRIVATE KEY-----"
        )
        assertFalse(sanitizedExtended.contains("ghp_1234567890"))
        assertFalse(sanitizedExtended.contains("github_pat_1234567890"))
        assertFalse(sanitizedExtended.contains("glpat-1234567890"))
        assertFalse(sanitizedExtended.contains("hf_1234567890"))
        assertFalse(sanitizedExtended.contains("xoxb-1234567890"))
        assertFalse(sanitizedExtended.contains("AKIAIOSFODNN7EXAMPLE"))
        assertFalse(sanitizedExtended.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
        assertFalse(sanitizedExtended.contains("MIIEowIBAAKCAQEA"))
        assertTrue(sanitizedExtended.contains("•••CLE_PRIVEE_MASQUEE•••"))
        assertTrue(sanitizedExtended.contains("•••JETON_JWT_MASQUE•••"))

        repeat(200) { idx ->
            AppErrorLog.record("Test", "Msg $idx", severity = ErrorSeverity.INFO)
        }
        assertTrue(AppErrorLog.entries.value.size <= 150)
        val report = AppErrorLog.exportTextReport("1.0")
        assertTrue(report.contains("MFTH Planner"))
    }

    @Test
    fun `UrlUtils detects local Mode B endpoints accurately`() {
        assertTrue(UrlUtils.isLocalEndpoint("http://127.0.0.1:11434/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://localhost:1234/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://10.0.2.2:11434/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://192.168.1.42:8080/v1"))
        assertFalse(UrlUtils.isLocalEndpoint("https://api.openai.com/v1"))
        assertFalse(UrlUtils.isLocalEndpoint(""))
    }

    @Test
    fun `WikiData searches and builds offline answers`() {
        assertEquals(24, WikiData.articles.size)
        assertEquals(WikiData.articles.size, WikiData.articles.map { it.id }.distinct().size)
        assertEquals(WikiData.articles.size, WikiData.articles.map { it.title }.distinct().size)
        val localHits = WikiData.filterArticles("ollama", WikiCategory.AI_MODES)
        assertTrue(localHits.any { it.id == "wiki_ai_mode_b" })
        val voiceHits = WikiData.filterArticles("dictée", WikiCategory.CUSTOMIZATION)
        assertTrue(voiceHits.any { it.id == "wiki_voice_tts_stt" })
        val diagHits = WikiData.filterArticles("auto-diagnostic", WikiCategory.TROUBLESHOOTING)
        assertTrue(diagHits.any { it.id == "wiki_troubleshoot" })
        val bubbleHits = WikiData.filterArticles("bouton flottant", WikiCategory.GETTING_STARTED)
        assertTrue(bubbleHits.any { it.id == "wiki_system_floating_hub" })
        val companionHits = WikiData.filterArticles("compagnon", WikiCategory.GETTING_STARTED)
        assertTrue(companionHits.any { it.id == "wiki_companion_music" })
        val presetHits = WikiData.filterArticles("régression", WikiCategory.ORGANIZATION)
        assertTrue(presetHits.any { it.id == "wiki_prompt_presets_guide" })
        val answer = WikiData.buildOfflineAssistantAnswer("Comment exporter mes sauvegardes JSON ?")
        assertTrue(answer.contains("Sauvegarde") || answer.contains("JSON"))
        val localAnswer = WikiData.buildOfflineAssistantAnswer("modèles locaux")
        assertTrue(localAnswer.contains("Mode B") || localAnswer.contains("Ollama"))
        val promptAnswer = WikiData.buildOfflineAssistantAnswer("prompt final hors ligne")
        assertTrue(promptAnswer.contains("Prompt final"))
        assertTrue(WikiData.buildWikiContextForAi().contains("MFTH Planner"))
    }

    @Test
    fun `ClipboardClassifier and cleaner categorize cleanly`() {
        val cleaned = ClipboardHelper.cleanClipText("  Bonjour   \r\n\r\n\r\n\r\nMonde  ")
        assertEquals("Bonjour\n\nMonde", cleaned)

        val linkClass = ClipboardClassifier.classify("https://developer.android.com/compose")
        assertEquals(ClipboardCategory.LINK, linkClass.category)

        val codeClass = ClipboardClassifier.classify("fun hello() { println(\"ok\") }")
        assertEquals(ClipboardCategory.CODE, codeClass.category)

        val sensitiveClass = ClipboardClassifier.classify("sk-1234567890abcdefghijklmnop")
        assertTrue(sensitiveClass.isLikelySensitive)
        assertTrue(ClipboardClassifier.classify("github_pat_1234567890abcdefghijklmnop").isLikelySensitive)
        assertTrue(ClipboardClassifier.classify("glpat-1234567890abcdefghijklmnop").isLikelySensitive)
        assertTrue(ClipboardClassifier.classify("hf_1234567890abcdefghijklmnop").isLikelySensitive)
        assertTrue(ClipboardClassifier.classify("npm_1234567890abcdefghijklmnop").isLikelySensitive)
        assertTrue(ClipboardClassifier.classify("xoxb-1234567890-abcdef1234").isLikelySensitive)
    }

    @Test
    fun `ThemePalette count includes new palettes without duplicates`() {
        val labels = ThemePalette.entries.map { it.labelFr }
        assertEquals(24, ThemePalette.entries.size)
        assertEquals(labels.size, labels.distinct().size)
        assertTrue(ThemePalette.entries.contains(ThemePalette.LAVENDER))
        assertTrue(ThemePalette.entries.contains(ThemePalette.PETROL_COPPER))
        assertTrue(ThemePalette.entries.contains(ThemePalette.BALTIC_SAND))
        assertTrue(ThemePalette.entries.contains(ThemePalette.CRIMSON_SLATE))
        assertTrue(ThemePalette.entries.contains(ThemePalette.FJORD_PINE))
        assertTrue(ThemePalette.entries.contains(ThemePalette.GRAPHITE_CITRUS))
        assertTrue(ThemePalette.entries.contains(ThemePalette.AURORA_BOREALIS))
        assertTrue(ThemePalette.entries.contains(ThemePalette.COPPER_DUSK))
    }

    @Test
    fun `SeedData templates actions and presets are rich and unique`() {
        val templates = SeedData.defaultTemplates
        assertEquals(18, templates.size)
        assertEquals(templates.size, templates.map { it.id }.distinct().size)
        assertEquals(templates.size, templates.map { it.name.lowercase() }.distinct().size)
        assertTrue(templates.any { it.name == "Documentation & guide" })
        assertTrue(templates.any { it.name == "Lancement & checklist" })
        assertTrue(templates.any { it.name == "Formation & atelier" })
        assertTrue(templates.any { it.name == "Produit & roadmap" })

        val actions = SeedData.defaultActions
        assertEquals(26, actions.size)
        assertEquals(actions.size, actions.map { it.id }.distinct().size)
        assertEquals(actions.size, actions.map { it.name.lowercase() }.distinct().size)
        assertTrue(actions.any { it.name == "Reformuler" })
        assertTrue(actions.any { it.name == "Expliquer" })
        assertTrue(actions.any { it.name == "Continuer" })
        assertTrue(actions.any { it.name == "Risques & parades" })
        assertTrue(actions.any { it.name == "Synthèse exécutive" })
        assertTrue(actions.any { it.name == "Mettre en tableau" })
        assertTrue(actions.any { it.name == "Notes de version" })
        assertTrue(actions.any { it.name == "Vulgariser" })
        assertTrue(actions.any { it.name == "Critères d'acceptation" })

        val presets = SeedData.defaultPromptPresets
        assertEquals(26, presets.size)
        assertEquals(presets.size, presets.map { it.id }.distinct().size)
        assertEquals(presets.size, presets.map { it.title.lowercase() }.distinct().size)
        assertTrue(presets.any { it.title == "Plan de tests & cas limites" })
        assertTrue(presets.any { it.title == "FAQ utilisateur claire" })
        assertTrue(presets.any { it.title == "Adaptation UI multilingue" })
        assertTrue(presets.any { it.title == "Rétrospective d'itération" })
        assertTrue(presets.any { it.title == "Audit sécurité & permissions" })
        assertTrue(presets.any { it.title == "Micro-textes d'interface (UX)" })
        assertTrue(presets.any { it.title == "Vérification anti-régression" })
        assertTrue(presets.any { it.title == "Plan de migration propre" })
        assertEquals(
            PromptPresetCategory.entries.toSet(),
            presets.map { it.category }.toSet(),
        )
    }

    @Test
    fun `ClipboardRepository formats Markdown export cleanly`() {
        assertEquals("", ClipboardRepository.formatEntriesAsMarkdown(emptyList()))
        val entries = listOf(
            ClipboardEntryEntity(
                id = "c1",
                title = "Snippet Kotlin",
                content = "fun main() { println(\"ok\") }",
                category = ClipboardCategory.CODE,
                autoTagsCsv = "kotlin,test",
                isPinned = true,
                copyCount = 2,
                normalizedHash = "h1",
                capturedAt = 1000L,
                lastCopiedAt = 2000L,
            ),
            ClipboardEntryEntity(
                id = "c2",
                title = "Note réunion",
                content = "Valider les priorités de la semaine.",
                category = ClipboardCategory.NOTE,
                autoTagsCsv = "equipe",
                normalizedHash = "h2",
                capturedAt = 3000L,
                lastCopiedAt = 4000L,
            ),
        )
        val md = ClipboardRepository.formatEntriesAsMarkdown(entries)
        assertTrue(md.contains("# Export Presse-papiers"))
        assertTrue(md.contains("Snippet Kotlin"))
        assertTrue(md.contains("```"))
        assertTrue(md.contains("Épinglé"))
        assertTrue(md.contains("×2"))
        assertTrue(md.contains("#kotlin, #test"))
        assertTrue(md.contains("Note réunion"))
    }

    @Test
    fun `AiOrchestrator trims multi-turn history to character and turn budgets`() {
        val turns = (1..12).map { i ->
            ChatTurn(
                role = if (i % 2 == 1) "user" else "assistant",
                content = "Tour $i " + "x".repeat(400),
            )
        } + listOf(ChatTurn(role = "user", content = "   "))

        val trimmed = AiOrchestrator.trimHistoryToBudget(turns, maxChars = 1500, maxTurns = 6)
        assertTrue(trimmed.size in 1..6)
        assertTrue(trimmed.sumOf { it.content.length } <= 1500)
        assertTrue(trimmed.last().content.startsWith("Tour 12"))
    }

    @Test
    fun `AiClient normalizes alternating turns for Anthropic messages API`() {
        val messy = listOf(
            ChatTurn(role = "assistant", content = "Salut orphelin"),
            ChatTurn(role = "user", content = "Question 1"),
            ChatTurn(role = "user", content = "Précision 1"),
            ChatTurn(role = "assistant", content = "Réponse 1"),
            ChatTurn(role = "assistant", content = "Suite 1"),
            ChatTurn(role = "user", content = "Demande annulée en fin"),
        )
        val normalized = AiClient.normalizeHistoryForAnthropic(messy)
        assertEquals(2, normalized.size)
        assertEquals("user", normalized[0].role)
        assertEquals("Question 1\n\nPrécision 1", normalized[0].content)
        assertEquals("assistant", normalized[1].role)
        assertEquals("Réponse 1\n\nSuite 1", normalized[1].content)
    }

    @Test
    fun `AiClient normalizeProbeHost handles IPv4 DNS and bracketed IPv6 with port`() {
        assertEquals("127.0.0.1", AiClient.normalizeProbeHost(""))
        assertEquals("192.168.1.42", AiClient.normalizeProbeHost("http://192.168.1.42:11434/v1"))
        assertEquals("localhost", AiClient.normalizeProbeHost("localhost:1234"))
        assertEquals("[::1]", AiClient.normalizeProbeHost("[::1]"))
        assertEquals("[::1]", AiClient.normalizeProbeHost("http://[::1]:11434/v1"))
    }

    @Test
    fun `BackupRepository deduplication prevents duplicate imports`() {
        val existingAct = AiActionEntity(
            id = "act_1",
            name = "Résumer",
            instruction = "Fais un résumé clair.",
        )
        val duplicateByContent = AiActionEntity(
            id = "act_other",
            name = "  résumer ",
            instruction = "fais un résumé clair.",
        )
        val uniqueIncoming = AiActionEntity(
            id = "act_2",
            name = "Synthèse",
            instruction = "Donne 3 points clés.",
        )
        val uniqueIncomingClone = AiActionEntity(
            id = "act_2_clone",
            name = "synthèse",
            instruction = "donne 3 points clés.",
        )
        val mergedActs = BackupRepository.mergeActionsWithoutDuplicates(
            existing = listOf(existingAct),
            incoming = listOf(duplicateByContent, uniqueIncoming, uniqueIncomingClone),
        )
        assertEquals(1, mergedActs.size)
        assertEquals("act_2", mergedActs.first().id)

        val existingTpl = ProjectTemplateEntity(
            id = "tpl_1",
            name = "Modèle A",
            description = "Desc",
            sectionsJson = "[{\"name\":\"Idées\"}]",
        )
        val dupTpl = ProjectTemplateEntity(
            id = "tpl_dup",
            name = "modèle a",
            description = "Desc autre",
            sectionsJson = "[{\"name\":\"Idées\"}]",
        )
        val freshTpl = ProjectTemplateEntity(
            id = "tpl_2",
            name = "Modèle B",
            description = "Desc B",
            sectionsJson = "[{\"name\":\"Notes\"}]",
        )
        val freshTplClone = ProjectTemplateEntity(
            id = "tpl_2_clone",
            name = "modèle b",
            description = "Clone",
            sectionsJson = "[{\"name\":\"Notes\"}]",
        )
        val mergedTpls = BackupRepository.mergeTemplatesWithoutDuplicates(
            existing = listOf(existingTpl),
            incoming = listOf(dupTpl, freshTpl, freshTplClone),
        )
        assertEquals(1, mergedTpls.size)
        assertEquals("tpl_2", mergedTpls.first().id)

        val existingPreset = PromptPreset(
            id = "pre_1",
            title = "Preset Un",
            description = "D1",
            content = "Contenu 1",
        )
        val dupPreset = PromptPreset(
            id = "pre_99",
            title = "preset un",
            description = "D2",
            content = "contenu 1",
        )
        val freshPreset = PromptPreset(
            id = "pre_2",
            title = "Preset Deux",
            description = "D2",
            content = "Contenu 2",
        )
        val mergedPresets = BackupRepository.mergePromptPresetsWithoutDuplicates(
            existing = listOf(existingPreset),
            incoming = listOf(dupPreset, freshPreset),
        )
        assertEquals(2, mergedPresets.size)
        assertTrue(mergedPresets.any { it.id == "pre_2" })
    }

    @Test
    fun `HomeQuickAction default order and BackupPayload v2 round-trip`() {
        assertEquals(13, HomeQuickAction.entries.size)
        assertEquals(HomeQuickAction.DEFAULT_ORDER.size, HomeQuickAction.DEFAULT_ORDER.distinct().size)
        assertTrue(HomeQuickAction.DEFAULT_ORDER.all { HomeQuickAction.fromId(it) != null })
        assertTrue(HomeQuickAction.THEMES.subtitleFr.contains("24"))

        val payload = BackupPayload(
            formatVersion = 2,
            promptPresets = listOf(
                PromptPreset(
                    id = "custom_1",
                    title = "Mon Preset",
                    description = "Desc",
                    content = "Prompt",
                    category = PromptPresetCategory.CODING,
                )
            ),
            settings = SettingsBackup(
                soundFeedbackEnabled = false,
                floatingMenuEnabled = false,
                systemOverlayEnabled = true,
                enabledQuickActionIds = listOf("quick_paste", "wiki"),
                favoriteActionIds = setOf("act_improve"),
                favoriteTemplateIds = setOf("tpl_app"),
                favoritePromptPresetIds = setOf("pre_spec_complete"),
                savedWebsites = listOf(
                    SavedWebsite(
                        id = "web_1",
                        title = "Android Developers",
                        url = "https://developer.android.com",
                        isFavorite = true,
                        lastVisitedAt = 123456L,
                        visitCount = 4,
                    )
                ),
                favoriteAppPackages = setOf("com.android.chrome"),
                recentAppPackages = listOf("com.android.chrome", "com.example.notes"),
            ),
        )
        val codec = Json { ignoreUnknownKeys = true }
        val encoded = codec.encodeToString(payload)
        val decoded = codec.decodeFromString<BackupPayload>(encoded)
        assertEquals(2, decoded.formatVersion)
        assertEquals("custom_1", decoded.promptPresets.first().id)
        assertEquals(false, decoded.settings?.soundFeedbackEnabled)
        assertEquals(false, decoded.settings?.floatingMenuEnabled)
        assertEquals(true, decoded.settings?.systemOverlayEnabled)
        assertEquals(listOf("quick_paste", "wiki"), decoded.settings?.enabledQuickActionIds)
        assertEquals(setOf("act_improve"), decoded.settings?.favoriteActionIds)
        assertEquals("https://developer.android.com", decoded.settings?.savedWebsites?.firstOrNull()?.url)
        assertEquals(true, decoded.settings?.savedWebsites?.firstOrNull()?.isFavorite)
        assertEquals(setOf("com.android.chrome"), decoded.settings?.favoriteAppPackages)
        assertEquals(listOf("com.android.chrome", "com.example.notes"), decoded.settings?.recentAppPackages)
    }

    @Test
    fun `AppWindowHelper normalizes URLs and derives readable titles`() {
        assertEquals(
            "https://developer.android.com/compose",
            AppWindowHelper.extractNormalizedUrl("Regarde https://developer.android.com/compose)."),
        )
        assertEquals(
            "https://www.example.com/docs",
            AppWindowHelper.extractNormalizedUrl("www.example.com/docs"),
        )
        assertEquals(
            "https://openai.com",
            AppWindowHelper.extractNormalizedUrl("openai.com"),
        )
        assertEquals(null, AppWindowHelper.extractNormalizedUrl("bonjour le monde"))
        assertEquals(null, AppWindowHelper.extractNormalizedUrl("ftp://server.local/file"))
        assertEquals(
            "developer.android.com/compose",
            AppWindowHelper.deriveWebsiteTitle("https://www.developer.android.com/compose"),
        )
        assertEquals(
            "openai.com",
            AppWindowHelper.deriveWebsiteTitle("https://www.openai.com/"),
        )
    }

    @Test
    fun `SpeechTextUtils combines dictated and replaced text cleanly`() {
        assertEquals(
            "Nouveau",
            com.example.util.SpeechTextUtils.combineDictation("Ancien", "Nouveau", append = false),
        )
        assertEquals(
            "Ancien Nouveau",
            com.example.util.SpeechTextUtils.combineDictation("Ancien", "Nouveau", append = true),
        )
        assertEquals(
            "Ancien\nNouveau",
            com.example.util.SpeechTextUtils.combineDictation("Ancien\n", "Nouveau", append = true),
        )
        assertEquals(
            "Nouveau",
            com.example.util.SpeechTextUtils.combineDictation("", "Nouveau", append = true),
        )
    }

    @Test
    fun `ClipboardHelper bounds max read length and AppWindowHelper clears caches safely`() {
        assertEquals(100_000, ClipboardHelper.MAX_CLIP_LENGTH)
        AppWindowHelper.clearMemoryCaches()
        AppWindowHelper.clearIconCache()
        assertEquals(null, AppWindowHelper.getCachedAppIcon("com.example.unknown"))
    }

    @Test
    fun `Floating hub appearance and backup settings serialize cleanly`() {
        val backup = SettingsBackup(
            hiddenBubbleAppPackages = setOf("com.example.game", "com.example.video"),
            bubbleInjectAppendMode = true,
            bubbleSizeDp = 58,
            bubbleOpacity = 0.72f,
            bubbleEdgeDockEnabled = false,
            floatingMenuEnabled = true,
        )
        val codec = Json { ignoreUnknownKeys = true }
        val decoded = codec.decodeFromString<SettingsBackup>(codec.encodeToString(backup))
        assertEquals(setOf("com.example.game", "com.example.video"), decoded.hiddenBubbleAppPackages)
        assertTrue(decoded.bubbleInjectAppendMode)
        assertEquals(58, decoded.bubbleSizeDp)
        assertEquals(0.72f, decoded.bubbleOpacity, 0.001f)
        assertFalse(decoded.bubbleEdgeDockEnabled)
        assertTrue(decoded.floatingMenuEnabled)
    }

    @Test
    fun `ClipboardHelper toggleCodeBlock wraps and unwraps cleanly`() {
        val raw = "fun main() {\n    println(\"ok\")\n}"
        val wrapped = ClipboardHelper.toggleCodeBlock(raw)
        assertEquals("```\nfun main() {\n    println(\"ok\")\n}\n```", wrapped)
        assertEquals(raw, ClipboardHelper.toggleCodeBlock(wrapped))
        assertEquals("", ClipboardHelper.toggleCodeBlock("   "))
        val langWrapped = "```kotlin\nval x = 1\n```"
        assertEquals("val x = 1", ClipboardHelper.toggleCodeBlock(langWrapped))
    }

    @Test
    fun `SpeechTextUtils cleans markdown, combines dictation, and chunks long text`() {
        val md = "## Titre\nVoici un **test** avec [un lien](https://example.com) et `code`.\n```kotlin\nval a = 1\n```"
        val spoken = com.example.util.SpeechTextUtils.stripMarkdownForSpeech(md)
        assertFalse(spoken.contains("```"))
        assertFalse(spoken.contains("**"))
        assertTrue(spoken.contains("Titre"))
        assertTrue(spoken.contains("un lien"))
        assertTrue(spoken.contains("Bloc de code"))

        assertEquals(
            "Bonjour le monde",
            com.example.util.SpeechTextUtils.combineDictation("Bonjour", "le monde", append = true),
        )
        assertEquals(
            "Nouveau texte",
            com.example.util.SpeechTextUtils.combineDictation("Ancien", "Nouveau texte", append = false),
        )

        val longText = List(40) { "Phrase numéro $it pour vérifier le découpage vocal propre." }.joinToString(" ")
        val chunks = com.example.util.SpeechTextUtils.splitForTtsChunks(longText, maxLen = 250)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 250 })
    }

    @Test
    fun `SettingsBackup preserves TTS STT and PrivateLM preferences`() {
        val backup = SettingsBackup(
            ttsEnabled = false,
            ttsAutoReadReplies = true,
            ttsSpeechRate = 1.25f,
            ttsPitch = 0.9f,
            ttsLanguageTag = "fr-FR",
            ttsStripMarkdown = false,
            sttLanguageTag = "en-US",
            sttPreferOffline = true,
            sttAutoSendAssistant = true,
            sttAppendMode = false,
            privateLmAutoConnect = true,
            privateLmHost = "192.168.1.42",
            privateLmPort = 8081,
        )
        val codec = Json { ignoreUnknownKeys = true }
        val decoded = codec.decodeFromString<SettingsBackup>(codec.encodeToString(backup))
        assertFalse(decoded.ttsEnabled)
        assertTrue(decoded.ttsAutoReadReplies)
        assertEquals(1.25f, decoded.ttsSpeechRate, 0.001f)
        assertEquals(0.9f, decoded.ttsPitch, 0.001f)
        assertEquals("fr-FR", decoded.ttsLanguageTag)
        assertFalse(decoded.ttsStripMarkdown)
        assertEquals("en-US", decoded.sttLanguageTag)
        assertTrue(decoded.sttPreferOffline)
        assertTrue(decoded.sttAutoSendAssistant)
        assertFalse(decoded.sttAppendMode)
        assertTrue(decoded.privateLmAutoConnect)
        assertEquals("192.168.1.42", decoded.privateLmHost)
        assertEquals(8081, decoded.privateLmPort)
    }

    @Test
    fun `AiOrchestrator stripReasoningTags cleans closed and unclosed think blocks`() {
        val withThink = "<think>Analyse interne secrète\nsur plusieurs lignes</think>\nVoici la réponse finale."
        assertEquals("Voici la réponse finale.", AiOrchestrator.stripReasoningTags(withThink))

        val withThoughtJson = "<thought>Planification</thought>```json\n{\"message\":\"OK\",\"actions\":[]}\n```"
        assertTrue(AiOrchestrator.stripReasoningTags(withThoughtJson).contains("\"message\":\"OK\""))

        val unclosedPrefix = "Réponse claire.\n<think>raisonnement inachevé"
        // Strips trailing unclosed <think> tags while preserving preceding valid answer text
        assertEquals("Réponse claire.", AiOrchestrator.stripReasoningTags(unclosedPrefix))
        val leadingUnclosed = "<think>brouillon en cours sans fin"
        assertEquals(leadingUnclosed, AiOrchestrator.stripReasoningTags(leadingUnclosed))
    }

    @Test
    fun `AiContextBudgeter prioritizes pinned and valid blocks and excludes invalid`() {
        val sec = SectionEntity(id = "s1", projectId = "p1", name = "Architecture", sortOrder = 0)
        val invalidBlock = BlockEntity(
            id = "b_inv",
            projectId = "p1",
            sectionId = "s1",
            title = "Obsolète",
            content = "Contenu exclu",
            validityStatus = ValidityStatus.INVALID,
        )
        val toVerifyBlock = BlockEntity(
            id = "b_tv",
            projectId = "p1",
            sectionId = "s1",
            title = "À vérifier",
            content = "X".repeat(600),
            validityStatus = ValidityStatus.TO_VERIFY,
        )
        val pinnedValid = BlockEntity(
            id = "b_pin",
            projectId = "p1",
            sectionId = "s1",
            title = "Cœur épinglé",
            content = "Spécification critique conservée.",
            validityStatus = ValidityStatus.VALID,
            isPinned = true,
        )

        val result = AiContextBudgeter.buildAssistantContext(
            sections = listOf(sec),
            blocks = listOf(invalidBlock, toVerifyBlock, pinnedValid),
            maxChars = 420,
        )
        assertFalse(result.text.contains("Obsolète"))
        assertTrue(result.text.contains("Cœur épinglé"))
        assertTrue(result.wasTruncated)
        assertEquals(1, result.includedBlocks)
        assertEquals(2, result.totalCandidateBlocks)

        assertEquals(
            AiContextBudgeter.LOCAL_BUDGET_CHARS,
            AiContextBudgeter.budgetCharsFor(AiRoutingMode.LOCAL_ONLY),
        )
        assertEquals(
            AiContextBudgeter.LOCAL_BUDGET_CHARS,
            AiContextBudgeter.budgetCharsFor(AiRoutingMode.LOCAL_FIRST, hasLocalPreferred = true),
        )
        assertEquals(
            AiContextBudgeter.CLOUD_BUDGET_CHARS,
            AiContextBudgeter.budgetCharsFor(AiRoutingMode.AUTO_CLOUD_FIRST),
        )
    }

    @Test
    fun `AiClient parseNonStreamingPayload handles OpenAI JSON, Ollama NDJSON, and Anthropic`() {
        val openAiJson = """{"choices":[{"message":{"content":"Bonjour depuis OpenAI"}}]}"""
        assertEquals(
            "Bonjour depuis OpenAI",
            AiClient.parseNonStreamingPayload(openAiJson, ProviderType.OPENAI_COMPATIBLE),
        )

        val ollamaNdjson = """
            {"message":{"content":"Salut "},"done":false}
            {"message":{"content":"PrivateLM!"},"done":true}
        """.trimIndent()
        assertEquals(
            "Salut PrivateLM!",
            AiClient.parseNonStreamingPayload(ollamaNdjson, ProviderType.OPENAI_COMPATIBLE),
        )

        val anthropicJson = """{"content":[{"type":"text","text":"Réponse "},{"type":"text","text":"Claude"}]}"""
        assertEquals(
            "Réponse Claude",
            AiClient.parseNonStreamingPayload(anthropicJson, ProviderType.ANTHROPIC),
        )
    }

    @Test
    fun `AppErrorLog filter and exportTextReport sanitize headers and filter severities`() {
        AppErrorLog.record("Net", "Info réseau", severity = ErrorSeverity.INFO)
        AppErrorLog.record("Auth", "Erreur critique", severity = ErrorSeverity.ERROR)
        assertEquals(1, AppErrorLog.filter(ErrorSeverity.INFO).size)
        assertEquals(1, AppErrorLog.filter(ErrorSeverity.ERROR).size)
        assertEquals(2, AppErrorLog.filter(null).size)

        val report = AppErrorLog.exportTextReport(
            appVersion = "1.0",
            deviceSummary = "SDK 35 · Bearer sk-secret-1234567890",
        )
        assertTrue(report.contains("SDK 35"))
        assertFalse(report.contains("sk-secret-1234567890"))
    }

    @Test
    fun `CompanionCommandParser resolves French actions, apps, music, notes, and modules`() {
        assertEquals(
            CompanionIntent.OpenApp("spotify"),
            CompanionCommandParser.parse("ouvre Spotify"),
        )
        assertEquals(
            CompanionIntent.OpenUrl("github.com"),
            CompanionCommandParser.parse("va sur github.com"),
        )
        assertEquals(
            CompanionIntent.PlayMusic("focus lo-fi"),
            CompanionCommandParser.parse("joue focus lo-fi"),
        )
        assertEquals(
            CompanionIntent.ControlMusic(MusicControlAction.NEXT),
            CompanionCommandParser.parse("piste suivante"),
        )
        assertEquals(
            CompanionIntent.SetSleepTimer(15),
            CompanionCommandParser.parse("minuteur 15 minutes"),
        )
        assertEquals(
            CompanionIntent.CreateNoteBlock("tester le lecteur audio"),
            CompanionCommandParser.parse("note que tester le lecteur audio"),
        )
        assertEquals(
            CompanionIntent.ReadNotifications,
            CompanionCommandParser.parse("lis les notifications"),
        )
        assertEquals(
            CompanionIntent.RunDiagnostic,
            CompanionCommandParser.parse("lance l'auto-diagnostic"),
        )
        assertEquals(
            CompanionIntent.ToggleBubble(true),
            CompanionCommandParser.parse("active la bulle"),
        )
        assertEquals(
            CompanionIntent.Navigate(CompanionCommandNavigation.Providers, "Fournisseurs IA"),
            CompanionCommandParser.parse("ouvre fournisseurs"),
        )
        assertEquals(
            CompanionIntent.Silence,
            CompanionCommandParser.parse("silence"),
        )
    }

    @Test
    fun `SettingsBackup preserves Companion and MusicPlayer preferences`() {
        val backup = SettingsBackup(
            companionEnabled = true,
            companionName = "Nova",
            companionPersonality = CompanionPersonality.COACH,
            companionProactiveEnabled = true,
            companionAutoSpeakEnabled = false,
            companionAutoExecuteEnabled = true,
            companionSpeakNotifications = true,
            companionNotifyClipboard = false,
            companionNotifySystem = true,
            companionIntervalSec = 60,
            musicVolume = 0.68f,
            musicShuffle = true,
            musicRepeatMode = MusicRepeatMode.ALL,
            musicPlaybackSpeed = 1.15f,
            musicAutoDuckOnSpeech = true,
            musicTracks = listOf(
                MusicTrack(
                    id = "trk_1",
                    title = "Pluie du soir",
                    artist = "Synthèse locale",
                    ambientPresetName = "RAIN_SOFT",
                    durationMs = 120_000L,
                )
            ),
        )
        val codec = Json { ignoreUnknownKeys = true }
        val decoded = codec.decodeFromString<SettingsBackup>(codec.encodeToString(backup))
        assertEquals("Nova", decoded.companionName)
        assertEquals(CompanionPersonality.COACH, decoded.companionPersonality)
        assertFalse(decoded.companionAutoSpeakEnabled)
        assertEquals(60, decoded.companionIntervalSec)
        assertEquals(0.68f, decoded.musicVolume, 0.001f)
        assertTrue(decoded.musicShuffle)
        assertEquals(MusicRepeatMode.ALL, decoded.musicRepeatMode)
        assertEquals(1.15f, decoded.musicPlaybackSpeed, 0.001f)
        assertEquals("Pluie du soir", decoded.musicTracks.first().title)
    }

    @Test
    fun `AppLanguage resolution RTL flags and SettingsBackup persistence work cleanly`() {
        assertFalse(AppLanguage.FR.isRtl)
        assertFalse(AppLanguage.EN.isRtl)
        assertTrue(AppLanguage.AR.isRtl)
        assertEquals(AppLanguage.AR, AppLanguage.SYSTEM.resolve("ar"))
        assertEquals(AppLanguage.EN, AppLanguage.SYSTEM.resolve("en"))
        assertEquals(AppLanguage.FR, AppLanguage.SYSTEM.resolve("fr"))
        assertEquals(AppLanguage.FR, AppLanguage.SYSTEM.resolve("es"))
        assertEquals(AppLanguage.AR, AppLanguage.fromTag("ar-SA"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en_US"))
        assertEquals(AppLanguage.FR, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))

        val codec = Json { ignoreUnknownKeys = true }
        val backup = SettingsBackup(appLanguage = AppLanguage.AR)
        val decoded = codec.decodeFromString<SettingsBackup>(codec.encodeToString(backup))
        assertEquals(AppLanguage.AR, decoded.appLanguage)
    }

    @Test
    fun `L10n dictionaries and EnumLabels are populated for FR EN and AR`() {
        listOf(AppLanguage.FR, AppLanguage.EN, AppLanguage.AR).forEach { lang ->
            val s = L10n.strings(lang)
            assertEquals(lang, s.lang)
            assertTrue(s.common.appName.isNotBlank())
            assertTrue(s.home.projectsTitle.isNotBlank())
            assertTrue(s.project.finalPromptBtn.isNotBlank())
            assertTrue(s.editor.aiToolsTitle.isNotBlank())
            assertTrue(s.clipboard.title.isNotBlank())
            assertTrue(s.companion.title.isNotBlank())
            assertTrue(s.settings.title.isNotBlank())
            assertTrue(s.providers.title.isNotBlank())
            assertTrue(s.wiki.title.isNotBlank())
            assertTrue(s.overlay.hubTitle.isNotBlank())
            assertTrue(s.voice.cardTitle.isNotBlank())

            AppLanguage.entries.forEach { assertTrue(it.displayLabel(lang).isNotBlank()) }
            BlockType.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            SendStatus.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            SendDestination.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ValidityStatus.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ProgressStatus.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ProviderType.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AiRoutingMode.entries.forEach {
                assertTrue(it.label(lang).isNotBlank())
                assertTrue(it.subtitle(lang).isNotBlank())
            }
            ThemeMode.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            TextScaleOption.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ThemePalette.entries.forEach {
                assertTrue(it.label(lang).isNotBlank())
                assertTrue(it.subtitle(lang).isNotBlank())
            }
            FinalPromptLength.entries.forEach {
                assertTrue(it.label(lang).isNotBlank())
                assertTrue(it.guidance(lang).isNotBlank())
            }
            FinalPromptDestination.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AiActionSlot.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ClipboardCategory.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            HomeQuickAction.entries.forEach {
                assertTrue(it.label(lang).isNotBlank())
                assertTrue(it.subtitle(lang).isNotBlank())
            }
            PromptPresetCategory.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            CompanionPersonality.entries.forEach {
                assertTrue(it.label(lang).isNotBlank())
                assertTrue(it.tagline(lang).isNotBlank())
            }
            CompanionMood.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            MusicRepeatMode.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AmbientSoundPreset.entries.forEach {
                assertTrue(it.title(lang).isNotBlank())
                assertTrue(it.subtitle(lang).isNotBlank())
            }
            WikiCategory.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            DiagnosticState.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ErrorSeverity.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            ClipboardFilterMode.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
        }
    }

    @Test
    fun `CompanionCommandParser parses English and Arabic intents accurately`() {
        // English
        assertEquals(CompanionIntent.PlayMusic("lofi"), CompanionCommandParser.parse("play lofi"))
        assertEquals(CompanionIntent.ControlMusic(MusicControlAction.PAUSE), CompanionCommandParser.parse("pause music"))
        assertEquals(CompanionIntent.SetSleepTimer(20), CompanionCommandParser.parse("sleep timer 20 minutes"))
        assertEquals(CompanionIntent.ReadNotifications, CompanionCommandParser.parse("read notifications"))
        assertEquals(CompanionIntent.CreateNoteBlock("review UI layout"), CompanionCommandParser.parse("take a note review UI layout"))
        assertEquals(CompanionIntent.SetTheme(mode = ThemeMode.DARK), CompanionCommandParser.parse("enable dark mode"))
        assertEquals(CompanionIntent.ToggleBubble(false), CompanionCommandParser.parse("hide bubble"))
        assertEquals(CompanionIntent.RunDiagnostic, CompanionCommandParser.parse("run diagnostic"))
        assertEquals(CompanionIntent.Silence, CompanionCommandParser.parse("be quiet"))
        assertEquals(CompanionIntent.SurpriseMe, CompanionCommandParser.parse("surprise me"))
        assertEquals(CompanionIntent.OpenApp("youtube"), CompanionCommandParser.parse("open YouTube"))

        // Arabic
        assertEquals(CompanionIntent.PlayMusic(null), CompanionCommandParser.parse("شغل موسيقى"))
        assertEquals(CompanionIntent.ControlMusic(MusicControlAction.NEXT), CompanionCommandParser.parse("المقطع التالي"))
        assertEquals(CompanionIntent.SetSleepTimer(10), CompanionCommandParser.parse("مؤقت 10"))
        assertEquals(CompanionIntent.ReadNotifications, CompanionCommandParser.parse("اقرأ الإشعارات"))
        assertEquals(CompanionIntent.CreateNoteBlock("مراجعة التصميم"), CompanionCommandParser.parse("سجل ملاحظة مراجعة التصميم"))
        assertEquals(CompanionIntent.SetTheme(mode = ThemeMode.LIGHT), CompanionCommandParser.parse("الوضع الفاتح"))
        assertEquals(CompanionIntent.ToggleBubble(true), CompanionCommandParser.parse("فعّل الفقاعة"))
        assertEquals(CompanionIntent.RunDiagnostic, CompanionCommandParser.parse("تشخيص"))
        assertEquals(CompanionIntent.Silence, CompanionCommandParser.parse("صمت"))
        assertEquals(CompanionIntent.SurpriseMe, CompanionCommandParser.parse("فاجئني"))
        assertEquals(
            CompanionIntent.Navigate(CompanionCommandNavigation.Settings, "Réglages"),
            CompanionCommandParser.parse("افتح الاعدادات"),
        )
    }

    @Test
    fun `WikiData SpeechTextUtils and TokenEstimator support French English and Arabic`() {
        val enArticles = WikiData.articlesFor(AppLanguage.EN)
        val arArticles = WikiData.articlesFor(AppLanguage.AR)
        assertTrue(enArticles.isNotEmpty())
        assertEquals(enArticles.size, arArticles.size)
        assertTrue(WikiData.filterArticles("ollama", WikiCategory.AI_MODES, AppLanguage.EN).any { it.id == "wiki_ai_mode_b" })
        assertTrue(WikiData.buildOfflineAssistantAnswer("local model", AppLanguage.EN).contains("Mode B"))
        assertTrue(WikiData.buildOfflineAssistantAnswer("الوضع B أو Ollama", AppLanguage.AR).isNotBlank())
        assertTrue(WikiData.buildWikiContextForAi(AppLanguage.EN).contains("MFTH Planner"))
        assertTrue(WikiData.buildWikiContextForAi(AppLanguage.AR).contains("MFTH Planner"))

        assertEquals("fr-FR", SpeechTextUtils.resolveVoiceTag("", AppLanguage.FR))
        assertEquals("en-US", SpeechTextUtils.resolveVoiceTag("", AppLanguage.EN))
        assertEquals("ar-SA", SpeechTextUtils.resolveVoiceTag("", AppLanguage.AR))
        assertEquals("en-GB", SpeechTextUtils.resolveVoiceTag("en-GB", AppLanguage.AR))
        assertTrue(SpeechTextUtils.stripMarkdownForSpeech("```kt\nval a=1\n```", AppLanguage.EN).contains("Code block"))
        assertTrue(SpeechTextUtils.stripMarkdownForSpeech("```kt\nval a=1\n```", AppLanguage.AR).contains("كتلة كود"))

        assertTrue(TokenEstimator.formatStats("Hello world", AppLanguage.EN).contains("chars"))
        assertTrue(TokenEstimator.formatStats("مرحبا بكم", AppLanguage.AR).contains("حرف"))
        assertEquals("New block", TokenEstimator.autoTitleFromText("", lang = AppLanguage.EN))
        assertEquals("بطاقة جديدة", TokenEstimator.autoTitleFromText("", lang = AppLanguage.AR))
    }

    @Test
    fun `Enriched SeedData library has expected counts unique IDs and full FR EN AR localization`() {
        assertEquals(18, SeedData.defaultTemplates.size)
        assertEquals(26, SeedData.defaultActions.size)
        assertEquals(26, SeedData.defaultPromptPresets.size)
        assertEquals(18, SeedData.defaultTemplates.map { it.id }.toSet().size)
        assertEquals(26, SeedData.defaultActions.map { it.id }.toSet().size)
        assertEquals(26, SeedData.defaultPromptPresets.map { it.id }.toSet().size)

        listOf(AppLanguage.FR, AppLanguage.EN, AppLanguage.AR).forEach { lang ->
            SeedData.defaultTemplates.forEach { tpl ->
                assertTrue("template name blank for ${tpl.id}/$lang", tpl.localizedName(lang).isNotBlank())
                assertTrue("template desc blank for ${tpl.id}/$lang", tpl.localizedDescription(lang).isNotBlank())
            }
            SeedData.defaultActions.forEach { act ->
                assertTrue("action name blank for ${act.id}/$lang", act.localizedName(lang).isNotBlank())
                assertTrue("action instruction blank for ${act.id}/$lang", act.localizedInstruction(lang).isNotBlank())
            }
            SeedData.defaultPromptPresets.forEach { pre ->
                assertTrue("preset title blank for ${pre.id}/$lang", pre.localizedTitle(lang).isNotBlank())
                assertTrue("preset desc blank for ${pre.id}/$lang", pre.localizedDescription(lang).isNotBlank())
                assertTrue("preset content blank for ${pre.id}/$lang", pre.localizedContent(lang).isNotBlank())
            }
        }
        assertEquals(
            "Marketing campaign",
            SeedData.defaultTemplates.first { it.id == "tpl_marketing_campaign" }.localizedName(AppLanguage.EN),
        )
        assertEquals(
            "تدقيق أمني",
            SeedData.defaultActions.first { it.id == "act_security_check" }.localizedName(AppLanguage.AR),
        )
        assertTrue(
            WikiData.articles.first { it.id == "wiki_themes" }.summary.contains("24 palettes")
        )
    }

    @Test
    fun `AiOrchestrator strips mid-string unclosed reasoning tags and sanitizes JSON`() {
        assertEquals("Final answer", AiOrchestrator.stripReasoningTags("<think>draft</think> Final answer"))
        assertEquals("Clean intro", AiOrchestrator.stripReasoningTags("Clean intro <think>cut off mid-stream"))
        assertEquals("{\"a\":1}", AiOrchestrator.sanitizeJsonCandidate("\uFEFF{\"a\":1,}"))
        assertEquals("[1,2]", AiOrchestrator.sanitizeJsonCandidate("[1,2, ]"))
    }

    @Test
    fun `AiPrompts produces localized FR EN and AR system instructions`() {
        assertTrue(
            AiPrompts.buildFinalPromptSystem(FinalPromptLength.DETAILED, FinalPromptDestination.GEMINI_STUDIO, false, AppLanguage.FR)
                .contains("PROMPT FINAL")
        )
        assertTrue(
            AiPrompts.buildFinalPromptSystem(FinalPromptLength.DETAILED, FinalPromptDestination.GEMINI_STUDIO, false, AppLanguage.EN)
                .contains("FINAL PROMPT")
        )
        assertTrue(
            AiPrompts.buildFinalPromptSystem(FinalPromptLength.DETAILED, FinalPromptDestination.GEMINI_STUDIO, false, AppLanguage.AR)
                .contains("أمر نهائي")
        )
        assertTrue(AiPrompts.buildContradictionCheckSystem(AppLanguage.EN).contains("strict JSON"))
        assertTrue(AiPrompts.buildContradictionCheckSystem(AppLanguage.AR).contains("التناقضات"))
        assertTrue(AiPrompts.buildSplitTextSystem(listOf("Ideas"), AppLanguage.EN).contains("Existing project sections"))
        assertTrue(AiPrompts.buildSplitTextSystem(listOf("الأفكار"), AppLanguage.AR).contains("الأقسام الحالية"))
        assertTrue(AiPrompts.buildAssistantSystem("Proj", "Goal", AppLanguage.EN).contains("Always reply in English"))
        assertTrue(AiPrompts.buildAssistantSystem("مشروع", "هدف", AppLanguage.AR).contains("أجب دائماً بالعربية"))
    }

    @Test
    fun `UrlUtils supports IPv6 single-label LAN Tailscale and endpoint suffix cleanup`() {
        assertTrue(UrlUtils.isValidHttpUrl("http://[::1]:8080/v1"))
        assertTrue(UrlUtils.isValidHttpUrl("http://[fe80::1]:11434/v1"))
        assertTrue(UrlUtils.isValidHttpUrl("http://ollama:11434/v1"))
        assertTrue(UrlUtils.isValidHttpUrl("http://termux-phone:8080"))
        assertTrue(UrlUtils.isValidHttpUrl("https://api.openai.com/v1"))
        assertFalse(UrlUtils.isValidHttpUrl("http://bad host/v1"))
        assertFalse(UrlUtils.isValidHttpUrl("http://127.0.0.1:99999/v1"))
        assertFalse(UrlUtils.isValidHttpUrl("ftp://example.com"))

        assertTrue(UrlUtils.isLocalEndpoint("http://[::1]:8080/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://0.0.0.0:8080/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://ollama:11434/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://100.80.1.2:11434/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://my-pc.ts.net:11434/v1"))
        assertTrue(UrlUtils.isLocalEndpoint("http://169.254.1.10:8080/v1"))
        assertFalse(UrlUtils.isLocalEndpoint("https://api.openai.com/v1"))
        assertFalse(UrlUtils.isLocalEndpoint("https://openrouter.ai/api/v1"))

        assertEquals("http://192.168.1.50:1234/v1", UrlUtils.normalizeWithScheme("192.168.1.50:1234/v1"))
        assertEquals("http://ollama:11434/v1", UrlUtils.normalizeWithScheme("ollama:11434/v1/api/tags"))
        assertEquals("http://[::1]:8080/v1", UrlUtils.normalizeWithScheme("[::1]:8080/v1/props"))
        assertEquals("https://api.openai.com/v1", UrlUtils.normalizeWithScheme("api.openai.com/v1/chat/completions"))
        assertEquals("http://127.0.0.1:11434", UrlUtils.stripVersionSegment("http://127.0.0.1:11434/v1"))
        assertEquals("::1", UrlUtils.extractHost("http://[::1]:8080/v1"))
        assertEquals(8080, UrlUtils.extractPort("http://[::1]:8080/v1"))
    }

    @Test
    fun `AiClient parses OpenAI Ollama string-array llama-cpp and KoboldCpp model payloads`() {
        val openai = AiClient.parseModelsJson("""{"data":[{"id":"gpt-4o-mini","display_name":"GPT-4o Mini"}]}""")
        assertEquals(listOf("gpt-4o-mini"), openai.map { it.modelId })
        assertEquals("GPT-4o Mini", openai.first().displayName)

        val ollama = AiClient.parseModelsJson("""{"models":[{"model":"qwen2.5:1.5b"},{"name":"llama3.2:1b"}]}""")
        assertEquals(listOf("llama3.2:1b", "qwen2.5:1.5b"), ollama.map { it.modelId })

        val strings = AiClient.parseModelsJson("""["phi4-mini","smollm2:1.7b"]""")
        assertEquals(listOf("phi4-mini", "smollm2:1.7b"), strings.map { it.modelId })

        val llamaProps = AiClient.parseModelsJson("""{"model_path":"/models/Qwen2.5-1.5B-Q4_K_M.gguf"}""")
        assertEquals(listOf("Qwen2.5-1.5B-Q4_K_M.gguf"), llamaProps.map { it.modelId })

        val kobold = AiClient.parseModelsJson("""{"result":"koboldcpp/gemma-3-1b"}""")
        assertEquals(listOf("koboldcpp/gemma-3-1b"), kobold.map { it.modelId })
        assertEquals("gemma-3-1b", kobold.first().displayName)
    }

    @Test
    fun `AiClient parseModelListInput supports bulk text JSON comments and deduplication`() {
        val rawText = """
            # Small local models
            - qwen2.5:1.5b | Qwen 1.5B
            llama3.2:1b, phi4-mini; QWEN2.5:1.5B
            * smollm2:1.7b
        """.trimIndent()
        val parsed = AiClient.parseModelListInput(rawText)
        assertEquals(listOf("qwen2.5:1.5b", "llama3.2:1b", "phi4-mini", "smollm2:1.7b"), parsed.map { it.modelId })
        assertEquals("Qwen 1.5B", parsed.first().displayName)

        val fromJson = AiClient.parseModelListInput("""{"models":[{"name":"gemma3:1b"}]}""")
        assertEquals(listOf("gemma3:1b"), fromJson.map { it.modelId })

        assertTrue(com.example.data.model.SmallModelPresets.ALL.size >= 10)
        assertEquals(
            com.example.data.model.SmallModelPresets.ALL.size,
            com.example.data.model.SmallModelPresets.ALL.map { it.modelId.lowercase() }.toSet().size,
        )
    }

    @Test
    fun `Dove companion default identity dynamic context and non-repeating variants work in FR EN and AR`() {
        val prefs = UserPrefs()
        assertEquals("Dove", prefs.companionName)
        assertEquals("Dove", SettingsBackup().companionName)

        val project = ProjectEntity(
            id = "p_dove",
            name = "Launch Video",
            objective = "Ship teaser",
        )
        val summaries = listOf(
            ProjectSummary(
                project = project,
                totalBlocks = 6,
                doneBlocks = 2,
                unsentBlocks = 3,
                toVerifyBlocks = 1,
                sectionCount = 2,
            )
        )

        listOf(AppLanguage.FR, AppLanguage.EN, AppLanguage.AR).forEach { lang ->
            val p = prefs.copy(appLanguage = lang)
            val boot = CompanionCopy.bootThought(lang, p.companionName)
            assertTrue("boot missing Dove for $lang", boot.text.contains("Dove"))

            val greeting = CompanionCopy.greeting(p, summaries, true, "Focus Lo-Fi")
            assertTrue("greeting missing Dove for $lang", greeting.contains("Dove"))
            assertTrue("greeting missing project name for $lang", greeting.contains("Launch Video"))
            assertTrue("greeting missing track for $lang", greeting.contains("Focus Lo-Fi"))

            val sysPrompt = CompanionCopy.systemPromptForChat(p, summaries, true, "Focus Lo-Fi", 82)
            assertTrue("chat prompt missing Dove for $lang", sysPrompt.contains("Dove"))
            assertTrue("chat prompt missing project for $lang", sysPrompt.contains("Launch Video"))

            val autoPrompt = CompanionCopy.autonomousThoughtSystemPrompt(
                curPrefs = p,
                projects = summaries,
                playing = false,
                trackTitle = null,
                batteryPct = 55,
                isCharging = true,
                sessionMinutes = 40,
                lastClipHint = "github.com",
            )
            assertTrue("auto prompt missing Dove for $lang", autoPrompt.contains("Dove"))
            assertTrue("auto prompt missing clipboard hint for $lang", autoPrompt.contains("github.com"))

            val clip = CompanionCopy.clipboardReaction(
                lang = lang,
                hasUrl = true,
                isCode = false,
                isDup = false,
                cat = ClipboardCategory.LINK,
                preview = "https://www.example.org/docs",
            )
            assertTrue("clip reaction missing domain for $lang", clip.contains("example.org"))

            val milestone = CompanionCopy.projectReaction(
                lang = lang,
                name = "Dove",
                projectName = "Launch Video",
                completedDelta = 2,
                createdProject = false,
                addedBlocksDelta = 0,
                clearedVerify = false,
            )
            assertTrue("milestone missing project for $lang", milestone.contains("Launch Video"))
        }

        CompanionCopy.resetRotationForTests()
        val choices = listOf("alpha", "beta", "gamma")
        val first = CompanionCopy.pickVariant("k_test", choices)
        val second = CompanionCopy.pickVariant("k_test", choices)
        val third = CompanionCopy.pickVariant("k_test", choices)
        assertTrue(first != second)
        assertTrue(second != third)
    }

    @Test
    fun `native TTS and STT defaults are enabled out of the box`() {
        val prefs = UserPrefs()
        assertTrue(prefs.ttsEnabled)
        assertTrue(prefs.ttsAutoReadReplies)
        assertTrue(prefs.ttsStripMarkdown)
        assertTrue(prefs.sttAppendMode)

        val backup = SettingsBackup()
        assertTrue(backup.ttsEnabled)
        assertTrue(backup.ttsAutoReadReplies)
    }

    @Test
    fun `CompanionCommandParser parses dictation and scan downloads in FR EN AR`() {
        assertEquals(CompanionIntent.StartDictation, CompanionCommandParser.parse("dicter"))
        assertEquals(CompanionIntent.StartDictation, CompanionCommandParser.parse("mode dictée"))
        assertEquals(CompanionIntent.StartDictation, CompanionCommandParser.parse("start dictating"))
        assertEquals(CompanionIntent.StartDictation, CompanionCommandParser.parse("ابدأ الإملاء"))

        assertEquals(CompanionIntent.StopDictation, CompanionCommandParser.parse("arrête dicter"))
        assertEquals(CompanionIntent.StopDictation, CompanionCommandParser.parse("arrête de dicter maintenant"))
        assertEquals(CompanionIntent.StopDictation, CompanionCommandParser.parse("stop dictating"))
        assertEquals(CompanionIntent.StopDictation, CompanionCommandParser.parse("توقف عن الإملاء"))

        assertEquals(CompanionIntent.ScanDownloads, CompanionCommandParser.parse("scanne mon dossier download"))
        assertEquals(CompanionIntent.ScanDownloads, CompanionCommandParser.parse("scanner téléchargements"))
        assertEquals(CompanionIntent.ScanDownloads, CompanionCommandParser.parse("scan my downloads"))
        assertEquals(CompanionIntent.ScanDownloads, CompanionCommandParser.parse("افحص التنزيلات"))
    }

    @Test
    fun `DictationState and MusicPlayerController audio filter behave correctly`() {
        val rec = com.example.companion.DictationState.Recording(
            segments = listOf("Bonjour Dove", "Rappelle-moi demain matin"),
        )
        assertEquals("Bonjour Dove\nRappelle-moi demain matin", rec.fullText)
        assertEquals(5, rec.wordCount)

        assertTrue(com.example.companion.MusicPlayerController.isSupportedAudioFile("song.mp3", null))
        assertTrue(com.example.companion.MusicPlayerController.isSupportedAudioFile("clip.FLAC", "application/octet-stream"))
        assertTrue(com.example.companion.MusicPlayerController.isSupportedAudioFile("unknown", "audio/mpeg"))
        assertTrue(!com.example.companion.MusicPlayerController.isSupportedAudioFile("notes.pdf", "application/pdf"))
        assertTrue(!com.example.companion.MusicPlayerController.isSupportedAudioFile("photo.jpg", "image/jpeg"))
    }

    @Test
    fun `CompanionCommandParser parses memory intents in FR EN AR`() {
        assertEquals(
            CompanionIntent.RememberFact("j'aime le café"),
            CompanionCommandParser.parse("souviens-toi que j'aime le café"),
        )
        assertEquals(
            CompanionIntent.RememberFact("I prefer dark mode"),
            CompanionCommandParser.parse("remember that I prefer dark mode"),
        )
        assertEquals(
            CompanionIntent.RememberFact("أحب القهوة"),
            CompanionCommandParser.parse("تذكر أن أحب القهوة"),
        )
        assertEquals(CompanionIntent.ListMemories, CompanionCommandParser.parse("qu'est-ce que tu sais sur moi"))
        assertEquals(CompanionIntent.ListMemories, CompanionCommandParser.parse("what do you remember"))
        assertEquals(CompanionIntent.ListMemories, CompanionCommandParser.parse("ماذا تتذكر"))

        assertEquals(
            CompanionIntent.ForgetFact("café"),
            CompanionCommandParser.parse("oublie café"),
        )
        assertEquals(
            CompanionIntent.ForgetFact("dark mode"),
            CompanionCommandParser.parse("forget dark mode"),
        )
    }

    @Test
    fun `CompanionEngine cleans dictation locally and parses AI cleaned output`() {
        val cleaned = com.example.companion.CompanionEngine.cleanDictationLocally("  euh   bonjour  dove   comment ça va  ")
        assertTrue(cleaned.startsWith("B"))
        assertFalse(cleaned.contains("  "))
        assertFalse(cleaned.lowercase().contains("euh"))

        val (title, body) = com.example.companion.CompanionEngine.parseAiCleanedDictation(
            rawAiOutput = "TITLE: Plan de la semaine\nTEXT: Lundi finir le rapport. Mardi réviser le budget.",
            fallbackText = "fallback text",
            fallbackTitle = "Fallback Title",
        )
        assertEquals("Plan de la semaine", title)
        assertEquals("Lundi finir le rapport. Mardi réviser le budget.", body)

        val (fbTitle, fbBody) = com.example.companion.CompanionEngine.parseAiCleanedDictation(
            rawAiOutput = "   ",
            fallbackText = "fallback text",
            fallbackTitle = "Fallback Title",
        )
        assertEquals("Fallback Title", fbTitle)
        assertEquals("fallback text", fbBody)
    }

    @Test
    fun `CompanionCopy formats memory snippet and MusicPlayerState filters visibleQueue`() {
        assertEquals("", CompanionCopy.formatMemorySnippet(emptyList()))
        val snippet = CompanionCopy.formatMemorySnippet(
            listOf(
                com.example.companion.CompanionMemoryEntry(id = "m1", text = "Prefers concise replies"),
                com.example.companion.CompanionMemoryEntry(id = "m2", text = "Loves lo-fi music"),
            ),
            maxItems = 5,
        )
        assertTrue(snippet.contains("Prefers concise replies"))
        assertTrue(snippet.contains("Loves lo-fi music"))

        val t1 = com.example.companion.MusicTrack(id = "t1", title = "Track 1", artist = "A", uriString = "u1")
        val t2 = com.example.companion.MusicTrack(id = "t2", title = "Track 2", artist = "B", uriString = "u2")
        val pl = com.example.companion.MusicPlaylist(id = "pl_1", name = "Focus", trackIds = listOf("t2"))
        val stateAll = com.example.companion.MusicPlayerState(queue = listOf(t1, t2), playlists = listOf(pl), activePlaylistId = null)
        assertEquals(2, stateAll.visibleQueue.size)

        val stateFiltered = stateAll.copy(activePlaylistId = "pl_1")
        assertEquals(listOf(t2), stateFiltered.visibleQueue)
    }

    @Test
    fun `CompanionCommandParser handles note ca, multitasking parseAll, and rich music controls`() {
        assertEquals(CompanionIntent.NoteLastMessage, CompanionCommandParser.parse("note ça"))
        assertEquals(CompanionIntent.NoteLastMessage, CompanionCommandParser.parse("note ca"))
        assertEquals(CompanionIntent.NoteLastMessage, CompanionCommandParser.parse("note that"))
        assertEquals(CompanionIntent.NoteLastMessage, CompanionCommandParser.parse("سجل هذا"))

        assertEquals(
            CompanionIntent.CreateNoteBlock("acheter du café"),
            CompanionCommandParser.parse("note ça : acheter du café"),
        )
        assertEquals(
            CompanionIntent.CreateNoteBlock("call Alex tomorrow"),
            CompanionCommandParser.parse("note down call Alex tomorrow"),
        )

        val compound = CompanionCommandParser.parseAll("mets du lo-fi et note acheter du pain")
        assertEquals(2, compound.size)
        assertTrue(compound[0] is CompanionIntent.PlayMusic)
        assertEquals(CompanionIntent.CreateNoteBlock("acheter du pain"), compound[1])

        // Normal conversational sentence with "et" stays a single Chat turn!
        val chatSingle = CompanionCommandParser.parseAll("j'aime le pain et le beurre")
        assertEquals(1, chatSingle.size)
        assertTrue(chatSingle.first() is CompanionIntent.Chat)

        assertEquals(CompanionIntent.ControlMusic(com.example.companion.MusicControlAction.VOLUME_UP), CompanionCommandParser.parse("monte le son"))
        assertEquals(CompanionIntent.ControlMusic(com.example.companion.MusicControlAction.VOLUME_DOWN), CompanionCommandParser.parse("baisse le volume"))
        assertEquals(CompanionIntent.ControlMusic(com.example.companion.MusicControlAction.MUTE), CompanionCommandParser.parse("coupe le son"))
        assertEquals(CompanionIntent.ControlMusic(com.example.companion.MusicControlAction.REPEAT), CompanionCommandParser.parse("mode répétition"))
        assertEquals(CompanionIntent.ControlMusic(com.example.companion.MusicControlAction.RESTART), CompanionCommandParser.parse("recommence la piste"))
        assertEquals(CompanionIntent.SetMusicVolume(40), CompanionCommandParser.parse("volume à 40%"))
        assertEquals(CompanionIntent.SeekMusic(30), CompanionCommandParser.parse("avance 30 secondes"))
        assertEquals(CompanionIntent.SeekMusic(-15), CompanionCommandParser.parse("recule 15 secondes"))
    }

    @Test
    fun `CompanionCopy cleanForLiveSpeech strips markdown and live prompt avoids robotic clichés`() {
        val raw = "## Titre\n- **Bonjour** l'ami\n`code` ici"
        val clean = CompanionCopy.cleanForLiveSpeech(raw)
        assertFalse(clean.contains("**"))
        assertFalse(clean.contains("##"))
        assertFalse(clean.contains("`"))
        assertTrue(clean.contains("Bonjour"))

        val prompt = CompanionCopy.systemPromptForChat(
            curPrefs = UserPrefs(companionName = "Dove"),
            projects = emptyList(),
            playing = true,
            trackTitle = "Focus Lo-Fi",
            batteryPct = 80,
            voiceLiveMode = true,
        )
        assertTrue(prompt.contains("Gemini Live"))
        assertTrue(prompt.contains("Focus Lo-Fi"))
    }
}
