package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AnswerEvaluationEngine
import com.example.ai.ChapterBlueprintEngine
import com.example.ai.ChapterExplanationEngine
import com.example.ai.DiagramGenerationEngine
import com.example.ai.DocumentUnderstandingEngine
import com.example.ai.KeyIdeasEngine
import com.example.ai.LearningAnalyticsEngine
import com.example.ai.PersonalTutorEngine
import com.example.ai.QuestionGenerationEngine
import com.example.data.AnswerEvaluation
import com.example.data.ChapterRecord
import com.example.data.EducationalDiagram
import com.example.data.ScanPageProcessor
import com.example.data.ScannedPage
import com.example.data.StudentProfile
import com.example.data.StudyLensRepository
import com.example.data.TestAttemptRecord
import com.example.data.TutorConversationRecord
import com.example.data.TutorMessage
import com.example.data.WorksheetQuestion
import com.example.data.WorksheetRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "StudyLensVM"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

data class ProcessingProgress(
    val active: Boolean = false,
    val stepIndex: Int = 0, // 0..4
    val stepLabel: String = "",
    val detail: String = "",
    val error: String? = null,
    val completedChapterId: String? = null,
)

data class TutorUiState(
    val conversationId: String = "",
    val chapterId: String = "",
    val topicName: String = "",
    val mode: String = "Simple",
    val activeDiagram: EducationalDiagram? = null,
    val messages: List<TutorMessage> = emptyList(),
    val streamingReply: String = "",
    val isSending: Boolean = false,
    val error: String? = null,
)

data class AssessmentUiState(
    val activeWorksheet: WorksheetRecord? = null,
    val isGenerating: Boolean = false,
    val isEvaluating: Boolean = false,
    val error: String? = null,
    val latestAttempt: TestAttemptRecord? = null,
)

