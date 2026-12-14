package com.example.data

import com.example.data.local.CategoryEntity
import com.example.data.local.NoorStudyDao
import com.example.data.local.NoorStudyPreferences
import com.example.data.local.NoteEntity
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
    }

    val preferencesFlow: Flow<UserPreferencesData> = preferences.preferencesFlow

    val notesFlow: Flow<List<NoteEntity>> = dao.getAllNotes()

    val categoriesFlow: Flow<List<String>> = dao.getAllCategories().map { list ->
        list.map { it.name }
    }

    suspend fun ensureDefaultCategories() {
        val seeded = preferences.isCategoriesSeeded()
        if (!seeded || dao.getCategoryCount() == 0) {
            dao.insertCategories(DEFAULT_CATEGORIES.map { CategoryEntity(name = it) })
            preferences.setCategoriesSeeded(true)
        }
    }

    suspend fun addCategory(rawName: String): String? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null
        val rowId = dao.insertCategory(CategoryEntity(name = trimmed))
        return if (rowId != -1L) trimmed else null
    }

    suspend fun addNote(category: String, rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.insertNote(
            NoteEntity(
                id = now,
                category = category,
                text = trimmed,
                createdAt = now
            )
        )
    }

    suspend fun deleteNote(noteId: Long) {
        dao.deleteNoteById(noteId)
    }

    suspend fun updateCountdown(eventName: String?, eventDate: String) {
        preferences.updateCountdown(eventName, eventDate)
    }

    suspend fun validateStreak(today: String, yesterday: String) {
        val current = preferences.preferencesFlow.first()
        if (current.lastTapDate != today && current.lastTapDate != yesterday && current.streak != 0) {
            preferences.updateStreak(streak = 0)
        }
    }

    suspend fun ringStudyBell(today: String): Boolean {
        val current = preferences.preferencesFlow.first()
        if (current.lastTapDate == today) return false
        preferences.updateStreak(
            streak = current.streak + 1,
            lastTapDate = today
        )
        return current.soundEnabled
    }

    suspend fun saveProfile(userName: String, userGoal: String) {
        preferences.saveProfile(userName, userGoal)
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        preferences.setSoundEnabled(enabled)
    }

    suspend fun setLightMode(enabled: Boolean) {
        preferences.setLightMode(enabled)
    }

    suspend fun resetAllData() {
        dao.clearNotes()
        dao.clearCategories()
        preferences.clearAll()
        dao.insertCategories(DEFAULT_CATEGORIES.map { CategoryEntity(name = it) })
        preferences.setCategoriesSeeded(true)
    }
}
