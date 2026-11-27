package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.catalog.IndianCarCatalog
import com.example.data.catalog.PdiChecklistTemplate
import com.example.data.local.MediaStorageManager
import com.example.data.model.CheckStatus
import com.example.data.model.CheckpointItem
import com.example.data.model.VehicleInspection
import com.example.pdf.PdfReportLayout
import com.example.ui.components.InlineSignatureCanvasCard
import com.example.ui.components.PhotoEvidenceStrip
import com.example.ui.theme.LocalInspectionColors
import java.io.File

private sealed interface PhotoCaptureTarget {
    data class Checkpoint(val key: String) : PhotoCaptureTarget
    data class General(val defaultRemark: String) : PhotoCaptureTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectionEditorScreen(
    draft: VehicleInspection,
    currentStep: Int,
    selectedCategory: String,
    pdfReportLayout: PdfReportLayout,
    isGeneratingPdf: Boolean,
    mediaStorage: MediaStorageManager,
    onBackToDashboard: () -> Unit,
    onSelectStep: (Int) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPdfLayout: (PdfReportLayout) -> Unit,
    onUpdateDraft: ((VehicleInspection) -> VehicleInspection) -> Unit,
    onUpdateCheckpointStatus: (String, CheckStatus) -> Unit,
    onUpdateCheckpointRemark: (String, String) -> Unit,
    onMarkCategoryAllOk: (String) -> Unit,
    onAddCustomCheckpoint: (category: String, title: String, guidance: String) -> Unit,
    onSaveChecklistAsTemplate: (name: String, carType: String, description: String) -> Unit,
    onAddCheckpointPhotoFile: (String, File) -> Unit,
    onAddCheckpointPhotoUri: (String, Uri) -> Unit,
    onUpdateCheckpointPhotoRemark: (String, String, String) -> Unit,
    onDeleteCheckpointPhoto: (String, String) -> Unit,
    onAddGeneralPhotoFile: (File, String) -> Unit,
    onAddGeneralPhotoUri: (Uri, String) -> Unit,
    onUpdateGeneralPhotoRemark: (String, String) -> Unit,
    onDeleteGeneralPhoto: (String) -> Unit,
    onSaveSignature: (isInspector: Boolean, Bitmap) -> Unit,
    onClearSignature: (isInspector: Boolean) -> Unit,
    onFinalizeAndGeneratePdf: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semanticColors = LocalInspectionColors.current

    // Survive OS process death when switching to external Camera or Photo Picker apps
    var activePhotoTargetKind by rememberSaveable { mutableStateOf("") }
    var activePhotoTargetValue by rememberSaveable { mutableStateOf("") }
    var pendingTempPhotoPath by rememberSaveable { mutableStateOf("") }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingTempPhotoPath
        val kind = activePhotoTargetKind
        val targetVal = activePhotoTargetValue
        pendingTempPhotoPath = ""
        activePhotoTargetKind = ""
        activePhotoTargetValue = ""
        if (success && path.isNotBlank() && kind.isNotBlank()) {
            val file = File(path)
            if (file.exists()) {
                when (kind) {
                    "CHECKPOINT" -> onAddCheckpointPhotoFile(targetVal, file)
                    "GENERAL" -> onAddGeneralPhotoFile(file, targetVal)
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = mediaStorage.createCameraCaptureTarget()
            pendingTempPhotoPath = file.absolutePath
            takePictureLauncher.launch(uri)
        } else {
            activePhotoTargetKind = ""
            activePhotoTargetValue = ""
            onShowMessage("Camera permission denied. You can still attach photos from Gallery.")
        }
    }

    // Zero-permission Android Photo Picker per Google Play Policy
    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val kind = activePhotoTargetKind
        val targetVal = activePhotoTargetValue
        activePhotoTargetKind = ""
        activePhotoTargetValue = ""
        if (uri != null && kind.isNotBlank()) {
            when (kind) {
                "CHECKPOINT" -> onAddCheckpointPhotoUri(targetVal, uri)
                "GENERAL" -> onAddGeneralPhotoUri(uri, targetVal)
            }
        }
    }

    fun launchCamera(target: PhotoCaptureTarget) {
        when (target) {
            is PhotoCaptureTarget.Checkpoint -> {
                activePhotoTargetKind = "CHECKPOINT"
                activePhotoTargetValue = target.key
            }
            is PhotoCaptureTarget.General -> {
                activePhotoTargetKind = "GENERAL"
                activePhotoTargetValue = target.defaultRemark
            }
        }
        val hasCameraPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPerm) {
            val (file, uri) = mediaStorage.createCameraCaptureTarget()
            pendingTempPhotoPath = file.absolutePath
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGallery(target: PhotoCaptureTarget) {
        when (target) {
            is PhotoCaptureTarget.Checkpoint -> {
                activePhotoTargetKind = "CHECKPOINT"
                activePhotoTargetValue = target.key
            }
            is PhotoCaptureTarget.General -> {
                activePhotoTargetKind = "GENERAL"
                activePhotoTargetValue = target.defaultRemark
            }
        }
        pickVisualMediaLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Required BackHandler for state-based screen navigation
    BackHandler {
        if (currentStep > 0) {
            onSelectStep(currentStep - 1)
        } else {
            onBackToDashboard()
        }
    }

    val stepTitles = listOf("Vehicle", "Checklist", "Photos", "Sign & PDF")
    val progressFraction = if (draft.checkpoints.isEmpty()) 0f
    else draft.checkedCount.toFloat() / draft.checkpoints.size.toFloat()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBackToDashboard,
                            modifier = Modifier.testTag("editor_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save draft and return")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = draft.vehicleDisplayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Score ${draft.overallScore}/100 • ${draft.defectCount} Defects • ${draft.totalPhotosCount} Photos",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )

                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = semanticColors.ok,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                TabRow(selectedTabIndex = currentStep) {
                    stepTitles.forEachIndexed { idx, label ->
                        Tab(
                            selected = currentStep == idx,
                            onClick = { onSelectStep(idx) },
                            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("editor_tab_$idx")
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { onSelectStep(currentStep - 1) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("step_prev_btn")
                        ) {
                            Text("Previous")
                        }
                    }

                    if (currentStep < 3) {
                        Button(
                            onClick = { onSelectStep(currentStep + 1) },
                            modifier = Modifier
                                .weight(1.6f)
                                .height(48.dp)
                                .testTag("step_next_btn")
                        ) {
                            Text("Next: ${stepTitles[currentStep + 1]}")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Button(
                            onClick = onFinalizeAndGeneratePdf,
                            enabled = !isGeneratingPdf,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semanticColors.ok,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.8f)
                                .height(50.dp)
                                .testTag("finalize_generate_pdf_btn")
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating PDF…")
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Finalize & Generate PDF")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                when (currentStep) {
                    0 -> VehicleDetailsStep(
                        draft = draft,
                        onUpdateDraft = onUpdateDraft
                    )

                    1 -> ChecklistStepContent(
                        draft = draft,
                        selectedCategory = selectedCategory,
                        onSelectCategory = onSelectCategory,
                        onMarkCategoryAllOk = onMarkCategoryAllOk,
                        onAddCustomCheckpoint = onAddCustomCheckpoint,
                        onSaveChecklistAsTemplate = onSaveChecklistAsTemplate,
                        onUpdateCheckpointStatus = onUpdateCheckpointStatus,
                        onUpdateCheckpointRemark = onUpdateCheckpointRemark,
                        onCapturePhoto = { key -> launchCamera(PhotoCaptureTarget.Checkpoint(key)) },
                        onPickGallery = { key -> launchGallery(PhotoCaptureTarget.Checkpoint(key)) },
                        onUpdatePhotoRemark = onUpdateCheckpointPhotoRemark,
                        onDeletePhoto = onDeleteCheckpointPhoto
                    )

                    2 -> AdditionalPhotosStepContent(
                        draft = draft,
                        onCaptureGeneralPhoto = { tag -> launchCamera(PhotoCaptureTarget.General(tag)) },
                        onPickGeneralGallery = { tag -> launchGallery(PhotoCaptureTarget.General(tag)) },
                        onUpdateGeneralPhotoRemark = onUpdateGeneralPhotoRemark,
                        onDeleteGeneralPhoto = onDeleteGeneralPhoto
                    )

                    else -> FinalizeAndSignStepContent(
                        draft = draft,
                        pdfReportLayout = pdfReportLayout,
                        onSelectPdfLayout = onSelectPdfLayout,
                        onUpdateOverallRemarks = { text -> onUpdateDraft { it.copy(overallRemarks = text.take(2000)) } },
                        onSaveSignature = onSaveSignature,
                        onClearSignature = onClearSignature
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistStepContent(
    draft: VehicleInspection,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onMarkCategoryAllOk: (String) -> Unit,
    onAddCustomCheckpoint: (category: String, title: String, guidance: String) -> Unit,
    onSaveChecklistAsTemplate: (name: String, carType: String, description: String) -> Unit,
    onUpdateCheckpointStatus: (String, CheckStatus) -> Unit,
    onUpdateCheckpointRemark: (String, String) -> Unit,
    onCapturePhoto: (String) -> Unit,
    onPickGallery: (String) -> Unit,
    onUpdatePhotoRemark: (String, String, String) -> Unit,
    onDeletePhoto: (String, String) -> Unit
) {
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }

    val availableCategories = remember(draft.checkpoints) {
        val present = draft.checkpoints.map { it.category }.distinct()
        val orderedStandard = PdiChecklistTemplate.categories.filter { it in present }
        val extra = present.filter { it !in PdiChecklistTemplate.categories }
        (orderedStandard + extra).ifEmpty { PdiChecklistTemplate.categories }
    }
    val effectiveCategory = remember(availableCategories, selectedCategory) {
        if (selectedCategory in availableCategories) selectedCategory else availableCategories.first()
    }
    val categoryItems = remember(draft.checkpoints, effectiveCategory) {
        draft.checkpoints.filter { it.category == effectiveCategory }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Horizontal Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(availableCategories) { cat ->
                val catAll = draft.checkpoints.filter { it.category == cat }
                val catDone = catAll.count { it.status != CheckStatus.PENDING }
                FilterChip(
                    selected = effectiveCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text("$cat ($catDone/${catAll.size})") },
                    modifier = Modifier.testTag("cat_chip_${cat.take(8).lowercase()}")
                )
            }
        }

        // Utility Row: Custom Check + Save as Template + Mark Remaining OK
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                OutlinedButton(
                    onClick = { showAddItemDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("add_custom_checkpoint_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Check", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                OutlinedButton(
                    onClick = { showSaveTemplateDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("save_checklist_as_template_btn")
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Template", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                TextButton(
                    onClick = { onMarkCategoryAllOk(effectiveCategory) },
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("mark_all_ok_btn")
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark Remaining OK", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(categoryItems, key = { it.key }) { checkpoint ->
                CheckpointRapidCard(
                    item = checkpoint,
                    onStatusSelected = { status -> onUpdateCheckpointStatus(checkpoint.key, status) },
                    onRemarkChanged = { remark -> onUpdateCheckpointRemark(checkpoint.key, remark) },
                    onCaptureCamera = { onCapturePhoto(checkpoint.key) },
                    onPickGallery = { onPickGallery(checkpoint.key) },
                    onUpdatePhotoRemark = { photoId, newRemark ->
                        onUpdatePhotoRemark(checkpoint.key, photoId, newRemark)
                    },
                    onDeletePhoto = { photoId -> onDeletePhoto(checkpoint.key, photoId) }
                )
            }
            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    if (showAddItemDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newGuidance by remember { mutableStateOf("") }
        var targetCat by remember(effectiveCategory) { mutableStateOf(effectiveCategory) }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text("Add Custom Checkpoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PdiChecklistTemplate.categories) { cat ->
                            FilterChip(
                                selected = targetCat == cat,
                                onClick = { targetCat = cat },
                                shape = RoundedCornerShape(6.dp),
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it.take(100) },
                        label = { Text("Check Title *") },
                        placeholder = { Text("e.g., CNG Tank Hydro-Test / 4x4 Lock") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_custom_check_title")
                    )
                    OutlinedTextField(
                        value = newGuidance,
                        onValueChange = { newGuidance = it.take(240) },
                        label = { Text("Guidance (Optional)") },
                        placeholder = { Text("What should the inspector verify?") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_custom_check_guidance")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            onAddCustomCheckpoint(targetCat, newTitle.trim(), newGuidance.trim())
                            showAddItemDialog = false
                        }
                    },
                    enabled = newTitle.isNotBlank(),
                    modifier = Modifier.testTag("editor_custom_check_confirm")
                ) {
                    Text("Add Check")
                }
            }
        )
    }

    if (showSaveTemplateDialog) {
        var tplName by remember { mutableStateOf("${draft.brand} ${draft.model} PDI".trim().take(80)) }
        var tplCarType by remember { mutableStateOf("Hatchback") }
        var tplDesc by remember { mutableStateOf("Custom checklist (${draft.checkpoints.size} checkpoints)") }

        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Save Checklist as Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saves all ${draft.checkpoints.size} checkpoints in this inspection as a reusable template.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it.take(80) },
                        label = { Text("Template Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_tpl_dialog_name")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(IndianCarCatalog.carBodyTypes) { type ->
                            FilterChip(
                                selected = tplCarType == type,
                                onClick = { tplCarType = type },
                                shape = RoundedCornerShape(6.dp),
                                label = { Text(type) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tplDesc,
                        onValueChange = { tplDesc = it.take(300) },
                        label = { Text("Description (Optional)") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_tpl_dialog_desc")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tplName.isNotBlank()) {
                            onSaveChecklistAsTemplate(tplName.trim(), tplCarType, tplDesc.trim())
                            showSaveTemplateDialog = false
                        }
                    },
                    enabled = tplName.isNotBlank(),
                    modifier = Modifier.testTag("save_tpl_dialog_confirm")
                ) {
                    Text("Save Template")
                }
            }
        )
    }
}

@Composable
private fun CheckpointRapidCard(
    item: CheckpointItem,
    onStatusSelected: (CheckStatus) -> Unit,
    onRemarkChanged: (String) -> Unit,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onUpdatePhotoRemark: (String, String) -> Unit,
    onDeletePhoto: (String) -> Unit
) {
    val semanticColors = LocalInspectionColors.current
    val borderColor = when (item.status) {
        CheckStatus.DEFECT -> semanticColors.defect
        CheckStatus.MINOR -> semanticColors.minor
        CheckStatus.OK -> semanticColors.ok.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (item.status == CheckStatus.DEFECT) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checkpoint_card_${item.key}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.guidance.isNotBlank()) {
                    Text(
                        text = item.guidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1-tap high-contrast 48dp status buttons for outdoor rapid entry
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val buttons = listOf(
                    CheckStatus.OK to Triple("OK", semanticColors.ok, semanticColors.okContainer),
                    CheckStatus.MINOR to Triple("Minor", semanticColors.minor, semanticColors.minorContainer),
                    CheckStatus.DEFECT to Triple("Defect", semanticColors.defect, semanticColors.defectContainer),
                    CheckStatus.NA to Triple("N/A", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                )
                buttons.forEach { (status, style) ->
                    val (label, activeTint, activeBg) = style
                    val selected = item.status == status
                    Surface(
                        onClick = { onStatusSelected(status) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) activeTint else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("status_${item.key}_${status.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) activeTint else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Always available remark field on every option
            OutlinedTextField(
                value = item.remark,
                onValueChange = { onRemarkChanged(it.take(400)) },
                placeholder = { Text("Add remark / defect note for this checkpoint…") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remark_${item.key}")
            )

            // Always available multi-photo Camera + Gallery strip with per-photo remark on every option!
            PhotoEvidenceStrip(
                photos = item.photos,
                onCaptureCamera = onCaptureCamera,
                onPickGallery = onPickGallery,
                onUpdatePhotoRemark = onUpdatePhotoRemark,
                onDeletePhoto = onDeletePhoto,
                testTagPrefix = "cp_${item.key}"
            )
        }
    }
}

@Composable
private fun AdditionalPhotosStepContent(
    draft: VehicleInspection,
    onCaptureGeneralPhoto: (String) -> Unit,
    onPickGeneralGallery: (String) -> Unit,
    onUpdateGeneralPhotoRemark: (String, String) -> Unit,
    onDeleteGeneralPhoto: (String) -> Unit
) {
    val presetTags = listOf(
        "Front 3/4 View", "Rear 3/4 View", "Left Profile", "Right Profile",
        "Odometer Reading", "VIN / Chassis Plate", "Engine Bay", "Interior Dashboard", "RC / Insurance Copy"
    )
    var selectedTag by remember { mutableStateOf(presetTags.first()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Additional Vehicle & Document Photos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose a quick label below before shooting, or tap any photo afterward to edit its custom remark for the PDF report.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presetTags) { tag ->
                            FilterChip(
                                selected = selectedTag == tag,
                                onClick = { selectedTag = tag },
                                label = { Text(tag) }
                            )
                        }
                    }

                    PhotoEvidenceStrip(
                        photos = draft.generalPhotos,
                        onCaptureCamera = { onCaptureGeneralPhoto(selectedTag) },
                        onPickGallery = { onPickGeneralGallery(selectedTag) },
                        onUpdatePhotoRemark = onUpdateGeneralPhotoRemark,
                        onDeletePhoto = onDeleteGeneralPhoto,
                        testTagPrefix = "general"
                    )
                }
            }
        }

        item {
            val cpPhotoCount = draft.checkpoints.sumOf { it.photos.size }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Total media attached to this PDI report: ${draft.generalPhotos.size} general photo(s) + $cpPhotoCount checkpoint defect photo(s). All photos with remarks are embedded into the generated PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun FinalizeAndSignStepContent(
    draft: VehicleInspection,
    pdfReportLayout: PdfReportLayout,
    onSelectPdfLayout: (PdfReportLayout) -> Unit,
    onUpdateOverallRemarks: (String) -> Unit,
    onSaveSignature: (isInspector: Boolean, Bitmap) -> Unit,
    onClearSignature: (Boolean) -> Unit
) {
    val semanticColors = LocalInspectionColors.current

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Score Summary
        item {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Inspection Summary",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = draft.recommendationLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (draft.defectCount == 0) semanticColors.ok else semanticColors.defect
                            )
                        }
                        Text(
                            text = "${draft.overallScore}/100",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("OK: ${draft.okCount}", style = MaterialTheme.typography.labelLarge, color = semanticColors.ok)
                        Text("Minor: ${draft.minorCount}", style = MaterialTheme.typography.labelLarge, color = semanticColors.minor)
                        Text("Defects: ${draft.defectCount}", style = MaterialTheme.typography.labelLarge, color = semanticColors.defect)
                        Text("Photos: ${draft.totalPhotosCount}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    Text(
                        text = "Inspector on PDF: ${draft.inspectorName.ifBlank { "Required (set in Vehicle tab)" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (draft.inspectorName.isBlank()) semanticColors.defect else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // PDF Report Layout Toggle (Compact vs Detailed)
        item {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PDF Report Layout", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PdfReportLayout.entries.forEach { option ->
                            val selected = pdfReportLayout == option
                            Surface(
                                onClick = { onSelectPdfLayout(option) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_pdf_layout_${option.name.lowercase()}_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = option.displayLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = pdfReportLayout.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Overall Summary Remarks
        item {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Final Technician Verdict & Remarks", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = draft.overallRemarks,
                        onValueChange = onUpdateOverallRemarks,
                        placeholder = { Text("Overall buying/delivery recommendation, test drive observations, repair estimate notes…") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overall_remarks_input")
                    )
                }
            }
        }

        // Direct On-Screen Inspector Signature Canvas
        item {
            InlineSignatureCanvasCard(
                title = "Inspector Signature",
                signerName = draft.inspectorName.ifBlank { "Inspector" },
                savedSignaturePath = draft.inspectorSignaturePath,
                onSaveSignatureBitmap = { bitmap -> onSaveSignature(true, bitmap) },
                onClearSavedSignature = { onClearSignature(true) },
                testTagPrefix = "inspector"
            )
        }

        // Direct On-Screen Client / Dealer Signature Canvas
        item {
            InlineSignatureCanvasCard(
                title = "Client / Dealer Signature (Optional)",
                signerName = draft.clientName.ifBlank { draft.dealerOrSellerName.ifBlank { "Client Representative" } },
                savedSignaturePath = draft.clientSignaturePath,
                onSaveSignatureBitmap = { bitmap -> onSaveSignature(false, bitmap) },
                onClearSavedSignature = { onClearSignature(false) },
                testTagPrefix = "client"
            )
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
