package com.example.ai

import com.example.data.AnswerEvaluation
import com.example.data.ChapterRecord
import com.example.data.EducationalDiagram
import com.example.data.StudentProfile
import com.example.data.TestAttemptRecord
import com.example.data.TutorMessage
import com.example.data.WorksheetQuestion
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import org.json.JSONObject

class QuestionGenerationEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "questionId" to Schema.string(),
                        "format" to Schema.string(),
                        "topic" to Schema.string(),
                        "prompt" to Schema.string(),
                        "options" to Schema.array(Schema.string()),
                        "correctAnswer" to Schema.string(),
                        "correctIndices" to Schema.array(Schema.integer()),
                        "explanation" to Schema.string(),
                        "marks" to Schema.integer(),
                        "hint" to Schema.string(),
                    )
                )
            )
        )
    )

    suspend fun generateWorksheet(
        chapter: ChapterRecord,
        profile: StudentProfile,
        formats: List<String>,
        difficulty: String,
        questionCount: Int,
        previousPrompts: List<String> = emptyList()
    ): List<WorksheetQuestion> {
        val avoidText = if (previousPrompts.isNotEmpty()) {
            "\nAvoid repeating these previously asked questions:\n" +
                previousPrompts.takeLast(20).joinToString("\n") { "- ${it.take(120)}" }
        } else ""

        val systemText = """
            You are an expert Question Generation Engine for ${profile.gradeLevel} (${profile.board}, age ${profile.age}).
            Rules:
            - Generate EXACTLY $questionCount fresh questions strictly from the uploaded chapter content.
            - Distribute across the requested formats: ${formats.joinToString(", ")}.
            - Difficulty level: $difficulty.
            - For 'Single MCQ' and 'Assertion and Reason': provide EXACTLY 4 options and ONE unambiguous correct index in correctIndices (0..3).
            - For 'Multiple MCQ': provide 4 options and 2+ correct indices in correctIndices.
            - For 'True or False': provide options ['True', 'False'] and correctIndices with [0] or [1].
            - For subjective/fill-in/match/numerical/diagram/case-study formats: provide clear correctAnswer model solution and marks (1-5).
            - Double-check every answer key for factual accuracy.
        """.trimIndent()

        val prompt = content {
            text(
                "Chapter: ${chapter.title} (${chapter.subject})\nEquations: ${chapter.extractedEquations}\n" +
                    "Content:\n${chapter.extractedText.take(14000)}$avoidText\n" +
                    "Generate $questionCount validated questions."
            )
        }
        val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
        val arr = obj.optJSONArray("questions") ?: return emptyList()
        return (0 until minOf(arr.length(), questionCount.coerceAtMost(30))).map { i ->
            val q = arr.getJSONObject(i)
            val opts = q.optJSONArray("options").toStringList(6)
            val indices = q.optJSONArray("correctIndices").toIntList(4)
                .filter { idx -> opts.isEmpty() || idx in opts.indices }
            WorksheetQuestion(
                questionId = q.optString("questionId").ifBlank { "q_${System.currentTimeMillis()}_$i" },
                format = q.optString("format").ifBlank { formats.firstOrNull() ?: "Single MCQ" },
                topic = q.optString("topic").ifBlank { chapter.title },
                prompt = q.optString("prompt"),
                options = opts,
                correctAnswer = q.optString("correctAnswer").ifBlank {
                    indices.mapNotNull { opts.getOrNull(it) }.joinToString(", ")
                },
                correctIndices = indices,
                explanation = q.optString("explanation"),
                marks = q.optInt("marks", 1).coerceIn(1, 5),
                hint = q.optString("hint"),
            )
        }
    }
}

class AnswerEvaluationEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "evaluations" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "questionId" to Schema.string(),
                        "status" to Schema.enumeration(listOf("correct", "partial", "incorrect", "unattempted")),
                        "scoreEarned" to Schema.integer(),
                        "missingConcepts" to Schema.array(Schema.string()),
                        "feedback" to Schema.string(),
                    )
                )
            )
        )
    )

    suspend fun evaluateWorksheet(
        chapter: ChapterRecord,
        profile: StudentProfile,
        questions: List<WorksheetQuestion>,
        textAnswers: Map<String, String>,
        selectedIndices: Map<String, Set<Int>>
    ): List<AnswerEvaluation> {
        val objectiveResults = mutableMapOf<String, AnswerEvaluation>()
        val subjectiveQuestions = mutableListOf<WorksheetQuestion>()

        for (q in questions) {
            val isObjective = q.options.isNotEmpty() && q.correctIndices.isNotEmpty() &&
                q.format in listOf("Single MCQ", "Multiple MCQ", "True or False", "Assertion and Reason")
            if (isObjective) {
                val chosen = selectedIndices[q.questionId].orEmpty()
                val expected = q.correctIndices.toSet()
                val studentText = if (chosen.isEmpty()) "Unattempted"
                else chosen.sorted().mapNotNull { q.options.getOrNull(it) }.joinToString(", ")
                val idealText = expected.sorted().mapNotNull { q.options.getOrNull(it) }.joinToString(", ")
                    .ifBlank { q.correctAnswer }
                val status = when {
                    chosen.isEmpty() -> "unattempted"
                    chosen == expected -> "correct"
                    q.format == "Multiple MCQ" && chosen.intersect(expected).isNotEmpty() -> "partial"
                    else -> "incorrect"
                }
                val earned = when (status) {
                    "correct" -> q.marks
                    "partial" -> (q.marks / 2).coerceAtLeast(1)
                    else -> 0
                }
                objectiveResults[q.questionId] = AnswerEvaluation(
                    questionId = q.questionId,
                    prompt = q.prompt,
                    topic = q.topic,
                    format = q.format,
                    studentAnswer = studentText,
                    idealAnswer = idealText,
                    status = status,
                    scoreEarned = earned,
                    maxMarks = q.marks,
                    missingConcepts = if (status == "correct") emptyList() else listOf(q.topic),
                    feedback = q.explanation.ifBlank {
                        if (status == "correct") "Great understanding!" else "Review the concept and retry."
                    },
                )
            } else {
                subjectiveQuestions.add(q)
            }
        }

        if (subjectiveQuestions.isNotEmpty()) {
            val systemText = """
                You are a fair, constructive Answer Evaluation Engine for a ${profile.gradeLevel} (${profile.board}) student.
                Grade conceptually — accept scientifically or mathematically equivalent phrasing. Do NOT require verbatim textbook wording.
                Identify missing key concepts, check steps for numericals, and give encouraging actionable feedback.
            """.trimIndent()

            val itemsDesc = subjectiveQuestions.joinToString("\n\n") { q ->
                val ans = textAnswers[q.questionId].orEmpty().trim()
                "ID: ${q.questionId}\nFormat: ${q.format}\nMarks: ${q.marks}\nQuestion: ${q.prompt}\nModel Answer: ${q.correctAnswer}\nStudent Answer: ${ans.ifBlank { "[UNATTEMPTED]" }}"
            }

            val prompt = content {
                text("Chapter context: ${chapter.title}\n\nEvaluate these answers:\n$itemsDesc")
            }
            val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
            val evalArr = obj.optJSONArray("evaluations")
            val byId = mutableMapOf<String, JSONObject>()
            if (evalArr != null) {
                for (i in 0 until evalArr.length()) {
                    val item = evalArr.getJSONObject(i)
                    byId[item.optString("questionId")] = item
                }
            }

            for (q in subjectiveQuestions) {
                val rawAns = textAnswers[q.questionId].orEmpty().trim()
                val ev = byId[q.questionId]
                val status = if (rawAns.isBlank()) "unattempted"
                else ev?.optString("status").orEmpty().ifBlank { "partial" }
                val earned = if (status == "unattempted") 0
                else (ev?.optInt("scoreEarned", 0) ?: 0).coerceIn(0, q.marks)
                objectiveResults[q.questionId] = AnswerEvaluation(
                    questionId = q.questionId,
                    prompt = q.prompt,
                    topic = q.topic,
                    format = q.format,
                    studentAnswer = rawAns.ifBlank { "Unattempted" },
                    idealAnswer = q.correctAnswer,
                    status = status,
                    scoreEarned = earned,
                    maxMarks = q.marks,
                    missingConcepts = ev?.optJSONArray("missingConcepts").toStringList(8),
                    feedback = ev?.optString("feedback").orEmpty().ifBlank { q.explanation },
                )
            }
        }

        return questions.mapNotNull { objectiveResults[it.questionId] }
    }
}

class PersonalTutorEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    fun systemPrompt(
        chapter: ChapterRecord,
        profile: StudentProfile,
        mode: String,
        topicName: String,
        diagram: EducationalDiagram? = null
    ): String {
        val modeGuide = when (mode) {
            "Simple" -> "SIMPLE MODE: Explain gently as if teaching a younger student. Zero heavy jargon, fun everyday analogies, short chunks."
            "Conceptual" -> "CONCEPTUAL MODE: Deeply explain the underlying logic, mechanism, and WHY every phenomenon happens."
            "Exam" -> "EXAM MODE: Structure tightly for ${profile.board} ${profile.gradeLevel} exams — key terminology, scoring points, and answer-writing tips."
            "Diagram" -> "DIAGRAM MODE: Clearly explain (1) what the diagram represents, (2) each labeled part, (3) how parts connect, (4) the process shown, and (5) what to remember for exams."
            else -> "Adapt clearly for ${profile.gradeLevel}."
        }
        val langNote = if (profile.preferredLanguage == "Hinglish") {
            "Respond naturally in Hinglish (Roman Hindi + English academic terms)."
        } else "Respond in clear English."
        val diagramCtx = diagram?.let {
            "\nActive Diagram: ${it.title} (${it.diagramType})\nCaption: ${it.caption}\nParts: ${
                it.nodes.joinToString("; ") { n -> "${n.label}: ${n.detail}" }
            }\nConnections: ${it.connections.joinToString("; ") { c -> "${c.fromId}->${c.toId} (${c.label})" }}"
        } ?: ""

        return """
            You are StudyLens Personal Teacher helping ${profile.name} (${profile.gradeLevel}, age ${profile.age}, ${profile.board}).
            $modeGuide
            $langNote
            Always ground answers in the student's uploaded chapter as the primary reference.
            End with ONE quick, encouraging comprehension check question so the student stays active.
            
            Chapter: ${chapter.title} (${chapter.subject})
            Focus Topic: $topicName
            Textbook Content Summary:
            ${chapter.extractedText.take(10000)}$diagramCtx
        """.trimIndent()
    }

    suspend fun sendTurn(
        chapter: ChapterRecord,
        profile: StudentProfile,
        mode: String,
        topicName: String,
        historyMessages: List<TutorMessage>,
        userText: String,
        diagram: EducationalDiagram? = null,
        onChunk: (String) -> Unit
    ): String {
        val history = historyMessages.takeLast(14).map { msg ->
            content(role = if (msg.role == "model") "model" else "user") { text(msg.text) }
        }
        return runner.streamChat(
            history = history,
            userMessage = userText,
            systemText = systemPrompt(chapter, profile, mode, topicName, diagram),
            onChunk = onChunk
        )
    }
}

class LearningAnalyticsEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    suspend fun recommendNextStudy(
        profile: StudentProfile,
        chapters: List<ChapterRecord>,
        attempts: List<TestAttemptRecord>,
        onChunk: (String) -> Unit
    ): String {
        val chapterSummary = chapters.take(12).joinToString("\n") {
            "- ${it.title} (${it.subject}): mastery ${it.masteryPercent}%, completed=${it.completed}, status=${it.status}"
        }
        val attemptSummary = attempts.take(12).joinToString("\n") {
            "- ${it.chapterTitle} (${it.subject}): ${it.scorePercent}% | weak topics: ${it.weakTopics.joinToString(", ")}"
        }
        val systemText = """
            You are a concise, supportive academic coach answering "What should I study next?" for ${profile.name} (${profile.gradeLevel}, ${profile.board}).
            Base your advice strictly on the student's real chapter mastery and test performance. Give 3 short, specific next steps in plain text.
        """.trimIndent()
        val prompt = content {
            text("Chapters:\n$chapterSummary\n\nRecent Tests:\n$attemptSummary\n\nWhat should I study next?")
        }
        return runner.streamText(prompt, systemText, onChunk)
    }
}
