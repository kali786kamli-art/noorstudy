package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Strictly on-device storage used only when the user explicitly chooses to skip Google Sign-In.
 * Never touches Firestore so unauthenticated users experience zero permission errors.
 */
class LocalGuestRepository(context: Context) : NoorStudyDataSource {

    private val prefs = context.applicationContext.getSharedPreferences(
        "noorstudy_guest_store",
        Context.MODE_PRIVATE
    )

    private val profileFlow = MutableStateFlow<UserProfileDoc?>(null)
    private val countdownsFlow = MutableStateFlow<List<CountdownEventDoc>>(emptyList())
    private val checkInsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val categoriesFlow = MutableStateFlow<List<NoteCategoryDoc>>(emptyList())
    private val notesFlow = MutableStateFlow<List<StudyNoteDoc>>(emptyList())
    private val todosFlow = MutableStateFlow<List<TodoTaskDoc>>(emptyList())
    private val studyGoalsFlow = MutableStateFlow<List<DailyStudyGoalDoc>>(emptyList())
    private val doubtsFlow = MutableStateFlow<List<StudyDoubtDoc>>(emptyList())
    private val doubtSolutionsFlow = MutableStateFlow<List<DoubtSolutionDoc>>(emptyList())
    private val studyFoldersFlow = MutableStateFlow<List<StudyFolderDoc>>(emptyList())
    private val studyFilesFlow = MutableStateFlow<List<StudyFileDoc>>(emptyList())

