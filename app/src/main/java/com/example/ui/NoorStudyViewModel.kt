package com.example.ui

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiActionType
import com.example.ai.AiChatStorage
import com.example.ai.AiMentorMode
import com.example.ai.AiTurnContext
import com.example.ai.EnglishPracticeLevel
import com.example.ai.NoorAiAssistant
import com.example.audio.BellSoundPlayer
import com.example.data.CountdownEventDoc
import com.example.data.DailyStudyGoalDoc
import com.example.data.DoubtSolutionDoc
import com.example.data.FirestoreRepository
import com.example.data.NoorStudyDataSource
import com.example.data.NoteCategoryDoc
import com.example.data.StudyDoubtDoc
import com.example.data.StudyFileDoc
import com.example.data.StudyFolderDoc
import com.example.data.StudyNoteDoc
import com.example.data.TodoTaskDoc
import com.example.data.UserProfileDoc
import com.example.ui.components.formatTargetDateDisplay
import com.example.ui.screens.AiChatMessage
import com.example.ui.screens.AiChatSession
import com.example.ui.screens.CountdownEventUiItem
import com.example.ui.screens.CountdownParts
import com.example.ui.screens.DayConsistencyItem
import com.example.util.IndiaTime
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private const val TAG = "NoorStudyViewModel"
private const val MISSING_FIREBASE_AI_MESSAGE =
    "AI is unavailable in this APK because Firebase config (app/google-services.json) was missing during the build. Generate the APK directly from AI Studio (Settings → Generate APK) or include app/google-services.json in your build."
private const val APP_CHECK_BLOCKED_MESSAGE =
    "AI request was blocked by Firebase App Check (403). Install the Release APK from AI Studio so reCAPTCHA App Check activates automatically."

enum class NoorTab {
    HOME,
    CONNECT,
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
    val activeTab: NoorTab = NoorTab.HOME,
    val currentUserId: String = "guest",
    val headerDateText: String = "",
    val todayDateKey: String = "",
    val hijriDayOffset: Int = 0,
    val eventName: String = UserProfileDoc.DEFAULT_EVENT_NAME,
    val eventDateIso: String = UserProfileDoc.DEFAULT_EVENT_DATE,
    val countdown: CountdownParts = CountdownParts(),
    val otherEvents: List<CountdownEventUiItem> = emptyList(),
    val streakStats: StreakStats = StreakStats(),
    val soundEnabled: Boolean = true,
    val userName: String = UserProfileDoc.DEFAULT_DISPLAY_NAME,
    val userEmail: String? = null,
    val userGoal: String = "",
    val studentClass: String = "",
    val studentAge: String = "",
    val targetExam: String = "",
    val subjects: String = UserProfileDoc.DEFAULT_SUBJECTS,
    val pyqAutoTagEnabled: Boolean = true,
    val pyqFocusRange: String = UserProfileDoc.DEFAULT_PYQ_RANGE,
    val showStreakPublicly: Boolean = true,
    val showClassPublicly: Boolean = true,
    val notifyDoubtReplies: Boolean = true,
    val notifyDailyStreak: Boolean = true,
    val isGuest: Boolean = false,
    val categories: List<NoteCategoryDoc> = emptyList(),
    val notes: List<StudyNoteDoc> = emptyList(),
    val todoTasks: List<TodoTaskDoc> = emptyList(),
    val dailyStudyGoals: List<DailyStudyGoalDoc> = emptyList(),
    val doubts: List<StudyDoubtDoc> = emptyList(),
    val doubtSolutions: List<DoubtSolutionDoc> = emptyList(),
    val studyFolders: List<StudyFolderDoc> = emptyList(),
    val studyFiles: List<StudyFileDoc> = emptyList(),
    val activeFilter: String = "All",
    val searchQuery: String = "",
    val syncError: String? = null
)

data class AiChatUiState(
    val activeSessionId: String = UUID.randomUUID().toString(),
    val sessions: List<AiChatSession> = emptyList(),
    val messages: List<AiChatMessage> = emptyList(),
    val mentorMode: AiMentorMode = AiMentorMode.GENERAL,
    val englishLevel: EnglishPracticeLevel = EnglishPracticeLevel.INTERMEDIATE,
    val isLoading: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val streamingReplyText: String? = null,
    val errorMessage: String? = null
)

