package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiActionSlot
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mfth_prefs")

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoMarkSentOnCopy: Boolean = false,
    val defaultTimeoutSec: Int = 60,
    val preferredModelsBySlot: Map<String, String> = emptyMap(),
    val lastProjectId: String? = null,
)

class AppPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_MARK_SENT = booleanPreferencesKey("auto_mark_sent_on_copy")
        val TIMEOUT_SEC = intPreferencesKey("default_timeout_sec")
        val PREFERRED_MODELS = stringPreferencesKey("preferred_models_json")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.SYSTEM

        val preferredJson = prefs[Keys.PREFERRED_MODELS].orEmpty()
        val preferredMap = if (preferredJson.isBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, String>>(preferredJson) }
                .getOrDefault(emptyMap())
        }

        UserPrefs(
            themeMode = theme,
            autoMarkSentOnCopy = prefs[Keys.AUTO_MARK_SENT] ?: false,
            defaultTimeoutSec = (prefs[Keys.TIMEOUT_SEC] ?: 60).coerceIn(10, 300),
            preferredModelsBySlot = preferredMap,
            lastProjectId = prefs[Keys.LAST_PROJECT_ID],
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoMarkSentOnCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MARK_SENT] = enabled }
    }

    suspend fun setTimeoutSec(seconds: Int) {
        context.dataStore.edit { it[Keys.TIMEOUT_SEC] = seconds.coerceIn(10, 300) }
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
}