    companion object {
        private const val KEY_SEEDED = "guest_seeded"
        private const val KEY_DISPLAY_NAME = "guest_display_name"
        private const val KEY_STUDY_GOAL = "guest_study_goal"
        private const val KEY_STUDENT_CLASS = "guest_student_class"
        private const val KEY_STUDENT_AGE = "guest_student_age"
        private const val KEY_TARGET_EXAM = "guest_target_exam"
        private const val KEY_SUBJECTS = "guest_subjects"
        private const val KEY_EVENT_NAME = "guest_event_name"
        private const val KEY_EVENT_DATE = "guest_event_date"
        private const val KEY_SOUND_ENABLED = "guest_sound_enabled"
        private const val KEY_HIJRI_OFFSET = "guest_hijri_offset"
        private const val KEY_PYQ_AUTOTAG = "guest_pyq_autotag"
        private const val KEY_PYQ_RANGE = "guest_pyq_range"
        private const val KEY_SHOW_STREAK = "guest_show_streak"
        private const val KEY_SHOW_CLASS = "guest_show_class"
        private const val KEY_NOTIFY_REPLIES = "guest_notify_replies"
        private const val KEY_NOTIFY_STREAK = "guest_notify_streak"
        private const val KEY_COUNTDOWNS_JSON = "guest_countdowns_json"
        private const val KEY_CHECKINS_SET = "guest_checkins_set"
        private const val KEY_CATEGORIES_JSON = "guest_categories_json"
        private const val KEY_NOTES_JSON = "guest_notes_json"
        private const val KEY_TODOS_JSON = "guest_todos_json"
        private const val KEY_STUDY_GOALS_JSON = "guest_study_goals_json"
        private const val KEY_DOUBTS_JSON = "guest_doubts_json"
        private const val KEY_DOUBT_SOLUTIONS_JSON = "guest_doubt_solutions_json"
        private const val KEY_STUDY_FOLDERS_JSON = "guest_study_folders_json"
        private const val KEY_STUDY_FILES_JSON = "guest_study_files_json"

        private val ISO_DATE_TIME_REGEX =
            Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}(:[0-9]{2})?$")
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }

    init {
        loadFromDisk()
    }

    override fun observeProfile(uid: String): Flow<UserProfileDoc?> = profileFlow.asStateFlow()
    override fun observeCountdowns(uid: String): Flow<List<CountdownEventDoc>> = countdownsFlow.asStateFlow()
    override fun observeCheckInKeys(uid: String): Flow<Set<String>> = checkInsFlow.asStateFlow()
    override fun observeCategories(uid: String): Flow<List<NoteCategoryDoc>> = categoriesFlow.asStateFlow()
    override fun observeNotes(uid: String): Flow<List<StudyNoteDoc>> = notesFlow.asStateFlow()
    override fun observeTodoTasks(uid: String): Flow<List<TodoTaskDoc>> = todosFlow.asStateFlow()
    override fun observeDailyStudyGoals(uid: String): Flow<List<DailyStudyGoalDoc>> = studyGoalsFlow.asStateFlow()
    override fun observeDoubts(uid: String): Flow<List<StudyDoubtDoc>> = doubtsFlow.asStateFlow()
    override fun observeDoubtSolutions(uid: String): Flow<List<DoubtSolutionDoc>> = doubtSolutionsFlow.asStateFlow()
    override fun observeStudyFolders(uid: String): Flow<List<StudyFolderDoc>> = studyFoldersFlow.asStateFlow()
    override fun observeStudyFiles(uid: String): Flow<List<StudyFileDoc>> = studyFilesFlow.asStateFlow()
    override fun observeConnectPeers(uid: String): Flow<List<ConnectPeerDoc>> =
        MutableStateFlow<List<ConnectPeerDoc>>(emptyList()).asStateFlow()
    override fun observeIncomingDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>> =
        MutableStateFlow<List<DoubtRequestDoc>>(emptyList()).asStateFlow()
    override fun observeSentDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>> =
        MutableStateFlow<List<DoubtRequestDoc>>(emptyList()).asStateFlow()

    override suspend fun ensureUserInitialized(
        initialName: String?,
        initialEmail: String?
    ): Result<Unit> {
        if (!prefs.getBoolean(KEY_SEEDED, false)) {
            seedDefaults()
        } else {
            loadFromDisk()
        }
        return Result.success(Unit)
    }

    override suspend fun updateMainCountdown(eventName: String?, dateIsoLocal: String): Result<Unit> {
        val cleanIso = dateIsoLocal.trim()
        if (!ISO_DATE_TIME_REGEX.matches(cleanIso)) {
            return Result.failure(IllegalArgumentException("Invalid date/time format"))
        }
        val current = profileFlow.value ?: defaultProfile()
        val updatedName = eventName?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: current.eventName
        val updated = current.copy(eventName = updatedName, eventDateIso = cleanIso)
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addCountdownEvent(name: String, targetDateIso: String): Result<Unit> {
        val cleanName = name.trim().take(80)
        val cleanIso = targetDateIso.trim()
        if (cleanName.isEmpty() || !ISO_DATE_TIME_REGEX.matches(cleanIso)) {
            return Result.failure(IllegalArgumentException("Invalid countdown input"))
        }
        val now = Timestamp(Date())
        val item = CountdownEventDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            name = cleanName,
            targetDateIso = cleanIso,
            createdAt = now,
            updatedAt = now
        )
        val updated = countdownsFlow.value + item
        saveCountdownsToDisk(updated)
        countdownsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteCountdownEvent(eventId: String): Result<Unit> {
        val updated = countdownsFlow.value.filterNot { it.id == eventId }
        saveCountdownsToDisk(updated)
        countdownsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun recordStudyCheckIn(todayKey: String): Result<Boolean> {
        if (!DATE_KEY_REGEX.matches(todayKey)) {
            return Result.failure(IllegalArgumentException("Invalid date key"))
        }
        val current = checkInsFlow.value
        if (todayKey in current) {
            return Result.success(false)
        }
        val updated = current + todayKey
        prefs.edit().putStringSet(KEY_CHECKINS_SET, updated).apply()
        checkInsFlow.value = updated
        return Result.success(true)
    }

    override suspend fun toggleStudyCheckInDate(dateKey: String): Result<Boolean> {
        if (!DATE_KEY_REGEX.matches(dateKey)) {
            return Result.failure(IllegalArgumentException("Invalid date key"))
        }
        val current = checkInsFlow.value
        val added: Boolean
        val updated = if (dateKey in current) {
            added = false
            current - dateKey
        } else {
            added = true
            current + dateKey
        }
        prefs.edit().putStringSet(KEY_CHECKINS_SET, updated).apply()
        checkInsFlow.value = updated
        return Result.success(added)
    }

    override suspend fun setSoundEnabled(enabled: Boolean): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val updated = current.copy(soundEnabled = enabled)
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun setHijriDayOffset(offset: Int): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val updated = current.copy(hijriDayOffset = offset.coerceIn(-1, 1))
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun saveProfile(
        displayName: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val safeName = displayName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME }
        val safeClass = studentClass.trim().take(60)
        val safeAge = studentAge.trim().take(12)
        val safeExam = targetExam.trim().take(80)
        val safeSubjects = subjects.trim().take(200)
        val summaryGoal = listOf(safeClass, safeExam)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .take(120)
        val updated = current.copy(
            displayName = safeName,
            studyGoal = summaryGoal,
            studentClass = safeClass,
            studentAge = safeAge,
            targetExam = safeExam,
            subjects = safeSubjects
        )
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun updateAppPreferences(
        pyqAutoTagEnabled: Boolean,
        pyqFocusRange: String,
        showStreakPublicly: Boolean,
        showClassPublicly: Boolean,
        notifyDoubtReplies: Boolean,
        notifyDailyStreak: Boolean
    ): Result<Unit> {
        val current = profileFlow.value ?: defaultProfile()
        val updated = current.copy(
            pyqAutoTagEnabled = pyqAutoTagEnabled,
            pyqFocusRange = pyqFocusRange.trim().take(40).ifEmpty { UserProfileDoc.DEFAULT_PYQ_RANGE },
            showStreakPublicly = showStreakPublicly,
            showClassPublicly = showClassPublicly,
            notifyDoubtReplies = notifyDoubtReplies,
            notifyDailyStreak = notifyDailyStreak
        )
        saveProfileToDisk(updated)
        profileFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addCategory(rawName: String, existingNames: List<String>): Result<Unit> {
        val cleanName = rawName.trim().take(40)
        if (cleanName.isEmpty()) return Result.success(Unit)
        if (existingNames.any { it.equals(cleanName, ignoreCase = true) } ||
            categoriesFlow.value.any { it.name.equals(cleanName, ignoreCase = true) }
        ) {
            return Result.success(Unit)
        }
        val doc = NoteCategoryDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            name = cleanName,
            createdAt = Timestamp(Date())
        )
        val updated = categoriesFlow.value + doc
        saveCategoriesToDisk(updated)
        categoriesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val updated = categoriesFlow.value.filterNot { it.id == categoryId }
        saveCategoriesToDisk(updated)
        categoriesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun saveNote(
        existingId: String?,
        category: String,
        rawTitle: String,
        rawText: String
    ): Result<Unit> {
        val cleanCat = category.trim().take(40).ifEmpty { "General" }
        val cleanTitle = rawTitle.trim().take(100)
        val cleanText = rawText.trim().take(5000)
        if (cleanTitle.isEmpty() && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Note title or text is required"))
        }
        val now = Timestamp(Date())
        val updated = if (existingId.isNullOrBlank()) {
            val newDoc = StudyNoteDoc(
                id = UUID.randomUUID().toString(),
                userId = "guest",
                category = cleanCat,
                title = cleanTitle,
                text = cleanText,
                createdAt = now,
                updatedAt = now
            )
            listOf(newDoc) + notesFlow.value
        } else {
            notesFlow.value.map { note ->
                if (note.id == existingId) {
                    note.copy(
                        category = cleanCat,
                        title = cleanTitle,
                        text = cleanText,
                        updatedAt = now
                    )
                } else {
                    note
                }
            }
        }
        saveNotesToDisk(updated)
        notesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteNote(noteId: String): Result<Unit> {
        val updated = notesFlow.value.filterNot { it.id == noteId }
        saveNotesToDisk(updated)
        notesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun saveTodoTask(
        existingId: String?,
        dateKey: String,
        rawTitle: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ): Result<Unit> {
        val cleanDateKey = dateKey.trim()
        val cleanTitle = rawTitle.trim().take(120)
        val cleanCategory = category.trim().take(40).ifEmpty { TodoTaskDoc.DEFAULT_CATEGORY }
        val cleanPriority = priority.trim().uppercase().takeIf { it in TodoTaskDoc.VALID_PRIORITIES }
            ?: TodoTaskDoc.PRIORITY_MEDIUM
        val cleanReminder = reminderTime.trim().take(20)
        if (!DATE_KEY_REGEX.matches(cleanDateKey) || cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid task input"))
        }
        val now = Timestamp(Date())
        val updated = if (existingId.isNullOrBlank()) {
            val item = TodoTaskDoc(
                id = UUID.randomUUID().toString(),
                userId = "guest",
                dateKey = cleanDateKey,
                title = cleanTitle,
                category = cleanCategory,
                priority = cleanPriority,
                reminderTime = cleanReminder,
                completed = completed,
                createdAt = now,
                updatedAt = now
            )
            todosFlow.value + item
        } else {
            todosFlow.value.map { task ->
                if (task.id == existingId) {
                    task.copy(
                        dateKey = cleanDateKey,
                        title = cleanTitle,
                        category = cleanCategory,
                        priority = cleanPriority,
                        reminderTime = cleanReminder,
                        completed = completed,
                        updatedAt = now
                    )
                } else {
                    task
                }
            }
        }
        saveTodosToDisk(updated)
        todosFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun setTodoTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        val now = Timestamp(Date())
        val updated = todosFlow.value.map { task ->
            if (task.id == taskId) task.copy(completed = completed, updatedAt = now) else task
        }
        saveTodosToDisk(updated)
        todosFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteTodoTask(taskId: String): Result<Unit> {
        val updated = todosFlow.value.filterNot { it.id == taskId }
        saveTodosToDisk(updated)
        todosFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addDailyStudyGoal(rawTitle: String): Result<Unit> {
        val cleanTitle = rawTitle.trim().take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Goal title cannot be empty"))
        }
        val now = Timestamp(Date())
        val goal = DailyStudyGoalDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            title = cleanTitle,
            completedDateKey = "",
            createdAt = now,
            updatedAt = now
        )
        val updated = studyGoalsFlow.value + goal
        saveStudyGoalsToDisk(updated)
        studyGoalsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun setDailyStudyGoalCompletedDate(
        goalId: String,
        completedDateKey: String
    ): Result<Unit> {
        val cleanKey = completedDateKey.trim()
        if (cleanKey.isNotEmpty() && !DATE_KEY_REGEX.matches(cleanKey)) {
            return Result.failure(IllegalArgumentException("Invalid completed date key"))
        }
        val now = Timestamp(Date())
        val updated = studyGoalsFlow.value.map { goal ->
            if (goal.id == goalId) {
                goal.copy(completedDateKey = cleanKey, updatedAt = now)
            } else {
                goal
            }
        }
        saveStudyGoalsToDisk(updated)
        studyGoalsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteDailyStudyGoal(goalId: String): Result<Unit> {
        val updated = studyGoalsFlow.value.filterNot { it.id == goalId }
        saveStudyGoalsToDisk(updated)
        studyGoalsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addStudyFolder(rawName: String, existingNames: List<String>): Result<Unit> {
        val cleanName = rawName.trim().take(40)
        if (cleanName.isEmpty()) return Result.success(Unit)
        if (existingNames.any { it.equals(cleanName, ignoreCase = true) } ||
            studyFoldersFlow.value.any { it.name.equals(cleanName, ignoreCase = true) }
        ) {
            return Result.success(Unit)
        }
        val doc = StudyFolderDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            name = cleanName,
            createdAt = Timestamp(Date())
        )
        val updated = studyFoldersFlow.value + doc
        saveStudyFoldersToDisk(updated)
        studyFoldersFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteStudyFolder(folderId: String): Result<Unit> {
        val updated = studyFoldersFlow.value.filterNot { it.id == folderId }
        saveStudyFoldersToDisk(updated)
        studyFoldersFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun addStudyFile(
        folderName: String,
        rawTitle: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ): Result<Unit> {
        val cleanTitle = rawTitle.trim().take(120)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("File title cannot be empty"))
        }
        val cleanFolder = folderName.trim().take(40).ifEmpty { StudyFileDoc.DEFAULT_FOLDER }
        val cleanType = fileType.trim().uppercase().takeIf { it in StudyFileDoc.VALID_TYPES }
            ?: StudyFileDoc.TYPE_DOC
        val doc = StudyFileDoc(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            folderName = cleanFolder,
            title = cleanTitle,
            fileType = cleanType,
            uriOrUrl = uriOrUrl.trim().take(500),
            localPath = localPath.trim().take(300),
            createdAt = Timestamp(Date())
        )
        val updated = listOf(doc) + studyFilesFlow.value
        saveStudyFilesToDisk(updated)
        studyFilesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteStudyFile(fileId: String): Result<Unit> {
        val updated = studyFilesFlow.value.filterNot { it.id == fileId }
        saveStudyFilesToDisk(updated)
        studyFilesFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun postDoubt(
        authorName: String,
        authorStreak: Int,
        authorClass: String,
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<String> {
        val cleanDesc = description.trim().take(2000)
        if (cleanDesc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please describe your doubt."))
        }
        val safeSubject = subject.trim().takeIf { it in StudyDoubtDoc.SUBJECTS }
            ?: StudyDoubtDoc.SUBJECT_PHYSICS
        val now = Timestamp(Date())
        val doubtId = UUID.randomUUID().toString()
        val doubt = StudyDoubtDoc(
            id = doubtId,
            authorId = "guest",
            authorName = authorName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME },
            authorStreak = authorStreak.coerceIn(-1, 10000),
            authorClass = authorClass.trim().take(60),
            subject = safeSubject,
            topic = topic.trim().take(100),
            description = cleanDesc,
            photoPreset = photoPreset.trim().take(60),
            photoLocalPath = photoLocalPath.trim().take(300),
            videoLabel = videoLabel.trim().take(120),
            upvoterIds = emptyList(),
            solved = false,
            createdAt = now,
            updatedAt = now
        )
        val updated = listOf(doubt) + doubtsFlow.value
        saveDoubtsToDisk(updated)
        doubtsFlow.value = updated
        return Result.success(doubtId)
    }

    override suspend fun toggleDoubtUpvote(
        doubtId: String,
        currentUpvoterIds: List<String>
    ): Result<Unit> {
        val now = Timestamp(Date())
        val updated = doubtsFlow.value.map { item ->
            if (item.id == doubtId) {
                val next = if ("guest" in item.upvoterIds) {
                    item.upvoterIds.filterNot { it == "guest" }
                } else {
                    item.upvoterIds + "guest"
                }
                item.copy(upvoterIds = next, updatedAt = now)
            } else {
                item
            }
        }
        saveDoubtsToDisk(updated)
        doubtsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun setDoubtSolved(doubtId: String, solved: Boolean): Result<Unit> {
        val now = Timestamp(Date())
        val updated = doubtsFlow.value.map { item ->
            if (item.id == doubtId) item.copy(solved = solved, updatedAt = now) else item
        }
        saveDoubtsToDisk(updated)
        doubtsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteDoubt(doubtId: String): Result<Unit> {
        val updatedDoubts = doubtsFlow.value.filterNot { it.id == doubtId }
        val updatedSolutions = doubtSolutionsFlow.value.filterNot { it.doubtId == doubtId }
        saveDoubtsToDisk(updatedDoubts)
        saveDoubtSolutionsToDisk(updatedSolutions)
        doubtsFlow.value = updatedDoubts
        doubtSolutionsFlow.value = updatedSolutions
        return Result.success(Unit)
    }

    override suspend fun addDoubtSolution(
        doubtId: String,
        authorName: String,
        text: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<Unit> {
        val cleanText = text.trim().take(2000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Solution cannot be empty."))
        }
        val solution = DoubtSolutionDoc(
            id = UUID.randomUUID().toString(),
            doubtId = doubtId,
            authorId = "guest",
            authorName = authorName.trim().take(60).ifEmpty { UserProfileDoc.DEFAULT_DISPLAY_NAME },
            text = cleanText,
            photoLocalPath = photoLocalPath.trim().take(300),
            videoLabel = videoLabel.trim().take(120),
            createdAt = Timestamp(Date())
        )
        val updated = doubtSolutionsFlow.value + solution
        saveDoubtSolutionsToDisk(updated)
        doubtSolutionsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun deleteDoubtSolution(solutionId: String): Result<Unit> {
        val updated = doubtSolutionsFlow.value.filterNot { it.id == solutionId }
        saveDoubtSolutionsToDisk(updated)
        doubtSolutionsFlow.value = updated
        return Result.success(Unit)
    }

    override suspend fun sendDoubtSolveRequest(
        doubt: StudyDoubtDoc,
        recipient: ConnectPeerDoc,
        senderName: String,
        note: String
    ): Result<Unit> {
        return Result.failure(
            IllegalStateException("Sign in with Google to send doubt solve requests to other app users.")
        )
    }

    override suspend fun respondToDoubtRequest(requestId: String, status: String): Result<Unit> {
        return Result.failure(
            IllegalStateException("Sign in with Google to manage peer doubt requests.")
        )
    }

    override suspend fun deleteDoubtRequest(requestId: String): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun resetUserData(): Result<Unit> {
        prefs.edit().clear().apply()
        seedDefaults()
        return Result.success(Unit)
    }

    private fun seedDefaults() {
        val profile = defaultProfile()
        val now = Timestamp(Date())
        val defaultCats = FirestoreRepository.DEFAULT_CATEGORIES.mapIndexed { idx, name ->
            NoteCategoryDoc(id = "guest_cat_$idx", userId = "guest", name = name, createdAt = now)
        }
        val defaultEvents = FirestoreRepository.DEFAULT_COUNTDOWNS.mapIndexed { idx, (name, iso) ->
            CountdownEventDoc(
                id = "guest_evt_$idx",
                userId = "guest",
                name = name,
                targetDateIso = iso,
                createdAt = now,
                updatedAt = now
            )
        }
        val defaultFolders = StudyFileDoc.DEFAULT_FOLDERS.mapIndexed { idx, name ->
            StudyFolderDoc(id = "guest_folder_$idx", userId = "guest", name = name, createdAt = now)
        }
        saveProfileToDisk(profile)
        saveCategoriesToDisk(defaultCats)
        saveCountdownsToDisk(defaultEvents)
        saveNotesToDisk(emptyList())
        saveTodosToDisk(emptyList())
        saveStudyGoalsToDisk(emptyList())
        saveDoubtsToDisk(emptyList())
        saveDoubtSolutionsToDisk(emptyList())
        saveStudyFoldersToDisk(defaultFolders)
        saveStudyFilesToDisk(emptyList())
        prefs.edit()
            .putStringSet(KEY_CHECKINS_SET, emptySet())
            .putBoolean(KEY_SEEDED, true)
            .apply()

        profileFlow.value = profile
        categoriesFlow.value = defaultCats
        countdownsFlow.value = defaultEvents
        notesFlow.value = emptyList()
        todosFlow.value = emptyList()
        studyGoalsFlow.value = emptyList()
        doubtsFlow.value = emptyList()
        doubtSolutionsFlow.value = emptyList()
        studyFoldersFlow.value = defaultFolders
        studyFilesFlow.value = emptyList()
        checkInsFlow.value = emptySet()
    }

    private fun loadFromDisk() {
        if (!prefs.getBoolean(KEY_SEEDED, false)) return

        profileFlow.value = UserProfileDoc(
            userId = "guest",
            displayName = prefs.getString(KEY_DISPLAY_NAME, UserProfileDoc.DEFAULT_DISPLAY_NAME)
                ?: UserProfileDoc.DEFAULT_DISPLAY_NAME,
            studyGoal = prefs.getString(KEY_STUDY_GOAL, "").orEmpty(),
            studentClass = prefs.getString(KEY_STUDENT_CLASS, "").orEmpty(),
            studentAge = prefs.getString(KEY_STUDENT_AGE, "").orEmpty(),
            targetExam = prefs.getString(KEY_TARGET_EXAM, "").orEmpty(),
            subjects = prefs.getString(KEY_SUBJECTS, UserProfileDoc.DEFAULT_SUBJECTS)
                ?: UserProfileDoc.DEFAULT_SUBJECTS,
            email = null,
            eventName = prefs.getString(KEY_EVENT_NAME, UserProfileDoc.DEFAULT_EVENT_NAME)
                ?: UserProfileDoc.DEFAULT_EVENT_NAME,
            eventDateIso = prefs.getString(KEY_EVENT_DATE, UserProfileDoc.DEFAULT_EVENT_DATE)
                ?: UserProfileDoc.DEFAULT_EVENT_DATE,
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            defaultsSeeded = true,
            hijriDayOffset = prefs.getInt(KEY_HIJRI_OFFSET, 0).coerceIn(-1, 1),
            pyqAutoTagEnabled = prefs.getBoolean(KEY_PYQ_AUTOTAG, true),
            pyqFocusRange = prefs.getString(KEY_PYQ_RANGE, UserProfileDoc.DEFAULT_PYQ_RANGE)
                ?: UserProfileDoc.DEFAULT_PYQ_RANGE,
            showStreakPublicly = prefs.getBoolean(KEY_SHOW_STREAK, true),
            showClassPublicly = prefs.getBoolean(KEY_SHOW_CLASS, true),
            notifyDoubtReplies = prefs.getBoolean(KEY_NOTIFY_REPLIES, true),
            notifyDailyStreak = prefs.getBoolean(KEY_NOTIFY_STREAK, true)
        )

        checkInsFlow.value = prefs.getStringSet(KEY_CHECKINS_SET, emptySet()).orEmpty().toSet()
        countdownsFlow.value = parseCountdowns(prefs.getString(KEY_COUNTDOWNS_JSON, "[]").orEmpty())
        categoriesFlow.value = parseCategories(prefs.getString(KEY_CATEGORIES_JSON, "[]").orEmpty())
        notesFlow.value = parseNotes(prefs.getString(KEY_NOTES_JSON, "[]").orEmpty())
        todosFlow.value = parseTodos(prefs.getString(KEY_TODOS_JSON, "[]").orEmpty())
        studyGoalsFlow.value = parseStudyGoals(prefs.getString(KEY_STUDY_GOALS_JSON, "[]").orEmpty())
        doubtsFlow.value = parseDoubts(prefs.getString(KEY_DOUBTS_JSON, "[]").orEmpty())
        doubtSolutionsFlow.value = parseDoubtSolutions(prefs.getString(KEY_DOUBT_SOLUTIONS_JSON, "[]").orEmpty())
        val parsedFolders = parseStudyFolders(prefs.getString(KEY_STUDY_FOLDERS_JSON, "").orEmpty())
        studyFoldersFlow.value = if (parsedFolders.isNotEmpty()) {
            parsedFolders
        } else {
            val now = Timestamp(Date())
            StudyFileDoc.DEFAULT_FOLDERS.mapIndexed { idx, name ->
                StudyFolderDoc(id = "guest_folder_$idx", userId = "guest", name = name, createdAt = now)
            }
        }
        studyFilesFlow.value = parseStudyFiles(prefs.getString(KEY_STUDY_FILES_JSON, "[]").orEmpty())
    }

    private fun defaultProfile(): UserProfileDoc = UserProfileDoc(
        userId = "guest",
        displayName = UserProfileDoc.DEFAULT_DISPLAY_NAME,
        studyGoal = "",
        studentClass = "",
        studentAge = "",
        targetExam = "",
        subjects = UserProfileDoc.DEFAULT_SUBJECTS,
        email = null,
        eventName = UserProfileDoc.DEFAULT_EVENT_NAME,
        eventDateIso = UserProfileDoc.DEFAULT_EVENT_DATE,
        soundEnabled = true,
        defaultsSeeded = true,
        hijriDayOffset = 0,
        pyqAutoTagEnabled = true,
        pyqFocusRange = UserProfileDoc.DEFAULT_PYQ_RANGE,
        showStreakPublicly = true,
        showClassPublicly = true,
        notifyDoubtReplies = true,
        notifyDailyStreak = true
    )

    private fun saveProfileToDisk(profile: UserProfileDoc) {
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_STUDY_GOAL, profile.studyGoal)
            .putString(KEY_STUDENT_CLASS, profile.studentClass)
            .putString(KEY_STUDENT_AGE, profile.studentAge)
            .putString(KEY_TARGET_EXAM, profile.targetExam)
            .putString(KEY_SUBJECTS, profile.subjects)
            .putString(KEY_EVENT_NAME, profile.eventName)
            .putString(KEY_EVENT_DATE, profile.eventDateIso)
            .putBoolean(KEY_SOUND_ENABLED, profile.soundEnabled)
            .putInt(KEY_HIJRI_OFFSET, profile.hijriDayOffset.coerceIn(-1, 1))
            .putBoolean(KEY_PYQ_AUTOTAG, profile.pyqAutoTagEnabled)
            .putString(KEY_PYQ_RANGE, profile.pyqFocusRange)
            .putBoolean(KEY_SHOW_STREAK, profile.showStreakPublicly)
            .putBoolean(KEY_SHOW_CLASS, profile.showClassPublicly)
            .putBoolean(KEY_NOTIFY_REPLIES, profile.notifyDoubtReplies)
            .putBoolean(KEY_NOTIFY_STREAK, profile.notifyDailyStreak)
            .apply()
    }

    private fun saveCountdownsToDisk(list: List<CountdownEventDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("targetDateIso", item.targetDateIso)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_COUNTDOWNS_JSON, arr.toString()).apply()
    }

    private fun parseCountdowns(raw: String): List<CountdownEventDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            val ts = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            CountdownEventDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                name = obj.optString("name", ""),
                targetDateIso = obj.optString("targetDateIso", ""),
                createdAt = ts,
                updatedAt = ts
            )
        }
    }.getOrDefault(emptyList())

    private fun saveCategoriesToDisk(list: List<NoteCategoryDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_CATEGORIES_JSON, arr.toString()).apply()
    }

    private fun parseCategories(raw: String): List<NoteCategoryDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            NoteCategoryDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                name = obj.optString("name", "General"),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveNotesToDisk(list: List<StudyNoteDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("category", item.category)
                    put("title", item.title)
                    put("text", item.text)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_NOTES_JSON, arr.toString()).apply()
    }

    private fun parseNotes(raw: String): List<StudyNoteDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            StudyNoteDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                category = obj.optString("category", "General"),
                title = obj.optString("title", ""),
                text = obj.optString("text", ""),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveTodosToDisk(list: List<TodoTaskDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("dateKey", item.dateKey)
                    put("title", item.title)
                    put("category", item.category)
                    put("priority", item.priority)
                    put("reminderTime", item.reminderTime)
                    put("completed", item.completed)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_TODOS_JSON, arr.toString()).apply()
    }

    private fun parseTodos(raw: String): List<TodoTaskDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            TodoTaskDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                dateKey = obj.optString("dateKey", ""),
                title = obj.optString("title", ""),
                category = obj.optString("category", TodoTaskDoc.DEFAULT_CATEGORY),
                priority = obj.optString("priority", TodoTaskDoc.PRIORITY_MEDIUM),
                reminderTime = obj.optString("reminderTime", ""),
                completed = obj.optBoolean("completed", false),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveStudyGoalsToDisk(list: List<DailyStudyGoalDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("completedDateKey", item.completedDateKey)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_STUDY_GOALS_JSON, arr.toString()).apply()
    }

    private fun parseStudyGoals(raw: String): List<DailyStudyGoalDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            DailyStudyGoalDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                title = obj.optString("title", ""),
                completedDateKey = obj.optString("completedDateKey", ""),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveDoubtsToDisk(list: List<StudyDoubtDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("authorId", item.authorId)
                    put("authorName", item.authorName)
                    put("authorStreak", item.authorStreak)
                    put("authorClass", item.authorClass)
                    put("subject", item.subject)
                    put("topic", item.topic)
                    put("description", item.description)
                    put("photoPreset", item.photoPreset)
                    put("photoLocalPath", item.photoLocalPath)
                    put("videoLabel", item.videoLabel)
                    put("upvoterIds", JSONArray(item.upvoterIds))
                    put("solved", item.solved)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedMs", item.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_DOUBTS_JSON, arr.toString()).apply()
    }

    private fun parseDoubts(raw: String): List<StudyDoubtDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            val upvotersArr = obj.optJSONArray("upvoterIds")
            val upvoters = buildList {
                if (upvotersArr != null) {
                    for (i in 0 until upvotersArr.length()) {
                        val v = upvotersArr.optString(i, "")
                        if (v.isNotBlank()) add(v)
                    }
                }
            }
            StudyDoubtDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                authorId = obj.optString("authorId", "guest"),
                authorName = obj.optString("authorName", UserProfileDoc.DEFAULT_DISPLAY_NAME),
                authorStreak = obj.optInt("authorStreak", 0),
                authorClass = obj.optString("authorClass", ""),
                subject = obj.optString("subject", StudyDoubtDoc.SUBJECT_PHYSICS),
                topic = obj.optString("topic", ""),
                description = obj.optString("description", ""),
                photoPreset = obj.optString("photoPreset", ""),
                photoLocalPath = obj.optString("photoLocalPath", ""),
                videoLabel = obj.optString("videoLabel", ""),
                upvoterIds = upvoters,
                solved = obj.optBoolean("solved", false),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveDoubtSolutionsToDisk(list: List<DoubtSolutionDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("doubtId", item.doubtId)
                    put("authorId", item.authorId)
                    put("authorName", item.authorName)
                    put("text", item.text)
                    put("photoLocalPath", item.photoLocalPath)
                    put("videoLabel", item.videoLabel)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_DOUBT_SOLUTIONS_JSON, arr.toString()).apply()
    }

    private fun parseDoubtSolutions(raw: String): List<DoubtSolutionDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            DoubtSolutionDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                doubtId = obj.optString("doubtId", ""),
                authorId = obj.optString("authorId", "guest"),
                authorName = obj.optString("authorName", UserProfileDoc.DEFAULT_DISPLAY_NAME),
                text = obj.optString("text", ""),
                photoLocalPath = obj.optString("photoLocalPath", ""),
                videoLabel = obj.optString("videoLabel", ""),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveStudyFoldersToDisk(list: List<StudyFolderDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_STUDY_FOLDERS_JSON, arr.toString()).apply()
    }

    private fun parseStudyFolders(raw: String): List<StudyFolderDoc> = runCatching {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            StudyFolderDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                name = obj.optString("name", StudyFileDoc.DEFAULT_FOLDER),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())

    private fun saveStudyFilesToDisk(list: List<StudyFileDoc>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("folderName", item.folderName)
                    put("title", item.title)
                    put("fileType", item.fileType)
                    put("uriOrUrl", item.uriOrUrl)
                    put("localPath", item.localPath)
                    put("createdMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_STUDY_FILES_JSON, arr.toString()).apply()
    }

    private fun parseStudyFiles(raw: String): List<StudyFileDoc> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            StudyFileDoc(
                id = obj.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                folderName = obj.optString("folderName", StudyFileDoc.DEFAULT_FOLDER),
                title = obj.optString("title", "Untitled File"),
                fileType = obj.optString("fileType", StudyFileDoc.TYPE_DOC),
                uriOrUrl = obj.optString("uriOrUrl", ""),
                localPath = obj.optString("localPath", ""),
                createdAt = Timestamp(Date(obj.optLong("createdMs", System.currentTimeMillis())))
            )
        }
    }.getOrDefault(emptyList())
}
