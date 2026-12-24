package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyLensRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operation, path)
        }
        throw error
    }

    // --- Profile ---
    fun observeProfile(): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/main"
        emitAll(
            userRoot(uid).collection("profile").document("main")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveProfile(profile: StudentProfile): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/profile/main"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("profile").document("main")
            path = ref.path
            val existing = ref.get().await()
            val cleanName = profile.name.trim().take(80).ifEmpty { "Student" }
            val cleanAge = profile.age.coerceIn(5, 25)
            val cleanSubjects = profile.subjects.take(15)
            if (existing.exists()) {
                val updateMap = mapOf(
                    "name" to cleanName,
                    "age" to cleanAge,
                    "gradeLevel" to profile.gradeLevel.take(30),
                    "academicBand" to profile.academicBand,
                    "board" to profile.board,
                    "subjects" to cleanSubjects,
                    "preferredLanguage" to profile.preferredLanguage,
                    "difficultyPreference" to profile.difficultyPreference,
                    "onboardingDone" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "age" to cleanAge,
                    "gradeLevel" to profile.gradeLevel.take(30),
                    "academicBand" to profile.academicBand,
                    "board" to profile.board,
                    "subjects" to cleanSubjects,
                    "preferredLanguage" to profile.preferredLanguage,
                    "difficultyPreference" to profile.difficultyPreference,
                    "onboardingDone" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Chapters ---
    fun observeChapters(): Flow<List<ChapterRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chapters"
        emitAll(
            userRoot(uid).collection("chapters")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChapterRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createChapter(chapter: ChapterRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/chapters"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("chapters").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to chapter.title.trim().take(180).ifEmpty { "Untitled Chapter" },
                "subject" to chapter.subject.trim().take(60).ifEmpty { "General" },
                "gradeLevel" to chapter.gradeLevel.take(30).ifEmpty { "Class 9" },
                "board" to chapter.board.take(40).ifEmpty { "CBSE" },
                "language" to if (chapter.language == "Hinglish") "Hinglish" else "English",
                "pageCount" to chapter.pageCount.coerceIn(1, 30),
                "status" to chapter.status,
                "qualityWarning" to chapter.qualityWarning.take(1500).ifBlank { null },
                "missingPageHint" to chapter.missingPageHint.take(1500).ifBlank { null },
                "saved" to chapter.saved,
                "completed" to chapter.completed,
                "masteryPercent" to chapter.masteryPercent.coerceIn(0, 100),
                "extractedText" to chapter.extractedText.take(60000),
                "extractedEquations" to chapter.extractedEquations.take(80),
                "extractedTables" to chapter.extractedTables.take(30),
                "extractedHeadings" to chapter.extractedHeadings.take(60),
                "explanationEn" to chapter.explanationEn?.let(::explanationToMap),
                "explanationHi" to chapter.explanationHi?.let(::explanationToMap),
                "keyIdeas" to chapter.keyIdeas?.let(::keyIdeasToMap),
                "diagrams" to if (chapter.diagrams.isNotEmpty()) chapter.diagrams.take(12).map(::diagramToMap) else null,
                "blueprint" to chapter.blueprint?.let(::blueprintToMap),
                "understoodConcepts" to chapter.understoodConcepts.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChapterFields(
        chapterId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(chapterId.isNotBlank()) { "Chapter ID required" }
            val ref = userRoot(uid).collection("chapters").document(chapterId)
            path = ref.path
            val finalMap = updates.toMutableMap()
            finalMap["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(finalMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChapterSaved(chapterId: String, saved: Boolean): Result<Unit> =
        updateChapterFields(chapterId, mapOf("saved" to saved))

    suspend fun toggleChapterCompleted(chapterId: String, completed: Boolean): Result<Unit> =
        updateChapterFields(chapterId, mapOf("completed" to completed))

    suspend fun deleteChapter(chapterId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("chapters").document(chapterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Worksheets ---
    fun observeWorksheets(): Flow<List<WorksheetRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/worksheets"
        emitAll(
            userRoot(uid).collection("worksheets")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WorksheetRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveWorksheet(ws: WorksheetRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/worksheets"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("worksheets").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "chapterId" to ws.chapterId,
                "chapterTitle" to ws.chapterTitle.take(180).ifEmpty { "Chapter" },
                "subject" to ws.subject.take(60).ifEmpty { "General" },
                "difficulty" to ws.difficulty,
                "questionCount" to ws.questions.size.coerceIn(1, 50),
                "formats" to ws.formats.take(15).ifEmpty { listOf("Single MCQ") },
                "questions" to ws.questions.take(50).map(::questionToMap),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Test Attempts ---
    fun observeTestAttempts(): Flow<List<TestAttemptRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/testAttempts"
        emitAll(
            userRoot(uid).collection("testAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TestAttemptRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveTestAttempt(attempt: TestAttemptRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/testAttempts"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("testAttempts").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "chapterId" to attempt.chapterId,
                "chapterTitle" to attempt.chapterTitle.take(180).ifEmpty { "Chapter" },
                "subject" to attempt.subject.take(60).ifEmpty { "General" },
                "worksheetId" to attempt.worksheetId.take(128),
                "mode" to if (attempt.mode == "worksheet") "worksheet" else "mcq_test",
                "totalQuestions" to attempt.totalQuestions.coerceIn(1, 50),
                "correctCount" to attempt.correctCount.coerceIn(0, 50),
                "incorrectCount" to attempt.incorrectCount.coerceIn(0, 50),
                "unattemptedCount" to attempt.unattemptedCount.coerceIn(0, 50),
                "scorePercent" to attempt.scorePercent.coerceIn(0, 100),
                "elapsedSeconds" to attempt.elapsedSeconds.coerceIn(0, 36000),
                "topicScores" to attempt.topicScores,
                "weakTopics" to attempt.weakTopics.take(30),
                "evaluations" to attempt.evaluations.take(50).map(::evaluationToMap),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Tutor Conversations ---
    fun observeConversations(): Flow<List<TutorConversationRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            userRoot(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TutorConversationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveConversation(conv: TutorConversationRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/conversations"
        return try {
            val uid = requireUserId()
            val col = userRoot(uid).collection("conversations")
            if (conv.id.isNotBlank()) {
                val ref = col.document(conv.id)
                path = ref.path
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(
                        mapOf(
                            "mode" to conv.mode,
                            "messages" to conv.messages.takeLast(80).map {
                                mapOf(
                                    "role" to it.role,
                                    "text" to it.text.take(6000),
                                    "timestampMs" to it.timestampMs,
                                )
                            },
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    return Result.success(conv.id)
                }
            }
            val ref = col.document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "chapterId" to conv.chapterId.take(128),
                "chapterTitle" to conv.chapterTitle.take(180).ifEmpty { "Chapter" },
                "topicName" to conv.topicName.take(160).ifEmpty { "General" },
                "mode" to conv.mode,
                "messages" to conv.messages.takeLast(80).map {
                    mapOf(
                        "role" to it.role,
                        "text" to it.text.take(6000),
                        "timestampMs" to it.timestampMs,
                    )
                },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Serialization helpers matching Firestore Maps cleanly ---
    fun explanationToMap(e: ChapterExplanation): Map<String, Any> = mapOf(
        "introduction" to e.introduction,
        "learningObjectives" to e.learningObjectives,
        "topics" to e.topics.map {
            mapOf(
                "heading" to it.heading,
                "summary" to it.summary,
                "whyItHappens" to it.whyItHappens,
                "stepByStep" to it.stepByStep,
                "examTip" to it.examTip,
            )
        },
        "definitions" to e.definitions.map {
            mapOf(
                "term" to it.term,
                "meaning" to it.meaning,
                "simpleExample" to it.simpleExample,
            )
        },
        "conceptualBreakdown" to e.conceptualBreakdown,
        "realLifeExamples" to e.realLifeExamples,
        "reasoningPoints" to e.reasoningPoints,
        "importantFacts" to e.importantFacts,
        "misconceptions" to e.misconceptions,
        "conclusion" to e.conclusion,
    )

    fun keyIdeasToMap(k: KeyIdeasSection): Map<String, Any> = mapOf(
        "essentialConcepts" to k.essentialConcepts,
        "supportingConcepts" to k.supportingConcepts,
        "additionalKnowledge" to k.additionalKnowledge,
        "definitions" to k.definitions.map {
            mapOf("term" to it.term, "meaning" to it.meaning, "simpleExample" to it.simpleExample)
        },
        "formulas" to k.formulas.map {
            mapOf("name" to it.name, "expression" to it.expression, "unitsOrNote" to it.unitsOrNote)
        },
        "datesAndFacts" to k.datesAndFacts,
        "confusedConcepts" to k.confusedConcepts.map {
            mapOf("conceptA" to it.conceptA, "conceptB" to it.conceptB, "keyDifference" to it.keyDifference)
        },
        "qaPoints" to k.qaPoints.map {
            mapOf("question" to it.question, "answerPoints" to it.answerPoints)
        },
        "revisionNotes" to k.revisionNotes,
    )

    fun diagramToMap(d: EducationalDiagram): Map<String, Any> = mapOf(
        "diagramId" to d.diagramId,
        "title" to d.title,
        "conceptName" to d.conceptName,
        "diagramType" to d.diagramType,
        "caption" to d.caption,
        "examTip" to d.examTip,
        "nodes" to d.nodes.map {
            mapOf(
                "id" to it.id,
                "label" to it.label,
                "detail" to it.detail,
                "xPercent" to it.xPercent.toDouble(),
                "yPercent" to it.yPercent.toDouble(),
                "shape" to it.shape,
            )
        },
        "connections" to d.connections.map {
            mapOf("fromId" to it.fromId, "toId" to it.toId, "label" to it.label)
        },
    )

    fun blueprintToMap(b: ChapterBlueprint): Map<String, Any> = mapOf(
        "centralTopic" to b.centralTopic,
        "overview" to b.overview,
        "branches" to b.branches.map {
            mapOf(
                "branchId" to it.branchId,
                "title" to it.title,
                "summary" to it.summary,
                "keyConcepts" to it.keyConcepts,
                "definitions" to it.definitions,
                "formulas" to it.formulas,
                "examples" to it.examples,
                "connections" to it.connections,
                "examImportant" to it.examImportant,
            )
        },
    )

    private fun questionToMap(q: WorksheetQuestion): Map<String, Any> = mapOf(
        "questionId" to q.questionId,
        "format" to q.format,
        "topic" to q.topic,
        "prompt" to q.prompt,
        "options" to q.options,
        "correctAnswer" to q.correctAnswer,
        "correctIndices" to q.correctIndices,
        "explanation" to q.explanation,
        "marks" to q.marks,
        "hint" to q.hint,
    )

    private fun evaluationToMap(e: AnswerEvaluation): Map<String, Any> = mapOf(
        "questionId" to e.questionId,
        "prompt" to e.prompt,
        "topic" to e.topic,
        "format" to e.format,
        "studentAnswer" to e.studentAnswer,
        "idealAnswer" to e.idealAnswer,
        "status" to e.status,
        "scoreEarned" to e.scoreEarned,
        "maxMarks" to e.maxMarks,
        "missingConcepts" to e.missingConcepts,
        "feedback" to e.feedback,
    )
}
