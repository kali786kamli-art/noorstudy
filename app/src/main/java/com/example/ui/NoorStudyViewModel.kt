package com.example.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.BellSoundPlayer
import com.example.data.NoorStudyRepository
import com.example.data.local.CountdownEventEntity
import com.example.data.local.NoorStudyDatabase
import com.example.data.local.NoorStudyPreferences
import com.example.data.local.NoteEntity
import com.example.data.local.UserPreferencesData
import com.example.ui.components.formatTargetDateDisplay
import com.example.ui.screens.CountdownEventUiItem
import com.example.ui.screens.CountdownParts
import com.example.ui.screens.DayConsistencyItem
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

data class StreakStats(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalDays: Int = 0,
    val isTappedToday: Boolean = false,
    val last7Days: List<DayConsistencyItem> = emptyList()
)

data class NoorStudyUiState(
    val activeTab: NoorTab = NoorTab.TIMER,
    val headerDateText: String = "",
    val eventName: String = UserPreferencesData.DEFAULT_EVENT_NAME,
    val eventDateIso: String = UserPreferencesData.DEFAULT_EVENT_DATE,
    val countdown: CountdownParts = CountdownParts(),
    val otherEvents: List<CountdownEventUiItem> = emptyList(),
    val streakStats: StreakStats = StreakStats(),
    val soundEnabled: Boolean = true,
    val userName: String = UserPreferencesData.DEFAULT_USER_NAME,
    val userGoal: String = "",
    val categories: List<String> = NoorStudyRepository.DEFAULT_CATEGORIES,
    val notes: List<NoteEntity> = emptyList(),
    val activeFilter: String = "All",
    val searchQuery: String = ""
)

class NoorStudyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NoorStudyRepository
    private val bellSoundPlayer = BellSoundPlayer()

    private val activeTabFlow = MutableStateFlow(NoorTab.TIMER)
    private val activeFilterFlow = MutableStateFlow("All")
    private val searchQueryFlow = MutableStateFlow("")
    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    val uiState: StateFlow<NoorStudyUiState>

    init {
        val db = NoorStudyDatabase.getInstance(application)
        val prefs = NoorStudyPreferences(application)
        repository = NoorStudyRepository(db.noorStudyDao(), prefs)

        val persistenceFlow = combine(
            repository.preferencesFlow,
            repository.eventsFlow,
            repository.checkInDateKeysFlow,
            repository.categoriesFlow,
            repository.notesFlow
        ) { userPrefs, events, checkIns, categories, notes ->
            PersistedSnapshot(userPrefs, events, checkIns, categories, notes)
        }

        uiState = combine(
            persistenceFlow,
            activeTabFlow,
            activeFilterFlow,
            searchQueryFlow,
            nowMillisFlow
        ) { snapshot, tab, filter, query, now ->
            val effectiveCategories = snapshot.categories
            val effectiveFilter = if (filter != "All" && filter !in effectiveCategories) "All" else filter
            val otherEventItems = snapshot.events.map { entity ->
                CountdownEventUiItem(
                    id = entity.id,
                    name = entity.name,
                    targetDateIso = entity.targetDateIso,
                    formattedTarget = formatTargetDateDisplay(entity.targetDateIso),
                    countdown = computeCountdown(entity.targetDateIso, now)
                )
            }

            NoorStudyUiState(
                activeTab = tab,
                headerDateText = formatHeaderDate(now),
                eventName = snapshot.userPrefs.eventName,
                eventDateIso = snapshot.userPrefs.eventDate,
                countdown = computeCountdown(snapshot.userPrefs.eventDate, now),
                otherEvents = otherEventItems,
                streakStats = computeStreakStats(snapshot.checkIns, now),
                soundEnabled = snapshot.userPrefs.soundEnabled,
                userName = snapshot.userPrefs.userName,
                userGoal = snapshot.userPrefs.userGoal,
                categories = effectiveCategories,
                notes = snapshot.notes,
                activeFilter = effectiveFilter,
                searchQuery = query
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = buildInitialState(System.currentTimeMillis())
        )

        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
        }

        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                nowMillisFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun selectTab(tab: NoorTab) {
        activeTabFlow.value = tab
    }

    fun updateMainCountdown(eventName: String, dateIsoLocal: String) {
        if (dateIsoLocal.isBlank()) {
            emitMessage(R.string.msg_select_date_time)
            return
        }
        viewModelScope.launch {
            repository.updateMainCountdown(eventName, dateIsoLocal)
            nowMillisFlow.value = System.currentTimeMillis()
            emitMessage(R.string.msg_countdown_updated)
        }
    }

    fun addCountdownEvent(name: String, dateIsoLocal: String) {
        if (name.isBlank()) {
            emitMessage(R.string.msg_enter_event_name)
            return
        }
        if (dateIsoLocal.isBlank()) {
            emitMessage(R.string.msg_select_date_time)
            return
        }
        viewModelScope.launch {
            repository.addCountdownEvent(name, dateIsoLocal)
            nowMillisFlow.value = System.currentTimeMillis()
            emitMessage(R.string.msg_event_added)
        }
    }

    fun deleteCountdownEvent(eventId: Long) {
        viewModelScope.launch {
            repository.deleteCountdownEvent(eventId)
        }
    }

    fun ringStudyBell() {
        viewModelScope.launch {
            val todayKey = formatDateKey(System.currentTimeMillis())
            val shouldPlaySound = repository.ringStudyBell(todayKey)
            if (shouldPlaySound) {
                bellSoundPlayer.playChime()
            }
        }
    }

    fun toggleSound() {
        viewModelScope.launch {
            repository.toggleSoundEnabled()
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSoundEnabled(enabled)
        }
    }

    fun saveProfile(name: String, goal: String) {
        viewModelScope.launch {
            repository.saveProfile(name, goal)
            emitMessage(R.string.msg_profile_saved)
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            activeFilterFlow.value = "All"
            searchQueryFlow.value = ""
            activeTabFlow.value = NoorTab.TIMER
            nowMillisFlow.value = System.currentTimeMillis()
            emitMessage(R.string.msg_data_reset)
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectFilter(category: String) {
        activeFilterFlow.value = category
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            repository.addCategory(name)
        }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch {
            if (activeFilterFlow.value == name) {
                activeFilterFlow.value = "All"
            }
            repository.deleteCategory(name)
        }
    }

    fun saveNote(existingId: Long?, category: String, title: String, text: String) {
        viewModelScope.launch {
            repository.saveNote(existingId, category, title, text)
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    private fun emitMessage(@StringRes resId: Int) {
        _messages.tryEmit(resId)
    }

    private data class PersistedSnapshot(
        val userPrefs: UserPreferencesData,
        val events: List<CountdownEventEntity>,
        val checkIns: Set<String>,
        val categories: List<String>,
        val notes: List<NoteEntity>
    )

    companion object {
        private fun buildInitialState(now: Long): NoorStudyUiState {
            return NoorStudyUiState(
                headerDateText = formatHeaderDate(now),
                countdown = computeCountdown(UserPreferencesData.DEFAULT_EVENT_DATE, now),
                streakStats = computeStreakStats(emptySet(), now)
            )
        }

        internal fun formatHeaderDate(epochMillis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            val sdf = SimpleDateFormat("EEEE, d MMM yyyy", Locale.US)
            sdf.timeZone = TimeZone.getDefault()
            return sdf.format(cal.time)
        }

        internal fun formatDateKey(epochMillis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            return formatCalendarKey(cal)
        }

        private fun formatCalendarKey(cal: Calendar): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = cal.timeZone
            return sdf.format(cal.time)
        }

        internal fun computeStreakStats(checkInKeys: Set<String>, nowMillis: Long): StreakStats {
            val todayCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayKey = formatCalendarKey(todayCal)
            val isTappedToday = todayKey in checkInKeys

            val cursor = (todayCal.clone() as Calendar)
            if (!isTappedToday) {
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            }
            var currentStreak = 0
            while (formatCalendarKey(cursor) in checkInKeys) {
                currentStreak++
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            }

            val sortedDates = checkInKeys.mapNotNull { parseDateKeyToDayEpoch(it) }.sorted()
            var bestStreak = 0
            var running = 0
            var prevDay: Long? = null
            for (day in sortedDates) {
                running = if (prevDay != null && day == prevDay + 1L) running + 1 else 1
                if (running > bestStreak) bestStreak = running
                prevDay = day
            }

            val shortDayFormat = SimpleDateFormat("EEE", Locale.US)
            val dayOfMonthFormat = SimpleDateFormat("d", Locale.US)
            val last7 = (-6..0).map { offset ->
                val dayCal = (todayCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                val key = formatCalendarKey(dayCal)
                DayConsistencyItem(
                    dateKey = key,
                    dayShortName = shortDayFormat.format(dayCal.time),
                    dayOfMonth = dayOfMonthFormat.format(dayCal.time),
                    isToday = offset == 0,
                    isCompleted = key in checkInKeys
                )
            }

            return StreakStats(
                currentStreak = currentStreak,
                bestStreak = bestStreak,
                totalDays = checkInKeys.size,
                isTappedToday = isTappedToday,
                last7Days = last7
            )
        }

        private fun parseDateKeyToDayEpoch(dateKey: String): Long? {
            return runCatching {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val millis = sdf.parse(dateKey)?.time ?: return null
                millis / 86_400_000L
            }.getOrNull()
        }

        internal fun computeCountdown(targetIsoLocal: String, nowMillis: Long): CountdownParts {
            val targetMillis = parseIsoLocalMillis(targetIsoLocal) ?: return CountdownParts(isEnded = true)
            val diff = targetMillis - nowMillis
            if (diff <= 0L) return CountdownParts(isEnded = true)

            val totalSeconds = diff / 1000L
            val days = totalSeconds / 86_400L
            val hours = (totalSeconds / 3_600L) % 24L
            val mins = (totalSeconds / 60L) % 60L
            val secs = totalSeconds % 60L

            return CountdownParts(
                days = days.toString().padStart(2, '0'),
                hours = hours.toString().padStart(2, '0'),
                mins = mins.toString().padStart(2, '0'),
                secs = secs.toString().padStart(2, '0'),
                isEnded = false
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
