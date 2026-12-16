package com.example.data

import kotlinx.coroutines.flow.Flow

interface NoorStudyDataSource {
    fun observeProfile(uid: String): Flow<UserProfileDoc?>
    fun observeCountdowns(uid: String): Flow<List<CountdownEventDoc>>
    fun observeCheckInKeys(uid: String): Flow<Set<String>>
    fun observeCategories(uid: String): Flow<List<NoteCategoryDoc>>
    fun observeNotes(uid: String): Flow<List<StudyNoteDoc>>
    fun observeTodoTasks(uid: String): Flow<List<TodoTaskDoc>>
    fun observeDailyStudyGoals(uid: String): Flow<List<DailyStudyGoalDoc>>
    fun observeDoubts(uid: String): Flow<List<StudyDoubtDoc>>
    fun observeDoubtSolutions(uid: String): Flow<List<DoubtSolutionDoc>>
    fun observeStudyFolders(uid: String): Flow<List<StudyFolderDoc>>
    fun observeStudyFiles(uid: String): Flow<List<StudyFileDoc>>
    fun observeConnectPeers(uid: String): Flow<List<ConnectPeerDoc>>
    fun observeIncomingDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>>
    fun observeSentDoubtRequests(uid: String): Flow<List<DoubtRequestDoc>>

    suspend fun ensureUserInitialized(initialName: String?, initialEmail: String?): Result<Unit>
    suspend fun updateMainCountdown(eventName: String?, dateIsoLocal: String): Result<Unit>
    suspend fun addCountdownEvent(name: String, targetDateIso: String): Result<Unit>
    suspend fun deleteCountdownEvent(eventId: String): Result<Unit>
    suspend fun recordStudyCheckIn(todayKey: String): Result<Boolean>
    suspend fun toggleStudyCheckInDate(dateKey: String): Result<Boolean>
    suspend fun setSoundEnabled(enabled: Boolean): Result<Unit>
    suspend fun setHijriDayOffset(offset: Int): Result<Unit>
    suspend fun saveProfile(
        displayName: String,
        studentClass: String,
        studentAge: String,
        targetExam: String,
        subjects: String
    ): Result<Unit>
    suspend fun updateAppPreferences(
        pyqAutoTagEnabled: Boolean,
        pyqFocusRange: String,
        showStreakPublicly: Boolean,
        showClassPublicly: Boolean,
        notifyDoubtReplies: Boolean,
        notifyDailyStreak: Boolean
    ): Result<Unit>
    suspend fun addCategory(rawName: String, existingNames: List<String>): Result<Unit>
    suspend fun deleteCategory(categoryId: String): Result<Unit>
    suspend fun saveNote(
        existingId: String?,
        category: String,
        rawTitle: String,
        rawText: String
    ): Result<Unit>
    suspend fun deleteNote(noteId: String): Result<Unit>
    suspend fun saveTodoTask(
        existingId: String?,
        dateKey: String,
        rawTitle: String,
        category: String,
        priority: String,
        reminderTime: String,
        completed: Boolean
    ): Result<Unit>
    suspend fun setTodoTaskCompleted(taskId: String, completed: Boolean): Result<Unit>
    suspend fun deleteTodoTask(taskId: String): Result<Unit>
    suspend fun addDailyStudyGoal(rawTitle: String): Result<Unit>
    suspend fun setDailyStudyGoalCompletedDate(goalId: String, completedDateKey: String): Result<Unit>
    suspend fun deleteDailyStudyGoal(goalId: String): Result<Unit>
    suspend fun addStudyFolder(rawName: String, existingNames: List<String>): Result<Unit>
    suspend fun deleteStudyFolder(folderId: String): Result<Unit>
    suspend fun addStudyFile(
        folderName: String,
        rawTitle: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ): Result<Unit>
    suspend fun deleteStudyFile(fileId: String): Result<Unit>
    suspend fun postDoubt(
        authorName: String,
        authorStreak: Int,
        authorClass: String,
        subject: String,
        topic: String,
        description: String,
        photoPreset: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<String>
    suspend fun toggleDoubtUpvote(doubtId: String, currentUpvoterIds: List<String>): Result<Unit>
    suspend fun setDoubtSolved(doubtId: String, solved: Boolean): Result<Unit>
    suspend fun deleteDoubt(doubtId: String): Result<Unit>
    suspend fun addDoubtSolution(
        doubtId: String,
        authorName: String,
        text: String,
        photoLocalPath: String,
        videoLabel: String
    ): Result<Unit>
    suspend fun deleteDoubtSolution(solutionId: String): Result<Unit>
    suspend fun sendDoubtSolveRequest(
        doubt: StudyDoubtDoc,
        recipient: ConnectPeerDoc,
        senderName: String,
        note: String
    ): Result<Unit>
    suspend fun respondToDoubtRequest(requestId: String, status: String): Result<Unit>
    suspend fun deleteDoubtRequest(requestId: String): Result<Unit>
    suspend fun resetUserData(): Result<Unit>
}
