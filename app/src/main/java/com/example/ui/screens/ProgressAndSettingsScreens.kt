package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChapterRecord
import com.example.data.StudentProfile
import com.example.data.TestAttemptRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PillBadge
import com.example.ui.components.StudyCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseAlert

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressDashboardScreen(
    chapters: List<ChapterRecord>,
    attempts: List<TestAttemptRecord>,
    studyNextText: String,
    studyNextLoading: Boolean,
    studyNextError: String?,
    onAskStudyNext: () -> Unit,
    onOpenAttempt: (TestAttemptRecord) -> Unit,
    onOpenScanner: () -> Unit,
) {
    val avgScore = if (attempts.isEmpty()) 0 else attempts.map { it.scorePercent }.average().toInt()
    val subjectScores = attempts.groupBy { it.subject }
        .mapValues { (_, list) -> list.map { it.scorePercent }.average().toInt() }
    val weakConcepts = attempts.flatMap { it.weakTopics }.groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }.map { it.key }.take(8)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Learning Progress", style = MaterialTheme.typography.headlineMedium)

            if (chapters.isEmpty() && attempts.isEmpty()) {
                StudyCard {
                    EmptyStateView(
                        title = "Track your growth here",
                        message = "Upload a chapter and complete an MCQ test to visualize score trends, subject strengths, and weak topics.",
                        illustrationRes = R.drawable.img_empty_chapters,
                        actionLabel = "Scan a Chapter",
                        onAction = onOpenScanner
                    )
                }
                return@Column
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudyCard(modifier = Modifier.weight(1f)) {
                    Text("Average Score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (attempts.isEmpty()) "—" else "$avgScore%", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                }
                StudyCard(modifier = Modifier.weight(1f)) {
                    Text("Completed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${chapters.count { it.completed }}/${chapters.size}", style = MaterialTheme.typography.headlineLarge, color = EmeraldSuccess)
                }
            }

            // Score Trend Chart
            if (attempts.size >= 2) {
                StudyCard {
                    Text("Score Improvement Trend", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    val ordered = attempts.reversed().takeLast(8).map { it.scorePercent }
                    val primary = MaterialTheme.colorScheme.primary
                    val outline = MaterialTheme.colorScheme.outlineVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val pad = 16.dp.toPx()
                        val w = size.width - pad * 2
                        val h = size.height - pad * 2
                        // horizontal guides
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = pad + h * (1f - frac)
                            drawLine(outline, Offset(pad, y), Offset(size.width - pad, y), 1.5f)
                        }
                        val path = Path()
                        ordered.forEachIndexed { idx, score ->
                            val x = pad + (if (ordered.size == 1) w / 2 else w * (idx.toFloat() / (ordered.size - 1)))
                            val y = pad + h * (1f - (score / 100f).coerceIn(0f, 1f))
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, primary, style = Stroke(width = 6f, cap = StrokeCap.Round))
                        ordered.forEachIndexed { idx, score ->
                            val x = pad + (if (ordered.size == 1) w / 2 else w * (idx.toFloat() / (ordered.size - 1)))
                            val y = pad + h * (1f - (score / 100f).coerceIn(0f, 1f))
                            drawCircle(Color.White, radius = 9f, center = Offset(x, y))
                            drawCircle(primary, radius = 6f, center = Offset(x, y))
                        }
                    }
                }
            }

            // Subject performance bars
            if (subjectScores.isNotEmpty()) {
                StudyCard {
                    Text("Subject-Wise Performance", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    subjectScores.forEach { (subject, pct) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(subject, style = MaterialTheme.typography.bodyMedium)
                            Text("$pct%", style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (pct >= 70) EmeraldSuccess else AmberHighlight
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            // Weak concepts
            if (weakConcepts.isNotEmpty()) {
                StudyCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberHighlight, modifier = Modifier.size(20.dp))
                        Text("Concepts to Revise", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weakConcepts.forEach { topic ->
                            PillBadge(text = topic, containerColor = AmberContainer, contentColor = Color(0xFF78350F))
                        }
                    }
                }
            }

            // AI Recommendation
            StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("What should I study next?", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                when {
                    studyNextError != null -> ErrorBanner(studyNextError, onRetry = onAskStudyNext)
                    studyNextText.isNotBlank() -> Text(studyNextText, style = MaterialTheme.typography.bodyMedium)
                    else -> Text("Let StudyLens analyze your weak concepts and suggest the best next step.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onAskStudyNext, enabled = !studyNextLoading) {
                    Text(if (studyNextLoading) "Analyzing..." else "Generate Next Steps")
                }
            }

            // Practice history
            if (attempts.isNotEmpty()) {
                Text("Recent Practice History", style = MaterialTheme.typography.titleMedium)
                attempts.take(10).forEach { attempt ->
                    StudyCard(onClick = { onOpenAttempt(attempt) }) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(attempt.chapterTitle, style = MaterialTheme.typography.titleSmall)
                                Text("${attempt.subject} • ${if (attempt.mode == "worksheet") "Worksheet" else "MCQ Test"} • ${attempt.totalQuestions} Qs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            PillBadge(
                                text = "${attempt.scorePercent}%",
                                containerColor = if (attempt.scorePercent >= 70) MaterialTheme.colorScheme.secondaryContainer else AmberContainer,
                                contentColor = if (attempt.scorePercent >= 70) EmeraldSuccess else AmberHighlight
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SettingsScreen(
    profile: StudentProfile,
    userEmail: String,
    darkModeOverride: Boolean?,
    onDarkModeChange: (Boolean) -> Unit,
    onLanguageChange: (String) -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)

            StudyCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (profile.name.firstOrNull() ?: 'S').uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name.ifBlank { "Student" }, style = MaterialTheme.typography.titleMedium)
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        PillBadge("${profile.gradeLevel} • ${profile.board}")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onEditProfile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_edit_profile_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Academic Profile")
                }
            }

            StudyCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Default Explanation Language", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("English", "Hinglish").forEach { lang ->
                        FilterChip(
                            selected = profile.preferredLanguage == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            }

            StudyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Dark Study Mode", style = MaterialTheme.typography.titleSmall)
                            Text("Easier on eyes at night", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = darkModeOverride == true,
                        onCheckedChange = onDarkModeChange,
                        modifier = Modifier.testTag("dark_mode_switch")
                    )
                }
            }

            StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("StudyLens Student Edition", style = MaterialTheme.typography.titleSmall)
                        Text("Data isolated per student account. Ready for future Teacher App integration.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Button(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = RoseContainer,
                    contentColor = RoseAlert
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
