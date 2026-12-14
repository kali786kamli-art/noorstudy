package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class,
        CategoryEntity::class,
        CountdownEventEntity::class,
        StudyCheckInEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NoorStudyDatabase : RoomDatabase() {
    abstract fun noorStudyDao(): NoorStudyDao

    companion object {
        @Volatile
        private var INSTANCE: NoorStudyDatabase? = null

        fun getInstance(context: Context): NoorStudyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoorStudyDatabase::class.java,
                    "noorstudy_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
