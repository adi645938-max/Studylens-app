package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val name: String = "",
    val age: Int = 14,
    val gradeLevel: String = "Class 9",
    val academicBand: String = "Secondary",
    val board: String = "CBSE",
    val subjects: List<String> = listOf("Science", "Mathematics"),
    val preferredLanguage: String = "English",
    val difficultyPreference: String = "Medium",
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object AcademicCatalog {
    val gradeLevels = (1..12).map { "Class $it" }
    val boards = listOf("CBSE", "ICSE", "State Board", "General")
    val languages = listOf("English", "Hinglish")
    val difficulties = listOf("Easy", "Medium", "Hard", "Exam level", "Challenge level")
    val subjects = listOf(
        "Science", "Physics", "Chemistry", "Biology",
        "Mathematics", "History", "Geography", "Civics",
        "Economics", "English", "Hindi", "Computer Science"
    )
    val questionFormats = listOf(
        "Single MCQ",
        "Multiple MCQ",
        "Fill in the blanks",
        "Match the following",
        "True or False",
        "Assertion and Reason",
        "Short Answer",
        "Long Answer",
        "Numerical",
        "Diagram-based",
        "Application-based",
        "Case-study"
    )

    fun bandForGrade(gradeLevel: String): String {
        val num = gradeLevel.filter { it.isDigit() }.toIntOrNull() ?: 9
        return when {
            num <= 5 -> "Primary"
            num <= 8 -> "Middle School"
            num <= 10 -> "Secondary"
            else -> "Senior Secondary"
        }
    }

    fun defaultAgeForGrade(gradeLevel: String): Int {
        val num = gradeLevel.filter { it.isDigit() }.toIntOrNull() ?: 9
        return (num + 5).coerceIn(6, 18)
    }
}

@Keep
@IgnoreExtraProperties
data class ChapterExplanation(
    val introduction: String = "",
    val learningObjectives: List<String> = emptyList(),
    val topics: List<TopicExplanation> = emptyList(),
    val definitions: List<TermDefinition> = emptyList(),
    val conceptualBreakdown: List<String> = emptyList(),
    val realLifeExamples: List<String> = emptyList(),
    val reasoningPoints: List<String> = emptyList(),
    val importantFacts: List<String> = emptyList(),
    val misconceptions: List<String> = emptyList(),
    val conclusion: String = "",
)

@Keep
@IgnoreExtraProperties
data class TopicExplanation(
    val heading: String = "",
    val summary: String = "",
    val whyItHappens: String = "",
    val stepByStep: List<String> = emptyList(),
    val examTip: String = "",
)

@Keep
@IgnoreExtraProperties
data class TermDefinition(
    val term: String = "",
    val meaning: String = "",
    val simpleExample: String = "",
)

