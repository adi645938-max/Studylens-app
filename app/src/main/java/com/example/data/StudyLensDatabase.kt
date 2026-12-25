package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        ChapterEntity::class,
        WorksheetEntity::class,
        TestAttemptEntity::class,
        TutorConversationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class StudyLensDatabase : RoomDatabase() {
    abstract fun studyLensDao(): StudyLensDao

    companion object {
        @Volatile
        private var instance: StudyLensDatabase? = null

        fun getInstance(context: Context): StudyLensDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyLensDatabase::class.java,
                    "studylens_local.db",
                ).build().also { instance = it }
            }
        }
    }
}
