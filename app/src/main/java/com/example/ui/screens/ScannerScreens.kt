package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AcademicCatalog
import com.example.data.ScanPageProcessor
import com.example.data.ScannedPage
import com.example.data.StudentProfile
import com.example.ui.components.AsyncDrawableImage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudyCard
import com.example.ui.components.StudyTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.viewmodel.ProcessingProgress
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookScannerScreen(
    profile: StudentProfile,
    selectedSubject: String,
    pages: List<ScannedPage>,
    onSubjectChange: (String) -> Unit,
    onAddImages: (List<Uri>) -> Unit,
    onCameraCaptured: (File) -> Unit,
    onReplacePage: (String, Uri) -> Unit,
    onAddPdf: (Uri) -> Unit,
    onRotate: (String) -> Unit,
    onCycleCrop: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onAnalyze: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var replaceTargetId by remember { mutableStateOf<String?>(null) }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCaptureFile
        pendingCaptureFile = null
        if (success && file != null) {
            onCameraCaptured(file)
        }
    }

    fun launchCameraCapture() {
        cameraPermissionMessage = null
        val file = ScanPageProcessor.createCameraCaptureFile(context)
        pendingCaptureFile = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else cameraPermissionMessage = "Camera permission is needed to snap textbook pages. You can still upload from Gallery or PDF."
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) onAddImages(uris)
    }

    val replaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = replaceTargetId
        replaceTargetId = null
        if (uri != null && target != null) onReplacePage(target, uri)
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAddPdf(uri)
    }

    val subjectOptions = remember(profile.subjects) {
        (profile.subjects + AcademicCatalog.subjects).distinct().take(12)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StudyTopBar(
            title = "Scan Textbook Pages",
            subtitle = "Supports JPG, PNG, WEBP & multi-page PDFs",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Subject picker
            StudyCard {
                Text("1. Select Subject", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    subjectOptions.forEach { sub ->
                        FilterChip(
                            selected = selectedSubject == sub,
                            onClick = { onSubjectChange(sub) },
                            label = { Text(sub) }
                        )
                    }
                }
            }

            // Upload action card
            StudyCard {
                Text("2. Add Textbook Pages", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Capture clear, flat pages with good lighting for the most accurate OCR and diagrams.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCameraCapture()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("scan_camera_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("scan_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("scan_pdf_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Textbook PDF (up to 6 pages)")
                }
                if (cameraPermissionMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ErrorBanner(cameraPermissionMessage!!)
                }
            }

            if (pages.isEmpty()) {
                StudyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    AsyncDrawableImage(
                        resId = R.drawable.img_scanner_guide,
                        contentDescription = stringResource(R.string.cd_scanner_guide),
                        aspectRatio = 4f / 3f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Tips for crystal-clear scans",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "• Lay the page flat and avoid heavy shadows\n• Include full headings, equations, and diagram labels\n• Upload multiple consecutive pages for a full chapter blueprint",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                SectionHeader(
                    title = "Uploaded Pages (${pages.size}/12)",
                    subtitle = "Rotate, crop margins, reorder, or replace before analyzing"
                )
                pages.forEachIndexed { idx, page ->
                    ScannedPagePreviewCard(
                        index = idx,
                        total = pages.size,
                        page = page,
                        onRotate = { onRotate(page.id) },
                        onCrop = { onCycleCrop(page.id) },
                        onMoveUp = { onMove(page.id, -1) },
                        onMoveDown = { onMove(page.id, 1) },
                        onReplace = {
                            replaceTargetId = page.id
                            replaceLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemove = { onRemove(page.id) }
                    )
                }

                Button(
                    onClick = onAnalyze,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("analyze_pages_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Analyze ${pages.size} Page${if (pages.size > 1) "s" else ""} with AI Teacher",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ScannedPagePreviewCard(
    index: Int,
    total: Int,
    page: ScannedPage,
    onRotate: () -> Unit,
    onCrop: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit
) {
    StudyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(width = 76.dp, height = 98.dp)
            ) {
                AsyncImage(
                    model = Uri.parse(page.uriString),
                    contentDescription = "Preview of ${page.label}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(page.rotationDegrees.toFloat())
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Page ${index + 1}" + if (page.isPdfPage) " (PDF)" else "",
                    style = MaterialTheme.typography.titleSmall
                )
                PillBadge(
                    text = page.qualityLabel,
                    containerColor = if (page.qualityOk) EmeraldContainer else AmberContainer,
                    contentColor = if (page.qualityOk) EmeraldSuccess else AmberHighlight,
                    icon = if (page.qualityOk) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber
                )
                if (page.cropMarginPercent > 0) {
                    Text(
                        text = "Margin crop: ${page.cropMarginPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(onClick = onRotate) {
                        Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate page", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onCrop) {
                        Icon(Icons.Rounded.Crop, contentDescription = "Crop margin", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onReplace) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Replace page", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onMoveUp, enabled = index > 0) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move page earlier", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move page later", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove page",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AiProcessingScreen(
    progress: ProcessingProgress,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val steps = listOf(
        "Preparing textbook images",
        "OCR & reading headings, formulas, tables",
        "Writing 10-part personal explanation",
        "Distilling key ideas & revision notes",
        "Drawing diagrams & chapter blueprint"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StudyCard(modifier = Modifier.widthIn(max = 520.dp)) {
            if (progress.error != null) {
                Text(
                    "Could not finish analyzing",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(10.dp))
                ErrorBanner(progress.error)
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                        Text("Back to Pages")
                    }
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("processing_retry_button")
                    ) {
                        Text("Retry")
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        strokeWidth = 3.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = progress.stepLabel.ifBlank { "Analyzing your textbook..." },
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = progress.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { ((progress.stepIndex + 1).toFloat() / steps.size.toFloat()).coerceIn(0.1f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.height(18.dp))
                steps.forEachIndexed { idx, label ->
                    val done = idx < progress.stepIndex
                    val current = idx == progress.stepIndex
                    Row(
                        modifier = Modifier.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = when {
                                done -> EmeraldSuccess
                                current -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (done || current) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
