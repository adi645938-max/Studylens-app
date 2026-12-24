package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChapterRecord
import com.example.data.StudentProfile
import com.example.data.TestAttemptRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudyCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueDark

@Composable
fun DashboardHomeScreen(
    profile: StudentProfile,
    chapters: List<ChapterRecord>,
    attempts: List<TestAttemptRecord>,
    studyNextText: String,
    studyNextLoading: Boolean,
    studyNextError: String?,
    onAskStudyNext: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenChapter: (ChapterRecord) -> Unit,
    onOpenProgress: () -> Unit,
    onToggleSave: (ChapterRecord) -> Unit,
) {
    val completedCount = chapters.count { it.completed }
    val avgScore = if (attempts.isEmpty()) 0 else attempts.map { it.scorePercent }.average().toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Greeting header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hi, ${profile.name.ifBlank { "Learner" }}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PillBadge("${profile.gradeLevel} • ${profile.board}")
                        PillBadge(
                            profile.preferredLanguage,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Hero Scan CTA Banner
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(colors = listOf(StudyBlue, StudyBlueDark))
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillBadge(
                            text = "24/7 PERSONAL TEACHER",
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White,
                            icon = Icons.Rounded.AutoAwesome
                        )
                        Text(
                            text = "Turn textbook pages into clarity",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Upload book photos or a PDF for simple explanations, diagrams, blueprints & tests.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onOpenScanner,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = StudyBlueDark
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_scan_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Textbook Page", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // KPI row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Chapters", "${chapters.size}", Icons.Rounded.MenuBook, Modifier.weight(1f))
                MetricTile("Completed", "$completedCount", Icons.Rounded.CheckCircle, Modifier.weight(1f))
                MetricTile("Avg Score", if (attempts.isEmpty()) "—" else "$avgScore%", Icons.Rounded.TrendingUp, Modifier.weight(1f), onClick = onOpenProgress)
                MetricTile("Tests", "${attempts.size}", Icons.Rounded.Quiz, Modifier.weight(1f), onClick = onOpenProgress)
            }

            // AI "What should I study next?" coach card
            StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.what_study_next), style = MaterialTheme.typography.titleSmall)
                    }
                    if (studyNextLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                when {
                    studyNextError != null -> ErrorBanner(studyNextError, onRetry = onAskStudyNext)
                    studyNextText.isNotBlank() -> Text(studyNextText, style = MaterialTheme.typography.bodyMedium)
                    else -> Text(
                        "Get a personalized study plan based on your uploaded chapters and quiz performance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onAskStudyNext,
                    enabled = !studyNextLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("study_next_button")
                ) {
                    Text(if (studyNextText.isBlank()) "Ask AI Coach" else "Refresh Advice")
                }
            }

            // Recent Chapters
            SectionHeader(
                title = "Your Chapters",
                subtitle = if (chapters.isEmpty()) "Scan your first page to begin" else "${chapters.size} processed learning package(s)"
            )

            if (chapters.isEmpty()) {
                StudyCard {
                    EmptyStateView(
                        title = "No chapters yet",
                        message = "Take a photo of any textbook page and StudyLens will build your personal lesson, diagrams, blueprint, and quiz.",
                        illustrationRes = R.drawable.img_empty_chapters,
                        actionLabel = "Scan First Chapter",
                        onAction = onOpenScanner,
                        actionTag = "empty_scan_cta"
                    )
                }
            } else {
                chapters.take(6).forEach { chapter ->
                    ChapterSummaryCard(
                        chapter = chapter,
                        onOpen = { onOpenChapter(chapter) },
                        onToggleSave = { onToggleSave(chapter) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun ChapterSummaryCard(
    chapter: ChapterRecord,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit
) {
    StudyCard(onClick = onOpen, modifier = Modifier.testTag("chapter_card_${chapter.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (chapter.completed) EmeraldContainer else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (chapter.completed) Icons.Rounded.CheckCircle else Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = if (chapter.completed) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${chapter.subject} • ${chapter.pageCount} page(s) • ${chapter.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { (chapter.masteryPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text("${chapter.masteryPercent}%", style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (chapter.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (chapter.saved) "Unsave chapter" else "Save chapter",
                    tint = if (chapter.saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SavedChaptersScreen(
    chapters: List<ChapterRecord>,
    onOpenChapter: (ChapterRecord) -> Unit,
    onToggleSave: (ChapterRecord) -> Unit,
    onOpenScanner: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }

    val filtered = remember(chapters, query, filter) {
        chapters.filter { ch ->
            val matchFilter = when (filter) {
                "Saved" -> ch.saved
                "Completed" -> ch.completed
                else -> true
            }
            val matchQuery = query.isBlank() ||
                ch.title.contains(query, ignoreCase = true) ||
                ch.subject.contains(query, ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Chapters Library", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search chapter or subject...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Saved", "Completed").forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
                }
            }
            if (filtered.isEmpty()) {
                StudyCard {
                    EmptyStateView(
                        title = if (chapters.isEmpty()) "Library is empty" else "No matching chapters",
                        message = if (chapters.isEmpty()) "Scan a textbook page to save your first chapter here." else "Try clearing your search or switching filters.",
                        illustrationRes = R.drawable.img_empty_chapters,
                        actionLabel = if (chapters.isEmpty()) "Scan Textbook" else null,
                        onAction = if (chapters.isEmpty()) onOpenScanner else null
                    )
                }
            } else {
                filtered.forEach { ch ->
                    ChapterSummaryCard(ch, onOpen = { onOpenChapter(ch) }, onToggleSave = { onToggleSave(ch) })
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
