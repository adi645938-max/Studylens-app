package com.example.ai

import com.example.data.BlueprintBranch
import com.example.data.ChapterBlueprint
import com.example.data.ChapterExplanation
import com.example.data.ChapterRecord
import com.example.data.ComparisonItem
import com.example.data.DiagramConnection
import com.example.data.DiagramNode
import com.example.data.EducationalDiagram
import com.example.data.FormulaItem
import com.example.data.KeyIdeasSection
import com.example.data.QaPoint
import com.example.data.StudentProfile
import com.example.data.TermDefinition
import com.example.data.TopicExplanation
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import org.json.JSONObject

class ChapterExplanationEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "introduction" to Schema.string(),
            "learningObjectives" to Schema.array(Schema.string()),
            "topics" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "heading" to Schema.string(),
                        "summary" to Schema.string(),
                        "whyItHappens" to Schema.string(),
                        "stepByStep" to Schema.array(Schema.string()),
                        "examTip" to Schema.string(),
                    )
                )
            ),
            "definitions" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(),
                        "meaning" to Schema.string(),
                        "simpleExample" to Schema.string(),
                    )
                )
            ),
            "conceptualBreakdown" to Schema.array(Schema.string()),
            "realLifeExamples" to Schema.array(Schema.string()),
            "reasoningPoints" to Schema.array(Schema.string()),
            "importantFacts" to Schema.array(Schema.string()),
            "misconceptions" to Schema.array(Schema.string()),
            "conclusion" to Schema.string(),
        )
    )

    suspend fun generateExplanation(
        chapter: ChapterRecord,
        profile: StudentProfile,
        language: String
    ): ChapterExplanation {
        val langInstruction = if (language == "Hinglish") {
            "Write in natural, student-friendly Hinglish (Roman Hindi mixed smoothly with English scientific/technical terms, e.g., 'Jab koi object move karta hai...')."
        } else {
            "Write in clear, simple English suited to the student's age."
        }
        val systemText = """
            You are a warm, crystal-clear personal AI teacher explaining a textbook chapter to a ${profile.age}-year-old ${profile.gradeLevel} (${profile.board}, ${profile.academicBand}) student.
            $langInstruction
            Rules:
            - Ground everything strictly in the uploaded textbook content. Do NOT invent unrelated textbook facts.
            - Explain difficult terminology in simple words.
            - Explain WHY things happen, not just WHAT happens.
            - Include step-by-step reasoning or numerical steps wherever applicable.
            - Highlight exam-important ideas without guaranteeing exact exam questions.
            - Avoid repetition.
        """.trimIndent()

        val prompt = content {
            text(
                """
                Chapter Title: ${chapter.title}
                Subject: ${chapter.subject}
                Headings: ${chapter.extractedHeadings.joinToString(", ")}
                Equations: ${chapter.extractedEquations.joinToString(" | ")}
                Tables/Diagrams: ${chapter.extractedTables.joinToString(" | ")}
                
                Textbook Content:
                ${chapter.extractedText.take(16000)}
                
                Generate the complete 10-part chapter explanation.
                """.trimIndent()
            )
        }

        val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
        val topicsArr = obj.optJSONArray("topics")
        val topics = if (topicsArr != null) {
            (0 until topicsArr.length()).map { i ->
                val t = topicsArr.getJSONObject(i)
                TopicExplanation(
                    heading = t.optString("heading"),
                    summary = t.optString("summary"),
                    whyItHappens = t.optString("whyItHappens"),
                    stepByStep = t.optJSONArray("stepByStep").toStringList(10),
                    examTip = t.optString("examTip"),
                )
            }
        } else emptyList()

        val defsArr = obj.optJSONArray("definitions")
        val defs = if (defsArr != null) {
            (0 until defsArr.length()).map { i ->
                val d = defsArr.getJSONObject(i)
                TermDefinition(
                    term = d.optString("term"),
                    meaning = d.optString("meaning"),
                    simpleExample = d.optString("simpleExample"),
                )
            }
        } else emptyList()

        return ChapterExplanation(
            introduction = obj.optString("introduction"),
            learningObjectives = obj.optJSONArray("learningObjectives").toStringList(12),
            topics = topics,
            definitions = defs,
            conceptualBreakdown = obj.optJSONArray("conceptualBreakdown").toStringList(12),
            realLifeExamples = obj.optJSONArray("realLifeExamples").toStringList(10),
            reasoningPoints = obj.optJSONArray("reasoningPoints").toStringList(12),
            importantFacts = obj.optJSONArray("importantFacts").toStringList(12),
            misconceptions = obj.optJSONArray("misconceptions").toStringList(8),
            conclusion = obj.optString("conclusion"),
        )
    }
}

class KeyIdeasEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "essentialConcepts" to Schema.array(Schema.string()),
            "supportingConcepts" to Schema.array(Schema.string()),
            "additionalKnowledge" to Schema.array(Schema.string()),
            "definitions" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(),
                        "meaning" to Schema.string(),
                        "simpleExample" to Schema.string(),
                    )
                )
            ),
            "formulas" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "expression" to Schema.string(),
                        "unitsOrNote" to Schema.string(),
                    )
                )
            ),
            "datesAndFacts" to Schema.array(Schema.string()),
            "confusedConcepts" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "conceptA" to Schema.string(),
                        "conceptB" to Schema.string(),
                        "keyDifference" to Schema.string(),
                    )
                )
            ),
            "qaPoints" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(),
                        "answerPoints" to Schema.string(),
                    )
                )
            ),
            "revisionNotes" to Schema.array(Schema.string()),
        )
    )

    suspend fun generateKeyIdeas(chapter: ChapterRecord, profile: StudentProfile): KeyIdeasSection {
        val systemText = """
            You are creating crisp exam-oriented revision notes for a ${profile.gradeLevel} (${profile.board}) student.
            Clearly separate Essential Concepts, Supporting Concepts, and Additional Knowledge.
            Do NOT claim any question will definitely appear in an examination.
            Stay grounded in the extracted textbook text.
        """.trimIndent()

        val prompt = content {
            text(
                "Chapter: ${chapter.title} (${chapter.subject})\nEquations: ${chapter.extractedEquations}\n" +
                    "Content:\n${chapter.extractedText.take(15000)}"
            )
        }
        val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
        val defs = obj.optJSONArray("definitions")?.let { arr ->
            (0 until arr.length()).map {
                val d = arr.getJSONObject(it)
                TermDefinition(d.optString("term"), d.optString("meaning"), d.optString("simpleExample"))
            }
        } ?: emptyList()
        val formulas = obj.optJSONArray("formulas")?.let { arr ->
            (0 until arr.length()).map {
                val f = arr.getJSONObject(it)
                FormulaItem(f.optString("name"), f.optString("expression"), f.optString("unitsOrNote"))
            }
        } ?: emptyList()
        val confused = obj.optJSONArray("confusedConcepts")?.let { arr ->
            (0 until arr.length()).map {
                val c = arr.getJSONObject(it)
                ComparisonItem(c.optString("conceptA"), c.optString("conceptB"), c.optString("keyDifference"))
            }
        } ?: emptyList()
        val qa = obj.optJSONArray("qaPoints")?.let { arr ->
            (0 until arr.length()).map {
                val q = arr.getJSONObject(it)
                QaPoint(q.optString("question"), q.optString("answerPoints"))
            }
        } ?: emptyList()

        return KeyIdeasSection(
            essentialConcepts = obj.optJSONArray("essentialConcepts").toStringList(12),
            supportingConcepts = obj.optJSONArray("supportingConcepts").toStringList(12),
            additionalKnowledge = obj.optJSONArray("additionalKnowledge").toStringList(8),
            definitions = defs,
            formulas = formulas,
            datesAndFacts = obj.optJSONArray("datesAndFacts").toStringList(12),
            confusedConcepts = confused,
            qaPoints = qa,
            revisionNotes = obj.optJSONArray("revisionNotes").toStringList(14),
        )
    }
}

class DiagramGenerationEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "diagrams" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "diagramId" to Schema.string(),
                        "title" to Schema.string(),
                        "conceptName" to Schema.string(),
                        "diagramType" to Schema.enumeration(
                            listOf("wave", "cycle", "cell", "atom", "circuit", "timeline", "geometry", "flow", "heart", "earth")
                        ),
                        "caption" to Schema.string(description = "Short age-appropriate explanation directly below the diagram"),
                        "examTip" to Schema.string(description = "What to remember/label for exams"),
                        "nodes" to Schema.array(
                            Schema.obj(
                                properties = mapOf(
                                    "id" to Schema.string(),
                                    "label" to Schema.string(description = "Short crisp label (1-3 words)"),
                                    "detail" to Schema.string(description = "One-line meaning when tapped"),
                                    "xPercent" to Schema.double(description = "Horizontal position 0.14 to 0.86"),
                                    "yPercent" to Schema.double(description = "Vertical position 0.16 to 0.84"),
                                    "shape" to Schema.enumeration(listOf("box", "circle", "pill", "triangle")),
                                )
                            )
                        ),
                        "connections" to Schema.array(
                            Schema.obj(
                                properties = mapOf(
                                    "fromId" to Schema.string(),
                                    "toId" to Schema.string(),
                                    "label" to Schema.string(description = "Optional short arrow label"),
                                )
                            )
                        ),
                    )
                )
            )
        )
    )

    suspend fun generateDiagrams(chapter: ChapterRecord, profile: StudentProfile): List<EducationalDiagram> {
        val systemText = """
            You are an Educational Diagram Generation Engine creating ACCURATE, structured vector diagrams for a ${profile.gradeLevel} student.
            Generate 2 to 4 relevant diagrams directly tied to the textbook concepts — NEVER decorative diagrams.
            Place nodes evenly so they do not overlap (xPercent in 0.16..0.84, yPercent in 0.18..0.82).
            Choose the closest diagramType ('wave', 'cycle', 'cell', 'atom', 'circuit', 'timeline', 'geometry', 'flow', 'heart', 'earth').
            Keep node labels crisp (max 24 chars) and include clear scientific connections/arrows.
        """.trimIndent()

        val prompt = content {
            text(
                "Chapter: ${chapter.title} (${chapter.subject})\nHeadings: ${chapter.extractedHeadings}\n" +
                    "Content:\n${chapter.extractedText.take(12000)}"
            )
        }
        val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
        val arr = obj.optJSONArray("diagrams") ?: return emptyList()
        return (0 until minOf(arr.length(), 6)).map { i ->
            val d = arr.getJSONObject(i)
            val nodes = d.optJSONArray("nodes")?.let { na ->
                (0 until minOf(na.length(), 10)).map { j ->
                    val n = na.getJSONObject(j)
                    DiagramNode(
                        id = n.optString("id").ifBlank { "n$j" },
                        label = n.optString("label").take(28),
                        detail = n.optString("detail"),
                        xPercent = n.optDouble("xPercent", 0.5).toFloat().coerceIn(0.14f, 0.86f),
                        yPercent = n.optDouble("yPercent", 0.5).toFloat().coerceIn(0.16f, 0.84f),
                        shape = n.optString("shape").ifBlank { "box" },
                    )
                }
            } ?: emptyList()
            val conns = d.optJSONArray("connections")?.let { ca ->
                (0 until minOf(ca.length(), 12)).map { j ->
                    val c = ca.getJSONObject(j)
                    DiagramConnection(
                        fromId = c.optString("fromId"),
                        toId = c.optString("toId"),
                        label = c.optString("label").take(20),
                    )
                }
            } ?: emptyList()
            EducationalDiagram(
                diagramId = d.optString("diagramId").ifBlank { "diag_$i" },
                title = d.optString("title"),
                conceptName = d.optString("conceptName"),
                diagramType = d.optString("diagramType").ifBlank { "flow" },
                caption = d.optString("caption"),
                examTip = d.optString("examTip"),
                nodes = nodes,
                connections = conns,
            )
        }
    }
}

class ChapterBlueprintEngine(private val runner: AiRunner = FirebaseGeminiRunner) {

    private val schema = Schema.obj(
        properties = mapOf(
            "centralTopic" to Schema.string(),
            "overview" to Schema.string(),
            "branches" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "branchId" to Schema.string(),
                        "title" to Schema.string(),
                        "summary" to Schema.string(),
                        "keyConcepts" to Schema.array(Schema.string()),
                        "definitions" to Schema.array(Schema.string()),
                        "formulas" to Schema.array(Schema.string()),
                        "examples" to Schema.array(Schema.string()),
                        "connections" to Schema.array(Schema.string()),
                        "examImportant" to Schema.boolean(),
                    )
                )
            )
        )
    )

    suspend fun generateBlueprint(chapter: ChapterRecord, profile: StudentProfile): ChapterBlueprint {
        val systemText = """
            Build a visual Chapter Blueprint (concept map / mind map) for a ${profile.gradeLevel} (${profile.board}) student.
            Show the main chapter topic, 4 to 7 clear subtopic branches, definitions, formulas, examples, connections to other topics, and mark examImportant accurately.
        """.trimIndent()
        val prompt = content {
            text(
                "Chapter: ${chapter.title} (${chapter.subject})\nHeadings: ${chapter.extractedHeadings}\n" +
                    "Equations: ${chapter.extractedEquations}\nContent:\n${chapter.extractedText.take(14000)}"
            )
        }
        val obj = JSONObject(runner.generateJson(prompt, schema, systemText, maxTokens = 8192))
        val branches = obj.optJSONArray("branches")?.let { arr ->
            (0 until minOf(arr.length(), 10)).map { i ->
                val b = arr.getJSONObject(i)
                BlueprintBranch(
                    branchId = b.optString("branchId").ifBlank { "b_$i" },
                    title = b.optString("title"),
                    summary = b.optString("summary"),
                    keyConcepts = b.optJSONArray("keyConcepts").toStringList(8),
                    definitions = b.optJSONArray("definitions").toStringList(6),
                    formulas = b.optJSONArray("formulas").toStringList(6),
                    examples = b.optJSONArray("examples").toStringList(6),
                    connections = b.optJSONArray("connections").toStringList(5),
                    examImportant = b.optBoolean("examImportant", false),
                )
            }
        } ?: emptyList()

        return ChapterBlueprint(
            centralTopic = obj.optString("centralTopic").ifBlank { chapter.title },
            overview = obj.optString("overview"),
            branches = branches,
        )
    }
}
