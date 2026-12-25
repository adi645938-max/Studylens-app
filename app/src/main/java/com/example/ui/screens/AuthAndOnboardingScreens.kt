package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademicCatalog
import com.example.data.StudentProfile
import com.example.ui.components.AsyncDrawableImage
import com.example.ui.components.PillBadge
import com.example.ui.components.StudyCard
import com.example.ui.components.StudyTopBar
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentProfileScreen(
    initialProfile: StudentProfile,
    defaultName: String = "",
    isOnboarding: Boolean,
    onSave: (StudentProfile) -> Unit,
    onBack: (() -> Unit)? = null
) {
    var name by remember(initialProfile.name) { mutableStateOf(initialProfile.name.ifBlank { defaultName }) }
    var gradeLevel by remember(initialProfile.gradeLevel) { mutableStateOf(initialProfile.gradeLevel.ifBlank { "Class 9" }) }
    var age by remember(initialProfile.age) { mutableIntStateOf(initialProfile.age.coerceIn(6, 18)) }
    var board by remember(initialProfile.board) { mutableStateOf(initialProfile.board.ifBlank { "CBSE" }) }
    var language by remember(initialProfile.preferredLanguage) { mutableStateOf(initialProfile.preferredLanguage.ifBlank { "English" }) }
    var difficulty by remember(initialProfile.difficultyPreference) { mutableStateOf(initialProfile.difficultyPreference.ifBlank { "Medium" }) }
    val selectedSubjects = remember(initialProfile.subjects) {
        mutableStateListOf<String>().apply {
            addAll(initialProfile.subjects.ifEmpty { listOf("Science", "Mathematics") })
        }
    }
    var saving by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        StudyTopBar(
            title = if (isOnboarding) "Set Up Your Profile" else "Academic Profile",
            subtitle = if (isOnboarding) "Saved privately on this device • No sign-in required" else "Update your class, board & preferences",
            onBack = if (isOnboarding) null else onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isOnboarding) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AsyncDrawableImage(
                        resId = R.drawable.img_welcome_hero,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        aspectRatio = 16f / 7f
                    )
                }
                Text(
                    text = "Add your details once so StudyLens tailors explanations, diagrams, and quizzes to your level.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            StudyCard {
                Text("Student Details", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Your Name") },
                    placeholder = { Text("Enter your name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Age: $age years", style = MaterialTheme.typography.labelLarge)
                    PillBadge(text = AcademicCatalog.bandForGrade(gradeLevel))
                }
                Slider(
                    value = age.toFloat(),
                    onValueChange = { age = it.roundToInt().coerceIn(6, 18) },
                    valueRange = 6f..18f,
                    steps = 11,
                    modifier = Modifier.testTag("profile_age_slider")
                )
            }

            StudyCard {
                Text("Class / Grade", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AcademicCatalog.gradeLevels.forEach { g ->
                        FilterChip(
                            selected = gradeLevel == g,
                            onClick = {
                                gradeLevel = g
                                age = AcademicCatalog.defaultAgeForGrade(g)
                            },
                            label = { Text(g) }
                        )
                    }
                }
            }

            StudyCard {
                Text("Curriculum Board", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AcademicCatalog.boards.forEach { b ->
                        FilterChip(
                            selected = board == b,
                            onClick = { board = b },
                            label = { Text(b) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text("Preferred Language", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AcademicCatalog.languages.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text("Default Question Difficulty", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AcademicCatalog.difficulties.forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d) }
                        )
                    }
                }
            }

            StudyCard {
                Text("Your Subjects", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pick up to 10 subjects you study",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AcademicCatalog.subjects.forEach { sub ->
                        val isSelected = sub in selectedSubjects
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected && selectedSubjects.size > 1) selectedSubjects.remove(sub)
                                else if (!isSelected && selectedSubjects.size < 10) selectedSubjects.add(sub)
                            },
                            label = { Text(sub) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            Button(
                onClick = {
                    saving = true
                    onSave(
                        initialProfile.copy(
                            name = name.trim().ifEmpty { "Student" },
                            age = age,
                            gradeLevel = gradeLevel,
                            academicBand = AcademicCatalog.bandForGrade(gradeLevel),
                            board = board,
                            subjects = selectedSubjects.toList(),
                            preferredLanguage = language,
                            difficultyPreference = difficulty,
                            onboardingDone = true
                        )
                    )
                },
                enabled = !saving && name.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_profile_button")
            ) {
                Text(
                    text = if (isOnboarding) "Save Profile & Start Learning" else "Save Profile Changes",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
