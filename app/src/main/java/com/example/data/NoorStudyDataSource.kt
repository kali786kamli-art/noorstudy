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

    suspend fun ensureUserInitialized(initialName: String?, initialEmail: String?): Result<Unit>
    suspend fun updateMainCountdown(eventName: String?, dateIsoLocal: String): Result<Unit>
    suspend fun addCountdownEvent(name: String, targetDateIso: String): Result<Unit>
    suspend fun deleteCountdownEvent(eventId: String): Result<Unit>
    suspend fun recordStudyCheckIn(todayKey: String): Result<Boolean>
    suspend fun setSoundEnabled(enabled: Boolean): Result<Unit>
    suspend fun setHijriDayOffset(offset: Int): Result<Unit>
    suspend fun saveProfile(displayName: String, studyGoal: String): Result<Unit>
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
    suspend fun resetUserData(): Result<Unit>
}
