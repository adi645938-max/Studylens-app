package com.example.ai

import android.graphics.Bitmap
import com.example.data.StudentProfile
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import org.json.JSONArray
import org.json.JSONObject

data class ExtractedDocumentResult(
    val title: String,
    val detectedSubject: String,
    val extractedText: String,
    val equations: List<String>,
    val tables: List<String>,
    val headings: List<String>,
    val status: String, // ready, needs_pages
    val qualityWarning: String,
    val missingPageHint: String,
)

class DocumentUnderstandingEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Detected chapter or topic title from the textbook pages"),
            "detectedSubject" to Schema.string(description = "Academic subject visible on the page"),
            "extractedText" to Schema.string(description = "Faithful structured OCR text preserving textbook meaning"),
            "equations" to Schema.array(Schema.string(), description = "Mathematical equations or scientific formulas found"),
            "tables" to Schema.array(Schema.string(), description = "Concise summaries of any tables or labelled diagrams found"),
            "headings" to Schema.array(Schema.string(), description = "Headings and subheadings in reading order"),
            "status" to Schema.enumeration(listOf("ready", "needs_pages")),
            "qualityWarning" to Schema.string(description = "Empty if clear; warning if blurry, cropped, or unreadable"),
            "missingPageHint" to Schema.string(description = "Empty if complete; ask student for missing/cut-off pages if needed"),
        )
    )

    suspend fun extractFromPages(
        bitmaps: List<Bitmap>,
        selectedSubject: String,
        profile: StudentProfile
    ): ExtractedDocumentResult {
        val systemText = """
            You are a precise textbook OCR and Document Understanding Engine for students.
            Rules:
            - Extract ONLY content visible in the provided textbook page photographs.
            - NEVER invent textbook-specific facts not present in the images.
            - Preserve definitions, mathematical equations, scientific symbols, tables, and diagram labels faithfully.
            - If text is blurry, cut off, or starts/ends mid-sentence indicating a missing page, set status to 'needs_pages' and clearly explain in qualityWarning / missingPageHint.
            - Keep extractedText clear and well-structured (max ~12000 characters).
        """.trimIndent()

        val prompt = content {
            text(
                "Analyze these ${bitmaps.size} textbook page(s) for a ${profile.gradeLevel} (${profile.board}) student studying $selectedSubject. " +
                    "Extract all visible headings, text, formulas, tables, and diagram descriptions accurately."
            )
            bitmaps.forEachIndexed { idx, bmp ->
                text("Page ${idx + 1}:")
                image(bmp)
            }
        }

        val jsonStr = runner.generateJson(prompt, schema, systemText, maxTokens = 8192)
        val obj = JSONObject(jsonStr)
        return ExtractedDocumentResult(
            title = obj.optString("title").ifBlank { "$selectedSubject Chapter" }.take(160),
            detectedSubject = obj.optString("detectedSubject").ifBlank { selectedSubject }.take(60),
            extractedText = obj.optString("extractedText").take(58000),
            equations = obj.optJSONArray("equations").toStringList(80),
            tables = obj.optJSONArray("tables").toStringList(30),
            headings = obj.optJSONArray("headings").toStringList(60),
            status = if (obj.optString("status") == "needs_pages") "needs_pages" else "ready",
            qualityWarning = obj.optString("qualityWarning").take(1200),
            missingPageHint = obj.optString("missingPageHint").take(1200),
        )
    }
}

internal fun JSONArray?.toStringList(limit: Int = 50): List<String> {
    if (this == null) return emptyList()
    return (0 until minOf(length(), limit)).mapNotNull { i ->
        optString(i).takeIf { it.isNotBlank() }
    }
}

internal fun JSONArray?.toIntList(limit: Int = 10): List<Int> {
    if (this == null) return emptyList()
    return (0 until minOf(length(), limit)).map { i -> optInt(i, -1) }.filter { it >= 0 }
}
