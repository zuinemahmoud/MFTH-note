package com.example.data.model

import com.example.companion.CompanionMemoryEntry
import com.example.companion.CompanionPersonality
import com.example.companion.MusicPlaylist
import com.example.companion.MusicRepeatMode
import com.example.companion.MusicTrack
import kotlinx.serialization.Serializable

data class ProjectSummary(
    val project: ProjectEntity,
    val totalBlocks: Int,
    val doneBlocks: Int,
    val unsentBlocks: Int,
    val toVerifyBlocks: Int,
    val sectionCount: Int,
) {
    val progress: Float
        get() = if (totalBlocks == 0) 0f else doneBlocks.toFloat() / totalBlocks.toFloat()
}

data class BlockFilter(
    val sendStatuses: Set<SendStatus> = emptySet(),
    val validityStatuses: Set<ValidityStatus> = emptySet(),
    val progressStatuses: Set<ProgressStatus> = emptySet(),
    val types: Set<BlockType> = emptySet(),
    val tags: Set<String> = emptySet(),
    val onlyModifiedSinceSent: Boolean = false,
) {
    val isActive: Boolean
        get() = sendStatuses.isNotEmpty() ||
            validityStatuses.isNotEmpty() ||
            progressStatuses.isNotEmpty() ||
            types.isNotEmpty() ||
            tags.isNotEmpty() ||
            onlyModifiedSinceSent

    val activeCount: Int
        get() = sendStatuses.size + validityStatuses.size + progressStatuses.size +
            types.size + tags.size + if (onlyModifiedSinceSent) 1 else 0
}

@Serializable
data class TemplateSectionDef(
    val name: String,
    val colorHex: Long = 0xFF0E7C7BL,
    val isFinalPrompts: Boolean = false,
)

@Serializable
data class PromptPreset(
    val id: String,
    val title: String,
    val description: String,
    val content: String,
    val category: PromptPresetCategory = PromptPresetCategory.WRITING,
    val isBuiltIn: Boolean = false,
)

@Serializable
data class SavedWebsite(
    val id: String,
    val title: String,
    val url: String,
    val isFavorite: Boolean = false,
    val lastVisitedAt: Long = System.currentTimeMillis(),
    val visitCount: Int = 1,
)

