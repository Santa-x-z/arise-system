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
    val workoutReminderHour: Int = 18,
    val nutritionCaloriesGoal: Int = 0,
    val nutritionProteinGoal: Int = 0,
    val mealRemindersEnabled: Boolean = false
)

class ArisePreferences(private val context: Context) {
    private object Keys {
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val HYDRATION_INTERVAL_MIN = intPreferencesKey("hydration_interval_min")
        val WORKOUT_REMINDER_HOUR = intPreferencesKey("workout_reminder_hour")
        val NUTRITION_CALORIES_GOAL = intPreferencesKey("nutrition_calories_goal")
        val NUTRITION_PROTEIN_GOAL = intPreferencesKey("nutrition_protein_goal")
        val MEAL_REMINDERS_ENABLED = booleanPreferencesKey("meal_reminders_enabled")
    }

    val prefsFlow: Flow<ArisePrefsState> = context.ariseDataStore.data.map { prefs ->
        ArisePrefsState(
            apiBaseUrl = prefs[Keys.API_BASE_URL]?.takeIf { it.isNotBlank() } ?: BuildConfig.ARISE_API_BASE_URL,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            hydrationIntervalMin = prefs[Keys.HYDRATION_INTERVAL_MIN] ?: 120,
            workoutReminderHour = prefs[Keys.WORKOUT_REMINDER_HOUR] ?: 18,
            nutritionCaloriesGoal = prefs[Keys.NUTRITION_CALORIES_GOAL] ?: 0,
            nutritionProteinGoal = prefs[Keys.NUTRITION_PROTEIN_GOAL] ?: 0,
            mealRemindersEnabled = prefs[Keys.MEAL_REMINDERS_ENABLED] ?: false
        )
    }

    suspend fun setApiBaseUrl(url: String) {
        context.ariseDataStore.edit { prefs ->
            prefs[Keys.API_BASE_URL] = url.trim().trimEnd('/')
        }
    }

    suspend fun setNutritionPrefs(caloriesGoal: Int, proteinGoal: Int, remindersEnabled: Boolean) {
        context.ariseDataStore.edit { prefs ->
            prefs[Keys.NUTRITION_CALORIES_GOAL] = caloriesGoal.coerceIn(0, 10000)
            prefs[Keys.NUTRITION_PROTEIN_GOAL] = proteinGoal.coerceIn(0, 300)
            prefs[Keys.MEAL_REMINDERS_ENABLED] = remindersEnabled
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