class StudyLensViewModel(
    private val repository: StudyLensRepository,
    private val userId: String,
    private val docEngine: DocumentUnderstandingEngine = DocumentUnderstandingEngine(),
    private val explanationEngine: ChapterExplanationEngine = ChapterExplanationEngine(),
    private val keyIdeasEngine: KeyIdeasEngine = KeyIdeasEngine(),
    private val diagramEngine: DiagramGenerationEngine = DiagramGenerationEngine(),
    private val blueprintEngine: ChapterBlueprintEngine = ChapterBlueprintEngine(),
    private val questionEngine: QuestionGenerationEngine = QuestionGenerationEngine(),
    private val evalEngine: AnswerEvaluationEngine = AnswerEvaluationEngine(),
    private val tutorEngine: PersonalTutorEngine = PersonalTutorEngine(),
    private val analyticsEngine: LearningAnalyticsEngine = LearningAnalyticsEngine(),
) : ViewModel() {

    private fun Throwable.unwrapFirestoreErrorOrRethrow(): Throwable {
        val fs = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fs == null && this is CancellationException) throw this
        return fs ?: this
    }

    val profileState: StateFlow<DataState<StudentProfile?>> = repository.observeProfile()
        .map<StudentProfile?, DataState<StudentProfile?>> { DataState.Success(it) }
        .catch { e ->
            val root = e.unwrapFirestoreErrorOrRethrow()
            emit(DataState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    val chaptersState: StateFlow<DataState<List<ChapterRecord>>> = repository.observeChapters()
        .map<List<ChapterRecord>, DataState<List<ChapterRecord>>> { DataState.Success(it) }
        .catch { e ->
            val root = e.unwrapFirestoreErrorOrRethrow()
            emit(DataState.Error(root.message ?: "Failed to load chapters"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    val worksheetsState: StateFlow<DataState<List<WorksheetRecord>>> = repository.observeWorksheets()
        .map<List<WorksheetRecord>, DataState<List<WorksheetRecord>>> { DataState.Success(it) }
        .catch { e ->
            val root = e.unwrapFirestoreErrorOrRethrow()
            emit(DataState.Error(root.message ?: "Failed to load worksheets"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    val attemptsState: StateFlow<DataState<List<TestAttemptRecord>>> = repository.observeTestAttempts()
        .map<List<TestAttemptRecord>, DataState<List<TestAttemptRecord>>> { DataState.Success(it) }
        .catch { e ->
            val root = e.unwrapFirestoreErrorOrRethrow()
            emit(DataState.Error(root.message ?: "Failed to load test history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    val conversationsState: StateFlow<DataState<List<TutorConversationRecord>>> = repository.observeConversations()
        .map<List<TutorConversationRecord>, DataState<List<TutorConversationRecord>>> { DataState.Success(it) }
        .catch { e ->
            val root = e.unwrapFirestoreErrorOrRethrow()
            emit(DataState.Error(root.message ?: "Failed to load conversations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataState.Loading)

    // Scanner state
    private val _scannedPages = MutableStateFlow<List<ScannedPage>>(emptyList())
    val scannedPages: StateFlow<List<ScannedPage>> = _scannedPages.asStateFlow()

    private val _selectedScanSubject = MutableStateFlow("Science")
    val selectedScanSubject: StateFlow<String> = _selectedScanSubject.asStateFlow()

    private val _processing = MutableStateFlow(ProcessingProgress())
    val processing: StateFlow<ProcessingProgress> = _processing.asStateFlow()

    // Translation / Chapter sub-action state
    private val _chapterBusy = MutableStateFlow<String?>(null)
    val chapterBusy: StateFlow<String?> = _chapterBusy.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Assessment state
    private val _assessment = MutableStateFlow(AssessmentUiState())
    val assessment: StateFlow<AssessmentUiState> = _assessment.asStateFlow()

    // Tutor state
    private val _tutor = MutableStateFlow(TutorUiState())
    val tutor: StateFlow<TutorUiState> = _tutor.asStateFlow()

    // Analytics AI recommendation
    private val _studyNextText = MutableStateFlow("")
    val studyNextText: StateFlow<String> = _studyNextText.asStateFlow()

    private val _studyNextLoading = MutableStateFlow(false)
    val studyNextLoading: StateFlow<Boolean> = _studyNextLoading.asStateFlow()

    private val _studyNextError = MutableStateFlow<String?>(null)
    val studyNextError: StateFlow<String?> = _studyNextError.asStateFlow()

    // Dark theme toggle (in-session preference)
    private val _darkMode = MutableStateFlow<Boolean?>(null)
    val darkMode: StateFlow<Boolean?> = _darkMode.asStateFlow()

    fun setDarkMode(enabled: Boolean?) {
        _darkMode.value = enabled
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun postToast(msg: String) {
        _toastMessage.value = msg
    }

    fun currentProfile(): StudentProfile =
        (profileState.value as? DataState.Success)?.data ?: StudentProfile(userId = userId)

    fun saveProfile(profile: StudentProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveProfile(profile.copy(userId = userId, onboardingDone = true))
            result.onSuccess {
                _selectedScanSubject.value = profile.subjects.firstOrNull() ?: "Science"
                _toastMessage.value = "Academic profile saved!"
                onSuccess()
            }.onFailure { e ->
                _toastMessage.value = "Could not save profile: ${e.message}"
            }
        }
    }

    // --- Scanner Actions ---
    fun setScanSubject(subject: String) {
        _selectedScanSubject.value = subject
    }

    fun addImageUris(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            val existingCount = _scannedPages.value.size
            val added = uris.mapIndexedNotNull { idx, uri ->
                ScanPageProcessor.importImageUri(context, uri, existingCount + idx + 1)
            }
            if (added.isNotEmpty()) {
                _scannedPages.update { (it + added).take(12) }
            } else {
                _toastMessage.value = "Could not import selected image(s)."
            }
        }
    }

    fun addCameraFile(context: Context, file: File) {
        viewModelScope.launch {
            val page = ScanPageProcessor.importLocalFile(context, file, _scannedPages.value.size + 1)
            if (page != null) {
                _scannedPages.update { (it + page).take(12) }
            } else {
                _toastMessage.value = "Captured image was empty or unreadable."
            }
        }
    }

    fun replacePageWithUri(context: Context, pageId: String, uri: Uri) {
        viewModelScope.launch {
            val idx = _scannedPages.value.indexOfFirst { it.id == pageId }
            if (idx < 0) return@launch
            val replacement = ScanPageProcessor.importImageUri(context, uri, idx + 1)
            if (replacement != null) {
                _scannedPages.update { list ->
                    list.map { if (it.id == pageId) replacement.copy(id = pageId) else it }
                }
            }
        }
    }

    fun addPdfUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _toastMessage.value = "Rendering PDF pages..."
            val pages = ScanPageProcessor.importPdfUri(context, uri, _scannedPages.value.size + 1)
            if (pages.isNotEmpty()) {
                _scannedPages.update { (it + pages).take(12) }
                _toastMessage.value = "Added ${pages.size} page(s) from PDF."
            } else {
                _toastMessage.value = "Could not read PDF pages. Try uploading a clearer PDF or image."
            }
        }
    }

    fun rotatePage(pageId: String) {
        _scannedPages.update { list ->
            list.map {
                if (it.id == pageId) it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) else it
            }
        }
    }

    fun cycleCropPage(pageId: String) {
        val steps = listOf(0, 5, 10, 15)
        _scannedPages.update { list ->
            list.map {
                if (it.id == pageId) {
                    val next = steps[(steps.indexOf(it.cropMarginPercent) + 1) % steps.size]
                    it.copy(cropMarginPercent = next)
                } else it
            }
        }
    }

    fun movePage(pageId: String, delta: Int) {
        _scannedPages.update { list ->
            val mutable = list.toMutableList()
            val idx = mutable.indexOfFirst { it.id == pageId }
            val target = idx + delta
            if (idx in mutable.indices && target in mutable.indices) {
                val item = mutable.removeAt(idx)
                mutable.add(target, item)
            }
            mutable
        }
    }

    fun removePage(pageId: String) {
        _scannedPages.update { list -> list.filterNot { it.id == pageId } }
    }

    fun clearProcessing() {
        _processing.value = ProcessingProgress()
    }

    // --- Full Textbook-to-Learning-Package AI Pipeline ---
    fun processScannedPages(context: Context, onChapterReady: (String) -> Unit) {
        val pages = _scannedPages.value
        if (pages.isEmpty()) {
            _toastMessage.value = "Please capture or upload at least one textbook page."
            return
        }
        val profile = currentProfile()
        val subject = _selectedScanSubject.value

        viewModelScope.launch {
            _processing.value = ProcessingProgress(
                active = true,
                stepIndex = 0,
                stepLabel = "Reading textbook pages...",
                detail = "Optimizing ${pages.size} page image(s) for vision OCR"
            )
            try {
                val bitmaps = pages.mapNotNull { ScanPageProcessor.loadTransformedBitmap(context, it) }
                if (bitmaps.isEmpty()) {
                    _processing.value = ProcessingProgress(
                        active = false,
                        error = "Could not load the selected page images. Please try again."
                    )
                    return@launch
                }

                // Step 1: OCR & Document Understanding
                _processing.value = ProcessingProgress(
                    active = true,
                    stepIndex = 1,
                    stepLabel = "Understanding textbook content",
                    detail = "Extracting headings, equations, definitions & diagrams"
                )
                val extracted = docEngine.extractFromPages(bitmaps, subject, profile)
                bitmaps.forEach { it.recycle() }

                val draftChapter = ChapterRecord(
                    userId = userId,
                    title = extracted.title,
                    subject = subject.ifBlank { extracted.detectedSubject },
                    gradeLevel = profile.gradeLevel,
                    board = profile.board,
                    language = profile.preferredLanguage,
                    pageCount = pages.size,
                    status = extracted.status,
                    qualityWarning = extracted.qualityWarning,
                    missingPageHint = extracted.missingPageHint,
                    extractedText = extracted.extractedText,
                    extractedEquations = extracted.equations,
                    extractedTables = extracted.tables,
                    extractedHeadings = extracted.headings,
                )

                // Step 2: 10-Part Chapter Explanation
                _processing.value = ProcessingProgress(
                    active = true,
                    stepIndex = 2,
                    stepLabel = "Writing your personal explanation",
                    detail = "Tailoring vocabulary & examples for ${profile.gradeLevel}"
                )
                val explanation = explanationEngine.generateExplanation(
                    draftChapter, profile, profile.preferredLanguage
                )

                // Step 3: Key Ideas & Revision Notes
                _processing.value = ProcessingProgress(
                    active = true,
                    stepIndex = 3,
                    stepLabel = "Distilling key ideas & notes",
                    detail = "Sorting essential concepts, formulas & comparisons"
                )
                val keyIdeas = keyIdeasEngine.generateKeyIdeas(draftChapter, profile)

                // Step 4: Visual Diagrams & Blueprint
                _processing.value = ProcessingProgress(
                    active = true,
                    stepIndex = 4,
                    stepLabel = "Creating diagrams & chapter blueprint",
                    detail = "Mapping concept relationships and visual labels"
                )
                val diagrams = try {
                    diagramEngine.generateDiagrams(draftChapter, profile)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Diagram generation warning", e)
                    emptyList()
                }
                val blueprint = try {
                    blueprintEngine.generateBlueprint(draftChapter, profile)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Blueprint generation warning", e)
                    null
                }

                val finalChapter = draftChapter.copy(
                    explanationEn = if (profile.preferredLanguage == "English") explanation else null,
                    explanationHi = if (profile.preferredLanguage == "Hinglish") explanation else null,
                    keyIdeas = keyIdeas,
                    diagrams = diagrams,
                    blueprint = blueprint,
                    masteryPercent = 15,
                )

                val saved = repository.createChapter(finalChapter)
                saved.onSuccess { chapterId ->
                    _scannedPages.value = emptyList()
                    _processing.value = ProcessingProgress(
                        active = false,
                        stepIndex = 4,
                        completedChapterId = chapterId
                    )
                    onChapterReady(chapterId)
                }.onFailure { e ->
                    _processing.value = ProcessingProgress(
                        active = false,
                        error = "Processed chapter, but saving failed: ${e.message}"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Processing timed out", e)
                _processing.value = ProcessingProgress(
                    active = false,
                    error = "AI processing timed out. Try uploading fewer pages or retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Processing failed", e)
                _processing.value = ProcessingProgress(
                    active = false,
                    error = e.localizedMessage ?: "Failed to analyze textbook pages. Please retry."
                )
            }
        }
    }

    // --- Chapter Enhancements ---
    fun ensureLanguageExplanation(chapter: ChapterRecord, language: String) {
        val already = if (language == "Hinglish") chapter.explanationHi else chapter.explanationEn
        if (already != null) {
            if (chapter.language != language) {
                viewModelScope.launch {
                    repository.updateChapterFields(chapter.id, mapOf("language" to language))
                }
            }
            return
        }
        viewModelScope.launch {
            _chapterBusy.value = "Translating explanation to $language..."
            try {
                val exp = explanationEngine.generateExplanation(chapter, currentProfile(), language)
                val key = if (language == "Hinglish") "explanationHi" else "explanationEn"
                repository.updateChapterFields(
                    chapter.id,
                    mapOf(key to repository.explanationToMap(exp), "language" to language)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastMessage.value = "Language switch failed: ${e.localizedMessage}"
            } finally {
                _chapterBusy.value = null
            }
        }
    }

    fun regenerateDiagrams(chapter: ChapterRecord) {
        viewModelScope.launch {
            _chapterBusy.value = "Generating visual diagrams..."
            try {
                val diagrams = diagramEngine.generateDiagrams(chapter, currentProfile())
                repository.updateChapterFields(
                    chapter.id,
                    mapOf("diagrams" to diagrams.map(repository::diagramToMap))
                )
                _toastMessage.value = "Generated ${diagrams.size} visual diagram(s)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastMessage.value = "Could not generate diagrams: ${e.localizedMessage}"
            } finally {
                _chapterBusy.value = null
            }
        }
    }

    fun regenerateBlueprint(chapter: ChapterRecord) {
        viewModelScope.launch {
            _chapterBusy.value = "Mapping chapter blueprint..."
            try {
                val bp = blueprintEngine.generateBlueprint(chapter, currentProfile())
                repository.updateChapterFields(
                    chapter.id,
                    mapOf("blueprint" to repository.blueprintToMap(bp))
                )
                _toastMessage.value = "Blueprint updated!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastMessage.value = "Could not build blueprint: ${e.localizedMessage}"
            } finally {
                _chapterBusy.value = null
            }
        }
    }

    fun toggleConceptUnderstood(chapter: ChapterRecord, conceptName: String) {
        val current = chapter.understoodConcepts.toMutableSet()
        if (!current.add(conceptName)) current.remove(conceptName)
        val total = (chapter.blueprint?.branches?.size ?: chapter.extractedHeadings.size).coerceAtLeast(1)
        val conceptScore = ((current.size.toFloat() / total.toFloat()) * 60f).toInt().coerceIn(0, 60)
        val newMastery = maxOf(chapter.masteryPercent, 15 + conceptScore).coerceIn(0, 100)
        viewModelScope.launch {
            repository.updateChapterFields(
                chapter.id,
                mapOf(
                    "understoodConcepts" to current.toList().take(120),
                    "masteryPercent" to newMastery,
                    "completed" to (newMastery >= 85)
                )
            )
        }
    }

    fun toggleSaved(chapter: ChapterRecord) {
        viewModelScope.launch {
            repository.toggleChapterSaved(chapter.id, !chapter.saved)
                .onSuccess {
                    _toastMessage.value = if (!chapter.saved) "Chapter saved to Library" else "Removed from Saved"
                }
        }
    }

    fun deleteChapter(chapterId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChapter(chapterId)
                .onSuccess {
                    _toastMessage.value = "Chapter deleted"
                    onDeleted()
                }
                .onFailure { _toastMessage.value = "Failed to delete chapter" }
        }
    }

    // --- Worksheets & MCQ Tests ---
    fun generateWorksheet(
        chapter: ChapterRecord,
        formats: List<String>,
        difficulty: String,
        questionCount: Int,
        onReady: (WorksheetRecord) -> Unit
    ) {
        val existingPrompts = (worksheetsState.value as? DataState.Success)?.data
            ?.filter { it.chapterId == chapter.id }
            ?.flatMap { ws -> ws.questions.map { it.prompt } }
            .orEmpty()

        viewModelScope.launch {
            _assessment.update { it.copy(isGenerating = true, error = null) }
            try {
                val questions = questionEngine.generateWorksheet(
                    chapter = chapter,
                    profile = currentProfile(),
                    formats = formats.ifEmpty { listOf("Single MCQ") },
                    difficulty = difficulty,
                    questionCount = questionCount.coerceIn(1, 25),
                    previousPrompts = existingPrompts
                )
                if (questions.isEmpty()) {
                    _assessment.update { it.copy(isGenerating = false, error = "AI did not return questions. Please retry.") }
                    return@launch
                }
                val ws = WorksheetRecord(
                    userId = userId,
                    chapterId = chapter.id,
                    chapterTitle = chapter.title,
                    subject = chapter.subject,
                    difficulty = difficulty,
                    questionCount = questions.size,
                    formats = formats.ifEmpty { listOf("Single MCQ") },
                    questions = questions,
                )
                val savedId = repository.saveWorksheet(ws).getOrDefault("")
                val finalWs = ws.copy(id = savedId)
                _assessment.update { it.copy(isGenerating = false, activeWorksheet = finalWs) }
                onReady(finalWs)
            } catch (e: TimeoutCancellationException) {
                _assessment.update { it.copy(isGenerating = false, error = "Question generation timed out. Try fewer questions.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Worksheet generation failed", e)
                _assessment.update { it.copy(isGenerating = false, error = e.localizedMessage ?: "Failed to generate worksheet.") }
            }
        }
    }

    fun selectWorksheet(ws: WorksheetRecord) {
        _assessment.update { it.copy(activeWorksheet = ws, error = null) }
    }

    fun submitAndEvaluate(
        chapter: ChapterRecord,
        worksheet: WorksheetRecord,
        mode: String,
        textAnswers: Map<String, String>,
        selectedIndices: Map<String, Set<Int>>,
        elapsedSeconds: Int,
        onEvaluated: (TestAttemptRecord) -> Unit
    ) {
        viewModelScope.launch {
            _assessment.update { it.copy(isEvaluating = true, error = null) }
            try {
                val evaluations = evalEngine.evaluateWorksheet(
                    chapter = chapter,
                    profile = currentProfile(),
                    questions = worksheet.questions,
                    textAnswers = textAnswers,
                    selectedIndices = selectedIndices
                )
                val correct = evaluations.count { it.status == "correct" }
                val incorrect = evaluations.count { it.status == "incorrect" || it.status == "partial" }
                val unattempted = evaluations.count { it.status == "unattempted" }
                val totalMarks = evaluations.sumOf { it.maxMarks }.coerceAtLeast(1)
                val earnedMarks = evaluations.sumOf { it.scoreEarned }
                val scorePct = ((earnedMarks.toFloat() / totalMarks.toFloat()) * 100f).toInt().coerceIn(0, 100)

                val topicScores = evaluations.groupBy { it.topic.ifBlank { chapter.title } }
                    .mapValues { (_, list) ->
                        val maxM = list.sumOf { it.maxMarks }.coerceAtLeast(1)
                        ((list.sumOf { it.scoreEarned }.toFloat() / maxM) * 100f).toInt().coerceIn(0, 100)
                    }
                val weakTopics = topicScores.filter { it.value < 65 }.keys.toList()

                val attempt = TestAttemptRecord(
                    userId = userId,
                    chapterId = chapter.id,
                    chapterTitle = chapter.title,
                    subject = chapter.subject,
                    worksheetId = worksheet.id,
                    mode = mode,
                    totalQuestions = worksheet.questions.size,
                    correctCount = correct,
                    incorrectCount = incorrect,
                    unattemptedCount = unattempted,
                    scorePercent = scorePct,
                    elapsedSeconds = elapsedSeconds,
                    topicScores = topicScores,
                    weakTopics = weakTopics,
                    evaluations = evaluations,
                )
                val savedId = repository.saveTestAttempt(attempt).getOrDefault("")
                val savedAttempt = attempt.copy(id = savedId)
                // Update chapter mastery smoothly
                val updatedMastery = ((chapter.masteryPercent * 0.4f) + (scorePct * 0.6f)).toInt().coerceIn(0, 100)
                repository.updateChapterFields(
                    chapter.id,
                    mapOf("masteryPercent" to updatedMastery, "completed" to (updatedMastery >= 80))
                )
                _assessment.update { it.copy(isEvaluating = false, latestAttempt = savedAttempt) }
                onEvaluated(savedAttempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Evaluation failed", e)
                _assessment.update { it.copy(isEvaluating = false, error = e.localizedMessage ?: "Evaluation failed. Please retry.") }
            }
        }
    }

    fun showAttemptResult(attempt: TestAttemptRecord) {
        _assessment.update { it.copy(latestAttempt = attempt) }
    }

    // --- Understanding Mode (Personal AI Teacher) & Explain Diagram ---
    fun startTutorSession(
        chapter: ChapterRecord,
        topicName: String,
        mode: String,
        diagram: EducationalDiagram? = null
    ) {
        val initialPrompt = if (mode == "Diagram" && diagram != null) {
            "Explain this diagram step-by-step: ${diagram.title}. Cover what it represents, every label, how the parts connect, the process shown, and what to remember for exams."
        } else {
            "Please teach me '$topicName' from the beginning in $mode Mode."
        }
        _tutor.value = TutorUiState(
            chapterId = chapter.id,
            topicName = topicName,
            mode = mode,
            activeDiagram = diagram,
            messages = emptyList(),
        )
        sendTutorMessage(chapter, initialPrompt)
    }

    fun switchTutorMode(chapter: ChapterRecord, newMode: String) {
        val cur = _tutor.value
        _tutor.update { it.copy(mode = newMode, error = null) }
        sendTutorMessage(
            chapter,
            "Explain '${cur.topicName}' again using $newMode Mode with a fresh approach."
        )
    }

    fun sendTutorMessage(chapter: ChapterRecord, text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _tutor.value.isSending) return
        val cur = _tutor.value
        val userMsg = TutorMessage(role = "user", text = clean, timestampMs = System.currentTimeMillis())
        val updatedHistory = cur.messages + userMsg
        _tutor.update {
            it.copy(
                messages = updatedHistory,
                streamingReply = "",
                isSending = true,
                error = null
            )
        }

        viewModelScope.launch {
            try {
                val reply = tutorEngine.sendTurn(
                    chapter = chapter,
                    profile = currentProfile(),
                    mode = cur.mode,
                    topicName = cur.topicName.ifBlank { chapter.title },
                    historyMessages = cur.messages,
                    userText = clean,
                    diagram = cur.activeDiagram,
                    onChunk = { partial ->
                        _tutor.update { it.copy(streamingReply = partial) }
                    }
                )
                val modelMsg = TutorMessage(role = "model", text = reply, timestampMs = System.currentTimeMillis())
                val finalMessages = updatedHistory + modelMsg
                val conv = TutorConversationRecord(
                    id = cur.conversationId,
                    userId = userId,
                    chapterId = chapter.id,
                    chapterTitle = chapter.title,
                    topicName = cur.topicName.ifBlank { chapter.title },
                    mode = cur.mode,
                    messages = finalMessages,
                )
                val savedId = repository.saveConversation(conv).getOrDefault(cur.conversationId)
                _tutor.update {
                    it.copy(
                        conversationId = savedId,
                        messages = finalMessages,
                        streamingReply = "",
                        isSending = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _tutor.update { it.copy(isSending = false, streamingReply = "", error = "Tutor timed out. Please ask again.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor failed", e)
                _tutor.update { it.copy(isSending = false, streamingReply = "", error = e.localizedMessage ?: "Tutor failed to respond.") }
            }
        }
    }

    // --- AI Progress Recommendation ---
    fun generateStudyNextAdvice() {
        val chapters = (chaptersState.value as? DataState.Success)?.data.orEmpty()
        val attempts = (attemptsState.value as? DataState.Success)?.data.orEmpty()
        if (chapters.isEmpty()) {
            _studyNextText.value = "Upload your first textbook chapter photo to unlock personalized study recommendations!"
            return
        }
        viewModelScope.launch {
            _studyNextLoading.value = true
            _studyNextError.value = null
            _studyNextText.value = ""
            try {
                val text = analyticsEngine.recommendNextStudy(
                    profile = currentProfile(),
                    chapters = chapters,
                    attempts = attempts,
                    onChunk = { partial -> _studyNextText.value = partial }
                )
                _studyNextText.value = text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studyNextError.value = e.localizedMessage ?: "Could not generate recommendation."
            } finally {
                _studyNextLoading.value = false
            }
        }
    }
}