@Serializable
data class SettingsBackup(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.INDIGO,
    val textScale: TextScaleOption = TextScaleOption.NORMAL,
    val batterySaverMode: Boolean = false,
    val autoMarkSentOnCopy: Boolean = false,
    val vibrateOnCopy: Boolean = true,
    val soundFeedbackEnabled: Boolean = true,
    val floatingMenuEnabled: Boolean = true,
    val defaultTimeoutSec: Int = 60,
    val aiTemperature: Float = 0.4f,
    val aiMaxTokens: Int = 4096,
    val aiRoutingMode: AiRoutingMode = AiRoutingMode.AUTO_CLOUD_FIRST,
    val customSystemAssistant: String = "",
    val customSystemFinalPrompt: String = "",
    val customSystemSplit: String = "",
    val enabledQuickActionIds: List<String> = HomeQuickAction.DEFAULT_ORDER,
    val favoriteActionIds: Set<String> = emptySet(),
    val favoriteTemplateIds: Set<String> = emptySet(),
    val favoritePromptPresetIds: Set<String> = emptySet(),
    val clipboardAutoCapture: Boolean = true,
    val clipboardIgnoreSensitive: Boolean = true,
    val clipboardDedupe: Boolean = true,
    val clipboardMaxHistory: Int = 200,
    val clipboardGroupByCategory: Boolean = false,
    val systemOverlayEnabled: Boolean = false,
    val savedWebsites: List<SavedWebsite> = emptyList(),
    val favoriteAppPackages: Set<String> = emptySet(),
    val recentAppPackages: List<String> = emptyList(),
    val hiddenBubbleAppPackages: Set<String> = emptySet(),
    val bubbleInjectAppendMode: Boolean = false,
    val bubbleSizeDp: Int = 50,
    val bubbleOpacity: Float = 0.95f,
    val bubbleEdgeDockEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val ttsAutoReadReplies: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsLanguageTag: String = "",
    val ttsStripMarkdown: Boolean = true,
    val sttLanguageTag: String = "",
    val sttPreferOffline: Boolean = false,
    val sttAutoSendAssistant: Boolean = false,
    val sttAppendMode: Boolean = true,
    val privateLmAutoConnect: Boolean = true,
    val privateLmHost: String = "127.0.0.1",
    val privateLmPort: Int = 8080,
    val companionEnabled: Boolean = true,
    val companionName: String = "Dove",
    val companionPersonality: CompanionPersonality = CompanionPersonality.WARM_FRIEND,
    val companionProactiveEnabled: Boolean = true,
    val companionAutoSpeakEnabled: Boolean = true,
    val companionAutoExecuteEnabled: Boolean = true,
    val companionSpeakNotifications: Boolean = true,
    val companionNotifyClipboard: Boolean = true,
    val companionNotifySystem: Boolean = true,
    val companionIntervalSec: Int = 45,
    val musicVolume: Float = 0.85f,
    val musicShuffle: Boolean = false,
    val musicRepeatMode: MusicRepeatMode = MusicRepeatMode.ALL,
    val musicPlaybackSpeed: Float = 1.0f,
    val musicAutoDuckOnSpeech: Boolean = true,
    val musicTracks: List<MusicTrack> = emptyList(),
    val musicPlaylists: List<MusicPlaylist> = emptyList(),
    val companionMemories: List<CompanionMemoryEntry> = emptyList(),
    val dictationAiCleanup: Boolean = true,
    val dictationAutoCopy: Boolean = true,
    val dictationHandsFreeEnabled: Boolean = true,
    val dictationTargetProjectId: String? = null,
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val projects: List<ProjectEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val blocks: List<BlockEntity> = emptyList(),
    val versions: List<BlockVersionEntity> = emptyList(),
    val actions: List<AiActionEntity> = emptyList(),
    val templates: List<ProjectTemplateEntity> = emptyList(),
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val clipboardEntries: List<ClipboardEntryEntity> = emptyList(),
    val providersMeta: List<ProviderMetaExport> = emptyList(),
    val promptPresets: List<PromptPreset> = emptyList(),
    val settings: SettingsBackup? = null,
)

/** Métadonnées de fournisseurs sans AUCUNE clé API ni en-tête sensible. */
@Serializable
data class ProviderMetaExport(
    val id: String,
    val name: String,
    val type: ProviderType,
    val baseUrl: String,
    val isEnabled: Boolean,
)

@Serializable
data class SplitBlockProposal(
    val title: String,
    val content: String,
    val sectionName: String = "Boîte de réception",
    val type: String = "NOTE",
    val tags: List<String> = emptyList(),
    val selected: Boolean = true,
)

@Serializable
data class AssistantActionProposal(
    val id: String = "",
    val action: String, // create_block, create_section, rename_block, rename_section, move_block, merge_blocks, update_status
    val description: String = "",
    val title: String? = null,
    val content: String? = null,
    val sectionName: String? = null,
    val targetBlockId: String? = null,
    val targetBlockIds: List<String> = emptyList(),
    val targetSectionId: String? = null,
    val newName: String? = null,
    val blockType: String? = null,
    val validityStatus: String? = null,
    val progressStatus: String? = null,
    val sendStatus: String? = null,
    val tags: List<String> = emptyList(),
    val selected: Boolean = true,
)

@Serializable
data class AssistantStructuredReply(
    val message: String = "",
    val actions: List<AssistantActionProposal> = emptyList(),
)

data class UndoSnapshot(
    val label: String,
    val createdBlockIds: List<String> = emptyList(),
    val createdSectionIds: List<String> = emptyList(),
    val previousBlocks: List<BlockEntity> = emptyList(),
    val previousSections: List<SectionEntity> = emptyList(),
)

data class ProviderPreset(
    val name: String,
    val type: ProviderType,
    val baseUrl: String,
    val hint: String,
)

