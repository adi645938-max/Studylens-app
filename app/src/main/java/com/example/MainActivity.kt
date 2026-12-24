package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.performSignOut
import com.example.data.StudentProfile
import com.example.data.StudyLensRepository
import com.example.ui.components.ErrorBanner
import com.example.ui.screens.AiProcessingScreen
import com.example.ui.screens.BookScannerScreen
import com.example.ui.screens.ChapterDetailScreen
import com.example.ui.screens.DashboardHomeScreen
import com.example.ui.screens.InteractiveMcqTestScreen
import com.example.ui.screens.ProgressDashboardScreen
import com.example.ui.screens.SavedChaptersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.screens.TestResultsScreen
import com.example.ui.screens.UnderstandingModeScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.screens.WorksheetGeneratorScreen
import com.example.ui.screens.WorksheetSolveScreen
import com.example.ui.theme.StudyLensTheme
import com.example.viewmodel.DataState
import com.example.viewmodel.StudyLensViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class OverlayScreen {
    NONE,
    PROCESSING,
    CHAPTER_DETAIL,
    WORKSHEET_GEN,
    MCQ_TEST,
    WORKSHEET_SOLVE,
    TEST_RESULTS,
    TUTOR,
    EDIT_PROFILE,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before Compose UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            if (currentUser == null) {
                StudyLensTheme {
                    WelcomeAuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                }
            } else {
                val uid = currentUser!!.uid
                key(uid) {
                    val context = LocalContext.current
                    val vm: StudyLensViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                StudyLensViewModel(
                                    repository = StudyLensRepository(context),
                                    userId = uid
                                )
                            }
                        }
                    )
                    val darkOverride by vm.darkMode.collectAsStateWithLifecycle()
                    val useDark = darkOverride ?: isSystemInDarkTheme()
                    StudyLensTheme(darkTheme = useDark) {
                        StudyLensAuthenticatedApp(
                            vm = vm,
                            userEmail = currentUser?.email.orEmpty(),
                            userDisplayName = currentUser?.displayName.orEmpty(),
                            onSignedOut = { currentUser = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyLensAuthenticatedApp(
    vm: StudyLensViewModel,
    userEmail: String,
    userDisplayName: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val chaptersState by vm.chaptersState.collectAsStateWithLifecycle()
    val attemptsState by vm.attemptsState.collectAsStateWithLifecycle()
    val scannedPages by vm.scannedPages.collectAsStateWithLifecycle()
    val selectedScanSubject by vm.selectedScanSubject.collectAsStateWithLifecycle()
    val processing by vm.processing.collectAsStateWithLifecycle()
    val chapterBusy by vm.chapterBusy.collectAsStateWithLifecycle()
    val assessment by vm.assessment.collectAsStateWithLifecycle()
    val tutor by vm.tutor.collectAsStateWithLifecycle()
    val studyNextText by vm.studyNextText.collectAsStateWithLifecycle()
    val studyNextLoading by vm.studyNextLoading.collectAsStateWithLifecycle()
    val studyNextError by vm.studyNextError.collectAsStateWithLifecycle()
    val darkOverride by vm.darkMode.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toast) {
        if (!toast.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toast!!)
            vm.consumeToast()
        }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0=Home,1=Scan,2=Chapters,3=Progress,4=Settings
    var overlay by remember { mutableStateOf(OverlayScreen.NONE) }
    var activeChapterId by remember { mutableStateOf<String?>(null) }
    var previousOverlay by remember { mutableStateOf(OverlayScreen.NONE) }

    val chapters = (chaptersState as? DataState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? DataState.Success)?.data.orEmpty()
    val activeChapter = chapters.firstOrNull { it.id == activeChapterId }

    // Wait for profile loading, show onboarding if needed
    when (val ps = profileState) {
        DataState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        is DataState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                ErrorBanner(ps.message)
            }
            return
        }
        is DataState.Success -> {
            val existingProfile = ps.data
            if (existingProfile == null || !existingProfile.onboardingDone) {
                StudentProfileScreen(
                    initialProfile = existingProfile ?: StudentProfile(name = userDisplayName),
                    defaultName = userDisplayName,
                    isOnboarding = true,
                    onSave = { updated -> vm.saveProfile(updated) }
                )
                return
            }

            // Secondary screen back navigation
            if (overlay != OverlayScreen.NONE) {
                BackHandler {
                    overlay = when (overlay) {
                        OverlayScreen.TUTOR -> OverlayScreen.CHAPTER_DETAIL
                        OverlayScreen.WORKSHEET_GEN -> OverlayScreen.CHAPTER_DETAIL
                        OverlayScreen.MCQ_TEST, OverlayScreen.WORKSHEET_SOLVE -> OverlayScreen.WORKSHEET_GEN
                        OverlayScreen.TEST_RESULTS -> if (previousOverlay == OverlayScreen.CHAPTER_DETAIL) OverlayScreen.CHAPTER_DETAIL else OverlayScreen.NONE
                        OverlayScreen.PROCESSING -> { vm.clearProcessing(); OverlayScreen.NONE }
                        else -> OverlayScreen.NONE
                    }
                }
            }

            // Overlay screens
            when (overlay) {
                OverlayScreen.PROCESSING -> {
                    AiProcessingScreen(
                        progress = processing,
                        onRetry = {
                            vm.processScannedPages(context) { chId ->
                                activeChapterId = chId
                                overlay = OverlayScreen.CHAPTER_DETAIL
                            }
                        },
                        onBack = {
                            vm.clearProcessing()
                            overlay = OverlayScreen.NONE
                            activeTab = 1
                        }
                    )
                    return
                }
                OverlayScreen.EDIT_PROFILE -> {
                    StudentProfileScreen(
                        initialProfile = existingProfile,
                        defaultName = userDisplayName,
                        isOnboarding = false,
                        onSave = { updated ->
                            vm.saveProfile(updated) { overlay = OverlayScreen.NONE }
                        },
                        onBack = { overlay = OverlayScreen.NONE }
                    )
                    return
                }
                OverlayScreen.CHAPTER_DETAIL -> {
                    if (activeChapter != null) {
                        ChapterDetailScreen(
                            chapter = activeChapter,
                            busyMessage = chapterBusy,
                            onBack = { overlay = OverlayScreen.NONE },
                            onToggleSave = { vm.toggleSaved(activeChapter) },
                            onDelete = {
                                vm.deleteChapter(activeChapter.id) { overlay = OverlayScreen.NONE }
                            },
                            onLanguageSelect = { lang -> vm.ensureLanguageExplanation(activeChapter, lang) },
                            onRegenerateDiagrams = { vm.regenerateDiagrams(activeChapter) },
                            onRegenerateBlueprint = { vm.regenerateBlueprint(activeChapter) },
                            onToggleConceptUnderstood = { concept -> vm.toggleConceptUnderstood(activeChapter, concept) },
                            onOpenPractice = { overlay = OverlayScreen.WORKSHEET_GEN },
                            onHelpMeUnderstand = { topic ->
                                vm.startTutorSession(activeChapter, topic, "Simple")
                                overlay = OverlayScreen.TUTOR
                            },
                            onExplainDiagram = { diagram ->
                                vm.startTutorSession(activeChapter, diagram.title, "Diagram", diagram)
                                overlay = OverlayScreen.TUTOR
                            },
                            onAddMissingPages = {
                                vm.setScanSubject(activeChapter.subject)
                                overlay = OverlayScreen.NONE
                                activeTab = 1
                            }
                        )
                        return
                    } else {
                        overlay = OverlayScreen.NONE
                    }
                }
                OverlayScreen.WORKSHEET_GEN -> {
                    if (activeChapter != null) {
                        WorksheetGeneratorScreen(
                            chapter = activeChapter,
                            defaultDifficulty = existingProfile.difficultyPreference,
                            assessment = assessment,
                            onGenerate = { formats, difficulty, count, asMcq ->
                                vm.generateWorksheet(activeChapter, formats, difficulty, count) {
                                    overlay = if (asMcq) OverlayScreen.MCQ_TEST else OverlayScreen.WORKSHEET_SOLVE
                                }
                            },
                            onBack = { overlay = OverlayScreen.CHAPTER_DETAIL }
                        )
                        return
                    }
                }
                OverlayScreen.MCQ_TEST -> {
                    val ws = assessment.activeWorksheet
                    if (activeChapter != null && ws != null) {
                        InteractiveMcqTestScreen(
                            worksheet = ws,
                            isEvaluating = assessment.isEvaluating,
                            onSubmit = { sel, elapsed ->
                                vm.submitAndEvaluate(activeChapter, ws, "mcq_test", emptyMap(), sel, elapsed) {
                                    previousOverlay = OverlayScreen.CHAPTER_DETAIL
                                    overlay = OverlayScreen.TEST_RESULTS
                                }
                            },
                            onBack = { overlay = OverlayScreen.WORKSHEET_GEN }
                        )
                        return
                    }
                }
                OverlayScreen.WORKSHEET_SOLVE -> {
                    val ws = assessment.activeWorksheet
                    if (activeChapter != null && ws != null) {
                        WorksheetSolveScreen(
                            worksheet = ws,
                            isEvaluating = assessment.isEvaluating,
                            error = assessment.error,
                            onEvaluate = { textAns, sel ->
                                vm.submitAndEvaluate(activeChapter, ws, "worksheet", textAns, sel, 0) {
                                    previousOverlay = OverlayScreen.CHAPTER_DETAIL
                                    overlay = OverlayScreen.TEST_RESULTS
                                }
                            },
                            onBack = { overlay = OverlayScreen.WORKSHEET_GEN }
                        )
                        return
                    }
                }
                OverlayScreen.TEST_RESULTS -> {
                    val attempt = assessment.latestAttempt
                    if (attempt != null) {
                        TestResultsScreen(
                            attempt = attempt,
                            onRetest = {
                                if (activeChapter != null) overlay = OverlayScreen.WORKSHEET_GEN
                                else overlay = OverlayScreen.NONE
                            },
                            onDone = {
                                overlay = if (activeChapter != null && previousOverlay == OverlayScreen.CHAPTER_DETAIL)
                                    OverlayScreen.CHAPTER_DETAIL else OverlayScreen.NONE
                            }
                        )
                        return
                    }
                }
                OverlayScreen.TUTOR -> {
                    if (activeChapter != null) {
                        UnderstandingModeScreen(
                            chapter = activeChapter,
                            tutor = tutor,
                            onSwitchMode = { m -> vm.switchTutorMode(activeChapter, m) },
                            onSendMessage = { txt -> vm.sendTutorMessage(activeChapter, txt) },
                            onBack = { overlay = OverlayScreen.CHAPTER_DETAIL }
                        )
                        return
                    }
                }
                OverlayScreen.NONE -> Unit
            }

            // Primary adaptive tabbed shell (NavigationBar on Compact, NavigationRail on Expanded)
            val navItems = listOf(
                Triple("Home", Icons.Rounded.Home, Icons.Outlined.Home),
                Triple("Scan", Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt),
                Triple("Chapters", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
                Triple("Progress", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
                Triple("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                    NavigationBarItem(
                                        selected = activeTab == idx,
                                        onClick = { activeTab = idx },
                                        icon = { Icon(if (activeTab == idx) filled else outlined, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("nav_${label.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                    NavigationRailItem(
                                        selected = activeTab == idx,
                                        onClick = { activeTab = idx },
                                        icon = { Icon(if (activeTab == idx) filled else outlined, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("rail_${label.lowercase()}")
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (activeTab) {
                                0 -> DashboardHomeScreen(
                                    profile = existingProfile,
                                    chapters = chapters,
                                    attempts = attempts,
                                    studyNextText = studyNextText,
                                    studyNextLoading = studyNextLoading,
                                    studyNextError = studyNextError,
                                    onAskStudyNext = { vm.generateStudyNextAdvice() },
                                    onOpenScanner = { activeTab = 1 },
                                    onOpenChapter = { ch ->
                                        activeChapterId = ch.id
                                        overlay = OverlayScreen.CHAPTER_DETAIL
                                    },
                                    onOpenProgress = { activeTab = 3 },
                                    onToggleSave = { ch -> vm.toggleSaved(ch) }
                                )
                                1 -> BookScannerScreen(
                                    profile = existingProfile,
                                    selectedSubject = selectedScanSubject,
                                    pages = scannedPages,
                                    onSubjectChange = vm::setScanSubject,
                                    onAddImages = { uris -> vm.addImageUris(context, uris) },
                                    onCameraCaptured = { file -> vm.addCameraFile(context, file) },
                                    onReplacePage = { id, uri -> vm.replacePageWithUri(context, id, uri) },
                                    onAddPdf = { uri -> vm.addPdfUri(context, uri) },
                                    onRotate = vm::rotatePage,
                                    onCycleCrop = vm::cycleCropPage,
                                    onMove = vm::movePage,
                                    onRemove = vm::removePage,
                                    onAnalyze = {
                                        overlay = OverlayScreen.PROCESSING
                                        vm.processScannedPages(context) { chId ->
                                            activeChapterId = chId
                                            overlay = OverlayScreen.CHAPTER_DETAIL
                                        }
                                    }
                                )
                                2 -> SavedChaptersScreen(
                                    chapters = chapters,
                                    onOpenChapter = { ch ->
                                        activeChapterId = ch.id
                                        overlay = OverlayScreen.CHAPTER_DETAIL
                                    },
                                    onToggleSave = vm::toggleSaved,
                                    onOpenScanner = { activeTab = 1 }
                                )
                                3 -> ProgressDashboardScreen(
                                    chapters = chapters,
                                    attempts = attempts,
                                    studyNextText = studyNextText,
                                    studyNextLoading = studyNextLoading,
                                    studyNextError = studyNextError,
                                    onAskStudyNext = { vm.generateStudyNextAdvice() },
                                    onOpenAttempt = { attempt ->
                                        activeChapterId = attempt.chapterId
                                        vm.showAttemptResult(attempt)
                                        previousOverlay = OverlayScreen.NONE
                                        overlay = OverlayScreen.TEST_RESULTS
                                    },
                                    onOpenScanner = { activeTab = 1 }
                                )
                                4 -> SettingsScreen(
                                    profile = existingProfile,
                                    userEmail = userEmail,
                                    darkModeOverride = darkOverride,
                                    onDarkModeChange = { vm.setDarkMode(it) },
                                    onLanguageChange = { lang ->
                                        vm.saveProfile(existingProfile.copy(preferredLanguage = lang))
                                    },
                                    onEditProfile = { overlay = OverlayScreen.EDIT_PROFILE },
                                    onSignOut = {
                                        performSignOut(credentialManager, scope, onSignedOut)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
