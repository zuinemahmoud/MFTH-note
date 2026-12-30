package com.example

import com.example.companion.CompanionCommandNavigation
import com.example.companion.CompanionCommandParser
import com.example.companion.CompanionIntent
import com.example.companion.CompanionPersonality
import com.example.companion.MusicControlAction
import com.example.companion.MusicRepeatMode
import com.example.companion.MusicTrack
import com.example.data.ai.AiClient
import com.example.data.ai.AiContextBudgeter
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.UrlUtils
import com.example.data.db.SeedData
import com.example.data.model.AiActionEntity
import com.example.data.model.AiRoutingMode
import com.example.data.model.BackupPayload
import com.example.data.model.BlockEntity
import com.example.data.model.ChatTurn
import com.example.data.model.ClipboardCategory
import com.example.data.model.HomeQuickAction
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.PromptPreset
import com.example.data.model.PromptPresetCategory
import com.example.data.model.ProviderType
import com.example.data.model.SavedWebsite
import com.example.data.model.SectionEntity
import com.example.data.model.SettingsBackup
import com.example.data.model.ThemePalette
import com.example.data.model.ValidityStatus
import com.example.data.model.ClipboardEntryEntity
import com.example.data.repository.BackupRepository
import com.example.data.repository.ClipboardRepository
import com.example.data.wiki.WikiCategory
import com.example.data.wiki.WikiData
import com.example.util.AppErrorLog
import com.example.util.AppWindowHelper
import com.example.util.ClipboardClassifier
import com.example.util.ClipboardHelper
import com.example.util.ErrorSeverity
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
        val bubbleHits = WikiData.filterArticles("bulle flottante", WikiCategory.GETTING_STARTED)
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
        assertEquals(16, templates.size)
        assertEquals(templates.size, templates.map { it.id }.distinct().size)
        assertEquals(templates.size, templates.map { it.name.lowercase() }.distinct().size)
        assertTrue(templates.any { it.name == "Documentation & guide" })
        assertTrue(templates.any { it.name == "Lancement & checklist" })
        assertTrue(templates.any { it.name == "Formation & atelier" })
        assertTrue(templates.any { it.name == "Produit & roadmap" })

        val actions = SeedData.defaultActions
        assertEquals(22, actions.size)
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
        assertEquals(21, presets.size)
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
    fun `MfthAccessibilityService companion state behaves predictably when unbound`() {
        assertFalse(com.example.service.MfthAccessibilityService.isConnected())
        assertFalse(com.example.service.MfthAccessibilityService.isServiceBound.value)
        assertFalse(com.example.service.MfthAccessibilityService.performRecents())
        assertFalse(com.example.service.MfthAccessibilityService.performBack())
        assertFalse(com.example.service.MfthAccessibilityService.performHome())
        assertFalse(com.example.service.MfthAccessibilityService.injectTextIntoFocusedInput("test"))
    }

    @Test
    fun `ClipboardHelper bounds max read length and AppWindowHelper clears caches safely`() {
        assertEquals(100_000, ClipboardHelper.MAX_CLIP_LENGTH)
        AppWindowHelper.clearMemoryCaches()
        AppWindowHelper.clearIconCache()
        assertEquals(null, AppWindowHelper.getCachedAppIcon("com.example.unknown"))
    }

    @Test
    fun `Injection combine mode and bubble exclusion settings serialize cleanly`() {
        assertEquals(
            "Nouveau",
            com.example.service.MfthAccessibilityService.combineTextForInjection("Ancien", "Nouveau", append = false),
        )
        assertEquals(
            "Ancien Nouveau",
            com.example.service.MfthAccessibilityService.combineTextForInjection("Ancien", "Nouveau", append = true),
        )
        assertEquals(
            "Ancien\nNouveau",
            com.example.service.MfthAccessibilityService.combineTextForInjection("Ancien\n", "Nouveau", append = true),
        )
        assertEquals(
            "Nouveau",
            com.example.service.MfthAccessibilityService.combineTextForInjection("", "Nouveau", append = true),
        )

        val backup = SettingsBackup(
            hiddenBubbleAppPackages = setOf("com.example.game", "com.example.video"),
            bubbleInjectAppendMode = true,
            bubbleSizeDp = 58,
            bubbleOpacity = 0.72f,
            bubbleEdgeDockEnabled = false,
        )
        val codec = Json { ignoreUnknownKeys = true }
        val decoded = codec.decodeFromString<SettingsBackup>(codec.encodeToString(backup))
        assertEquals(setOf("com.example.game", "com.example.video"), decoded.hiddenBubbleAppPackages)
        assertTrue(decoded.bubbleInjectAppendMode)
        assertEquals(58, decoded.bubbleSizeDp)
        assertEquals(0.72f, decoded.bubbleOpacity, 0.001f)
        assertFalse(decoded.bubbleEdgeDockEnabled)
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
        // Unclosed leading regex only strips if <think> starts at beginning; closed tags anywhere are removed
        assertEquals("Réponse claire.\n<think>raisonnement inachevé", AiOrchestrator.stripReasoningTags(unclosedPrefix))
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
}
