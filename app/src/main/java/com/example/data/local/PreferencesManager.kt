package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "daroyar_settings")

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val activeProfileId: Long = 1L,
    val userRole: String = "SELF", // SELF or FAMILY
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val alarmToneMode: String = "NOTIFICATION", // NOTIFICATION, ALARM, RINGTONE
    val snoozeMinutes: Int = 10,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val simpleModeEnabled: Boolean = false,
    val darkMode: Boolean = false,
    val fontScale: Float = 1.0f, // 0.9f, 1.0f, 1.15f, 1.3f
    val accentTheme: String = "EMERALD" // EMERALD, OCEAN, VIOLET, WARM
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val USER_ROLE = stringPreferencesKey("user_role")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ALARM_TONE_MODE = stringPreferencesKey("alarm_tone_mode")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val SIMPLE_MODE_ENABLED = booleanPreferencesKey("simple_mode_enabled")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L,
            userRole = prefs[Keys.USER_ROLE] ?: "SELF",
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            alarmToneMode = prefs[Keys.ALARM_TONE_MODE] ?: "NOTIFICATION",
            snoozeMinutes = prefs[Keys.SNOOZE_MINUTES] ?: 10,
            quietStartHour = prefs[Keys.QUIET_START_HOUR] ?: 23,
            quietEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
            simpleModeEnabled = prefs[Keys.SIMPLE_MODE_ENABLED] ?: false,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            accentTheme = prefs[Keys.ACCENT_THEME] ?: "EMERALD"
        )
    }

    suspend fun completeOnboarding(role: String, profileId: Long) {
        context.dataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.USER_ROLE] = role
            it[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun setActiveProfileId(id: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = id }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAlarmToneMode(mode: String) {
        context.dataStore.edit { it[Keys.ALARM_TONE_MODE] = mode }
    }

    suspend fun setSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SNOOZE_MINUTES] = minutes }
    }

    suspend fun setQuietHours(startHour: Int, endHour: Int) {
        context.dataStore.edit {
            it[Keys.QUIET_START_HOUR] = startHour
            it[Keys.QUIET_END_HOUR] = endHour
        }
    }

    suspend fun setSimpleMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SIMPLE_MODE_ENABLED] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setFontScale(scale: Float) {
        context.dataStore.edit { it[Keys.FONT_SCALE] = scale }
    }

    suspend fun setAccentTheme(theme: String) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = theme }
    }
}