object ProviderPresets {
    val ALL = listOf(
        ProviderPreset("OpenAI", ProviderType.OPENAI_COMPATIBLE, "https://api.openai.com/v1", "Clé sk-..."),
        ProviderPreset("OpenRouter", ProviderType.OPENAI_COMPATIBLE, "https://openrouter.ai/api/v1", "Clé sk-or-..."),
        ProviderPreset("Groq", ProviderType.OPENAI_COMPATIBLE, "https://api.groq.com/openai/v1", "Clé gsk_..."),
        ProviderPreset("Mistral", ProviderType.OPENAI_COMPATIBLE, "https://api.mistral.ai/v1", "Clé Mistral"),
        ProviderPreset("Gemini (OpenAI)", ProviderType.OPENAI_COMPATIBLE, "https://generativelanguage.googleapis.com/v1beta/openai", "Clé AI Studio"),
        ProviderPreset("Anthropic", ProviderType.ANTHROPIC, "https://api.anthropic.com/v1", "Clé sk-ant-..."),
        ProviderPreset("PrivateLM (local)", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:8080/v1", "Serveur local PrivateLM (clé optionnelle)"),
        ProviderPreset("llama.cpp (local)", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:8080/v1", "Serveur GGUF local"),
        ProviderPreset("Ollama (téléphone)", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:11434/v1", "Serveur local sur ce téléphone"),
        ProviderPreset("LM Studio (local)", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:1234/v1", "Serveur local port 1234"),
        ProviderPreset("KoboldCpp (local)", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:5001/v1", "Serveur local port 5001"),
        ProviderPreset("vLLM / LocalAI", ProviderType.OPENAI_COMPATIBLE, "http://127.0.0.1:8000/v1", "Serveur local port 8000"),
        ProviderPreset("Ollama (réseau Wi-Fi)", ProviderType.OPENAI_COMPATIBLE, "http://192.168.1.10:11434/v1", "Serveur local sur PC/Mac"),
        ProviderPreset("Personnalisé", ProviderType.OPENAI_COMPATIBLE, "http://", "Toute URL HTTP/HTTPS compatible OpenAI ou Anthropic"),
    )
}

data class SmallModelPreset(
    val modelId: String,
    val displayName: String,
    val sizeTag: String,
)

object SmallModelPresets {
    val ALL = listOf(
        SmallModelPreset("qwen2.5:0.5b", "Qwen 2.5 0.5B", "0.5B"),
        SmallModelPreset("qwen2.5:1.5b", "Qwen 2.5 1.5B", "1.5B"),
        SmallModelPreset("qwen2.5:3b", "Qwen 2.5 3B", "3B"),
        SmallModelPreset("qwen3:1.7b", "Qwen 3 1.7B", "1.7B"),
        SmallModelPreset("qwen3:4b", "Qwen 3 4B", "4B"),
        SmallModelPreset("llama3.2:1b", "Llama 3.2 1B", "1B"),
        SmallModelPreset("llama3.2:3b", "Llama 3.2 3B", "3B"),
        SmallModelPreset("gemma3:1b", "Gemma 3 1B", "1B"),
        SmallModelPreset("gemma3:4b", "Gemma 3 4B", "4B"),
        SmallModelPreset("phi4-mini", "Phi-4 Mini", "3.8B"),
        SmallModelPreset("deepseek-r1:1.5b", "DeepSeek R1 Distill 1.5B", "1.5B"),
        SmallModelPreset("smollm2:1.7b", "SmolLM2 1.7B", "1.7B"),
        SmallModelPreset("tinyllama", "TinyLlama 1.1B", "1.1B"),
        SmallModelPreset("mistral:7b", "Mistral 7B", "7B"),
    )
}

data class ChatTurn(
    val role: String,
    val content: String,
)

data class AttemptLogEntry(
    val modelLabel: String,
    val providerName: String,
    val succeeded: Boolean,
    val errorFr: String? = null,
    val durationMs: Long = 0,
    val retried429: Boolean = false,
)

data class DiscoveredModel(
    val modelId: String,
    val displayName: String,
    val selected: Boolean = false,
)

data class DiscoverModelsResult(
    val models: List<DiscoveredModel>,
    val usedFallbackV1: Boolean = false,
    val suggestedBaseUrl: String? = null,
    val errorFr: String? = null,
)

data class LocalServerDetection(
    val label: String,
    val port: Int,
    val baseUrl: String,
    val isRunning: Boolean,
    val models: List<DiscoveredModel> = emptyList(),
    val statusDetail: String = "",
)

