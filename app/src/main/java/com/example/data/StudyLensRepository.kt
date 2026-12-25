package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class StudyLensRepository(private val dao: StudyLensDao) {

    constructor(context: Context) : this(
        StudyLensDatabase.getInstance(context).studyLensDao()
    )

    // --- Profile ---
    fun observeProfile(): Flow<StudentProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    suspend fun saveProfile(profile: StudentProfile): Result<Unit> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val existing = dao.getProfileOnce()
        val entity = ProfileEntity(
            id = "main",
            userId = LOCAL_STUDENT_ID,
            name = profile.name.trim().take(80).ifEmpty { "Student" },
            age = profile.age.coerceIn(5, 25),
            gradeLevel = profile.gradeLevel.take(30).ifEmpty { "Class 9" },
            academicBand = profile.academicBand.ifBlank { AcademicCatalog.bandForGrade(profile.gradeLevel) },
            board = profile.board.ifBlank { "CBSE" },
            subjectsJson = StudyLensJsonCodec.encodeStringList(profile.subjects.take(15)),
            preferredLanguage = if (profile.preferredLanguage == "Hinglish") "Hinglish" else "English",
            difficultyPreference = profile.difficultyPreference.ifBlank { "Medium" },
            onboardingDone = true,
            createdAtMs = existing?.createdAtMs?.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        dao.upsertProfile(entity)
    }

    // --- Chapters ---
    fun observeChapters(): Flow<List<ChapterRecord>> =
        dao.observeChapters().map { list -> list.map { it.toDomain() } }

    suspend fun createChapter(chapter: ChapterRecord): Result<String> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val id = chapter.id.ifBlank { UUID.randomUUID().toString() }
        val entity = ChapterEntity(
            id = id,
            userId = LOCAL_STUDENT_ID,
            title = chapter.title.trim().take(180).ifEmpty { "Untitled Chapter" },
            subject = chapter.subject.trim().take(60).ifEmpty { "General" },
            gradeLevel = chapter.gradeLevel.take(30).ifEmpty { "Class 9" },
            board = chapter.board.take(40).ifEmpty { "CBSE" },
            language = if (chapter.language == "Hinglish") "Hinglish" else "English",
            pageCount = chapter.pageCount.coerceIn(1, 30),
            status = chapter.status,
            qualityWarning = chapter.qualityWarning.take(1500),
            missingPageHint = chapter.missingPageHint.take(1500),
            saved = chapter.saved,
            completed = chapter.completed,
            masteryPercent = chapter.masteryPercent.coerceIn(0, 100),
            extractedText = chapter.extractedText.take(60000),
            extractedEquationsJson = StudyLensJsonCodec.encodeStringList(chapter.extractedEquations.take(80)),
            extractedTablesJson = StudyLensJsonCodec.encodeStringList(chapter.extractedTables.take(30)),
            extractedHeadingsJson = StudyLensJsonCodec.encodeStringList(chapter.extractedHeadings.take(60)),
            explanationEnJson = StudyLensJsonCodec.encodeExplanation(chapter.explanationEn),
            explanationHiJson = StudyLensJsonCodec.encodeExplanation(chapter.explanationHi),
            keyIdeasJson = StudyLensJsonCodec.encodeKeyIdeas(chapter.keyIdeas),
            diagramsJson = StudyLensJsonCodec.encodeDiagrams(chapter.diagrams.take(12)),
            blueprintJson = StudyLensJsonCodec.encodeBlueprint(chapter.blueprint),
            understoodConceptsJson = StudyLensJsonCodec.encodeStringList(chapter.understoodConcepts.take(120)),
            createdAtMs = chapter.createdAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        dao.upsertChapter(entity)
        id
    }

    suspend fun updateChapterLanguageAndExplanation(
        chapterId: String,
        language: String,
        explanationEn: ChapterExplanation?,
        explanationHi: ChapterExplanation?,
    ): Result<Unit> = runCatchingSuspend {
        val cleanLang = if (language == "Hinglish") "Hinglish" else "English"
        dao.updateChapterExplanation(
            chapterId = chapterId,
            language = cleanLang,
            explanationEnJson = StudyLensJsonCodec.encodeExplanation(explanationEn),
            explanationHiJson = StudyLensJsonCodec.encodeExplanation(explanationHi),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateChapterDiagrams(
        chapterId: String,
        diagrams: List<EducationalDiagram>,
    ): Result<Unit> = runCatchingSuspend {
        dao.updateChapterDiagrams(
            chapterId = chapterId,
            diagramsJson = StudyLensJsonCodec.encodeDiagrams(diagrams.take(12)),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateChapterBlueprint(
        chapterId: String,
        blueprint: ChapterBlueprint?,
    ): Result<Unit> = runCatchingSuspend {
        dao.updateChapterBlueprint(
            chapterId = chapterId,
            blueprintJson = StudyLensJsonCodec.encodeBlueprint(blueprint),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateChapterProgress(
        chapterId: String,
        understoodConcepts: List<String>,
        masteryPercent: Int,
        completed: Boolean,
    ): Result<Unit> = runCatchingSuspend {
        dao.updateChapterProgress(
            chapterId = chapterId,
            understoodJson = StudyLensJsonCodec.encodeStringList(understoodConcepts.take(120)),
            masteryPercent = masteryPercent.coerceIn(0, 100),
            completed = completed,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateChapterMastery(
        chapterId: String,
        masteryPercent: Int,
        completed: Boolean,
    ): Result<Unit> = runCatchingSuspend {
        dao.updateChapterMastery(
            chapterId = chapterId,
            masteryPercent = masteryPercent.coerceIn(0, 100),
            completed = completed,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun toggleChapterSaved(chapterId: String, saved: Boolean): Result<Unit> = runCatchingSuspend {
        dao.updateChapterSaved(chapterId, saved, System.currentTimeMillis())
    }

    suspend fun toggleChapterCompleted(chapterId: String, completed: Boolean): Result<Unit> = runCatchingSuspend {
        dao.updateChapterCompleted(chapterId, completed, System.currentTimeMillis())
    }

    suspend fun deleteChapter(chapterId: String): Result<Unit> = runCatchingSuspend {
        dao.deleteChapterById(chapterId)
    }

    // --- Worksheets ---
    fun observeWorksheets(): Flow<List<WorksheetRecord>> =
        dao.observeWorksheets().map { list -> list.map { it.toDomain() } }

    suspend fun saveWorksheet(ws: WorksheetRecord): Result<String> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val id = ws.id.ifBlank { UUID.randomUUID().toString() }
        val cleanQuestions = ws.questions.take(50)
        val entity = WorksheetEntity(
            id = id,
            userId = LOCAL_STUDENT_ID,
            chapterId = ws.chapterId,
            chapterTitle = ws.chapterTitle.take(180).ifEmpty { "Chapter" },
            subject = ws.subject.take(60).ifEmpty { "General" },
            difficulty = ws.difficulty,
            questionCount = cleanQuestions.size.coerceIn(1, 50),
            formatsJson = StudyLensJsonCodec.encodeStringList(ws.formats.take(15).ifEmpty { listOf("Single MCQ") }),
            questionsJson = StudyLensJsonCodec.encodeQuestions(cleanQuestions),
            createdAtMs = ws.createdAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        dao.upsertWorksheet(entity)
        id
    }

    // --- Test Attempts ---
    fun observeTestAttempts(): Flow<List<TestAttemptRecord>> =
        dao.observeTestAttempts().map { list -> list.map { it.toDomain() } }

    suspend fun saveTestAttempt(attempt: TestAttemptRecord): Result<String> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val id = attempt.id.ifBlank { UUID.randomUUID().toString() }
        val entity = TestAttemptEntity(
            id = id,
            userId = LOCAL_STUDENT_ID,
            chapterId = attempt.chapterId,
            chapterTitle = attempt.chapterTitle.take(180).ifEmpty { "Chapter" },
            subject = attempt.subject.take(60).ifEmpty { "General" },
            worksheetId = attempt.worksheetId.take(128),
            mode = if (attempt.mode == "worksheet") "worksheet" else "mcq_test",
            totalQuestions = attempt.totalQuestions.coerceIn(1, 50),
            correctCount = attempt.correctCount.coerceIn(0, 50),
            incorrectCount = attempt.incorrectCount.coerceIn(0, 50),
            unattemptedCount = attempt.unattemptedCount.coerceIn(0, 50),
            scorePercent = attempt.scorePercent.coerceIn(0, 100),
            elapsedSeconds = attempt.elapsedSeconds.coerceIn(0, 36000),
            topicScoresJson = StudyLensJsonCodec.encodeIntMap(attempt.topicScores),
            weakTopicsJson = StudyLensJsonCodec.encodeStringList(attempt.weakTopics.take(30)),
            evaluationsJson = StudyLensJsonCodec.encodeEvaluations(attempt.evaluations.take(50)),
            createdAtMs = attempt.createdAtMs.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        dao.upsertTestAttempt(entity)
        id
    }

    // --- Tutor Conversations ---
    fun observeConversations(): Flow<List<TutorConversationRecord>> =
        dao.observeConversations().map { list -> list.map { it.toDomain() } }

    suspend fun saveConversation(conv: TutorConversationRecord): Result<String> = runCatchingSuspend {
        val now = System.currentTimeMillis()
        val id = conv.id.ifBlank { UUID.randomUUID().toString() }
        val existing = if (conv.id.isNotBlank()) dao.getConversationById(conv.id) else null
        val entity = TutorConversationEntity(
            id = id,
            userId = LOCAL_STUDENT_ID,
            chapterId = conv.chapterId.take(128),
            chapterTitle = conv.chapterTitle.take(180).ifEmpty { existing?.chapterTitle ?: "Chapter" },
            topicName = conv.topicName.take(160).ifEmpty { existing?.topicName ?: "General" },
            mode = conv.mode,
            messagesJson = StudyLensJsonCodec.encodeMessages(
                conv.messages.takeLast(80).map { it.copy(text = it.text.take(6000)) }
            ),
            createdAtMs = existing?.createdAtMs?.takeIf { it > 0L } ?: now,
            updatedAtMs = now,
        )
        dao.upsertConversation(entity)
        id
    }

    private suspend inline fun <T> runCatchingSuspend(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun ProfileEntity.toDomain(): StudentProfile = StudentProfile(
        id = id,
        userId = userId,
        name = name,
        age = age,
        gradeLevel = gradeLevel,
        academicBand = academicBand,
        board = board,
        subjects = StudyLensJsonCodec.decodeStringList(subjectsJson).ifEmpty { listOf("Science", "Mathematics") },
        preferredLanguage = preferredLanguage,
        difficultyPreference = difficultyPreference,
        onboardingDone = onboardingDone,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )

    private fun ChapterEntity.toDomain(): ChapterRecord = ChapterRecord(
        id = id,
        userId = userId,
        title = title,
        subject = subject,
        gradeLevel = gradeLevel,
        board = board,
        language = language,
        pageCount = pageCount,
        status = status,
        qualityWarning = qualityWarning,
        missingPageHint = missingPageHint,
        saved = saved,
        completed = completed,
        masteryPercent = masteryPercent,
        extractedText = extractedText,
        extractedEquations = StudyLensJsonCodec.decodeStringList(extractedEquationsJson),
        extractedTables = StudyLensJsonCodec.decodeStringList(extractedTablesJson),
        extractedHeadings = StudyLensJsonCodec.decodeStringList(extractedHeadingsJson),
        explanationEn = StudyLensJsonCodec.decodeExplanation(explanationEnJson),
        explanationHi = StudyLensJsonCodec.decodeExplanation(explanationHiJson),
        keyIdeas = StudyLensJsonCodec.decodeKeyIdeas(keyIdeasJson),
        diagrams = StudyLensJsonCodec.decodeDiagrams(diagramsJson),
        blueprint = StudyLensJsonCodec.decodeBlueprint(blueprintJson),
        understoodConcepts = StudyLensJsonCodec.decodeStringList(understoodConceptsJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )

    private fun WorksheetEntity.toDomain(): WorksheetRecord = WorksheetRecord(
        id = id,
        userId = userId,
        chapterId = chapterId,
        chapterTitle = chapterTitle,
        subject = subject,
        difficulty = difficulty,
        questionCount = questionCount,
        formats = StudyLensJsonCodec.decodeStringList(formatsJson),
        questions = StudyLensJsonCodec.decodeQuestions(questionsJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )

    private fun TestAttemptEntity.toDomain(): TestAttemptRecord = TestAttemptRecord(
        id = id,
        userId = userId,
        chapterId = chapterId,
        chapterTitle = chapterTitle,
        subject = subject,
        worksheetId = worksheetId,
        mode = mode,
        totalQuestions = totalQuestions,
        correctCount = correctCount,
        incorrectCount = incorrectCount,
        unattemptedCount = unattemptedCount,
        scorePercent = scorePercent,
        elapsedSeconds = elapsedSeconds,
        topicScores = StudyLensJsonCodec.decodeIntMap(topicScoresJson),
        weakTopics = StudyLensJsonCodec.decodeStringList(weakTopicsJson),
        evaluations = StudyLensJsonCodec.decodeEvaluations(evaluationsJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )

    private fun TutorConversationEntity.toDomain(): TutorConversationRecord = TutorConversationRecord(
        id = id,
        userId = userId,
        chapterId = chapterId,
        chapterTitle = chapterTitle,
        topicName = topicName,
        mode = mode,
        messages = StudyLensJsonCodec.decodeMessages(messagesJson),
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )
}
