package com.example.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.BellSoundPlayer
import com.example.data.NoorStudyRepository
import com.example.data.local.NoorStudyDatabase
import com.example.data.local.NoorStudyPreferences
import com.example.data.local.NoteEntity
import com.example.data.local.UserPreferencesData
import com.example.ui.screens.CountdownParts
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class NoorTab {
    TIMER,
    BELL,
    NOTES,
    PROFILE
}

data class NoorStudyUiState(
    val activeTab: NoorTab = NoorTab.TIMER,
    val eventName: String = UserPreferencesData.DEFAULT_EVENT_NAME,
    val eventDate: String = UserPreferencesData.DEFAULT_EVENT_DATE,
    val countdown: CountdownParts = CountdownParts(),
    val streak: Int = 0,
    val isTappedToday: Boolean = false,
    val categories: List<String> = NoorStudyRepository.DEFAULT_CATEGORIES,
    val notes: List<NoteEntity> = emptyList(),
    val activeFilter: String = "All",
    val userName: String = UserPreferencesData.DEFAULT_USER_NAME,
    val userGoal: String = "",
    val soundEnabled: Boolean = true,
    val lightMode: Boolean = false
) {
    val headerUserBadge: String
        get() = if (userGoal.isNotBlank()) "$userName \u2022 $userGoal" else userName
}

class NoorStudyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NoorStudyRepository
    private val bellSoundPlayer = BellSoundPlayer()

    private val activeTabFlow = MutableStateFlow(NoorTab.TIMER)
    private val activeFilterFlow = MutableStateFlow("All")
    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    val uiState: StateFlow<NoorStudyUiState>

    init {
        val db = NoorStudyDatabase.getInstance(application)
        val prefs = NoorStudyPreferences(application)
        repository = NoorStudyRepository(db.noorStudyDao(), prefs)

        uiState = combine(
            repository.preferencesFlow,
            repository.categoriesFlow,
            repository.notesFlow,
            activeTabFlow,
            activeFilterFlow,
            nowMillisFlow
        ) { values ->
            val userPrefs = values[0] as UserPreferencesData
            @Suppress("UNCHECKED_CAST")
            val categories = values[1] as List<String>
            @Suppress("UNCHECKED_CAST")
            val notes = values[2] as List<NoteEntity>
            val tab = values[3] as NoorTab
            val filter = values[4] as String
            val now = values[5] as Long

            val todayStr = formatDateKey(now)
            val yesterdayStr = formatDateKey(now - MILLIS_PER_DAY)
            val validStreak = if (userPrefs.lastTapDate == todayStr || userPrefs.lastTapDate == yesterdayStr) {
                userPrefs.streak
            } else {
                0
            }

            NoorStudyUiState(
                activeTab = tab,
                eventName = userPrefs.eventName,
                eventDate = userPrefs.eventDate,
                countdown = computeCountdown(userPrefs.eventDate, now),
                streak = validStreak,
                isTappedToday = userPrefs.lastTapDate == todayStr,
                categories = categories.ifEmpty { NoorStudyRepository.DEFAULT_CATEGORIES },
                notes = notes,
                activeFilter = filter,
                userName = userPrefs.userName,
                userGoal = userPrefs.userGoal,
                soundEnabled = userPrefs.soundEnabled,
                lightMode = userPrefs.lightMode
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = NoorStudyUiState(
                countdown = computeCountdown(
                    UserPreferencesData.DEFAULT_EVENT_DATE,
                    System.currentTimeMillis()
                )
            )
        )

        viewModelScope.launch {
            repository.ensureDefaultCategories()
            validateCurrentStreak()
        }

        viewModelScope.launch {
            var lastDayKey = formatDateKey(System.currentTimeMillis())
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                nowMillisFlow.value = now
                val currentDayKey = formatDateKey(now)
                if (currentDayKey != lastDayKey) {
                    lastDayKey = currentDayKey
                    validateCurrentStreak()
                }
            }
        }
    }

    fun selectTab(tab: NoorTab) {
        activeTabFlow.value = tab
        if (tab == NoorTab.BELL) {
            viewModelScope.launch { validateCurrentStreak() }
        }
    }

    fun updateCountdown(eventName: String, dateIsoLocal: String) {
        if (dateIsoLocal.isBlank()) {
            emitMessage(R.string.msg_select_date_time)
            return
        }
        viewModelScope.launch {
            repository.updateCountdown(eventName, dateIsoLocal)
            nowMillisFlow.value = System.currentTimeMillis()
            emitMessage(R.string.msg_countdown_updated)
        }
    }

    fun ringStudyBell() {
        viewModelScope.launch {
            val today = formatDateKey(System.currentTimeMillis())
            val shouldPlaySound = repository.ringStudyBell(today)
            if (shouldPlaySound) {
                bellSoundPlayer.playChime()
            }
        }
    }

    fun selectFilter(category: String) {
        activeFilterFlow.value = category
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            repository.addCategory(name)
        }
    }

    fun addNote(category: String, text: String) {
        viewModelScope.launch {
            repository.addNote(category, text)
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun saveProfile(name: String, goal: String) {
        viewModelScope.launch {
            repository.saveProfile(name, goal)
            emitMessage(R.string.msg_profile_saved)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSoundEnabled(enabled)
        }
    }

    fun setLightMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLightMode(enabled)
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            activeFilterFlow.value = "All"
            activeTabFlow.value = NoorTab.TIMER
            nowMillisFlow.value = System.currentTimeMillis()
        }
    }

    private suspend fun validateCurrentStreak() {
        val now = System.currentTimeMillis()
        repository.validateStreak(
            today = formatDateKey(now),
            yesterday = formatDateKey(now - MILLIS_PER_DAY)
        )
    }

    private fun emitMessage(@StringRes resId: Int) {
        _messages.tryEmit(resId)
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L

        internal fun formatDateKey(epochMillis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getDefault()
            return sdf.format(cal.time)
        }

        internal fun computeCountdown(targetIsoLocal: String, nowMillis: Long): CountdownParts {
            val targetMillis = parseIsoLocalMillis(targetIsoLocal) ?: return CountdownParts()
            val diff = targetMillis - nowMillis
            if (diff <= 0L) return CountdownParts()

            val totalSeconds = diff / 1000L
            val days = totalSeconds / 86_400L
            val hours = (totalSeconds / 3_600L) % 24L
            val mins = (totalSeconds / 60L) % 60L
            val secs = totalSeconds % 60L

            return CountdownParts(
                days = days.toString().padStart(2, '0'),
                hours = hours.toString().padStart(2, '0'),
                mins = mins.toString().padStart(2, '0'),
                secs = secs.toString().padStart(2, '0')
            )
        }

        private fun parseIsoLocalMillis(isoLocal: String): Long? {
            val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
            for (pattern in patterns) {
                runCatching {
                    val sdf = SimpleDateFormat(pattern, Locale.US)
                    sdf.isLenient = false
                    sdf.timeZone = TimeZone.getDefault()
                    sdf.parse(isoLocal)?.time
                }.getOrNull()?.let { return it }
            }
            return null
        }
    }
}
