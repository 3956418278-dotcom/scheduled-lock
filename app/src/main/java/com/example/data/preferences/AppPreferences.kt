package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zhilv_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val DAILY_TARGET_MINUTES = intPreferencesKey("daily_target_minutes")
    }

    val themePreference: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
        runCatching { ThemePreference.valueOf(raw) }.getOrDefault(ThemePreference.SYSTEM)
    }

    val monitoringEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.MONITORING_ENABLED] ?: true
    }

    val dailyTargetMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.DAILY_TARGET_MINUTES] ?: 180
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setDailyTargetMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_TARGET_MINUTES] = minutes.coerceIn(30, 720) }
    }
}
