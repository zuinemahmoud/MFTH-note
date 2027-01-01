package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.companion.CompanionMemoryEntry
import com.example.companion.CompanionPersonality
import com.example.companion.MusicPlaylist
import com.example.companion.MusicRepeatMode
import com.example.companion.MusicTrack
import com.example.data.model.AiActionSlot
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
import com.example.data.model.HomeQuickAction
import com.example.data.model.PromptPreset
import com.example.data.model.SavedWebsite
import com.example.data.model.SettingsBackup
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.util.AppWindowHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mfth_prefs")

data class UserPrefs(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.INDIGO,
    val textScale: TextScaleOption = TextScaleOption.NORMAL,
    val batterySaverMode: Boolean = false,
    val hasSeenOnboarding: Boolean = false,
    val autoMarkSentOnCopy: Boolean = false,
    val defaultTimeoutSec: Int = 60,
    val aiTemperature: Float = 0.4f,
    val aiMaxTokens: Int = 4096,
    val aiRoutingMode: AiRoutingMode = AiRoutingMode.AUTO_CLOUD_FIRST,
    val customSystemAssistant: String = "",
    val customSystemFinalPrompt: String = "",
    val customSystemSplit: String = "",
    val preferredModelsBySlot: Map<String, String> = emptyMap(),
    val lastProjectId: String? = null,
    val vibrateOnCopy: Boolean = true,
    val soundFeedbackEnabled: Boolean = true,
    val floatingMenuEnabled: Boolean = true,
    val enabledQuickActionIds: List<String> = HomeQuickAction.DEFAULT_ORDER,
    val favoriteActionIds: Set<String> = emptySet(),
    val favoriteTemplateIds: Set<String> = emptySet(),
    val userPromptPresets: List<PromptPreset> = emptyList(),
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
    val activePlaylistId: String? = null,
    val companionMemories: List<CompanionMemoryEntry> = emptyList(),
    val dictationAiCleanup: Boolean = true,
    val dictationAutoCopy: Boolean = true,
    val dictationHandsFreeEnabled: Boolean = true,
    val dictationTargetProjectId: String? = null,
)