@Keep
@IgnoreExtraProperties
data class KeyIdeasSection(
    val essentialConcepts: List<String> = emptyList(),
    val supportingConcepts: List<String> = emptyList(),
    val additionalKnowledge: List<String> = emptyList(),
    val definitions: List<TermDefinition> = emptyList(),
    val formulas: List<FormulaItem> = emptyList(),
    val datesAndFacts: List<String> = emptyList(),
    val confusedConcepts: List<ComparisonItem> = emptyList(),
    val qaPoints: List<QaPoint> = emptyList(),
    val revisionNotes: List<String> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class FormulaItem(
    val name: String = "",
    val expression: String = "",
    val unitsOrNote: String = "",
)

@Keep
@IgnoreExtraProperties
data class ComparisonItem(
    val conceptA: String = "",
    val conceptB: String = "",
    val keyDifference: String = "",
)

@Keep
@IgnoreExtraProperties
data class QaPoint(
    val question: String = "",
    val answerPoints: String = "",
)

@Keep
@IgnoreExtraProperties
data class DiagramNode(
    val id: String = "",
    val label: String = "",
    val detail: String = "",
    val xPercent: Float = 0.5f,
    val yPercent: Float = 0.5f,
    val shape: String = "box", // box, circle, pill, triangle
)

@Keep
@IgnoreExtraProperties
data class DiagramConnection(
    val fromId: String = "",
    val toId: String = "",
    val label: String = "",
)

@Keep
@IgnoreExtraProperties
data class EducationalDiagram(
    val diagramId: String = "",
    val title: String = "",
    val conceptName: String = "",
    val diagramType: String = "flow", // wave, cycle, cell, atom, circuit, timeline, geometry, flow, heart, earth
    val caption: String = "",
    val examTip: String = "",
    val nodes: List<DiagramNode> = emptyList(),
    val connections: List<DiagramConnection> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class BlueprintBranch(
    val branchId: String = "",
    val title: String = "",
    val summary: String = "",
    val keyConcepts: List<String> = emptyList(),
    val definitions: List<String> = emptyList(),
    val formulas: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val connections: List<String> = emptyList(),
    val examImportant: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class ChapterBlueprint(
    val centralTopic: String = "",
    val overview: String = "",
    val branches: List<BlueprintBranch> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class ChapterRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val gradeLevel: String = "",
    val board: String = "",
    val language: String = "English",
    val pageCount: Int = 1,
    val status: String = "ready", // ready, needs_pages, error
    val qualityWarning: String = "",
    val missingPageHint: String = "",
    val saved: Boolean = false,
    val completed: Boolean = false,
    val masteryPercent: Int = 0,
    val extractedText: String = "",
    val extractedEquations: List<String> = emptyList(),
    val extractedTables: List<String> = emptyList(),
    val extractedHeadings: List<String> = emptyList(),
    val explanationEn: ChapterExplanation? = null,
    val explanationHi: ChapterExplanation? = null,
    val keyIdeas: KeyIdeasSection? = null,
    val diagrams: List<EducationalDiagram> = emptyList(),
    val blueprint: ChapterBlueprint? = null,
    val understoodConcepts: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorksheetQuestion(
    val questionId: String = "",
    val format: String = "Single MCQ",
    val topic: String = "",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val correctIndices: List<Int> = emptyList(),
    val explanation: String = "",
    val marks: Int = 1,
    val hint: String = "",
)

@Keep
@IgnoreExtraProperties
data class WorksheetRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val chapterTitle: String = "",
    val subject: String = "",
    val difficulty: String = "Medium",
    val questionCount: Int = 5,
    val formats: List<String> = listOf("Single MCQ"),
    val questions: List<WorksheetQuestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnswerEvaluation(
    val questionId: String = "",
    val prompt: String = "",
    val topic: String = "",
    val format: String = "",
    val studentAnswer: String = "",
    val idealAnswer: String = "",
    val status: String = "incorrect", // correct, partial, incorrect, unattempted
    val scoreEarned: Int = 0,
    val maxMarks: Int = 1,
    val missingConcepts: List<String> = emptyList(),
    val feedback: String = "",
)

@Keep
@IgnoreExtraProperties
data class TestAttemptRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val chapterTitle: String = "",
    val subject: String = "",
    val worksheetId: String = "",
    val mode: String = "mcq_test", // mcq_test, worksheet
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unattemptedCount: Int = 0,
    val scorePercent: Int = 0,
    val elapsedSeconds: Int = 0,
    val topicScores: Map<String, Int> = emptyMap(),
    val weakTopics: List<String> = emptyList(),
    val evaluations: List<AnswerEvaluation> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    val role: String = "user", // user, model
    val text: String = "",
    val timestampMs: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class TutorConversationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val chapterTitle: String = "",
    val topicName: String = "",
    val mode: String = "Simple", // Simple, Conceptual, Exam, Diagram
    val messages: List<TutorMessage> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ScannedPage(
    val id: String,
    val uriString: String,
    val label: String,
    val rotationDegrees: Int = 0,
    val cropMarginPercent: Int = 0, // 0, 5, 10, 15
    val qualityLabel: String = "Good", // Good, Check Blur, Low Light, Low Res
    val qualityOk: Boolean = true,
    val isPdfPage: Boolean = false,
)
