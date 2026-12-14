package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: Long,
    val category: String,
    val title: String = "",
    val text: String,
    val createdAt: Long = id
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String
)

@Entity(tableName = "countdown_events")
data class CountdownEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val targetDateIso: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_check_ins")
data class StudyCheckInEntity(
    @PrimaryKey val dateKey: String,
    val checkedAt: Long = System.currentTimeMillis()
)