class AppPreferences(
    private val context: Context,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val TEXT_SCALE = stringPreferencesKey("text_scale")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver_mode")
        val SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        val AUTO_MARK_SENT = booleanPreferencesKey("auto_mark_sent_on_copy")
        val VIBRATE_ON_COPY = booleanPreferencesKey("vibrate_on_copy")
        val SOUND_FEEDBACK = booleanPreferencesKey("sound_feedback_enabled")
        val FLOATING_MENU = booleanPreferencesKey("floating_menu_enabled")
        val QUICK_ACTIONS_ORDER = stringPreferencesKey("quick_actions_order_json")
        val FAV_ACTIONS = stringPreferencesKey("favorite_actions_json")
        val FAV_TEMPLATES = stringPreferencesKey("favorite_templates_json")
        val USER_PROMPT_PRESETS = stringPreferencesKey("user_prompt_presets_json")
        val FAV_PROMPT_PRESETS = stringPreferencesKey("favorite_prompt_presets_json")
        val TIMEOUT_SEC = intPreferencesKey("default_timeout_sec")
        val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
        val AI_MAX_TOKENS = intPreferencesKey("ai_max_tokens")
        val AI_ROUTING_MODE = stringPreferencesKey("ai_routing_mode")
        val CUSTOM_SYS_ASSISTANT = stringPreferencesKey("custom_system_assistant")
        val CUSTOM_SYS_FINAL = stringPreferencesKey("custom_system_final_prompt")
        val CUSTOM_SYS_SPLIT = stringPreferencesKey("custom_system_split")
        val PREFERRED_MODELS = stringPreferencesKey("preferred_models_json")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        val CLIP_AUTO_CAPTURE = booleanPreferencesKey("clipboard_auto_capture")
        val CLIP_IGNORE_SENSITIVE = booleanPreferencesKey("clipboard_ignore_sensitive")
        val CLIP_DEDUPE = booleanPreferencesKey("clipboard_dedupe")
        val CLIP_MAX_HISTORY = intPreferencesKey("clipboard_max_history")
        val CLIP_GROUP_BY_CATEGORY = booleanPreferencesKey("clipboard_group_by_category")
        val SYSTEM_OVERLAY_ENABLED = booleanPreferencesKey("system_overlay_enabled")
        val SAVED_WEBSITES = stringPreferencesKey("saved_websites_json")
        val FAV_APP_PACKAGES = stringPreferencesKey("favorite_app_packages_json")
        val RECENT_APP_PACKAGES = stringPreferencesKey("recent_app_packages_json")
        val HIDDEN_BUBBLE_APP_PACKAGES = stringPreferencesKey("hidden_bubble_app_packages_json")
        val BUBBLE_INJECT_APPEND = booleanPreferencesKey("bubble_inject_append_mode")
        val BUBBLE_SIZE_DP = intPreferencesKey("bubble_size_dp")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val BUBBLE_EDGE_DOCK = booleanPreferencesKey("bubble_edge_dock_enabled")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_AUTO_READ = booleanPreferencesKey("tts_auto_read_replies")
        val TTS_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val TTS_LANG = stringPreferencesKey("tts_language_tag")
        val TTS_STRIP_MD = booleanPreferencesKey("tts_strip_markdown")
        val STT_LANG = stringPreferencesKey("stt_language_tag")
        val STT_OFFLINE = booleanPreferencesKey("stt_prefer_offline")
        val STT_AUTO_SEND = booleanPreferencesKey("stt_auto_send_assistant")
        val STT_APPEND = booleanPreferencesKey("stt_append_mode")
        val PRIVATELM_AUTO = booleanPreferencesKey("privatelm_auto_connect")
        val PRIVATELM_HOST = stringPreferencesKey("privatelm_host")
        val PRIVATELM_PORT = intPreferencesKey("privatelm_port")
        val COMPANION_ENABLED = booleanPreferencesKey("companion_enabled")
        val COMPANION_NAME = stringPreferencesKey("companion_name")
        val COMPANION_PERSONALITY = stringPreferencesKey("companion_personality")
        val COMPANION_PROACTIVE = booleanPreferencesKey("companion_proactive")
        val COMPANION_AUTO_SPEAK = booleanPreferencesKey("companion_auto_speak")
        val COMPANION_AUTO_EXECUTE = booleanPreferencesKey("companion_auto_execute")
        val COMPANION_SPEAK_NOTIFS = booleanPreferencesKey("companion_speak_notifs")
        val COMPANION_NOTIFY_CLIP = booleanPreferencesKey("companion_notify_clip")
        val COMPANION_NOTIFY_SYS = booleanPreferencesKey("companion_notify_sys")
        val COMPANION_INTERVAL_SEC = intPreferencesKey("companion_interval_sec")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val MUSIC_SHUFFLE = booleanPreferencesKey("music_shuffle")
        val MUSIC_REPEAT = stringPreferencesKey("music_repeat_mode")
        val MUSIC_SPEED = floatPreferencesKey("music_playback_speed")
        val MUSIC_AUTO_DUCK = booleanPreferencesKey("music_auto_duck_on_speech")
        val MUSIC_TRACKS = stringPreferencesKey("music_tracks_json")
        val MUSIC_PLAYLISTS = stringPreferencesKey("music_playlists_json")
        val ACTIVE_PLAYLIST_ID = stringPreferencesKey("active_playlist_id")
        val COMPANION_MEMORIES = stringPreferencesKey("companion_memories_json")
        val DICTATION_AI_CLEANUP = booleanPreferencesKey("dictation_ai_cleanup")
        val DICTATION_AUTO_COPY = booleanPreferencesKey("dictation_auto_copy")
        val DICTATION_HANDS_FREE = booleanPreferencesKey("dictation_hands_free_enabled")
        val DICTATION_TARGET_PROJECT_ID = stringPreferencesKey("dictation_target_project_id")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val appLanguage = prefs[Keys.APP_LANGUAGE]?.let { name ->
            AppLanguage.entries.firstOrNull { it.name == name }
        } ?: AppLanguage.SYSTEM

        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM

        val palette = prefs[Keys.THEME_PALETTE]?.let { name ->
            ThemePalette.entries.firstOrNull { it.name == name }
        } ?: ThemePalette.INDIGO

        val textScale = prefs[Keys.TEXT_SCALE]?.let { name ->
            TextScaleOption.entries.firstOrNull { it.name == name }
        } ?: TextScaleOption.NORMAL

        val routing = prefs[Keys.AI_ROUTING_MODE]?.let { name ->
            AiRoutingMode.entries.firstOrNull { it.name == name }
        } ?: AiRoutingMode.AUTO_CLOUD_FIRST

        val preferredJson = prefs[Keys.PREFERRED_MODELS].orEmpty()
        val preferredMap = if (preferredJson.isBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, String>>(preferredJson) }
                .getOrDefault(emptyMap())
        }

        val quickActions = prefs[Keys.QUICK_ACTIONS_ORDER].orEmpty().let { raw ->
            if (raw.isBlank()) HomeQuickAction.DEFAULT_ORDER
            else runCatching {
                json.decodeFromString<List<String>>(raw)
                    .filter { HomeQuickAction.fromId(it) != null }
                    .distinct()
            }.getOrDefault(HomeQuickAction.DEFAULT_ORDER)
        }

        val favActions = decodeStringSet(prefs[Keys.FAV_ACTIONS])
        val favTemplates = decodeStringSet(prefs[Keys.FAV_TEMPLATES])
        val favPresets = decodeStringSet(prefs[Keys.FAV_PROMPT_PRESETS])
        val userPresets = prefs[Keys.USER_PROMPT_PRESETS].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<PromptPreset>>(raw) }.getOrDefault(emptyList())
        }
        val savedSites = prefs[Keys.SAVED_WEBSITES].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<SavedWebsite>>(raw) }.getOrDefault(emptyList())
        }
        val favApps = decodeStringSet(prefs[Keys.FAV_APP_PACKAGES])
        val hiddenBubbleApps = decodeStringSet(prefs[Keys.HIDDEN_BUBBLE_APP_PACKAGES])
        val recentApps = prefs[Keys.RECENT_APP_PACKAGES].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }
        val companionPersonality = prefs[Keys.COMPANION_PERSONALITY]?.let { name ->
            CompanionPersonality.entries.firstOrNull { it.name == name }
        } ?: CompanionPersonality.WARM_FRIEND
        val musicRepeatMode = prefs[Keys.MUSIC_REPEAT]?.let { name ->
            MusicRepeatMode.entries.firstOrNull { it.name == name }
        } ?: MusicRepeatMode.ALL
        val musicTracks = prefs[Keys.MUSIC_TRACKS].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<MusicTrack>>(raw) }.getOrDefault(emptyList())
        }
        val musicPlaylists = prefs[Keys.MUSIC_PLAYLISTS].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<MusicPlaylist>>(raw) }.getOrDefault(emptyList())
        }
        val companionMemories = prefs[Keys.COMPANION_MEMORIES].orEmpty().let { raw ->
            if (raw.isBlank()) emptyList()
            else runCatching { json.decodeFromString<List<CompanionMemoryEntry>>(raw) }.getOrDefault(emptyList())
        }

        UserPrefs(
            appLanguage = appLanguage,
            themeMode = theme,
            themePalette = palette,
            textScale = textScale,
            batterySaverMode = prefs[Keys.BATTERY_SAVER] ?: false,
            hasSeenOnboarding = prefs[Keys.SEEN_ONBOARDING] ?: false,
            autoMarkSentOnCopy = prefs[Keys.AUTO_MARK_SENT] ?: false,
            vibrateOnCopy = prefs[Keys.VIBRATE_ON_COPY] ?: true,
            soundFeedbackEnabled = prefs[Keys.SOUND_FEEDBACK] ?: true,
            floatingMenuEnabled = prefs[Keys.FLOATING_MENU] ?: true,
            enabledQuickActionIds = quickActions,
            favoriteActionIds = favActions,
            favoriteTemplateIds = favTemplates,
            userPromptPresets = userPresets,
            favoritePromptPresetIds = favPresets,
            defaultTimeoutSec = (prefs[Keys.TIMEOUT_SEC] ?: 60).coerceIn(10, 600),
            aiTemperature = (prefs[Keys.AI_TEMPERATURE] ?: 0.4f).coerceIn(0f, 2.0f),
            aiMaxTokens = (prefs[Keys.AI_MAX_TOKENS] ?: 4096).coerceIn(256, 32768),
            aiRoutingMode = routing,
            customSystemAssistant = prefs[Keys.CUSTOM_SYS_ASSISTANT].orEmpty(),
            customSystemFinalPrompt = prefs[Keys.CUSTOM_SYS_FINAL].orEmpty(),
            customSystemSplit = prefs[Keys.CUSTOM_SYS_SPLIT].orEmpty(),
            preferredModelsBySlot = preferredMap,
            lastProjectId = prefs[Keys.LAST_PROJECT_ID],
            clipboardAutoCapture = prefs[Keys.CLIP_AUTO_CAPTURE] ?: true,
            clipboardIgnoreSensitive = prefs[Keys.CLIP_IGNORE_SENSITIVE] ?: true,
            clipboardDedupe = prefs[Keys.CLIP_DEDUPE] ?: true,
            clipboardMaxHistory = (prefs[Keys.CLIP_MAX_HISTORY] ?: 200).coerceIn(30, 1000),
            clipboardGroupByCategory = prefs[Keys.CLIP_GROUP_BY_CATEGORY] ?: false,
            systemOverlayEnabled = prefs[Keys.SYSTEM_OVERLAY_ENABLED] ?: false,
            savedWebsites = savedSites,
            favoriteAppPackages = favApps,
            recentAppPackages = recentApps,
            hiddenBubbleAppPackages = hiddenBubbleApps,
            bubbleInjectAppendMode = prefs[Keys.BUBBLE_INJECT_APPEND] ?: false,
            bubbleSizeDp = (prefs[Keys.BUBBLE_SIZE_DP] ?: 50).coerceIn(42, 64),
            bubbleOpacity = (prefs[Keys.BUBBLE_OPACITY] ?: 0.95f).coerceIn(0.45f, 1.0f),
            bubbleEdgeDockEnabled = prefs[Keys.BUBBLE_EDGE_DOCK] ?: true,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsAutoReadReplies = prefs[Keys.TTS_AUTO_READ] ?: true,
            ttsSpeechRate = (prefs[Keys.TTS_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            ttsPitch = (prefs[Keys.TTS_PITCH] ?: 1.0f).coerceIn(0.6f, 1.5f),
            ttsLanguageTag = prefs[Keys.TTS_LANG].orEmpty(),
            ttsStripMarkdown = prefs[Keys.TTS_STRIP_MD] ?: true,
            sttLanguageTag = prefs[Keys.STT_LANG].orEmpty(),
            sttPreferOffline = prefs[Keys.STT_OFFLINE] ?: false,
            sttAutoSendAssistant = prefs[Keys.STT_AUTO_SEND] ?: false,
            sttAppendMode = prefs[Keys.STT_APPEND] ?: true,
            privateLmAutoConnect = prefs[Keys.PRIVATELM_AUTO] ?: true,
            privateLmHost = (prefs[Keys.PRIVATELM_HOST] ?: "127.0.0.1").ifBlank { "127.0.0.1" },
            privateLmPort = (prefs[Keys.PRIVATELM_PORT] ?: 8080).coerceIn(1, 65535),
            companionEnabled = prefs[Keys.COMPANION_ENABLED] ?: true,
            companionName = (prefs[Keys.COMPANION_NAME] ?: "Dove").trim().let {
                if (it.isBlank() || it.equals("Atlas", ignoreCase = true)) "Dove" else it
            },
            companionPersonality = companionPersonality,
            companionProactiveEnabled = prefs[Keys.COMPANION_PROACTIVE] ?: true,
            companionAutoSpeakEnabled = prefs[Keys.COMPANION_AUTO_SPEAK] ?: true,
            companionAutoExecuteEnabled = prefs[Keys.COMPANION_AUTO_EXECUTE] ?: true,
            companionSpeakNotifications = prefs[Keys.COMPANION_SPEAK_NOTIFS] ?: true,
            companionNotifyClipboard = prefs[Keys.COMPANION_NOTIFY_CLIP] ?: true,
            companionNotifySystem = prefs[Keys.COMPANION_NOTIFY_SYS] ?: true,
            companionIntervalSec = (prefs[Keys.COMPANION_INTERVAL_SEC] ?: 45).coerceIn(15, 300),
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            musicShuffle = prefs[Keys.MUSIC_SHUFFLE] ?: false,
            musicRepeatMode = musicRepeatMode,
            musicPlaybackSpeed = (prefs[Keys.MUSIC_SPEED] ?: 1.0f).coerceIn(0.5f, 1.75f),
            musicAutoDuckOnSpeech = prefs[Keys.MUSIC_AUTO_DUCK] ?: true,
            musicTracks = musicTracks,
            musicPlaylists = musicPlaylists,
            activePlaylistId = prefs[Keys.ACTIVE_PLAYLIST_ID]?.takeIf { it.isNotBlank() },
            companionMemories = companionMemories,
            dictationAiCleanup = prefs[Keys.DICTATION_AI_CLEANUP] ?: true,
            dictationAutoCopy = prefs[Keys.DICTATION_AUTO_COPY] ?: true,
            dictationHandsFreeEnabled = prefs[Keys.DICTATION_HANDS_FREE] ?: true,
            dictationTargetProjectId = prefs[Keys.DICTATION_TARGET_PROJECT_ID]?.takeIf { it.isNotBlank() },
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            replay = 1,
        )

    private fun decodeStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching { json.decodeFromString<Set<String>>(raw) }.getOrDefault(emptySet())
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.dataStore.edit { it[Keys.THEME_PALETTE] = palette.name }
    }

    suspend fun setTextScale(scale: TextScaleOption) {
        context.dataStore.edit { it[Keys.TEXT_SCALE] = scale.name }
    }

    suspend fun setBatterySaverMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BATTERY_SAVER] = enabled }
    }

    suspend fun setHasSeenOnboarding(seen: Boolean) {
        context.dataStore.edit { it[Keys.SEEN_ONBOARDING] = seen }
    }

    suspend fun setAutoMarkSentOnCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MARK_SENT] = enabled }
    }

    suspend fun setVibrateOnCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE_ON_COPY] = enabled }
    }

    suspend fun setSoundFeedbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_FEEDBACK] = enabled }
    }

    suspend fun setFloatingMenuEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_MENU] = enabled }
    }

    suspend fun setEnabledQuickActions(ids: List<String>) {
        val cleaned = ids.filter { HomeQuickAction.fromId(it) != null }.distinct()
        context.dataStore.edit { it[Keys.QUICK_ACTIONS_ORDER] = json.encodeToString(cleaned) }
    }

    suspend fun toggleFavoriteAction(actionId: String) {
        context.dataStore.edit { prefs ->
            val next = decodeStringSet(prefs[Keys.FAV_ACTIONS]).toMutableSet()
            if (!next.add(actionId)) next.remove(actionId)
            prefs[Keys.FAV_ACTIONS] = json.encodeToString(next)
        }
    }

    suspend fun toggleFavoriteTemplate(templateId: String) {
        context.dataStore.edit { prefs ->
            val next = decodeStringSet(prefs[Keys.FAV_TEMPLATES]).toMutableSet()
            if (!next.add(templateId)) next.remove(templateId)
            prefs[Keys.FAV_TEMPLATES] = json.encodeToString(next)
        }
    }

    suspend fun setUserPromptPresets(presets: List<PromptPreset>) {
        context.dataStore.edit { it[Keys.USER_PROMPT_PRESETS] = json.encodeToString(presets) }
    }

    suspend fun toggleFavoritePromptPreset(presetId: String) {
        context.dataStore.edit { prefs ->
            val next = decodeStringSet(prefs[Keys.FAV_PROMPT_PRESETS]).toMutableSet()
            if (!next.add(presetId)) next.remove(presetId)
            prefs[Keys.FAV_PROMPT_PRESETS] = json.encodeToString(next)
        }
    }

    suspend fun setTimeoutSec(seconds: Int) {
        context.dataStore.edit { it[Keys.TIMEOUT_SEC] = seconds.coerceIn(10, 600) }
    }

    suspend fun setAiTemperature(temp: Float) {
        context.dataStore.edit { it[Keys.AI_TEMPERATURE] = temp.coerceIn(0f, 2.0f) }
    }

    suspend fun setAiMaxTokens(tokens: Int) {
        context.dataStore.edit { it[Keys.AI_MAX_TOKENS] = tokens.coerceIn(256, 32768) }
    }

    suspend fun setAiRoutingMode(mode: AiRoutingMode) {
        context.dataStore.edit { it[Keys.AI_ROUTING_MODE] = mode.name }
    }

    suspend fun setCustomSystemPrompts(assistant: String, finalPrompt: String, split: String) {
        context.dataStore.edit {
            it[Keys.CUSTOM_SYS_ASSISTANT] = assistant.trim()
            it[Keys.CUSTOM_SYS_FINAL] = finalPrompt.trim()
            it[Keys.CUSTOM_SYS_SPLIT] = split.trim()
        }
    }

    suspend fun setPreferredModel(slot: AiActionSlot, modelEntityId: String?) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PREFERRED_MODELS].orEmpty().let {
                if (it.isBlank()) mutableMapOf()
                else runCatching { json.decodeFromString<Map<String, String>>(it).toMutableMap() }
                    .getOrDefault(mutableMapOf())
            }
            if (modelEntityId.isNullOrBlank()) {
                current.remove(slot.key)
            } else {
                current[slot.key] = modelEntityId
            }
            prefs[Keys.PREFERRED_MODELS] = json.encodeToString(current)
        }
    }

    suspend fun setLastProjectId(projectId: String?) {
        context.dataStore.edit {
            if (projectId == null) it.remove(Keys.LAST_PROJECT_ID)
            else it[Keys.LAST_PROJECT_ID] = projectId
        }
    }

    suspend fun setClipboardAutoCapture(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLIP_AUTO_CAPTURE] = enabled }
    }

    suspend fun setClipboardIgnoreSensitive(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLIP_IGNORE_SENSITIVE] = enabled }
    }

    suspend fun setClipboardDedupe(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLIP_DEDUPE] = enabled }
    }

    suspend fun setClipboardMaxHistory(limit: Int) {
        context.dataStore.edit { it[Keys.CLIP_MAX_HISTORY] = limit.coerceIn(30, 1000) }
    }

    suspend fun setClipboardGroupByCategory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLIP_GROUP_BY_CATEGORY] = enabled }
    }

    suspend fun setSystemOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SYSTEM_OVERLAY_ENABLED] = enabled }
    }

    suspend fun upsertWebsite(
        rawUrl: String,
        customTitle: String? = null,
        favorite: Boolean? = null,
        incrementVisit: Boolean = false,
    ): SavedWebsite? {
        val url = AppWindowHelper.extractNormalizedUrl(rawUrl) ?: return null
        val now = System.currentTimeMillis()
        var saved: SavedWebsite? = null
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_WEBSITES].orEmpty().let { raw ->
                if (raw.isBlank()) mutableListOf()
                else runCatching { json.decodeFromString<List<SavedWebsite>>(raw).toMutableList() }
                    .getOrDefault(mutableListOf())
            }
            val normalizedKey = url.trimEnd('/').lowercase()
            val idx = current.indexOfFirst { it.url.trimEnd('/').lowercase() == normalizedKey }
            if (idx >= 0) {
                val prev = current[idx]
                val updated = prev.copy(
                    title = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: prev.title,
                    isFavorite = favorite ?: prev.isFavorite,
                    lastVisitedAt = now,
                    visitCount = if (incrementVisit) prev.visitCount + 1 else prev.visitCount,
                )
                current[idx] = updated
                saved = updated
            } else {
                val created = SavedWebsite(
                    id = "site_${UUID.randomUUID()}",
                    title = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: AppWindowHelper.deriveWebsiteTitle(url),
                    url = url,
                    isFavorite = favorite ?: false,
                    lastVisitedAt = now,
                    visitCount = 1,
                )
                current.add(0, created)
                saved = created
            }
            val sorted = current
                .sortedWith(compareByDescending<SavedWebsite> { it.isFavorite }.thenByDescending { it.lastVisitedAt })
                .take(80)
            prefs[Keys.SAVED_WEBSITES] = json.encodeToString(sorted)
        }
        return saved
    }

    suspend fun toggleWebsiteFavorite(siteId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_WEBSITES].orEmpty().let { raw ->
                if (raw.isBlank()) mutableListOf()
                else runCatching { json.decodeFromString<List<SavedWebsite>>(raw).toMutableList() }
                    .getOrDefault(mutableListOf())
            }
            val idx = current.indexOfFirst { it.id == siteId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(isFavorite = !current[idx].isFavorite)
                val sorted = current.sortedWith(
                    compareByDescending<SavedWebsite> { it.isFavorite }.thenByDescending { it.lastVisitedAt }
                )
                prefs[Keys.SAVED_WEBSITES] = json.encodeToString(sorted)
            }
        }
    }

    suspend fun removeWebsite(siteId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_WEBSITES].orEmpty().let { raw ->
                if (raw.isBlank()) emptyList()
                else runCatching { json.decodeFromString<List<SavedWebsite>>(raw) }.getOrDefault(emptyList())
            }
            prefs[Keys.SAVED_WEBSITES] = json.encodeToString(current.filterNot { it.id == siteId })
        }
    }

    suspend fun toggleFavoriteApp(packageName: String) {
        if (packageName.isBlank()) return
        context.dataStore.edit { prefs ->
            val next = decodeStringSet(prefs[Keys.FAV_APP_PACKAGES]).toMutableSet()
            if (!next.add(packageName)) next.remove(packageName)
            prefs[Keys.FAV_APP_PACKAGES] = json.encodeToString(next)
        }
    }

    suspend fun recordLaunchedApp(packageName: String) {
        if (packageName.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_APP_PACKAGES].orEmpty().let { raw ->
                if (raw.isBlank()) mutableListOf()
                else runCatching { json.decodeFromString<List<String>>(raw).toMutableList() }
                    .getOrDefault(mutableListOf())
            }
            current.removeAll { it == packageName }
            current.add(0, packageName)
            prefs[Keys.RECENT_APP_PACKAGES] = json.encodeToString(current.take(12))
        }
    }

    suspend fun toggleHiddenBubbleApp(packageName: String) {
        if (packageName.isBlank()) return
        context.dataStore.edit { prefs ->
            val next = decodeStringSet(prefs[Keys.HIDDEN_BUBBLE_APP_PACKAGES]).toMutableSet()
            if (!next.add(packageName)) next.remove(packageName)
            prefs[Keys.HIDDEN_BUBBLE_APP_PACKAGES] = json.encodeToString(next)
        }
    }

    suspend fun setBubbleInjectAppendMode(append: Boolean) {
        context.dataStore.edit { it[Keys.BUBBLE_INJECT_APPEND] = append }
    }

    suspend fun setBubbleSizeDp(sizeDp: Int) {
        context.dataStore.edit { it[Keys.BUBBLE_SIZE_DP] = sizeDp.coerceIn(42, 64) }
    }

    suspend fun setBubbleOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.BUBBLE_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setBubbleEdgeDockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUBBLE_EDGE_DOCK] = enabled }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsAutoReadReplies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_AUTO_READ] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.dataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.dataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setTtsLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.TTS_LANG] = tag.trim() }
    }

    suspend fun setTtsStripMarkdown(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_STRIP_MD] = enabled }
    }

    suspend fun setSttLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.STT_LANG] = tag.trim() }
    }

    suspend fun setSttPreferOffline(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STT_OFFLINE] = enabled }
    }

    suspend fun setSttAutoSendAssistant(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STT_AUTO_SEND] = enabled }
    }

    suspend fun setSttAppendMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STT_APPEND] = enabled }
    }

    suspend fun setPrivateLmAutoConnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRIVATELM_AUTO] = enabled }
    }

    suspend fun setPrivateLmEndpoint(host: String, port: Int) {
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val cleanPort = port.coerceIn(1, 65535)
        context.dataStore.edit {
            it[Keys.PRIVATELM_HOST] = cleanHost
            it[Keys.PRIVATELM_PORT] = cleanPort
        }
    }

    suspend fun setCompanionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_ENABLED] = enabled }
    }

    suspend fun setCompanionName(name: String) {
        val clean = name.trim().take(24).ifBlank { "Dove" }
        context.dataStore.edit { it[Keys.COMPANION_NAME] = clean }
    }

    suspend fun setCompanionPersonality(personality: CompanionPersonality) {
        context.dataStore.edit { it[Keys.COMPANION_PERSONALITY] = personality.name }
    }

    suspend fun setCompanionProactiveEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_PROACTIVE] = enabled }
    }

    suspend fun setCompanionAutoSpeakEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_AUTO_SPEAK] = enabled }
    }

    suspend fun setCompanionAutoExecuteEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_AUTO_EXECUTE] = enabled }
    }

    suspend fun setCompanionSpeakNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_SPEAK_NOTIFS] = enabled }
    }

    suspend fun setCompanionNotifyClipboard(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_NOTIFY_CLIP] = enabled }
    }

    suspend fun setCompanionNotifySystem(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPANION_NOTIFY_SYS] = enabled }
    }

    suspend fun setCompanionIntervalSec(seconds: Int) {
        context.dataStore.edit { it[Keys.COMPANION_INTERVAL_SEC] = seconds.coerceIn(15, 300) }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.dataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setMusicShuffle(shuffle: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_SHUFFLE] = shuffle }
    }

    suspend fun setMusicRepeatMode(mode: MusicRepeatMode) {
        context.dataStore.edit { it[Keys.MUSIC_REPEAT] = mode.name }
    }

    suspend fun setMusicPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.MUSIC_SPEED] = speed.coerceIn(0.5f, 1.75f) }
    }

    suspend fun setMusicAutoDuckOnSpeech(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_AUTO_DUCK] = enabled }
    }

    suspend fun setMusicTracks(tracks: List<MusicTrack>) {
        context.dataStore.edit { it[Keys.MUSIC_TRACKS] = json.encodeToString(tracks.take(200)) }
    }

    suspend fun setMusicPlaylists(playlists: List<MusicPlaylist>) {
        context.dataStore.edit { it[Keys.MUSIC_PLAYLISTS] = json.encodeToString(playlists.take(40)) }
    }

    suspend fun setActivePlaylistId(playlistId: String?) {
        context.dataStore.edit { prefs ->
            if (playlistId.isNullOrBlank()) prefs.remove(Keys.ACTIVE_PLAYLIST_ID)
            else prefs[Keys.ACTIVE_PLAYLIST_ID] = playlistId
        }
    }

    suspend fun setCompanionMemories(memories: List<CompanionMemoryEntry>) {
        context.dataStore.edit { it[Keys.COMPANION_MEMORIES] = json.encodeToString(memories.take(120)) }
    }

    suspend fun setDictationAiCleanup(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DICTATION_AI_CLEANUP] = enabled }
    }

    suspend fun setDictationAutoCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DICTATION_AUTO_COPY] = enabled }
    }

    suspend fun setDictationHandsFreeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DICTATION_HANDS_FREE] = enabled }
    }

    suspend fun setDictationTargetProjectId(projectId: String?) {
        context.dataStore.edit { prefs ->
            if (projectId.isNullOrBlank()) prefs.remove(Keys.DICTATION_TARGET_PROJECT_ID)
            else prefs[Keys.DICTATION_TARGET_PROJECT_ID] = projectId
        }
    }

    suspend fun exportUserPromptPresets(): List<PromptPreset> = prefsFlow.first().userPromptPresets

    suspend fun exportSettingsBackup(): SettingsBackup {
        val cur = prefsFlow.first()
        return SettingsBackup(
            appLanguage = cur.appLanguage,
            themeMode = cur.themeMode,
            themePalette = cur.themePalette,
            textScale = cur.textScale,
            batterySaverMode = cur.batterySaverMode,
            autoMarkSentOnCopy = cur.autoMarkSentOnCopy,
            vibrateOnCopy = cur.vibrateOnCopy,
            soundFeedbackEnabled = cur.soundFeedbackEnabled,
            floatingMenuEnabled = cur.floatingMenuEnabled,
            defaultTimeoutSec = cur.defaultTimeoutSec,
            aiTemperature = cur.aiTemperature,
            aiMaxTokens = cur.aiMaxTokens,
            aiRoutingMode = cur.aiRoutingMode,
            customSystemAssistant = cur.customSystemAssistant,
            customSystemFinalPrompt = cur.customSystemFinalPrompt,
            customSystemSplit = cur.customSystemSplit,
            enabledQuickActionIds = cur.enabledQuickActionIds,
            favoriteActionIds = cur.favoriteActionIds,
            favoriteTemplateIds = cur.favoriteTemplateIds,
            favoritePromptPresetIds = cur.favoritePromptPresetIds,
            clipboardAutoCapture = cur.clipboardAutoCapture,
            clipboardIgnoreSensitive = cur.clipboardIgnoreSensitive,
            clipboardDedupe = cur.clipboardDedupe,
            clipboardMaxHistory = cur.clipboardMaxHistory,
            clipboardGroupByCategory = cur.clipboardGroupByCategory,
            systemOverlayEnabled = cur.systemOverlayEnabled,
            savedWebsites = cur.savedWebsites,
            favoriteAppPackages = cur.favoriteAppPackages,
            recentAppPackages = cur.recentAppPackages,
            hiddenBubbleAppPackages = cur.hiddenBubbleAppPackages,
            bubbleInjectAppendMode = cur.bubbleInjectAppendMode,
            bubbleSizeDp = cur.bubbleSizeDp,
            bubbleOpacity = cur.bubbleOpacity,
            bubbleEdgeDockEnabled = cur.bubbleEdgeDockEnabled,
            ttsEnabled = cur.ttsEnabled,
            ttsAutoReadReplies = cur.ttsAutoReadReplies,
            ttsSpeechRate = cur.ttsSpeechRate,
            ttsPitch = cur.ttsPitch,
            ttsLanguageTag = cur.ttsLanguageTag,
            ttsStripMarkdown = cur.ttsStripMarkdown,
            sttLanguageTag = cur.sttLanguageTag,
            sttPreferOffline = cur.sttPreferOffline,
            sttAutoSendAssistant = cur.sttAutoSendAssistant,
            sttAppendMode = cur.sttAppendMode,
            privateLmAutoConnect = cur.privateLmAutoConnect,
            privateLmHost = cur.privateLmHost,
            privateLmPort = cur.privateLmPort,
            companionEnabled = cur.companionEnabled,
            companionName = cur.companionName,
            companionPersonality = cur.companionPersonality,
            companionProactiveEnabled = cur.companionProactiveEnabled,
            companionAutoSpeakEnabled = cur.companionAutoSpeakEnabled,
            companionAutoExecuteEnabled = cur.companionAutoExecuteEnabled,
            companionSpeakNotifications = cur.companionSpeakNotifications,
            companionNotifyClipboard = cur.companionNotifyClipboard,
            companionNotifySystem = cur.companionNotifySystem,
            companionIntervalSec = cur.companionIntervalSec,
            musicVolume = cur.musicVolume,
            musicShuffle = cur.musicShuffle,
            musicRepeatMode = cur.musicRepeatMode,
            musicPlaybackSpeed = cur.musicPlaybackSpeed,
            musicAutoDuckOnSpeech = cur.musicAutoDuckOnSpeech,
            musicTracks = cur.musicTracks,
            musicPlaylists = cur.musicPlaylists,
            companionMemories = cur.companionMemories,
            dictationAiCleanup = cur.dictationAiCleanup,
            dictationAutoCopy = cur.dictationAutoCopy,
            dictationHandsFreeEnabled = cur.dictationHandsFreeEnabled,
            dictationTargetProjectId = cur.dictationTargetProjectId,
        )
    }

    suspend fun applySettingsBackup(backup: SettingsBackup, mergeFavorites: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = backup.appLanguage.name
            prefs[Keys.THEME_MODE] = backup.themeMode.name
            prefs[Keys.THEME_PALETTE] = backup.themePalette.name
            prefs[Keys.TEXT_SCALE] = backup.textScale.name
            prefs[Keys.BATTERY_SAVER] = backup.batterySaverMode
            prefs[Keys.AUTO_MARK_SENT] = backup.autoMarkSentOnCopy
            prefs[Keys.VIBRATE_ON_COPY] = backup.vibrateOnCopy
            prefs[Keys.SOUND_FEEDBACK] = backup.soundFeedbackEnabled
            prefs[Keys.FLOATING_MENU] = backup.floatingMenuEnabled
            prefs[Keys.TIMEOUT_SEC] = backup.defaultTimeoutSec.coerceIn(10, 600)
            prefs[Keys.AI_TEMPERATURE] = backup.aiTemperature.coerceIn(0f, 2.0f)
            prefs[Keys.AI_MAX_TOKENS] = backup.aiMaxTokens.coerceIn(256, 32768)
            prefs[Keys.AI_ROUTING_MODE] = backup.aiRoutingMode.name
            if (backup.customSystemAssistant.isNotBlank()) prefs[Keys.CUSTOM_SYS_ASSISTANT] = backup.customSystemAssistant
            if (backup.customSystemFinalPrompt.isNotBlank()) prefs[Keys.CUSTOM_SYS_FINAL] = backup.customSystemFinalPrompt
            if (backup.customSystemSplit.isNotBlank()) prefs[Keys.CUSTOM_SYS_SPLIT] = backup.customSystemSplit
            val validQuick = backup.enabledQuickActionIds.filter { HomeQuickAction.fromId(it) != null }.distinct()
            if (validQuick.isNotEmpty()) prefs[Keys.QUICK_ACTIONS_ORDER] = json.encodeToString(validQuick)

            val favAct = if (mergeFavorites) decodeStringSet(prefs[Keys.FAV_ACTIONS]) + backup.favoriteActionIds else backup.favoriteActionIds
            val favTpl = if (mergeFavorites) decodeStringSet(prefs[Keys.FAV_TEMPLATES]) + backup.favoriteTemplateIds else backup.favoriteTemplateIds
            val favPre = if (mergeFavorites) decodeStringSet(prefs[Keys.FAV_PROMPT_PRESETS]) + backup.favoritePromptPresetIds else backup.favoritePromptPresetIds
            prefs[Keys.FAV_ACTIONS] = json.encodeToString(favAct)
            prefs[Keys.FAV_TEMPLATES] = json.encodeToString(favTpl)
            prefs[Keys.FAV_PROMPT_PRESETS] = json.encodeToString(favPre)

            prefs[Keys.CLIP_AUTO_CAPTURE] = backup.clipboardAutoCapture
            prefs[Keys.CLIP_IGNORE_SENSITIVE] = backup.clipboardIgnoreSensitive
            prefs[Keys.CLIP_DEDUPE] = backup.clipboardDedupe
            prefs[Keys.CLIP_MAX_HISTORY] = backup.clipboardMaxHistory.coerceIn(30, 1000)
            prefs[Keys.CLIP_GROUP_BY_CATEGORY] = backup.clipboardGroupByCategory
            prefs[Keys.SYSTEM_OVERLAY_ENABLED] = backup.systemOverlayEnabled
            if (backup.savedWebsites.isNotEmpty()) {
                val existingSites = if (mergeFavorites) {
                    prefs[Keys.SAVED_WEBSITES].orEmpty().let { raw ->
                        if (raw.isBlank()) emptyList()
                        else runCatching { json.decodeFromString<List<SavedWebsite>>(raw) }.getOrDefault(emptyList())
                    }
                } else emptyList()
                val mergedSites = (existingSites + backup.savedWebsites)
                    .distinctBy { it.url.trimEnd('/').lowercase() }
                    .sortedWith(compareByDescending<SavedWebsite> { it.isFavorite }.thenByDescending { it.lastVisitedAt })
                    .take(80)
                prefs[Keys.SAVED_WEBSITES] = json.encodeToString(mergedSites)
            }
            val favApps = if (mergeFavorites) decodeStringSet(prefs[Keys.FAV_APP_PACKAGES]) + backup.favoriteAppPackages else backup.favoriteAppPackages
            prefs[Keys.FAV_APP_PACKAGES] = json.encodeToString(favApps)
            val hiddenApps = if (mergeFavorites) decodeStringSet(prefs[Keys.HIDDEN_BUBBLE_APP_PACKAGES]) + backup.hiddenBubbleAppPackages else backup.hiddenBubbleAppPackages
            prefs[Keys.HIDDEN_BUBBLE_APP_PACKAGES] = json.encodeToString(hiddenApps)
            prefs[Keys.BUBBLE_INJECT_APPEND] = backup.bubbleInjectAppendMode
            prefs[Keys.BUBBLE_SIZE_DP] = backup.bubbleSizeDp.coerceIn(42, 64)
            prefs[Keys.BUBBLE_OPACITY] = backup.bubbleOpacity.coerceIn(0.45f, 1.0f)
            prefs[Keys.BUBBLE_EDGE_DOCK] = backup.bubbleEdgeDockEnabled
            prefs[Keys.TTS_ENABLED] = backup.ttsEnabled
            prefs[Keys.TTS_AUTO_READ] = backup.ttsAutoReadReplies
            prefs[Keys.TTS_RATE] = backup.ttsSpeechRate.coerceIn(0.6f, 1.8f)
            prefs[Keys.TTS_PITCH] = backup.ttsPitch.coerceIn(0.6f, 1.5f)
            prefs[Keys.TTS_LANG] = backup.ttsLanguageTag.trim()
            prefs[Keys.TTS_STRIP_MD] = backup.ttsStripMarkdown
            prefs[Keys.STT_LANG] = backup.sttLanguageTag.trim()
            prefs[Keys.STT_OFFLINE] = backup.sttPreferOffline
            prefs[Keys.STT_AUTO_SEND] = backup.sttAutoSendAssistant
            prefs[Keys.STT_APPEND] = backup.sttAppendMode
            prefs[Keys.PRIVATELM_AUTO] = backup.privateLmAutoConnect
            prefs[Keys.PRIVATELM_HOST] = backup.privateLmHost.trim().ifBlank { "127.0.0.1" }
            prefs[Keys.PRIVATELM_PORT] = backup.privateLmPort.coerceIn(1, 65535)
            prefs[Keys.COMPANION_ENABLED] = backup.companionEnabled
            prefs[Keys.COMPANION_NAME] = backup.companionName.trim().take(24).let {
                if (it.isBlank() || it.equals("Atlas", ignoreCase = true)) "Dove" else it
            }
            prefs[Keys.COMPANION_PERSONALITY] = backup.companionPersonality.name
            prefs[Keys.COMPANION_PROACTIVE] = backup.companionProactiveEnabled
            prefs[Keys.COMPANION_AUTO_SPEAK] = backup.companionAutoSpeakEnabled
            prefs[Keys.COMPANION_AUTO_EXECUTE] = backup.companionAutoExecuteEnabled
            prefs[Keys.COMPANION_SPEAK_NOTIFS] = backup.companionSpeakNotifications
            prefs[Keys.COMPANION_NOTIFY_CLIP] = backup.companionNotifyClipboard
            prefs[Keys.COMPANION_NOTIFY_SYS] = backup.companionNotifySystem
            prefs[Keys.COMPANION_INTERVAL_SEC] = backup.companionIntervalSec.coerceIn(15, 300)
            prefs[Keys.MUSIC_VOLUME] = backup.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.MUSIC_SHUFFLE] = backup.musicShuffle
            prefs[Keys.MUSIC_REPEAT] = backup.musicRepeatMode.name
            prefs[Keys.MUSIC_SPEED] = backup.musicPlaybackSpeed.coerceIn(0.5f, 1.75f)
            prefs[Keys.MUSIC_AUTO_DUCK] = backup.musicAutoDuckOnSpeech
            if (backup.musicTracks.isNotEmpty()) {
                prefs[Keys.MUSIC_TRACKS] = json.encodeToString(backup.musicTracks.take(200))
            }
            if (backup.musicPlaylists.isNotEmpty()) {
                prefs[Keys.MUSIC_PLAYLISTS] = json.encodeToString(backup.musicPlaylists.take(40))
            }
            if (backup.companionMemories.isNotEmpty()) {
                val existingMem = if (mergeFavorites) {
                    prefs[Keys.COMPANION_MEMORIES].orEmpty().let { raw ->
                        if (raw.isBlank()) emptyList()
                        else runCatching { json.decodeFromString<List<CompanionMemoryEntry>>(raw) }.getOrDefault(emptyList())
                    }
                } else emptyList()
                val mergedMem = (existingMem + backup.companionMemories)
                    .distinctBy { it.text.trim().lowercase() }
                    .take(120)
                prefs[Keys.COMPANION_MEMORIES] = json.encodeToString(mergedMem)
            }
            prefs[Keys.DICTATION_AI_CLEANUP] = backup.dictationAiCleanup
            prefs[Keys.DICTATION_AUTO_COPY] = backup.dictationAutoCopy
            prefs[Keys.DICTATION_HANDS_FREE] = backup.dictationHandsFreeEnabled
            backup.dictationTargetProjectId?.takeIf { it.isNotBlank() }?.let {
                prefs[Keys.DICTATION_TARGET_PROJECT_ID] = it
            }
            if (backup.recentAppPackages.isNotEmpty()) {
                prefs[Keys.RECENT_APP_PACKAGES] = json.encodeToString(backup.recentAppPackages.distinct().take(12))
            }
        }
    }
}
