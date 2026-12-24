package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChapterExplanation
import com.example.data.ChapterRecord
import com.example.data.EducationalDiagram
import com.example.data.KeyIdeasSection
import com.example.ui.components.EducationalDiagramCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LoadingPulseCard
import com.example.ui.components.PillBadge
import com.example.ui.components.StudyCard
import com.example.ui.components.StudyTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoConcept
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.MonoFontFamily

@Composable
fun ChapterDetailScreen(
    chapter: ChapterRecord,
    busyMessage: String?,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onDelete: () -> Unit,
    onLanguageSelect: (String) -> Unit,
    onRegenerateDiagrams: () -> Unit,
    onRegenerateBlueprint: () -> Unit,
    onToggleConceptUnderstood: (String) -> Unit,
    onOpenPractice: () -> Unit,
    onHelpMeUnderstand: (topicName: String) -> Unit,
    onExplainDiagram: (EducationalDiagram) -> Unit,
    onAddMissingPages: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeLanguage by remember(chapter.language) { mutableStateOf(chapter.language) }
    val tabs = listOf("Overview", "Explanation", "Diagrams", "Blueprint", "Key Ideas")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            StudyTopBar(
                title = chapter.title,
                subtitle = "${chapter.subject} • ${chapter.gradeLevel} • ${chapter.board}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onToggleSave, modifier = Modifier.testTag("chapter_save_button")) {
                        Icon(
                            imageVector = if (chapter.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (chapter.saved) "Unsave chapter" else "Save chapter",
                            tint = if (chapter.saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("chapter_delete_button")) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete chapter",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, fontWeight = if (selectedTab == idx) FontWeight.SemiBold else FontWeight.Normal) },
                        modifier = Modifier.testTag("chapter_tab_${label.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (busyMessage != null) {
                    LoadingPulseCard(busyMessage)
                }

                // Missing / unreadable page alert
                if (chapter.status == "needs_pages" || chapter.qualityWarning.isNotBlank() || chapter.missingPageHint.isNotBlank()) {
                    StudyCard(
                        containerColor = AmberContainer.copy(alpha = 0.7f),
                        borderColor = AmberHighlight.copy(alpha = 0.35f)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberHighlight)
                            Text("Page Readability Note", style = MaterialTheme.typography.titleSmall, color = Color(0xFF78350F))
                        }
                        if (chapter.qualityWarning.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(chapter.qualityWarning, style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                        }
                        if (chapter.missingPageHint.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(chapter.missingPageHint, style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onAddMissingPages) {
                            Text("Upload Missing / Clearer Pages")
                        }
                    }
                }

                when (selectedTab) {
                    0 -> ChapterOverviewTab(
                        chapter = chapter,
                        onOpenTab = { selectedTab = it },
                        onOpenPractice = onOpenPractice,
                        onHelpMeUnderstand = { onHelpMeUnderstand(chapter.title) }
                    )
                    1 -> {
                        val explanation = if (activeLanguage == "Hinglish") chapter.explanationHi ?: chapter.explanationEn
                        else chapter.explanationEn ?: chapter.explanationHi
                        ExplanationTab(
                            chapter = chapter,
                            explanation = explanation,
                            activeLanguage = activeLanguage,
                            onSwitchLanguage = { lang ->
                                activeLanguage = lang
                                onLanguageSelect(lang)
                            },
                            onExplainDiagram = onExplainDiagram,
                            onHelpWithTopic = onHelpMeUnderstand
                        )
                    }
                    2 -> DiagramsTab(
                        diagrams = chapter.diagrams,
                        onRegenerate = onRegenerateDiagrams,
                        onExplainDiagram = onExplainDiagram
                    )
                    3 -> BlueprintTab(
                        chapter = chapter,
                        onRegenerate = onRegenerateBlueprint,
                        onToggleUnderstood = onToggleConceptUnderstood,
                        onOpenExplanation = onHelpMeUnderstand,
                        onShareBlueprint = {
                            val bp = chapter.blueprint ?: return@BlueprintTab
                            val shareText = buildString {
                                appendLine("StudyLens Chapter Blueprint: ${bp.centralTopic}")
                                appendLine(bp.overview)
                                appendLine()
                                bp.branches.forEach { b ->
                                    appendLine("• ${b.title}" + if (b.examImportant) " [Exam Important]" else "")
                                    if (b.summary.isNotBlank()) appendLine("  ${b.summary}")
                                    if (b.formulas.isNotEmpty()) appendLine("  Formulas: ${b.formulas.joinToString(", ")}")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Blueprint: ${chapter.title}")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share or Print Blueprint"))
                        }
                    )
                    4 -> KeyIdeasTab(keyIdeas = chapter.keyIdeas)
                }

                Spacer(modifier = Modifier.height(86.dp))
            }
        }

        // Dedicated "HELP ME UNDERSTAND" floating CTA
        FloatingActionButton(
            onClick = { onHelpMeUnderstand(chapter.title) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("help_me_understand_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.help_me_understand), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ChapterOverviewTab(
    chapter: ChapterRecord,
    onOpenTab: (Int) -> Unit,
    onOpenPractice: () -> Unit,
    onHelpMeUnderstand: () -> Unit
) {
    StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Chapter Mastery", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${chapter.masteryPercent}%", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            }
            PillBadge(
                text = if (chapter.completed) "Completed" else "${chapter.pageCount} page(s)",
                containerColor = if (chapter.completed) EmeraldContainer else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (chapter.completed) EmeraldSuccess else MaterialTheme.colorScheme.onPrimaryContainer,
                icon = if (chapter.completed) Icons.Rounded.CheckCircle else null
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = chapter.explanationEn?.introduction ?: chapter.explanationHi?.introduction ?: chapter.extractedText.take(260),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onOpenPractice,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("chapter_practice_button")
        ) {
            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Practice & Test")
        }
        OutlinedButton(
            onClick = onHelpMeUnderstand,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ask Tutor")
        }
    }

    val quickCards = listOf(
        Triple("Explanation", "10-part guided lesson (${chapter.language})", 1),
        Triple("Visual Diagrams", "${chapter.diagrams.size} labeled diagram(s) ready", 2),
        Triple("Chapter Blueprint", "${chapter.blueprint?.branches?.size ?: 0} concept map branches", 3),
        Triple("Key Ideas & Notes", "Definitions, formulas & comparisons", 4),
    )
    quickCards.forEach { (title, sub, tabIdx) ->
        StudyCard(onClick = { onOpenTab(tabIdx) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (chapter.extractedEquations.isNotEmpty()) {
        StudyCard {
            Text("Extracted Equations & Formulas", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            chapter.extractedEquations.forEach { eq ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Text(
                        text = eq,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplanationTab(
    chapter: ChapterRecord,
    explanation: ChapterExplanation?,
    activeLanguage: String,
    onSwitchLanguage: (String) -> Unit,
    onExplainDiagram: (EducationalDiagram) -> Unit,
    onHelpWithTopic: (String) -> Unit
) {
    // English / Hinglish switcher
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Language:", style = MaterialTheme.typography.labelLarge)
        listOf("English", "Hinglish").forEach { lang ->
            FilterChip(
                selected = activeLanguage == lang,
                onClick = { onSwitchLanguage(lang) },
                label = { Text(lang) },
                modifier = Modifier.testTag("lang_chip_${lang.lowercase()}")
            )
        }
    }

    if (explanation == null) {
        EmptyStateView(
            title = "No explanation yet",
            message = "Tap a language chip above to generate the 10-part explanation."
        )
        return
    }

    // 1. Introduction
    StudyCard {
        Text("1. Chapter Introduction", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(explanation.introduction, style = MaterialTheme.typography.bodyLarge)
    }

    // 2. What will you learn?
    if (explanation.learningObjectives.isNotEmpty()) {
        StudyCard {
            Text("2. What Will You Learn?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            explanation.learningObjectives.forEach { obj ->
                Text("• $obj", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }

    // 3. Topic-by-topic + embedded diagrams right below matching concepts
    if (explanation.topics.isNotEmpty()) {
        Text("3. Topic-by-Topic Explanation", style = MaterialTheme.typography.titleMedium)
        explanation.topics.forEachIndexed { idx, topic ->
            StudyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(topic.heading, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onHelpWithTopic(topic.heading) }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Explain ${topic.heading}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Text(topic.summary, style = MaterialTheme.typography.bodyLarge)
                if (topic.whyItHappens.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("WHY it happens", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(topic.whyItHappens, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (topic.stepByStep.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    topic.stepByStep.forEachIndexed { sIdx, step ->
                        Text("${sIdx + 1}. $step", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                if (topic.examTip.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    PillBadge(
                        text = "Exam tip: ${topic.examTip}",
                        containerColor = AmberContainer,
                        contentColor = Color(0xFF78350F),
                        icon = Icons.Rounded.Lightbulb
                    )
                }
            }
            // Place a matched educational diagram directly below the related topic
            val matched = chapter.diagrams.getOrNull(idx)
            if (matched != null) {
                EducationalDiagramCard(diagram = matched, onExplainDiagram = onExplainDiagram)
            }
        }
    }

    // 4. Definitions
    if (explanation.definitions.isNotEmpty()) {
        StudyCard {
            Text("4. Important Definitions", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            explanation.definitions.forEach { d ->
                Column(modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(d.term, style = MaterialTheme.typography.labelLarge)
                    Text(d.meaning, style = MaterialTheme.typography.bodyMedium)
                    if (d.simpleExample.isNotBlank()) {
                        Text("Example: ${d.simpleExample}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }

    // 5..9 sections
    BulletSectionCard("5. Conceptual Breakdown", explanation.conceptualBreakdown)
    BulletSectionCard("6. Real-Life Examples", explanation.realLifeExamples)
    BulletSectionCard("7. Scientific / Mathematical Reasoning", explanation.reasoningPoints)
    BulletSectionCard("8. Important Facts", explanation.importantFacts)
    BulletSectionCard("9. Common Misconceptions", explanation.misconceptions, containerColor = AmberContainer.copy(alpha = 0.35f))

    // 10. Conclusion
    if (explanation.conclusion.isNotBlank()) {
        StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Text("10. Chapter Conclusion", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(explanation.conclusion, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun BulletSectionCard(
    title: String,
    items: List<String>,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    if (items.isEmpty()) return
    StudyCard(containerColor = containerColor) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        items.forEach { item ->
            Text("• $item", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable
private fun DiagramsTab(
    diagrams: List<EducationalDiagram>,
    onRegenerate: () -> Unit,
    onExplainDiagram: (EducationalDiagram) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Educational Diagrams", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onRegenerate, modifier = Modifier.testTag("regenerate_diagrams_button")) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh")
        }
    }
    if (diagrams.isEmpty()) {
        EmptyStateView(
            title = "No diagrams generated yet",
            message = "Generate labeled scientific or conceptual vector diagrams tied directly to this chapter.",
            actionLabel = "Generate Diagrams",
            onAction = onRegenerate
        )
    } else {
        diagrams.forEach { diag ->
            EducationalDiagramCard(diagram = diag, onExplainDiagram = onExplainDiagram)
        }
    }
}

@Composable
private fun BlueprintTab(
    chapter: ChapterRecord,
    onRegenerate: () -> Unit,
    onToggleUnderstood: (String) -> Unit,
    onOpenExplanation: (String) -> Unit,
    onShareBlueprint: () -> Unit
) {
    val bp = chapter.blueprint
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Chapter Blueprint", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (bp != null) {
                IconButton(onClick = onShareBlueprint, modifier = Modifier.testTag("share_blueprint_button")) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share or print blueprint")
                }
            }
            OutlinedButton(onClick = onRegenerate) {
                Text("Rebuild")
            }
        }
    }

    if (bp == null || bp.branches.isEmpty()) {
        EmptyStateView(
            title = "No blueprint yet",
            message = "Build an expandable mind-map showing every topic, formula, and connection at a glance.",
            actionLabel = "Generate Blueprint",
            onAction = onRegenerate
        )
        return
    }

    // Central topic hub node
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("CENTRAL CONCEPT", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(4.dp))
            Text(bp.centralTopic, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            if (bp.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(bp.overview, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
        }
    }

    val expanded = remember { mutableStateListOf<String>().apply { bp.branches.firstOrNull()?.branchId?.let(::add) } }

    bp.branches.forEachIndexed { idx, branch ->
        val isOpen = branch.branchId in expanded
        val understood = branch.title in chapter.understoodConcepts
        StudyCard(
            borderColor = if (understood) EmeraldSuccess.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isOpen) expanded.remove(branch.branchId) else expanded.add(branch.branchId)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${idx + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(branch.title, style = MaterialTheme.typography.titleSmall)
                    if (branch.examImportant) {
                        PillBadge(
                            text = "Exam Important",
                            containerColor = AmberContainer,
                            contentColor = AmberHighlight,
                            icon = Icons.Rounded.Star
                        )
                    }
                }
                IconButton(onClick = { onToggleUnderstood(branch.title) }) {
                    Icon(
                        imageVector = if (understood) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (understood) "Mark not understood" else "Mark understood",
                        tint = if (understood) EmeraldSuccess else MaterialTheme.colorScheme.outline
                    )
                }
                Icon(
                    imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
            }
            AnimatedVisibility(visible = isOpen) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(branch.summary, style = MaterialTheme.typography.bodyMedium)
                    if (branch.keyConcepts.isNotEmpty()) {
                        Text("Concepts: ${branch.keyConcepts.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (branch.formulas.isNotEmpty()) {
                        branch.formulas.forEach { f ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Text(f, fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                    if (branch.examples.isNotEmpty()) {
                        Text("Examples: ${branch.examples.joinToString("; ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (branch.connections.isNotEmpty()) {
                        Text("Connects to: ${branch.connections.joinToString(" ↔ ")}", style = MaterialTheme.typography.bodySmall, color = IndigoConcept)
                    }
                    OutlinedButton(onClick = { onOpenExplanation(branch.title) }, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explain '${branch.title}'")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyIdeasTab(keyIdeas: KeyIdeasSection?) {
    if (keyIdeas == null) {
        EmptyStateView(title = "No revision notes yet", message = "Key ideas will appear here after chapter analysis.")
        return
    }
    if (keyIdeas.essentialConcepts.isNotEmpty()) {
        StudyCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)) {
            PillBadge("Essential Concepts", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.essentialConcepts.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
    if (keyIdeas.supportingConcepts.isNotEmpty()) {
        StudyCard {
            PillBadge("Supporting Concepts", IndigoContainer, IndigoConcept)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.supportingConcepts.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
    if (keyIdeas.additionalKnowledge.isNotEmpty()) {
        StudyCard {
            PillBadge("Additional Knowledge", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.additionalKnowledge.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
    if (keyIdeas.formulas.isNotEmpty()) {
        StudyCard {
            Text("Important Formulas", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.formulas.forEach { f ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(f.name, style = MaterialTheme.typography.labelLarge)
                        Text(f.expression, fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        if (f.unitsOrNote.isNotBlank()) Text(f.unitsOrNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (keyIdeas.confusedConcepts.isNotEmpty()) {
        StudyCard {
            Text("Frequently Confused & Differences", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.confusedConcepts.forEach { c ->
                Surface(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${c.conceptA}  vs  ${c.conceptB}", style = MaterialTheme.typography.labelLarge, color = IndigoConcept)
                        Text(c.keyDifference, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (keyIdeas.datesAndFacts.isNotEmpty()) {
        BulletSectionCard("Dates, Names & Key Facts", keyIdeas.datesAndFacts)
    }
    if (keyIdeas.qaPoints.isNotEmpty()) {
        StudyCard {
            Text("Quick Q&A Revision Points", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            keyIdeas.qaPoints.forEach { qa ->
                Text("Q: ${qa.question}", style = MaterialTheme.typography.labelLarge)
                Text("A: ${qa.answerPoints}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
    BulletSectionCard("Exam-Oriented Revision Notes", keyIdeas.revisionNotes, containerColor = EmeraldContainer.copy(alpha = 0.28f))
}
