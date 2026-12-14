package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.noorStudyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noorstudy_prefs"
)

data class UserPreferencesData(
    val eventName: String = DEFAULT_EVENT_NAME,
    val eventDate: String = DEFAULT_EVENT_DATE,
    val streak: Int = 0,
    val lastTapDate: String = "",
    val userName: String = DEFAULT_USER_NAME,
    val userGoal: String = "",
    val soundEnabled: Boolean = true,
    val lightMode: Boolean = false
) {
    companion object {
        const val DEFAULT_EVENT_NAME = "Ramazan Countdown"
        const val DEFAULT_EVENT_DATE = "2027-02-08T00:00:00"
        const val DEFAULT_USER_NAME = "Student"
    }
}

class NoorStudyPreferences(private val context: Context) {

    private object Keys {
        val EVENT_NAME = stringPreferencesKey("ns_eventName")
        val EVENT_DATE = stringPreferencesKey("ns_eventDate")
        val STREAK = intPreferencesKey("ns_streak")
        val LAST_TAP = stringPreferencesKey("ns_lastTap")
        val USER_NAME = stringPreferencesKey("ns_name")
        val USER_GOAL = stringPreferencesKey("ns_goal")
        val SOUND = booleanPreferencesKey("ns_sound")
        val LIGHT_MODE = booleanPreferencesKey("ns_light")
        val CATS_SEEDED = booleanPreferencesKey("ns_cats_seeded")
    }

    val preferencesFlow: Flow<UserPreferencesData> = context.noorStudyDataStore.data.map { prefs ->
        UserPreferencesData(
            eventName = prefs[Keys.EVENT_NAME] ?: UserPreferencesData.DEFAULT_EVENT_NAME,
            eventDate = prefs[Keys.EVENT_DATE] ?: UserPreferencesData.DEFAULT_EVENT_DATE,
            streak = prefs[Keys.STREAK] ?: 0,
            lastTapDate = prefs[Keys.LAST_TAP] ?: "",
            userName = prefs[Keys.USER_NAME] ?: UserPreferencesData.DEFAULT_USER_NAME,
            userGoal = prefs[Keys.USER_GOAL] ?: "",
            soundEnabled = prefs[Keys.SOUND] ?: true,
            lightMode = prefs[Keys.LIGHT_MODE] ?: false
        )
    }

    suspend fun isCategoriesSeeded(): Boolean {
        return context.noorStudyDataStore.data.first()[Keys.CATS_SEEDED] ?: false
    }

    suspend fun setCategoriesSeeded(seeded: Boolean) {
        context.noorStudyDataStore.edit { prefs ->
            prefs[Keys.CATS_SEEDED] = seeded
        }
    }

    suspend fun updateCountdown(eventName: String?, eventDate: String) {
        context.noorStudyDataStore.edit { prefs ->
            if (!eventName.isNullOrBlank()) {
                prefs[Keys.EVENT_NAME] = eventName.trim()
            }
            prefs[Keys.EVENT_DATE] = eventDate
        }
    }

    suspend fun updateStreak(streak: Int, lastTapDate: String? = null) {
        context.noorStudyDataStore.edit { prefs ->
            prefs[Keys.STREAK] = streak
            if (lastTapDate != null) {
                prefs[Keys.LAST_TAP] = lastTapDate
            }
        }
    }

    suspend fun saveProfile(userName: String, userGoal: String) {
        context.noorStudyDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim().ifEmpty { UserPreferencesData.DEFAULT_USER_NAME }
            prefs[Keys.USER_GOAL] = userGoal.trim()
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.noorStudyDataStore.edit { prefs ->
            prefs[Keys.SOUND] = enabled
        }
    }

    suspend fun setLightMode(enabled: Boolean) {
        context.noorStudyDataStore.edit { prefs ->
            prefs[Keys.LIGHT_MODE] = enabled
        }
    }

    suspend fun clearAll() {
        context.noorStudyDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