class NoorStudyViewModel(
    private val uid: String,
    private val repository: NoorStudyDataSource,
    private val aiChatStorage: AiChatStorage,
    private val initialDisplayName: String?,
    private val initialEmail: String?,
    private val isGuest: Boolean = false,
    private val ensureFirebaseReady: () -> Boolean = { true }
) : ViewModel() {

    private val bellSoundPlayer = BellSoundPlayer()
    private val aiAssistant by lazy { NoorAiAssistant() }

    private val activeTabFlow = MutableStateFlow(NoorTab.HOME)
    private val activeFilterFlow = MutableStateFlow("All")
    private val searchQueryFlow = MutableStateFlow("")
    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())
    private val syncErrorFlow = MutableStateFlow<String?>(null)

    private val _aiChatState = MutableStateFlow(loadInitialAiChatState())
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    val uiState: StateFlow<NoorStudyUiState>

    init {
        val profileFlow = repository.observeProfile(uid).catch { error ->
            handleStreamError(error)
            emit(null)
        }
        val eventsFlow = repository.observeCountdowns(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val checkInsFlow = repository.observeCheckInKeys(uid).catch { error ->
            handleStreamError(error)
            emit(emptySet())
        }
        val categoriesFlow = repository.observeCategories(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val notesFlow = repository.observeNotes(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val todosFlow = repository.observeTodoTasks(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val studyGoalsFlow = repository.observeDailyStudyGoals(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val doubtsFlow = repository.observeDoubts(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val doubtSolutionsFlow = repository.observeDoubtSolutions(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val studyFoldersFlow = repository.observeStudyFolders(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }
        val studyFilesFlow = repository.observeStudyFiles(uid).catch { error ->
            handleStreamError(error)
            emit(emptyList())
        }

        val corePersistenceFlow = combine(
            profileFlow,
            eventsFlow,
            checkInsFlow,
            categoriesFlow,
            notesFlow
        ) { profile, events, checkIns, categories, notes ->
            PersistedSnapshot(
                profile = profile,
                events = events,
                checkIns = checkIns,
                categories = categories,
                notes = notes
            )
        }

        val socialPersistenceFlow = combine(
            corePersistenceFlow,
            todosFlow,
            studyGoalsFlow,
            doubtsFlow,
            doubtSolutionsFlow
        ) { core, todos, studyGoals, doubts, solutions ->
            core.copy(
                todos = todos,
                studyGoals = studyGoals,
                doubts = doubts,
                doubtSolutions = solutions
            )
        }

        val persistenceFlow = combine(
            socialPersistenceFlow,
            studyFoldersFlow,
            studyFilesFlow
        ) { snap, folders, files ->
            snap.copy(
                studyFolders = folders,
                studyFiles = files
            )
        }

        val uiControlsFlow = combine(
            activeTabFlow,
            activeFilterFlow,
            searchQueryFlow,
            nowMillisFlow,
            syncErrorFlow
        ) { tab, filter, query, now, syncError ->
            UiControls(tab, filter, query, now, syncError)
        }

        uiState = combine(persistenceFlow, uiControlsFlow) { snapshot, controls ->
            val profile = snapshot.profile
            val eventName = profile?.eventName?.takeIf { it.isNotBlank() }
                ?: UserProfileDoc.DEFAULT_EVENT_NAME
            val eventDateIso = profile?.eventDateIso?.takeIf { it.isNotBlank() }
                ?: UserProfileDoc.DEFAULT_EVENT_DATE
            val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
                ?: initialDisplayName?.takeIf { it.isNotBlank() }
                ?: UserProfileDoc.DEFAULT_DISPLAY_NAME
            val email = profile?.email?.takeIf { it.isNotBlank() } ?: initialEmail
            val goal = profile?.studyGoal.orEmpty()
            val soundEnabled = profile?.soundEnabled ?: true
            val hijriDayOffset = (profile?.hijriDayOffset ?: 0).coerceIn(-1, 1)

            val categoryNames = snapshot.categories.map { it.name }
            val effectiveFilter =
                if (controls.filter != "All" && controls.filter !in categoryNames) "All" else controls.filter

            val otherEventItems = snapshot.events.map { doc ->
                CountdownEventUiItem(
                    id = doc.id,
                    name = doc.name,
                    targetDateIso = doc.targetDateIso,
                    formattedTarget = formatTargetDateDisplay(doc.targetDateIso),
                    countdown = computeCountdown(doc.targetDateIso, controls.now)
                )
            }

            NoorStudyUiState(
                activeTab = controls.tab,
                currentUserId = uid,
                headerDateText = formatHeaderDate(controls.now),
                todayDateKey = formatDateKey(controls.now),
                hijriDayOffset = hijriDayOffset,
                eventName = eventName,
                eventDateIso = eventDateIso,
                countdown = computeCountdown(eventDateIso, controls.now),
                otherEvents = otherEventItems,
                streakStats = computeStreakStats(snapshot.checkIns, controls.now),
                soundEnabled = soundEnabled,
                userName = displayName,
                userEmail = email,
                userGoal = goal,
                studentClass = profile?.studentClass.orEmpty(),
                studentAge = profile?.studentAge.orEmpty(),
                targetExam = profile?.targetExam.orEmpty(),
                subjects = profile?.subjects?.takeIf { it.isNotBlank() } ?: UserProfileDoc.DEFAULT_SUBJECTS,
                pyqAutoTagEnabled = profile?.pyqAutoTagEnabled ?: true,
                pyqFocusRange = profile?.pyqFocusRange?.takeIf { it.isNotBlank() } ?: UserProfileDoc.DEFAULT_PYQ_RANGE,
                showStreakPublicly = profile?.showStreakPublicly ?: true,
                showClassPublicly = profile?.showClassPublicly ?: true,
                notifyDoubtReplies = profile?.notifyDoubtReplies ?: true,
                notifyDailyStreak = profile?.notifyDailyStreak ?: true,
                isGuest = isGuest,
                categories = snapshot.categories,
                notes = snapshot.notes,
                todoTasks = snapshot.todos,
                dailyStudyGoals = snapshot.studyGoals,
                doubts = snapshot.doubts,
                doubtSolutions = snapshot.doubtSolutions,
                studyFolders = snapshot.studyFolders,
                studyFiles = snapshot.studyFiles,
                activeFilter = effectiveFilter,
                searchQuery = controls.query,
                syncError = controls.syncError
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = buildInitialState(
                uid = uid,
                now = System.currentTimeMillis(),
                initialDisplayName = initialDisplayName,
                initialEmail = initialEmail,
                isGuest = isGuest
            )
        )

        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialEmail)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to initialize cloud profile."
                }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                nowMillisFlow.value = System.currentTimeMillis()
            }
        }
    }

    private fun handleStreamError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.e(TAG, "Firestore stream error", firestoreError ?: error)
        syncErrorFlow.value = (firestoreError ?: error).localizedMessage
            ?: "Unable to sync your cloud data."
    }

    fun dismissSyncError() {
        syncErrorFlow.value = null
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
                .onSuccess {
                    nowMillisFlow.value = System.currentTimeMillis()
                    emitMessage(R.string.msg_countdown_updated)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update countdown."
                }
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
                .onSuccess {
                    nowMillisFlow.value = System.currentTimeMillis()
                    emitMessage(R.string.msg_event_added)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to add countdown."
                }
        }
    }

    fun deleteCountdownEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteCountdownEvent(eventId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete countdown."
                }
        }
    }

    fun ringStudyBell() {
        viewModelScope.launch {
            val todayKey = formatDateKey(System.currentTimeMillis())
            repository.recordStudyCheckIn(todayKey)
                .onSuccess { newlyRecorded ->
                    if (newlyRecorded && uiState.value.soundEnabled) {
                        bellSoundPlayer.playChime()
                    }
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to save study check-in."
                }
        }
    }

    fun quickCompleteNextGoal() {
        viewModelScope.launch {
            val todayKey = formatDateKey(System.currentTimeMillis())
            val goals = uiState.value.dailyStudyGoals
            val nextGoal = goals.firstOrNull { it.completedDateKey != todayKey }
            if (nextGoal == null) {
                ringStudyBell()
                return@launch
            }
            repository.setDailyStudyGoalCompletedDate(nextGoal.id, todayKey)
                .onSuccess {
                    val projected = goals.map { item ->
                        if (item.id == nextGoal.id) item.copy(completedDateKey = todayKey) else item
                    }
                    val allDone = projected.all { it.completedDateKey == todayKey }
                    if (allDone) {
                        autoCompleteStreakIfAllGoalsDone(projected, todayKey)
                    } else {
                        emitMessage(R.string.msg_next_goal_completed)
                    }
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to complete daily goal."
                }
        }
    }

    fun toggleStudyCheckInDate(dateKey: String) {
        viewModelScope.launch {
            repository.toggleStudyCheckInDate(dateKey)
                .onSuccess { added ->
                    if (added && uiState.value.soundEnabled) {
                        bellSoundPlayer.playChime()
                    }
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update check-in day."
                }
        }
    }

    fun toggleSound() {
        setSoundEnabled(!uiState.value.soundEnabled)
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSoundEnabled(enabled)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update sound setting."
                }
        }
    }

    fun saveProfile(
        name: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ) {
        viewModelScope.launch {
            repository.saveProfile(name, studentClass, studentAge, targetExam, subjects)
                .onSuccess {
                    emitMessage(R.string.msg_profile_saved)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to save profile."
                }
        }
    }

    fun updateAppPreferences(
        pyqAutoTagEnabled: Boolean = uiState.value.pyqAutoTagEnabled,
        pyqFocusRange: String = uiState.value.pyqFocusRange,
        showStreakPublicly: Boolean = uiState.value.showStreakPublicly,
        showClassPublicly: Boolean = uiState.value.showClassPublicly,
        notifyDoubtReplies: Boolean = uiState.value.notifyDoubtReplies,
        notifyDailyStreak: Boolean = uiState.value.notifyDailyStreak
    ) {
        viewModelScope.launch {
            repository.updateAppPreferences(
                pyqAutoTagEnabled = pyqAutoTagEnabled,
                pyqFocusRange = pyqFocusRange,
                showStreakPublicly = showStreakPublicly,
                showClassPublicly = showClassPublicly,
                notifyDoubtReplies = notifyDoubtReplies,
                notifyDailyStreak = notifyDailyStreak
            ).onFailure { error ->
                syncErrorFlow.value = error.localizedMessage ?: "Failed to save settings."
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetUserData()
                .onSuccess {
                    activeFilterFlow.value = "All"
                    searchQueryFlow.value = ""
                    activeTabFlow.value = NoorTab.HOME
                    deleteAllAiChats()
                    nowMillisFlow.value = System.currentTimeMillis()
                    emitMessage(R.string.msg_data_reset)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to reset data."
                }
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
            val existingNames = uiState.value.categories.map { it.name }
            repository.addCategory(name, existingNames)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to add category."
                }
        }
    }

    fun deleteCategory(category: NoteCategoryDoc) {
        viewModelScope.launch {
            if (activeFilterFlow.value == category.name) {
                activeFilterFlow.value = "All"
            }
            repository.deleteCategory(category.id)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete category."
                }
        }
    }

    fun saveNote(existingId: String?, category: String, title: String, text: String) {
        viewModelScope.launch {
            repository.saveNote(existingId, category, title, text)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to save note."
                }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete note."
                }
        }
    }

    fun setHijriDayOffset(offset: Int) {
        viewModelScope.launch {
            repository.setHijriDayOffset(offset.coerceIn(-1, 1))
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update Hijri offset."
                }
        }
    }

    fun saveTodoTask(
        existingId: String?,
        dateKey: String,
        title: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ) {
        viewModelScope.launch {
            repository.saveTodoTask(
                existingId = existingId,
                dateKey = dateKey,
                rawTitle = title,
                category = category,
                priority = priority,
                reminderTime = reminderTime,
                completed = completed
            ).onSuccess {
                emitMessage(R.string.msg_task_saved)
            }.onFailure { error ->
                syncErrorFlow.value = error.localizedMessage ?: "Failed to save task."
            }
        }
    }

    fun toggleTodoTaskCompleted(task: TodoTaskDoc) {
        viewModelScope.launch {
            repository.setTodoTaskCompleted(task.id, !task.completed)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update task."
                }
        }
    }

    fun deleteTodoTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTodoTask(taskId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete task."
                }
        }
    }

    fun addDailyStudyGoal(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addDailyStudyGoal(title)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to add daily goal."
                }
        }
    }

    fun toggleDailyStudyGoal(goal: DailyStudyGoalDoc) {
        viewModelScope.launch {
            val todayKey = formatDateKey(System.currentTimeMillis())
            val nextCompletedKey = if (goal.completedDateKey == todayKey) "" else todayKey
            val currentGoals = uiState.value.dailyStudyGoals
            repository.setDailyStudyGoalCompletedDate(goal.id, nextCompletedKey)
                .onSuccess {
                    val projectedGoals = currentGoals.map { item ->
                        if (item.id == goal.id) item.copy(completedDateKey = nextCompletedKey) else item
                    }
                    autoCompleteStreakIfAllGoalsDone(projectedGoals, todayKey)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update daily goal."
                }
        }
    }

    fun deleteDailyStudyGoal(goalId: String) {
        viewModelScope.launch {
            val todayKey = formatDateKey(System.currentTimeMillis())
            val remainingGoals = uiState.value.dailyStudyGoals.filterNot { it.id == goalId }
            repository.deleteDailyStudyGoal(goalId)
                .onSuccess {
                    autoCompleteStreakIfAllGoalsDone(remainingGoals, todayKey)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete daily goal."
                }
        }
    }

    private suspend fun autoCompleteStreakIfAllGoalsDone(
        goals: List<DailyStudyGoalDoc>,
        todayKey: String
    ) {
        if (goals.isEmpty()) return
        val allCompletedToday = goals.all { it.completedDateKey == todayKey }
        if (!allCompletedToday) return

        repository.recordStudyCheckIn(todayKey)
            .onSuccess { newlyRecorded ->
                if (newlyRecorded) {
                    if (uiState.value.soundEnabled) {
                        bellSoundPlayer.playChime()
                    }
                    emitMessage(R.string.msg_goals_streak_unlocked)
                }
            }
            .onFailure { error ->
                syncErrorFlow.value = error.localizedMessage ?: "Failed to update study streak."
            }
    }

    fun addStudyFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val existing = uiState.value.studyFolders.map { it.name }
            repository.addStudyFolder(name, existing)
                .onSuccess { emitMessage(R.string.msg_folder_added) }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to add folder."
                }
        }
    }

    fun deleteStudyFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteStudyFolder(folderId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete folder."
                }
        }
    }

    fun addStudyFile(
        folderName: String,
        title: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val existingFolders = uiState.value.studyFolders.map { it.name }
            if (folderName.isNotBlank() && existingFolders.none { it.equals(folderName, ignoreCase = true) }) {
                repository.addStudyFolder(folderName, existingFolders)
            }
            repository.addStudyFile(folderName, title, fileType, uriOrUrl, localPath)
                .onSuccess { emitMessage(R.string.msg_file_saved) }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to save study file."
                }
        }
    }

    fun deleteStudyFile(fileId: String) {
        viewModelScope.launch {
            repository.deleteStudyFile(fileId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete file."
                }
        }
    }

    fun postDoubt(
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ) {
        if (description.isBlank()) return
        viewModelScope.launch {
            val state = uiState.value
            val publicStreak = if (state.showStreakPublicly) state.streakStats.currentStreak else -1
            val publicClass = if (state.showClassPublicly) {
                state.studentClass.ifBlank { state.userGoal }
            } else {
                "Private"
            }
            repository.postDoubt(
                authorName = state.userName,
                authorStreak = publicStreak,
                authorClass = publicClass,
                subject = subject,
                topic = topic,
                description = description,
                photoPreset = photoPreset,
                photoLocalPath = photoLocalPath,
                videoLabel = videoLabel
            ).onSuccess {
                emitMessage(R.string.msg_doubt_posted)
            }.onFailure { error ->
                syncErrorFlow.value = error.localizedMessage ?: "Failed to post doubt."
            }
        }
    }

    fun toggleDoubtUpvote(doubt: StudyDoubtDoc) {
        viewModelScope.launch {
            repository.toggleDoubtUpvote(doubt.id, doubt.upvoterIds)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update upvote."
                }
        }
    }

    fun toggleDoubtSolved(doubtId: String, solved: Boolean) {
        viewModelScope.launch {
            repository.setDoubtSolved(doubtId, solved)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to update doubt status."
                }
        }
    }

    fun deleteDoubt(doubtId: String) {
        viewModelScope.launch {
            repository.deleteDoubt(doubtId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete doubt."
                }
        }
    }

    fun addDoubtSolution(
        doubtId: String,
        text: String,
        photoLocalPath: String = "",
        videoLabel: String = ""
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val authorName = uiState.value.userName
            repository.addDoubtSolution(doubtId, authorName, text, photoLocalPath, videoLabel)
                .onSuccess {
                    emitMessage(R.string.msg_solution_posted)
                }
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to post solution."
                }
        }
    }

    fun deleteDoubtSolution(solutionId: String) {
        viewModelScope.launch {
            repository.deleteDoubtSolution(solutionId)
                .onFailure { error ->
                    syncErrorFlow.value = error.localizedMessage ?: "Failed to delete solution."
                }
        }
    }

    private fun loadInitialAiChatState(): AiChatUiState {
        val saved = aiChatStorage.loadSessions()
        val latest = saved.firstOrNull()
        return if (latest != null) {
            AiChatUiState(
                activeSessionId = latest.id,
                sessions = saved,
                messages = latest.messages
            )
        } else {
            AiChatUiState(
                activeSessionId = UUID.randomUUID().toString(),
                sessions = emptyList(),
                messages = emptyList()
            )
        }
    }

    fun setAiMentorMode(mode: AiMentorMode) {
        _aiChatState.value = _aiChatState.value.copy(mentorMode = mode, errorMessage = null)
    }

    fun setEnglishPracticeLevel(level: EnglishPracticeLevel) {
        _aiChatState.value = _aiChatState.value.copy(englishLevel = level, errorMessage = null)
    }

    fun startNewAiChat() {
        if (_aiChatState.value.isLoading) return
        aiAssistant.clearHistory()
        _aiChatState.value = _aiChatState.value.copy(
            activeSessionId = UUID.randomUUID().toString(),
            messages = emptyList(),
            errorMessage = null
        )
    }

    fun selectAiChatSession(sessionId: String) {
        if (_aiChatState.value.isLoading) return
        val target = _aiChatState.value.sessions.firstOrNull { it.id == sessionId } ?: return
        aiAssistant.restoreHistory(target.messages.map { it.isFromUser to it.text })
        _aiChatState.value = _aiChatState.value.copy(
            activeSessionId = target.id,
            messages = target.messages,
            errorMessage = null
        )
    }

    fun deleteAiChatSession(sessionId: String) {
        if (_aiChatState.value.isLoading) return
        val current = _aiChatState.value
        val deletedSession = current.sessions.firstOrNull { it.id == sessionId }
        if (deletedSession != null) {
            aiChatStorage.deleteImageFiles(deletedSession.messages.map { it.imagePath })
        }
        val remaining = current.sessions.filterNot { it.id == sessionId }
        aiChatStorage.saveSessions(remaining)

        if (current.activeSessionId == sessionId) {
            val next = remaining.firstOrNull()
            if (next != null) {
                aiAssistant.restoreHistory(next.messages.map { it.isFromUser to it.text })
                _aiChatState.value = current.copy(
                    activeSessionId = next.id,
                    sessions = remaining,
                    messages = next.messages,
                    errorMessage = null
                )
            } else {
                aiAssistant.clearHistory()
                _aiChatState.value = current.copy(
                    activeSessionId = UUID.randomUUID().toString(),
                    sessions = emptyList(),
                    messages = emptyList(),
                    errorMessage = null
                )
            }
        } else {
            _aiChatState.value = current.copy(sessions = remaining)
        }
    }

    fun deleteAllAiChats() {
        if (_aiChatState.value.isLoading) return
        aiAssistant.clearHistory()
        aiChatStorage.clearAll()
        _aiChatState.value = AiChatUiState(
            activeSessionId = UUID.randomUUID().toString(),
            sessions = emptyList(),
            messages = emptyList()
        )
    }

    fun deleteAiMessage(messageId: String) {
        if (_aiChatState.value.isLoading) return
        val current = _aiChatState.value
        val removed = current.messages.firstOrNull { it.id == messageId }
        if (removed?.imagePath != null) {
            aiChatStorage.deleteImageFiles(listOf(removed.imagePath))
        }
        val updatedMessages = current.messages.filterNot { it.id == messageId }
        aiAssistant.restoreHistory(updatedMessages.map { it.isFromUser to it.text })
        persistActiveSessionMessages(updatedMessages)
    }

    private fun persistActiveSessionMessages(
        updatedMessages: List<AiChatMessage>,
        isLoading: Boolean = _aiChatState.value.isLoading,
        isGeneratingImage: Boolean = _aiChatState.value.isGeneratingImage,
        streamingReplyText: String? = _aiChatState.value.streamingReplyText,
        errorMessage: String? = _aiChatState.value.errorMessage
    ) {
        val current = _aiChatState.value
        val sessionId = current.activeSessionId
        val updatedSessions = if (updatedMessages.isEmpty()) {
            current.sessions.filterNot { it.id == sessionId }
        } else {
            val title = updatedMessages
                .firstOrNull { it.isFromUser }
                ?.text
                ?.trim()
                ?.replace("\n", " ")
                ?.take(42)
                ?.ifEmpty { "Chat" }
                ?: "Chat"
            val updatedSession = AiChatSession(
                id = sessionId,
                title = title,
                messages = updatedMessages,
                updatedAtMillis = System.currentTimeMillis()
            )
            listOf(updatedSession) + current.sessions.filterNot { it.id == sessionId }
        }
        aiChatStorage.saveSessions(updatedSessions)
        _aiChatState.value = current.copy(
            sessions = updatedSessions,
            messages = updatedMessages,
            isLoading = isLoading,
            isGeneratingImage = isGeneratingImage,
            streamingReplyText = streamingReplyText,
            errorMessage = errorMessage
        )
    }

    fun sendAiMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiChatState.value.isLoading) return

        // Ensure Gemini history stays synced with the active session on first message after restart
        if (_aiChatState.value.messages.isNotEmpty()) {
            aiAssistant.restoreHistory(_aiChatState.value.messages.map { it.isFromUser to it.text })
        }

        val userBubble = AiChatMessage(
            id = UUID.randomUUID().toString(),
            text = prompt,
            isFromUser = true
        )
        val withUser = _aiChatState.value.messages + userBubble
        persistActiveSessionMessages(
            updatedMessages = withUser,
            isLoading = true,
            isGeneratingImage = false,
            streamingReplyText = null,
            errorMessage = null
        )

        viewModelScope.launch {
            try {
                val snapshot = uiState.value
                val currentAi = _aiChatState.value
                val turnContext = AiTurnContext(
                    userName = snapshot.userName,
                    currentMainEventName = snapshot.eventName,
                    currentMainEventIso = snapshot.eventDateIso,
                    otherEventNames = snapshot.otherEvents.map { it.name },
                    existingCategories = snapshot.categories.map { it.name }.ifEmpty {
                        FirestoreRepository.DEFAULT_CATEGORIES
                    },
                    currentStreak = snapshot.streakStats.currentStreak,
                    isBellDoneToday = snapshot.streakStats.isTappedToday,
                    mentorMode = currentAi.mentorMode,
                    englishLevel = currentAi.englishLevel
                )

                val isOfflineCreatorQuery = NoorAiAssistant.detectCreatorReply(prompt) != null
                if (!isOfflineCreatorQuery && !ensureFirebaseReady()) {
                    _aiChatState.value = _aiChatState.value.copy(
                        isLoading = false,
                        isGeneratingImage = false,
                        streamingReplyText = null,
                        errorMessage = MISSING_FIREBASE_AI_MESSAGE
                    )
                    return@launch
                }

                val response = aiAssistant.sendMessage(
                    userMessage = prompt,
                    context = turnContext,
                    onStreamingReply = { partial ->
                        _aiChatState.value = _aiChatState.value.copy(streamingReplyText = partial)
                    }
                )
                var actionBadge: String? = null
                var exactCountdownText: String? = null
                var hasTimerAction = false
                var generatedImagePath: String? = null
                var actionError: String? = null

                when (response.actionType) {
                    AiActionType.SET_MAIN_TIMER -> {
                        val resolvedIso = resolveTargetIso(response.durationSeconds, response.targetDateIso)
                        if (resolvedIso != null) {
                            val title = response.timerName?.takeIf { it.isNotBlank() } ?: snapshot.eventName
                            val writeResult = repository.updateMainCountdown(title, resolvedIso)
                            if (writeResult.isSuccess) {
                                val now = System.currentTimeMillis()
                                nowMillisFlow.value = now
                                val live = computeCountdown(resolvedIso, now)
                                actionBadge = "Main Timer ON: $title"
                                exactCountdownText = formatExactCountdownLine(live, resolvedIso)
                                hasTimerAction = true
                            } else {
                                actionError = writeResult.exceptionOrNull()?.localizedMessage
                                    ?: "Could not save main timer."
                            }
                        }
                    }

                    AiActionType.ADD_EVENT_TIMER -> {
                        val resolvedIso = resolveTargetIso(response.durationSeconds, response.targetDateIso)
                        if (resolvedIso != null) {
                            val title = response.timerName?.takeIf { it.isNotBlank() } ?: "AI Event"
                            val writeResult = repository.addCountdownEvent(title, resolvedIso)
                            if (writeResult.isSuccess) {
                                val now = System.currentTimeMillis()
                                nowMillisFlow.value = now
                                val live = computeCountdown(resolvedIso, now)
                                actionBadge = "Live Event ON: $title"
                                exactCountdownText = formatExactCountdownLine(live, resolvedIso)
                                hasTimerAction = true
                            } else {
                                actionError = writeResult.exceptionOrNull()?.localizedMessage
                                    ?: "Could not add countdown event."
                            }
                        }
                    }

                    AiActionType.DELETE_EVENT_TIMER -> {
                        val targetName = response.timerName?.trim().orEmpty()
                        val matched = if (targetName.isNotEmpty()) {
                            snapshot.otherEvents.firstOrNull {
                                it.name.equals(targetName, ignoreCase = true)
                            } ?: snapshot.otherEvents.firstOrNull {
                                it.name.contains(targetName, ignoreCase = true) ||
                                    targetName.contains(it.name, ignoreCase = true)
                            }
                        } else {
                            null
                        }
                        if (matched != null) {
                            val deleteResult = repository.deleteCountdownEvent(matched.id)
                            if (deleteResult.isSuccess) {
                                actionBadge = "Deleted event: ${matched.name}"
                            } else {
                                actionError = deleteResult.exceptionOrNull()?.localizedMessage
                                    ?: "Could not delete countdown event."
                            }
                        }
                    }

                    AiActionType.CHECK_IN_STUDY_BELL -> {
                        val todayKey = formatDateKey(System.currentTimeMillis())
                        val checkInResult = repository.recordStudyCheckIn(todayKey)
                        if (checkInResult.isSuccess) {
                            val newlyRecorded = checkInResult.getOrDefault(false)
                            if (newlyRecorded && snapshot.soundEnabled) {
                                bellSoundPlayer.playChime()
                            }
                            actionBadge = if (newlyRecorded) {
                                "Study Bell completed for today!"
                            } else {
                                "Today's Study Bell was already completed"
                            }
                        } else {
                            actionError = checkInResult.exceptionOrNull()?.localizedMessage
                                ?: "Could not record Study Bell."
                        }
                    }

                    AiActionType.ADD_NOTE -> {
                        val cat = response.noteCategory?.takeIf { it.isNotBlank() } ?: "General"
                        val title = response.noteTitle.orEmpty()
                        val text = response.noteText.orEmpty()
                        if (title.isNotBlank() || text.isNotBlank()) {
                            val existingNames = snapshot.categories.map { it.name }
                            if (existingNames.none { it.equals(cat, ignoreCase = true) }) {
                                repository.addCategory(cat, existingNames)
                            }
                            val writeResult = repository.saveNote(null, cat, title, text)
                            if (writeResult.isSuccess) {
                                actionBadge = "Note saved in $cat"
                            } else {
                                actionError = writeResult.exceptionOrNull()?.localizedMessage
                                    ?: "Could not save study note."
                            }
                        }
                    }

                    AiActionType.GENERATE_IMAGE -> {
                        val visualPrompt = response.imagePrompt?.takeIf { it.isNotBlank() }
                        if (visualPrompt != null) {
                            _aiChatState.value = _aiChatState.value.copy(isGeneratingImage = true)
                            try {
                                val bitmap = aiAssistant.generateImage(visualPrompt)
                                generatedImagePath = aiChatStorage.saveImageBitmap(bitmap)
                                if (generatedImagePath != null) {
                                    actionBadge = "Image generated"
                                } else {
                                    actionError = "Image was generated but could not be saved locally."
                                }
                            } catch (e: TimeoutCancellationException) {
                                Log.e(TAG, "AI image generation timed out", e)
                                actionError = "Image generation timed out (60s). Please try again."
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.e(TAG, "AI image generation failed", e)
                                actionError = e.localizedMessage
                                    ?: "Image generation failed. Please try again."
                            }
                        }
                    }

                    AiActionType.NONE -> Unit
                }

                val aiBubble = AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    text = response.reply,
                    isFromUser = false,
                    actionBadge = actionBadge,
                    exactCountdownText = exactCountdownText,
                    hasTimerAction = hasTimerAction,
                    imagePath = generatedImagePath,
                    studyLinks = response.studyLinks
                )
                persistActiveSessionMessages(
                    updatedMessages = _aiChatState.value.messages + aiBubble,
                    isLoading = false,
                    isGeneratingImage = false,
                    streamingReplyText = null,
                    errorMessage = actionError
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _aiChatState.value = _aiChatState.value.copy(
                    isLoading = false,
                    isGeneratingImage = false,
                    streamingReplyText = null,
                    errorMessage = "AI response timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _aiChatState.value = _aiChatState.value.copy(
                    isLoading = false,
                    isGeneratingImage = false,
                    streamingReplyText = null,
                    errorMessage = formatAiErrorMessage(e, "AI request failed. Please try again.")
                )
            }
        }
    }

    fun generateAiImage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiChatState.value.isLoading) return

        val userBubble = AiChatMessage(
            id = UUID.randomUUID().toString(),
            text = prompt,
            isFromUser = true
        )
        val withUser = _aiChatState.value.messages + userBubble
        persistActiveSessionMessages(
            updatedMessages = withUser,
            isLoading = true,
            isGeneratingImage = true,
            errorMessage = null
        )

        viewModelScope.launch {
            try {
                if (!ensureFirebaseReady()) {
                    _aiChatState.value = _aiChatState.value.copy(
                        isLoading = false,
                        isGeneratingImage = false,
                        errorMessage = MISSING_FIREBASE_AI_MESSAGE
                    )
                    return@launch
                }
                val bitmap = aiAssistant.generateImage(prompt)
                val savedPath = aiChatStorage.saveImageBitmap(bitmap)
                if (savedPath == null) {
                    _aiChatState.value = _aiChatState.value.copy(
                        isLoading = false,
                        isGeneratingImage = false,
                        errorMessage = "Generated image could not be saved locally."
                    )
                    return@launch
                }
                val aiBubble = AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    text = "Here is your generated image!",
                    isFromUser = false,
                    actionBadge = "Image generated",
                    imagePath = savedPath
                )
                persistActiveSessionMessages(
                    updatedMessages = _aiChatState.value.messages + aiBubble,
                    isLoading = false,
                    isGeneratingImage = false,
                    errorMessage = null
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Direct AI image generation timed out", e)
                _aiChatState.value = _aiChatState.value.copy(
                    isLoading = false,
                    isGeneratingImage = false,
                    errorMessage = "Image generation timed out (60s). Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Direct AI image generation failed", e)
                _aiChatState.value = _aiChatState.value.copy(
                    isLoading = false,
                    isGeneratingImage = false,
                    errorMessage = formatAiErrorMessage(e, "Image generation failed. Please try again.")
                )
            }
        }
    }

    private fun formatAiErrorMessage(error: Throwable, fallback: String): String {
        val raw = error.localizedMessage.orEmpty()
        return when {
            raw.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
                raw.contains("FirebaseApp", ignoreCase = true) -> MISSING_FIREBASE_AI_MESSAGE

            raw.contains("App Check", ignoreCase = true) ||
                raw.contains("403") -> APP_CHECK_BLOCKED_MESSAGE

            raw.isNotBlank() -> raw
            else -> fallback
        }
    }

    private fun resolveTargetIso(durationSeconds: Long?, targetDateIso: String?): String? {
        val normalizedTarget = IndiaTime.normalizeIso(targetDateIso)
        if (normalizedTarget != null) {
            return normalizedTarget
        }
        if (durationSeconds != null && durationSeconds > 0L) {
            val targetMillis = System.currentTimeMillis() + (durationSeconds * 1000L)
            return IndiaTime.formatIso(targetMillis)
        }
        return null
    }

    private fun formatExactCountdownLine(parts: CountdownParts, targetIso: String): String {
        val targetDisplay = formatTargetDateDisplay(targetIso)
        if (parts.isEnded) return "Target: $targetDisplay (Ended)"
        val d = parts.days.trimStart('0').ifEmpty { "0" }
        return "${d}d ${parts.hours}h ${parts.mins}m ${parts.secs}s left • $targetDisplay"
    }

    private fun formatDurationCompact(totalSeconds: Long): String {
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val mins = (totalSeconds % 3_600L) / 60L
        val secs = totalSeconds % 60L
        return buildList {
            if (days > 0) add("${days}d")
            if (hours > 0) add("${hours}h")
            if (mins > 0) add("${mins}m")
            if (secs > 0 || isEmpty()) add("${secs}s")
        }.joinToString(" ")
    }

    private fun emitMessage(@StringRes resId: Int) {
        _messages.tryEmit(resId)
    }

    private data class PersistedSnapshot(
        val profile: UserProfileDoc?,
        val events: List<CountdownEventDoc>,
        val checkIns: Set<String>,
        val categories: List<NoteCategoryDoc>,
        val notes: List<StudyNoteDoc>,
        val todos: List<TodoTaskDoc> = emptyList(),
        val studyGoals: List<DailyStudyGoalDoc> = emptyList(),
        val doubts: List<StudyDoubtDoc> = emptyList(),
        val doubtSolutions: List<DoubtSolutionDoc> = emptyList(),
        val studyFolders: List<StudyFolderDoc> = emptyList(),
        val studyFiles: List<StudyFileDoc> = emptyList()
    )

    private data class UiControls(
        val tab: NoorTab,
        val filter: String,
        val query: String,
        val now: Long,
        val syncError: String?
    )

    companion object {
        private fun buildInitialState(
            uid: String,
            now: Long,
            initialDisplayName: String?,
            initialEmail: String?,
            isGuest: Boolean
        ): NoorStudyUiState {
            return NoorStudyUiState(
                currentUserId = uid,
                headerDateText = formatHeaderDate(now),
                todayDateKey = formatDateKey(now),
                countdown = computeCountdown(UserProfileDoc.DEFAULT_EVENT_DATE, now),
                streakStats = computeStreakStats(emptySet(), now),
                userName = initialDisplayName?.takeIf { it.isNotBlank() }
                    ?: UserProfileDoc.DEFAULT_DISPLAY_NAME,
                userEmail = initialEmail,
                isGuest = isGuest
            )
        }

        internal fun formatHeaderDate(epochMillis: Long): String {
            val cal = IndiaTime.nowCalendar(epochMillis)
            val sdf = SimpleDateFormat("EEEE, d MMM yyyy", Locale.US)
            sdf.timeZone = IndiaTime.TIME_ZONE
            return sdf.format(cal.time)
        }

        internal fun formatDateKey(epochMillis: Long): String {
            val cal = IndiaTime.nowCalendar(epochMillis)
            return formatCalendarKey(cal)
        }

        private fun formatCalendarKey(cal: Calendar): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = IndiaTime.TIME_ZONE
            return sdf.format(cal.time)
        }

        internal fun computeStreakStats(checkInKeys: Set<String>, nowMillis: Long): StreakStats {
            val todayCal = IndiaTime.nowCalendar(nowMillis).apply {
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

            val shortDayFormat = SimpleDateFormat("EEE", Locale.US).apply {
                timeZone = IndiaTime.TIME_ZONE
            }
            val dayOfMonthFormat = SimpleDateFormat("d", Locale.US).apply {
                timeZone = IndiaTime.TIME_ZONE
            }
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
            val targetMillis = IndiaTime.parseIsoMillis(targetIsoLocal)
                ?: return CountdownParts(isEnded = true)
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
    }
}
