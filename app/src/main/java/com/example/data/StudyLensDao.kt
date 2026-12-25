package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyLensDao {

    @Query("SELECT * FROM profile_table WHERE id = 'main' LIMIT 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile_table WHERE id = 'main' LIMIT 1")
    suspend fun getProfileOnce(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Query("SELECT * FROM chapters_table ORDER BY updatedAtMs DESC")
    fun observeChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters_table WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: String): ChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: ChapterEntity)

    @Query("UPDATE chapters_table SET saved = :saved, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterSaved(chapterId: String, saved: Boolean, updatedAtMs: Long)

    @Query("UPDATE chapters_table SET completed = :completed, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterCompleted(chapterId: String, completed: Boolean, updatedAtMs: Long)

    @Query("UPDATE chapters_table SET masteryPercent = :masteryPercent, completed = :completed, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterMastery(chapterId: String, masteryPercent: Int, completed: Boolean, updatedAtMs: Long)

    @Query("UPDATE chapters_table SET language = :language, explanationEnJson = :explanationEnJson, explanationHiJson = :explanationHiJson, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterExplanation(
        chapterId: String,
        language: String,
        explanationEnJson: String?,
        explanationHiJson: String?,
        updatedAtMs: Long,
    )

    @Query("UPDATE chapters_table SET diagramsJson = :diagramsJson, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterDiagrams(chapterId: String, diagramsJson: String, updatedAtMs: Long)

    @Query("UPDATE chapters_table SET blueprintJson = :blueprintJson, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterBlueprint(chapterId: String, blueprintJson: String?, updatedAtMs: Long)

    @Query("UPDATE chapters_table SET understoodConceptsJson = :understoodJson, masteryPercent = :masteryPercent, completed = :completed, updatedAtMs = :updatedAtMs WHERE id = :chapterId")
    suspend fun updateChapterProgress(
        chapterId: String,
        understoodJson: String,
        masteryPercent: Int,
        completed: Boolean,
        updatedAtMs: Long,
    )

    @Query("DELETE FROM chapters_table WHERE id = :chapterId")
    suspend fun deleteChapterById(chapterId: String)

    @Query("SELECT * FROM worksheets_table ORDER BY createdAtMs DESC")
    fun observeWorksheets(): Flow<List<WorksheetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorksheet(worksheet: WorksheetEntity)

    @Query("SELECT * FROM test_attempts_table ORDER BY createdAtMs DESC")
    fun observeTestAttempts(): Flow<List<TestAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTestAttempt(attempt: TestAttemptEntity)

    @Query("SELECT * FROM conversations_table ORDER BY updatedAtMs DESC")
    fun observeConversations(): Flow<List<TutorConversationEntity>>

    @Query("SELECT * FROM conversations_table WHERE id = :conversationId LIMIT 1")
    suspend fun getConversationById(conversationId: String): TutorConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: TutorConversationEntity)
}
