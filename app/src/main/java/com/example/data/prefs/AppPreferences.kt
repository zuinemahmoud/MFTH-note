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
import com.example.data.model.AiActionSlot
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mfth_prefs")

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.INDIGO,
    val autoMarkSentOnCopy: Boolean = false,
    val defaultTimeoutSec: Int = 60,
    val aiTemperature: Float = 0.4f,
    val aiMaxTokens: Int = 4096,
    val preferredModelsBySlot: Map<String, String> = emptyMap(),
    val lastProjectId: String? = null,
    val vibrateOnCopy: Boolean = true,
    val clipboardAutoCapture: Boolean = true,
    val clipboardIgnoreSensitive: Boolean = true,
    val clipboardDedupe: Boolean = true,
    val clipboardMaxHistory: Int = 200,
    val clipboardGroupByCategory: Boolean = false,
)

class AppPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val AUTO_MARK_SENT = booleanPreferencesKey("auto_mark_sent_on_copy")
        val VIBRATE_ON_COPY = booleanPreferencesKey("vibrate_on_copy")
        val TIMEOUT_SEC = intPreferencesKey("default_timeout_sec")
        val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
        val AI_MAX_TOKENS = intPreferencesKey("ai_max_tokens")
        val PREFERRED_MODELS = stringPreferencesKey("preferred_models_json")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        val CLIP_AUTO_CAPTURE = booleanPreferencesKey("clipboard_auto_capture")
        val CLIP_IGNORE_SENSITIVE = booleanPreferencesKey("clipboard_ignore_sensitive")
        val CLIP_DEDUPE = booleanPreferencesKey("clipboard_dedupe")
        val CLIP_MAX_HISTORY = intPreferencesKey("clipboard_max_history")
        val CLIP_GROUP_BY_CATEGORY = booleanPreferencesKey("clipboard_group_by_category")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM

        val palette = prefs[Keys.THEME_PALETTE]?.let { name ->
            ThemePalette.entries.firstOrNull { it.name == name }
        } ?: ThemePalette.INDIGO

        val preferredJson = prefs[Keys.PREFERRED_MODELS].orEmpty()
        val preferredMap = if (preferredJson.isBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, String>>(preferredJson) }
                .getOrDefault(emptyMap())
        }

        UserPrefs(
            themeMode = theme,
            themePalette = palette,
            autoMarkSentOnCopy = prefs[Keys.AUTO_MARK_SENT] ?: false,
            vibrateOnCopy = prefs[Keys.VIBRATE_ON_COPY] ?: true,
            defaultTimeoutSec = (prefs[Keys.TIMEOUT_SEC] ?: 60).coerceIn(10, 300),
            aiTemperature = (prefs[Keys.AI_TEMPERATURE] ?: 0.4f).coerceIn(0f, 1.5f),
            aiMaxTokens = (prefs[Keys.AI_MAX_TOKENS] ?: 4096).coerceIn(512, 16384),
            preferredModelsBySlot = preferredMap,
            lastProjectId = prefs[Keys.LAST_PROJECT_ID],
            clipboardAutoCapture = prefs[Keys.CLIP_AUTO_CAPTURE] ?: true,
            clipboardIgnoreSensitive = prefs[Keys.CLIP_IGNORE_SENSITIVE] ?: true,
            clipboardDedupe = prefs[Keys.CLIP_DEDUPE] ?: true,
            clipboardMaxHistory = (prefs[Keys.CLIP_MAX_HISTORY] ?: 200).coerceIn(30, 1000),
            clipboardGroupByCategory = prefs[Keys.CLIP_GROUP_BY_CATEGORY] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.dataStore.edit { it[Keys.THEME_PALETTE] = palette.name }
    }

    suspend fun setAutoMarkSentOnCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MARK_SENT] = enabled }
    }

    suspend fun setVibrateOnCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE_ON_COPY] = enabled }
    }

    suspend fun setTimeoutSec(seconds: Int) {
        context.dataStore.edit { it[Keys.TIMEOUT_SEC] = seconds.coerceIn(10, 300) }
    }

    suspend fun setAiTemperature(temp: Float) {
        context.dataStore.edit { it[Keys.AI_TEMPERATURE] = temp.coerceIn(0f, 1.5f) }
    }

    suspend fun setAiMaxTokens(tokens: Int) {
        context.dataStore.edit { it[Keys.AI_MAX_TOKENS] = tokens.coerceIn(512, 16384) }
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
}

