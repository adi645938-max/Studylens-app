package com.example.data

import org.json.JSONArray
import org.json.JSONObject

internal object StudyLensJsonCodec {

    fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx) }
        }.getOrDefault(emptyList())
    }

    fun encodeIntList(list: List<Int>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr
    }

    fun decodeIntList(arr: JSONArray?): List<Int> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optInt(idx) }
    }

    fun encodeIntMap(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun decodeIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = obj.optInt(key)
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun jsonArrayFromStrings(list: List<String>): JSONArray = JSONArray().apply {
        list.forEach { put(it) }
    }

    private fun stringListFromJsonArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx) }
    }

    private fun encodeDefinitions(defs: List<TermDefinition>): JSONArray = JSONArray().apply {
        defs.forEach {
            put(
                JSONObject()
                    .put("term", it.term)
                    .put("meaning", it.meaning)
                    .put("simpleExample", it.simpleExample)
            )
        }
    }

    private fun decodeDefinitions(arr: JSONArray?): List<TermDefinition> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx ->
            val o = arr.optJSONObject(idx) ?: JSONObject()
            TermDefinition(
                term = o.optString("term"),
                meaning = o.optString("meaning"),
                simpleExample = o.optString("simpleExample"),
            )
        }
    }

    fun encodeExplanation(e: ChapterExplanation?): String? {
        if (e == null) return null
        val topicsArr = JSONArray().apply {
            e.topics.forEach { t ->
                put(
                    JSONObject()
                        .put("heading", t.heading)
                        .put("summary", t.summary)
                        .put("whyItHappens", t.whyItHappens)
                        .put("stepByStep", jsonArrayFromStrings(t.stepByStep))
                        .put("examTip", t.examTip)
                )
            }
        }
        return JSONObject()
            .put("introduction", e.introduction)
            .put("learningObjectives", jsonArrayFromStrings(e.learningObjectives))
            .put("topics", topicsArr)
            .put("definitions", encodeDefinitions(e.definitions))
            .put("conceptualBreakdown", jsonArrayFromStrings(e.conceptualBreakdown))
            .put("realLifeExamples", jsonArrayFromStrings(e.realLifeExamples))
            .put("reasoningPoints", jsonArrayFromStrings(e.reasoningPoints))
            .put("importantFacts", jsonArrayFromStrings(e.importantFacts))
            .put("misconceptions", jsonArrayFromStrings(e.misconceptions))
            .put("conclusion", e.conclusion)
            .toString()
    }

    fun decodeExplanation(raw: String?): ChapterExplanation? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val tArr = o.optJSONArray("topics")
            val topics = if (tArr == null) emptyList() else List(tArr.length()) { idx ->
                val t = tArr.optJSONObject(idx) ?: JSONObject()
                TopicExplanation(
                    heading = t.optString("heading"),
                    summary = t.optString("summary"),
                    whyItHappens = t.optString("whyItHappens"),
                    stepByStep = stringListFromJsonArray(t.optJSONArray("stepByStep")),
                    examTip = t.optString("examTip"),
                )
            }
            ChapterExplanation(
                introduction = o.optString("introduction"),
                learningObjectives = stringListFromJsonArray(o.optJSONArray("learningObjectives")),
                topics = topics,
                definitions = decodeDefinitions(o.optJSONArray("definitions")),
                conceptualBreakdown = stringListFromJsonArray(o.optJSONArray("conceptualBreakdown")),
                realLifeExamples = stringListFromJsonArray(o.optJSONArray("realLifeExamples")),
                reasoningPoints = stringListFromJsonArray(o.optJSONArray("reasoningPoints")),
                importantFacts = stringListFromJsonArray(o.optJSONArray("importantFacts")),
                misconceptions = stringListFromJsonArray(o.optJSONArray("misconceptions")),
                conclusion = o.optString("conclusion"),
            )
        }.getOrNull()
    }

    fun encodeKeyIdeas(k: KeyIdeasSection?): String? {
        if (k == null) return null
        val formulasArr = JSONArray().apply {
            k.formulas.forEach { f ->
                put(
                    JSONObject()
                        .put("name", f.name)
                        .put("expression", f.expression)
                        .put("unitsOrNote", f.unitsOrNote)
                )
            }
        }
        val compArr = JSONArray().apply {
            k.confusedConcepts.forEach { c ->
                put(
                    JSONObject()
                        .put("conceptA", c.conceptA)
                        .put("conceptB", c.conceptB)
                        .put("keyDifference", c.keyDifference)
                )
            }
        }
        val qaArr = JSONArray().apply {
            k.qaPoints.forEach { q ->
                put(
                    JSONObject()
                        .put("question", q.question)
                        .put("answerPoints", q.answerPoints)
                )
            }
        }
        return JSONObject()
            .put("essentialConcepts", jsonArrayFromStrings(k.essentialConcepts))
            .put("supportingConcepts", jsonArrayFromStrings(k.supportingConcepts))
            .put("additionalKnowledge", jsonArrayFromStrings(k.additionalKnowledge))
            .put("definitions", encodeDefinitions(k.definitions))
            .put("formulas", formulasArr)
            .put("datesAndFacts", jsonArrayFromStrings(k.datesAndFacts))
            .put("confusedConcepts", compArr)
            .put("qaPoints", qaArr)
            .put("revisionNotes", jsonArrayFromStrings(k.revisionNotes))
            .toString()
    }

    fun decodeKeyIdeas(raw: String?): KeyIdeasSection? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val fArr = o.optJSONArray("formulas")
            val formulas = if (fArr == null) emptyList() else List(fArr.length()) { idx ->
                val f = fArr.optJSONObject(idx) ?: JSONObject()
                FormulaItem(
                    name = f.optString("name"),
                    expression = f.optString("expression"),
                    unitsOrNote = f.optString("unitsOrNote"),
                )
            }
            val cArr = o.optJSONArray("confusedConcepts")
            val comparisons = if (cArr == null) emptyList() else List(cArr.length()) { idx ->
                val c = cArr.optJSONObject(idx) ?: JSONObject()
                ComparisonItem(
                    conceptA = c.optString("conceptA"),
                    conceptB = c.optString("conceptB"),
                    keyDifference = c.optString("keyDifference"),
                )
            }
            val qArr = o.optJSONArray("qaPoints")
            val qaPoints = if (qArr == null) emptyList() else List(qArr.length()) { idx ->
                val q = qArr.optJSONObject(idx) ?: JSONObject()
                QaPoint(
                    question = q.optString("question"),
                    answerPoints = q.optString("answerPoints"),
                )
            }
            KeyIdeasSection(
                essentialConcepts = stringListFromJsonArray(o.optJSONArray("essentialConcepts")),
                supportingConcepts = stringListFromJsonArray(o.optJSONArray("supportingConcepts")),
                additionalKnowledge = stringListFromJsonArray(o.optJSONArray("additionalKnowledge")),
                definitions = decodeDefinitions(o.optJSONArray("definitions")),
                formulas = formulas,
                datesAndFacts = stringListFromJsonArray(o.optJSONArray("datesAndFacts")),
                confusedConcepts = comparisons,
                qaPoints = qaPoints,
                revisionNotes = stringListFromJsonArray(o.optJSONArray("revisionNotes")),
            )
        }.getOrNull()
    }

    fun encodeDiagrams(list: List<EducationalDiagram>): String {
        val arr = JSONArray()
        list.forEach { d ->
            val nodesArr = JSONArray().apply {
                d.nodes.forEach { n ->
                    put(
                        JSONObject()
                            .put("id", n.id)
                            .put("label", n.label)
                            .put("detail", n.detail)
                            .put("xPercent", n.xPercent.toDouble())
                            .put("yPercent", n.yPercent.toDouble())
                            .put("shape", n.shape)
                    )
                }
            }
            val connArr = JSONArray().apply {
                d.connections.forEach { c ->
                    put(
                        JSONObject()
                            .put("fromId", c.fromId)
                            .put("toId", c.toId)
                            .put("label", c.label)
                    )
                }
            }
            arr.put(
                JSONObject()
                    .put("diagramId", d.diagramId)
                    .put("title", d.title)
                    .put("conceptName", d.conceptName)
                    .put("diagramType", d.diagramType)
                    .put("caption", d.caption)
                    .put("examTip", d.examTip)
                    .put("nodes", nodesArr)
                    .put("connections", connArr)
            )
        }
        return arr.toString()
    }

    fun decodeDiagrams(raw: String?): List<EducationalDiagram> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val o = arr.optJSONObject(idx) ?: JSONObject()
                val nArr = o.optJSONArray("nodes")
                val nodes = if (nArr == null) emptyList() else List(nArr.length()) { nIdx ->
                    val n = nArr.optJSONObject(nIdx) ?: JSONObject()
                    DiagramNode(
                        id = n.optString("id"),
                        label = n.optString("label"),
                        detail = n.optString("detail"),
                        xPercent = n.optDouble("xPercent", 0.5).toFloat(),
                        yPercent = n.optDouble("yPercent", 0.5).toFloat(),
                        shape = n.optString("shape", "box"),
                    )
                }
                val cArr = o.optJSONArray("connections")
                val connections = if (cArr == null) emptyList() else List(cArr.length()) { cIdx ->
                    val c = cArr.optJSONObject(cIdx) ?: JSONObject()
                    DiagramConnection(
                        fromId = c.optString("fromId"),
                        toId = c.optString("toId"),
                        label = c.optString("label"),
                    )
                }
                EducationalDiagram(
                    diagramId = o.optString("diagramId"),
                    title = o.optString("title"),
                    conceptName = o.optString("conceptName"),
                    diagramType = o.optString("diagramType", "flow"),
                    caption = o.optString("caption"),
                    examTip = o.optString("examTip"),
                    nodes = nodes,
                    connections = connections,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeBlueprint(b: ChapterBlueprint?): String? {
        if (b == null) return null
        val branchesArr = JSONArray().apply {
            b.branches.forEach { br ->
                put(
                    JSONObject()
                        .put("branchId", br.branchId)
                        .put("title", br.title)
                        .put("summary", br.summary)
                        .put("keyConcepts", jsonArrayFromStrings(br.keyConcepts))
                        .put("definitions", jsonArrayFromStrings(br.definitions))
                        .put("formulas", jsonArrayFromStrings(br.formulas))
                        .put("examples", jsonArrayFromStrings(br.examples))
                        .put("connections", jsonArrayFromStrings(br.connections))
                        .put("examImportant", br.examImportant)
                )
            }
        }
        return JSONObject()
            .put("centralTopic", b.centralTopic)
            .put("overview", b.overview)
            .put("branches", branchesArr)
            .toString()
    }

    fun decodeBlueprint(raw: String?): ChapterBlueprint? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val bArr = o.optJSONArray("branches")
            val branches = if (bArr == null) emptyList() else List(bArr.length()) { idx ->
                val br = bArr.optJSONObject(idx) ?: JSONObject()
                BlueprintBranch(
                    branchId = br.optString("branchId"),
                    title = br.optString("title"),
                    summary = br.optString("summary"),
                    keyConcepts = stringListFromJsonArray(br.optJSONArray("keyConcepts")),
                    definitions = stringListFromJsonArray(br.optJSONArray("definitions")),
                    formulas = stringListFromJsonArray(br.optJSONArray("formulas")),
                    examples = stringListFromJsonArray(br.optJSONArray("examples")),
                    connections = stringListFromJsonArray(br.optJSONArray("connections")),
                    examImportant = br.optBoolean("examImportant", false),
                )
            }
            ChapterBlueprint(
                centralTopic = o.optString("centralTopic"),
                overview = o.optString("overview"),
                branches = branches,
            )
        }.getOrNull()
    }

    fun encodeQuestions(list: List<WorksheetQuestion>): String {
        val arr = JSONArray()
        list.forEach { q ->
            arr.put(
                JSONObject()
                    .put("questionId", q.questionId)
                    .put("format", q.format)
                    .put("topic", q.topic)
                    .put("prompt", q.prompt)
                    .put("options", jsonArrayFromStrings(q.options))
                    .put("correctAnswer", q.correctAnswer)
                    .put("correctIndices", encodeIntList(q.correctIndices))
                    .put("explanation", q.explanation)
                    .put("marks", q.marks)
                    .put("hint", q.hint)
            )
        }
        return arr.toString()
    }

    fun decodeQuestions(raw: String?): List<WorksheetQuestion> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val q = arr.optJSONObject(idx) ?: JSONObject()
                WorksheetQuestion(
                    questionId = q.optString("questionId"),
                    format = q.optString("format", "Single MCQ"),
                    topic = q.optString("topic"),
                    prompt = q.optString("prompt"),
                    options = stringListFromJsonArray(q.optJSONArray("options")),
                    correctAnswer = q.optString("correctAnswer"),
                    correctIndices = decodeIntList(q.optJSONArray("correctIndices")),
                    explanation = q.optString("explanation"),
                    marks = q.optInt("marks", 1),
                    hint = q.optString("hint"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeEvaluations(list: List<AnswerEvaluation>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("questionId", e.questionId)
                    .put("prompt", e.prompt)
                    .put("topic", e.topic)
                    .put("format", e.format)
                    .put("studentAnswer", e.studentAnswer)
                    .put("idealAnswer", e.idealAnswer)
                    .put("status", e.status)
                    .put("scoreEarned", e.scoreEarned)
                    .put("maxMarks", e.maxMarks)
                    .put("missingConcepts", jsonArrayFromStrings(e.missingConcepts))
                    .put("feedback", e.feedback)
            )
        }
        return arr.toString()
    }

    fun decodeEvaluations(raw: String?): List<AnswerEvaluation> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val e = arr.optJSONObject(idx) ?: JSONObject()
                AnswerEvaluation(
                    questionId = e.optString("questionId"),
                    prompt = e.optString("prompt"),
                    topic = e.optString("topic"),
                    format = e.optString("format"),
                    studentAnswer = e.optString("studentAnswer"),
                    idealAnswer = e.optString("idealAnswer"),
                    status = e.optString("status", "incorrect"),
                    scoreEarned = e.optInt("scoreEarned", 0),
                    maxMarks = e.optInt("maxMarks", 1),
                    missingConcepts = stringListFromJsonArray(e.optJSONArray("missingConcepts")),
                    feedback = e.optString("feedback"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeMessages(list: List<TutorMessage>): String {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("role", m.role)
                    .put("text", m.text)
                    .put("timestampMs", m.timestampMs)
            )
        }
        return arr.toString()
    }

    fun decodeMessages(raw: String?): List<TutorMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val m = arr.optJSONObject(idx) ?: JSONObject()
                TutorMessage(
                    role = m.optString("role", "user"),
                    text = m.optString("text"),
                    timestampMs = m.optLong("timestampMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }
}
