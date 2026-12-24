package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AcademicCatalog
import com.example.data.ChapterRecord
import com.example.data.TestAttemptRecord
import com.example.data.WorksheetRecord
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PillBadge
import com.example.ui.components.StudyCard
import com.example.ui.components.StudyTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseContainer
import com.example.viewmodel.AssessmentUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorksheetGeneratorScreen(
    chapter: ChapterRecord,
    defaultDifficulty: String,
    assessment: AssessmentUiState,
    onGenerate: (formats: List<String>, difficulty: String, count: Int, launchAsMcqTest: Boolean) -> Unit,
    onBack: () -> Unit
) {
    var difficulty by remember { mutableStateOf(defaultDifficulty.ifBlank { "Medium" }) }
    var count by remember { mutableIntStateOf(5) }
    var customCountText by remember { mutableStateOf("") }
    val selectedFormats = remember { mutableStateListOf("Single MCQ") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StudyTopBar(
            title = "Practice Generator",
            subtitle = chapter.title,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (assessment.isGenerating) {
                LoadingPulseCard("Generating fresh questions from '${chapter.title}'...")
            }
            if (assessment.error != null) {
                ErrorBanner(assessment.error)
            }

            StudyCard {
                Text("Question Formats", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AcademicCatalog.questionFormats.forEach { fmt ->
                        val active = fmt in selectedFormats
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active && selectedFormats.size > 1) selectedFormats.remove(fmt)
                                else if (!active) selectedFormats.add(fmt)
                            },
                            label = { Text(fmt) }
                        )
                    }
                }
            }

            StudyCard {
                Text("Difficulty Level", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AcademicCatalog.difficulties.forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                    }
                }
            }

            StudyCard {
                Text("Number of Questions", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 20).forEach { n ->
                        FilterChip(
                            selected = customCountText.isBlank() && count == n,
                            onClick = { count = n; customCountText = "" },
                            label = { Text("$n Qs") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = customCountText,
                    onValueChange = { raw -> customCountText = raw.filter { it.isDigit() }.take(2) },
                    label = { Text("Or custom count (1–25)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val finalCount = (customCountText.toIntOrNull() ?: count).coerceIn(1, 25)
            Button(
                onClick = { onGenerate(listOf("Single MCQ"), difficulty, finalCount, true) },
                enabled = !assessment.isGenerating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_mcq_test_button")
            ) {
                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start Interactive MCQ Test ($finalCount Qs)")
            }

            OutlinedButton(
                onClick = { onGenerate(selectedFormats.toList(), difficulty, finalCount, false) },
                enabled = !assessment.isGenerating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_worksheet_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate Mixed Worksheet ($finalCount Qs)")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun InteractiveMcqTestScreen(
    worksheet: WorksheetRecord,
    isEvaluating: Boolean,
    onSubmit: (selectedIndices: Map<String, Set<Int>>, elapsedSeconds: Int) -> Unit,
    onBack: () -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var useTimer by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateMapOf<String, Set<Int>>() }
    val reviewFlags = remember { mutableStateListOf<String>() }

    LaunchedEffect(useTimer) {
        while (useTimer) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val questions = worksheet.questions
    val q = questions.getOrNull(currentIndex) ?: return
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StudyTopBar(
            title = "Question ${currentIndex + 1} of ${questions.size}",
            subtitle = worksheet.chapterTitle,
            onBack = onBack,
            actions = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(String.format("%02d:%02d", mins, secs), style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(checked = useTimer, onCheckedChange = { useTimer = it })
                }
            }
        )

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Question number strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                questions.take(12).forEachIndexed { idx, item ->
                    val answered = !selected[item.questionId].isNullOrEmpty()
                    val flagged = item.questionId in reviewFlags
                    val bg = when {
                        idx == currentIndex -> MaterialTheme.colorScheme.primary
                        flagged -> AmberContainer
                        answered -> EmeraldContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = when {
                        idx == currentIndex -> Color.White
                        flagged -> AmberHighlight
                        answered -> EmeraldSuccess
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable { currentIndex = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${idx + 1}", style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isEvaluating) {
                LoadingPulseCard("Evaluating your answers...")
            }

            StudyCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    PillBadge(text = q.topic.ifBlank { worksheet.subject })
                    FilterChip(
                        selected = q.questionId in reviewFlags,
                        onClick = {
                            if (q.questionId in reviewFlags) reviewFlags.remove(q.questionId)
                            else reviewFlags.add(q.questionId)
                        },
                        label = { Text("Review") },
                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(q.prompt, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(14.dp))

                val chosen = selected[q.questionId].orEmpty()
                q.options.forEachIndexed { optIdx, optionText ->
                    val isSelected = optIdx in chosen
                    Surface(
                        onClick = {
                            selected[q.questionId] = if (q.format == "Multiple MCQ") {
                                if (isSelected) chosen - optIdx else chosen + optIdx
                            } else setOf(optIdx)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("mcq_option_$optIdx")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ('A' + optIdx).toString(),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Text(optionText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex-- },
                    enabled = currentIndex > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Previous")
                }
                if (currentIndex < questions.lastIndex) {
                    Button(
                        onClick = { currentIndex++ },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("mcq_next_button")
                    ) {
                        Text("Next")
                    }
                } else {
                    Button(
                        onClick = { onSubmit(selected.toMap(), elapsedSeconds) },
                        enabled = !isEvaluating,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("mcq_submit_button")
                    ) {
                        Text("Submit Test")
                    }
                }
            }
        }
    }
}

@Composable
fun WorksheetSolveScreen(
    worksheet: WorksheetRecord,
    isEvaluating: Boolean,
    error: String?,
    onEvaluate: (textAnswers: Map<String, String>, selectedIndices: Map<String, Set<Int>>) -> Unit,
    onBack: () -> Unit
) {
    val textAnswers = remember { mutableStateMapOf<String, String>() }
    val selectedIndices = remember { mutableStateMapOf<String, Set<Int>>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StudyTopBar(title = "Practice Worksheet", subtitle = "${worksheet.difficulty} • ${worksheet.questions.size} Qs", onBack = onBack)
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isEvaluating) LoadingPulseCard("AI Teacher is grading your worksheet conceptually...")
            if (error != null) ErrorBanner(error)

            worksheet.questions.forEachIndexed { idx, q ->
                StudyCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PillBadge(text = "Q${idx + 1} • ${q.format}")
                        Text("${q.marks} mark${if (q.marks > 1) "s" else ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(q.prompt, style = MaterialTheme.typography.titleSmall)
                    if (q.options.isNotEmpty() && q.format in listOf("Single MCQ", "Multiple MCQ", "True or False", "Assertion and Reason")) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val chosen = selectedIndices[q.questionId].orEmpty()
                        q.options.forEachIndexed { optIdx, opt ->
                            FilterChip(
                                selected = optIdx in chosen,
                                onClick = {
                                    selectedIndices[q.questionId] = if (q.format == "Multiple MCQ") {
                                        if (optIdx in chosen) chosen - optIdx else chosen + optIdx
                                    } else setOf(optIdx)
                                },
                                label = { Text(opt) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = textAnswers[q.questionId].orEmpty(),
                            onValueChange = { textAnswers[q.questionId] = it },
                            label = { Text("Write your answer / steps") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Button(
                onClick = { onEvaluate(textAnswers.toMap(), selectedIndices.toMap()) },
                enabled = !isEvaluating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("evaluate_worksheet_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Submit for AI Evaluation")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun TestResultsScreen(
    attempt: TestAttemptRecord,
    onRetest: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StudyTopBar(title = "Test Results", subtitle = attempt.chapterTitle, onBack = onDone)
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text("Overall Score", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${attempt.scorePercent}%",
                    style = MaterialTheme.typography.displaySmall,
                    color = when {
                        attempt.scorePercent >= 75 -> EmeraldSuccess
                        attempt.scorePercent >= 45 -> AmberHighlight
                        else -> RoseAlert
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatMini("Correct", "${attempt.correctCount}", EmeraldContainer, EmeraldSuccess, Modifier.weight(1f))
                    StatMini("Incorrect", "${attempt.incorrectCount}", RoseContainer, RoseAlert, Modifier.weight(1f))
                    StatMini("Skipped", "${attempt.unattemptedCount}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                }
            }

            if (attempt.topicScores.isNotEmpty()) {
                StudyCard {
                    Text("Topic-Wise Performance", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    attempt.topicScores.forEach { (topic, pct) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(topic, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("$pct%", style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (pct >= 65) EmeraldSuccess else AmberHighlight
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            Text("Answer Review & Feedback", style = MaterialTheme.typography.titleMedium)
            attempt.evaluations.forEachIndexed { idx, ev ->
                val (bg, fg) = when (ev.status) {
                    "correct" -> EmeraldContainer to EmeraldSuccess
                    "partial" -> AmberContainer to AmberHighlight
                    else -> RoseContainer to RoseAlert
                }
                StudyCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PillBadge("Q${idx + 1} • ${ev.status.replaceFirstChar { it.uppercase() }}", bg, fg)
                        Text("${ev.scoreEarned}/${ev.maxMarks}", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(ev.prompt, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Your answer: ${ev.studentAnswer}", style = MaterialTheme.typography.bodySmall)
                    Text("Ideal answer: ${ev.idealAnswer}", style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess, fontWeight = FontWeight.Medium)
                    if (ev.missingConcepts.isNotEmpty()) {
                        Text("Missing: ${ev.missingConcepts.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = AmberHighlight)
                    }
                    if (ev.feedback.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(ev.feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("Back to Chapter")
                }
                Button(
                    onClick = onRetest,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("retest_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retest Fresh Qs")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = bg) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}
