package com.pranav.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pranav_launcher_prefs"
)

class PreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val settingsKey = stringPreferencesKey("launcher_settings_json")

    val settingsFlow: Flow<LauncherSettings> = context.launcherDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val raw = prefs[settingsKey]
            if (raw.isNullOrBlank()) {
                LauncherSettings()
            } else {
                runCatching { json.decodeFromString<LauncherSettings>(raw) }
                    .getOrElse { LauncherSettings() }
            }
        }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let { raw ->
                runCatching { json.decodeFromString<LauncherSettings>(raw) }.getOrNull()
            } ?: LauncherSettings()
            val updated = transform(current)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    suspend fun replaceAll(newSettings: LauncherSettings) {
        context.launcherDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(newSettings)
        }
    }

    fun exportJson(settings: LauncherSettings): String {
        val pretty = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
        return pretty.encodeToString(
            LauncherBackup(
                schemaVersion = 1,
                exportedAtMillis = System.currentTimeMillis(),
                settings = settings
            )
        )
    }

    fun parseBackupJson(rawJson: String): Result<LauncherBackup> = runCatching {
        json.decodeFromString<LauncherBackup>(rawJson)
    }
}
