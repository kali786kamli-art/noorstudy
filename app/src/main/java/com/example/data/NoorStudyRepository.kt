package com.example.data

import com.example.data.local.CategoryEntity
import com.example.data.local.CountdownEventEntity
import com.example.data.local.NoorStudyDao
import com.example.data.local.NoorStudyPreferences
import com.example.data.local.NoteEntity
import com.example.data.local.StudyCheckInEntity
import com.example.data.local.UserPreferencesData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class NoorStudyRepository(
    private val dao: NoorStudyDao,
    private val preferences: NoorStudyPreferences
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            "Ct 1 - Physics",
            "Ct 2 - Chemistry",
            "General"
        )

        val DEFAULT_EVENTS = listOf(
            CountdownEventEntity(
                name = "Final Board Exams",
                targetDateIso = "2027-03-01T09:00:00",
                createdAt = 1L
            ),
            CountdownEventEntity(
                name = "Exam",
                targetDateIso = "2026-12-21T09:00:00",
                createdAt = 2L
            )
        )
    }

    val preferencesFlow: Flow<UserPreferencesData> = preferences.preferencesFlow
    val notesFlow: Flow<List<NoteEntity>> = dao.getAllNotes()
    val categoriesFlow: Flow<List<String>> = dao.getAllCategories().map { list ->
        list.map { it.name }
    }
    val eventsFlow: Flow<List<CountdownEventEntity>> = dao.getAllEvents()
    val checkInDateKeysFlow: Flow<Set<String>> = dao.getAllCheckIns().map { list ->
        list.map { it.dateKey }.toSet()
    }

    suspend fun ensureDefaultsSeeded() {
        if (!preferences.isCategoriesSeeded()) {
            dao.insertCategories(DEFAULT_CATEGORIES.map { CategoryEntity(name = it) })
            preferences.setCategoriesSeeded(true)
        }
        if (!preferences.isEventsSeeded()) {
            dao.insertEvents(DEFAULT_EVENTS)
            preferences.setEventsSeeded(true)
        }
    }

    suspend fun updateMainCountdown(eventName: String?, eventDate: String) {
        preferences.updateMainCountdown(eventName, eventDate)
    }

    suspend fun addCountdownEvent(name: String, targetDateIso: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || targetDateIso.isBlank()) return
        dao.insertEvent(
            CountdownEventEntity(
                name = trimmed,
                targetDateIso = targetDateIso,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCountdownEvent(eventId: Long) {
        dao.deleteEventById(eventId)
    }

    suspend fun ringStudyBell(todayKey: String): Boolean {
        val insertedRow = dao.insertCheckIn(StudyCheckInEntity(dateKey = todayKey))
        if (insertedRow == -1L) return false
        return preferences.preferencesFlow.first().soundEnabled
    }

    suspend fun toggleSoundEnabled(): Boolean {
        val current = preferences.preferencesFlow.first().soundEnabled
        val next = !current
        preferences.setSoundEnabled(next)
        return next
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        preferences.setSoundEnabled(enabled)
    }

    suspend fun saveProfile(name: String, goal: String) {
        preferences.saveProfile(name, goal)
    }

    suspend fun addCategory(rawName: String): String? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null
        val rowId = dao.insertCategory(CategoryEntity(name = trimmed))
        return if (rowId != -1L) trimmed else null
    }

    suspend fun deleteCategory(name: String) {
        dao.deleteCategoryByName(name)
    }

    suspend fun saveNote(existingId: Long?, category: String, rawTitle: String, rawText: String) {
        val trimmedText = rawText.trim()
        val trimmedTitle = rawTitle.trim()
        if (trimmedText.isEmpty() && trimmedTitle.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertNote(
            NoteEntity(
                id = existingId ?: now,
                category = category,
                title = trimmedTitle,
                text = trimmedText,
                createdAt = existingId ?: now
            )
        )
    }

    suspend fun deleteNote(noteId: Long) {
        dao.deleteNoteById(noteId)
    }

    suspend fun resetAllData() {
        dao.clearNotes()
        dao.clearCategories()
        dao.clearEvents()
        dao.clearCheckIns()
        preferences.clearAll()
        dao.insertCategories(DEFAULT_CATEGORIES.map { CategoryEntity(name = it) })
        preferences.setCategoriesSeeded(true)
        dao.insertEvents(DEFAULT_EVENTS)
        preferences.setEventsSeeded(true)
    }
}
