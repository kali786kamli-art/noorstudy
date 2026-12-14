package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoorStudyDao {

    // Notes
    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    // Categories
    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE name = :name")
    suspend fun deleteCategoryByName(name: String)

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    // Extra Countdown Events
    @Query("SELECT * FROM countdown_events ORDER BY id ASC")
    fun getAllEvents(): Flow<List<CountdownEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CountdownEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvents(events: List<CountdownEventEntity>)

    @Query("DELETE FROM countdown_events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Long)

    @Query("DELETE FROM countdown_events")
    suspend fun clearEvents()

    // Study Bell Daily Check-ins
    @Query("SELECT * FROM study_check_ins ORDER BY dateKey ASC")
    fun getAllCheckIns(): Flow<List<StudyCheckInEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCheckIn(checkIn: StudyCheckInEntity): Long

    @Query("DELETE FROM study_check_ins")
    suspend fun clearCheckIns()
}
