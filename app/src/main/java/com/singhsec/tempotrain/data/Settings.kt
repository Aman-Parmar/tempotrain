package com.singhsec.tempotrain.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tempotrain_settings")

data class Settings(
    val onboarded: Boolean = false,
    val goal: String = "Build strength",
    val equipment: String = "Full gym",
    val experience: String = "Intermediate",
    val unit: String = "kg",
    val defaultRestSec: Int = 90,
    val soundCues: Boolean = true,
    val hapticCues: Boolean = true,
    val theme: String = "dark", // dark | light | system
    val reminders: Boolean = false,
    val reminderHour: Int = 17,
    val nextWorkoutName: String = "Push Day",
    val streak: Int = 0,
    val proCached: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val goal = stringPreferencesKey("goal")
        val equipment = stringPreferencesKey("equipment")
        val experience = stringPreferencesKey("experience")
        val unit = stringPreferencesKey("unit")
        val rest = intPreferencesKey("default_rest")
        val sound = booleanPreferencesKey("sound_cues")
        val haptics = booleanPreferencesKey("haptic_cues")
        val theme = stringPreferencesKey("theme")
        val reminders = booleanPreferencesKey("reminders")
        val reminderHour = intPreferencesKey("reminder_hour")
        val nextWorkout = stringPreferencesKey("next_workout")
        val streak = intPreferencesKey("streak")
        val proCached = booleanPreferencesKey("pro_cached")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> fromPrefs(p) }

    private fun fromPrefs(p: androidx.datastore.preferences.core.Preferences): Settings =
        Settings(
            onboarded = p[K.onboarded] ?: false,
            goal = p[K.goal] ?: "Build strength",
            equipment = p[K.equipment] ?: "Full gym",
            experience = p[K.experience] ?: "Intermediate",
            unit = p[K.unit] ?: "kg",
            defaultRestSec = p[K.rest] ?: 90,
            soundCues = p[K.sound] ?: true,
            hapticCues = p[K.haptics] ?: true,
            theme = p[K.theme] ?: "dark",
            reminders = p[K.reminders] ?: false,
            reminderHour = p[K.reminderHour] ?: 17,
            nextWorkoutName = p[K.nextWorkout] ?: "Push Day",
            streak = p[K.streak] ?: 0,
            proCached = p[K.proCached] ?: false
        )

    /** Atomic read-modify-write: concurrent updates cannot clobber each other. */
    suspend fun update(transform: (Settings) -> Settings): Settings {
        var result = Settings()
        context.dataStore.edit { p ->
            val s = transform(fromPrefs(p))
            result = s
            p[K.onboarded] = s.onboarded; p[K.goal] = s.goal; p[K.equipment] = s.equipment
            p[K.experience] = s.experience; p[K.unit] = s.unit; p[K.rest] = s.defaultRestSec
            p[K.sound] = s.soundCues; p[K.haptics] = s.hapticCues; p[K.theme] = s.theme
            p[K.reminders] = s.reminders; p[K.reminderHour] = s.reminderHour
            p[K.nextWorkout] = s.nextWorkoutName; p[K.streak] = s.streak; p[K.proCached] = s.proCached
        }
        return result
    }
}
