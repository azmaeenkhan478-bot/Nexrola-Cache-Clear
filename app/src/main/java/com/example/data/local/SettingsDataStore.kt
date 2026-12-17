package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CleaningSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_cleaner_prefs")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val TURBO_MODE = booleanPreferencesKey("turbo_mode_enabled")
        val AUTO_SKIP_IGNORED = booleanPreferencesKey("auto_skip_ignored")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val MIN_CACHE_MB = intPreferencesKey("min_cache_threshold_mb")
        val FIRST_LAUNCH_SHOWN = booleanPreferencesKey("first_launch_shown")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BATTERY_MONITOR_GRANTED = booleanPreferencesKey("battery_monitor_granted")
        val AI_PERMISSION_GRANTED = booleanPreferencesKey("ai_permission_granted")
    }

    val settingsFlow: Flow<CleaningSettings> = context.dataStore.data.map { prefs ->
        CleaningSettings(
            turboModeEnabled = prefs[Keys.TURBO_MODE] ?: false,
            autoSkipIgnored = prefs[Keys.AUTO_SKIP_IGNORED] ?: true,
            showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: false,
            minCacheThresholdMb = prefs[Keys.MIN_CACHE_MB] ?: 1,
            firstLaunchShown = prefs[Keys.FIRST_LAUNCH_SHOWN] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            batteryMonitorGranted = prefs[Keys.BATTERY_MONITOR_GRANTED] ?: false,
            aiPermissionGranted = prefs[Keys.AI_PERMISSION_GRANTED] ?: false
        )
    }

    suspend fun setTurboMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TURBO_MODE] = enabled }
    }

    suspend fun setAutoSkipIgnored(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SKIP_IGNORED] = enabled }
    }

    suspend fun setShowSystemApps(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = enabled }
    }

    suspend fun setMinCacheThresholdMb(mb: Int) {
        context.dataStore.edit { it[Keys.MIN_CACHE_MB] = mb.coerceIn(0, 100) }
    }

    suspend fun markFirstLaunchShown() {
        context.dataStore.edit { it[Keys.FIRST_LAUNCH_SHOWN] = true }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setBatteryMonitorGranted(granted: Boolean) {
        context.dataStore.edit { it[Keys.BATTERY_MONITOR_GRANTED] = granted }
    }

    suspend fun setAiPermissionGranted(granted: Boolean) {
        context.dataStore.edit { it[Keys.AI_PERMISSION_GRANTED] = granted }
    }
}
