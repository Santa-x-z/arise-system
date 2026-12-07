package com.arise.system.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arise.system.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ariseDataStore: DataStore<Preferences> by preferencesDataStore(name = "arise_settings")

data class ArisePrefsState(
    val apiBaseUrl: String = BuildConfig.ARISE_API_BASE_URL,
    val notificationsEnabled: Boolean = false,
    val hydrationIntervalMin: Int = 120,
    val workoutReminderHour: Int = 18
)

class ArisePreferences(private val context: Context) {
    private object Keys {
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HYDRATION_INTERVAL_MIN = intPreferencesKey("hydration_interval_min")
        val WORKOUT_REMINDER_HOUR = intPreferencesKey("workout_reminder_hour")
    }

    val prefsFlow: Flow<ArisePrefsState> = context.ariseDataStore.data.map { prefs ->
        ArisePrefsState(
            apiBaseUrl = prefs[Keys.API_BASE_URL]?.takeIf { it.isNotBlank() } ?: BuildConfig.ARISE_API_BASE_URL,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            hydrationIntervalMin = prefs[Keys.HYDRATION_INTERVAL_MIN] ?: 120,
            workoutReminderHour = prefs[Keys.WORKOUT_REMINDER_HOUR] ?: 18
        )
    }

    suspend fun setApiBaseUrl(url: String) {
        context.ariseDataStore.edit { prefs ->
            prefs[Keys.API_BASE_URL] = url.trim().trimEnd('/')
        }
    }

    suspend fun setNotificationPrefs(
        enabled: Boolean,
        hydrationIntervalMin: Int,
        workoutReminderHour: Int
    ) {
        context.ariseDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
            prefs[Keys.HYDRATION_INTERVAL_MIN] = hydrationIntervalMin
            prefs[Keys.WORKOUT_REMINDER_HOUR] = workoutReminderHour
        }
    }
}
