package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profile_table")
data class ProfileEntity(
    @PrimaryKey val id: String = "main",
    val userId: String = LOCAL_STUDENT_ID,
    val name: String = "",
    val age: Int = 14,
    val gradeLevel: String = "Class 9",
    val academicBand: String = "Secondary",
    val board: String = "CBSE",
    val subjectsJson: String = "[]",
    val preferredLanguage: String = "English",
    val difficultyPreference: String = "Medium",
    val onboardingDone: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Entity(tableName = "chapters_table")
data class ChapterEntity(
    @PrimaryKey val id: String,
    val userId: String = LOCAL_STUDENT_ID,
    val title: String,
    val subject: String,
    val gradeLevel: String,
    val board: String,
    val language: String,
    val pageCount: Int,
    val status: String,
    val qualityWarning: String,
    val missingPageHint: String,
    val saved: Boolean,
    val completed: Boolean,
    val masteryPercent: Int,
    val extractedText: String,
    val extractedEquationsJson: String,
    val extractedTablesJson: String,
    val extractedHeadingsJson: String,
    val explanationEnJson: String?,
    val explanationHiJson: String?,
    val keyIdeasJson: String?,
    val diagramsJson: String,
    val blueprintJson: String?,
    val understoodConceptsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "worksheets_table")
data class WorksheetEntity(
    @PrimaryKey val id: String,
    val userId: String = LOCAL_STUDENT_ID,
    val chapterId: String,
    val chapterTitle: String,
    val subject: String,
    val difficulty: String,
    val questionCount: Int,
    val formatsJson: String,
    val questionsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "test_attempts_table")
data class TestAttemptEntity(
    @PrimaryKey val id: String,
    val userId: String = LOCAL_STUDENT_ID,
    val chapterId: String,
    val chapterTitle: String,
    val subject: String,
    val worksheetId: String,
    val mode: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unattemptedCount: Int,
    val scorePercent: Int,
    val elapsedSeconds: Int,
    val topicScoresJson: String,
    val weakTopicsJson: String,
    val evaluationsJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "conversations_table")
data class TutorConversationEntity(
    @PrimaryKey val id: String,
    val userId: String = LOCAL_STUDENT_ID,
    val chapterId: String,
    val chapterTitle: String,
    val topicName: String,
    val mode: String,
    val messagesJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)
