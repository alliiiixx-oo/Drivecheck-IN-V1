package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ThemePreference
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import com.example.data.remote.attemptAutoSignIn
import com.example.ui.components.CloudSyncSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InspectionEditorScreen
import com.example.ui.screens.ReportSummaryScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.DrivecheckTheme
import com.example.ui.viewmodel.DrivecheckScreen
import com.example.ui.viewmodel.DrivecheckViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DrivecheckApp()
        }
    }
}

@Composable
private fun DrivecheckApp(
    viewModel: DrivecheckViewModel = viewModel(factory = DrivecheckViewModel.Factory)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val inspections by viewModel.inspections.collectAsStateWithLifecycle()
    val allTemplates by viewModel.allTemplates.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val prefs by viewModel.technicianPrefs.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Immediately flush any active draft and navigation state whenever the app pauses or backgrounds
    // (including switching to external Camera / Gallery intents or screen lock)
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushPendingProgressAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Non-blocking silent startup Google sign-in check so returning technicians auto-sync seamlessly
    // without EVER blocking offline access to the main inspection workflow!
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { viewModel.triggerCloudSync(silent = true) },
            onUnauthenticated = { /* Offline local workflow remains immediately accessible */ },
            scope = scope
        )
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (prefs.themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    fun openPdf(inspection: VehicleInspection) {
        val file = File(inspection.pdfFilePath)
        if (!file.exists()) {
            viewModel.showSnackbar("PDF file not found locally. Tap Regenerate PDF.")
            return
        }
        try {
            context.startActivity(viewModel.mediaStorage.buildOpenPdfIntent(file))
        } catch (_: Exception) {
            // Fallback to share chooser if no PDF viewer is installed on the device
            try {
                context.startActivity(viewModel.mediaStorage.buildSharePdfIntent(file, inspection.vehicleDisplayTitle))
            } catch (_: Exception) {
                viewModel.showSnackbar("PDF saved to Downloads/DrivecheckIN/${inspection.pdfFileName}")
            }
        }
    }

    fun sharePdf(inspection: VehicleInspection) {
        val file = File(inspection.pdfFilePath)
        if (!file.exists()) {
            viewModel.showSnackbar("PDF file not found locally. Tap Build PDF first.")
            return
        }
        try {
            context.startActivity(viewModel.mediaStorage.buildSharePdfIntent(file, inspection.vehicleDisplayTitle))
        } catch (_: Exception) {
            viewModel.showSnackbar("Unable to open share sheet. PDF is saved in Downloads/DrivecheckIN.")
        }
    }

    DrivecheckTheme(darkTheme = isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { _ ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (uiState.isRestoringSession) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        when (val screen = uiState.currentScreen) {
                            DrivecheckScreen.Dashboard -> {
                                DashboardScreen(
                                    inspections = inspections,
                                    templates = allTemplates,
                                    selectedTemplateId = uiState.selectedTemplateId,
                                    isOnline = isOnline,
                                    currentUser = currentUser,
                                    isDarkTheme = isDarkTheme,
                                    isSyncing = uiState.isSyncing,
                                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                                    onOpenCloudSync = { viewModel.setCloudSyncSheetVisible(true) },
                                    onSelectTemplate = viewModel::selectTemplateForNewInspection,
                                    onOpenTemplates = viewModel::openTemplatesScreen,
                                    onStartNewInspection = { type -> viewModel.startNewInspection(type) },
                                    onOpenInspection = viewModel::openInspection,
                                    onSharePdf = { sharePdf(it) },
                                    onDeleteInspection = viewModel::deleteInspection
                                )
                            }

                            DrivecheckScreen.Templates -> {
                                TemplatesScreen(
                                    templates = allTemplates,
                                    selectedTemplateId = uiState.selectedTemplateId,
                                    onBack = viewModel::navigateToDashboard,
                                    onSelectDefaultTemplate = viewModel::selectTemplateForNewInspection,
                                    onStartInspectionWithTemplate = { type, template ->
                                        viewModel.startNewInspection(type, template)
                                    },
                                    onSaveTemplate = viewModel::saveCustomTemplate,
                                    onDeleteTemplate = viewModel::deleteCustomTemplate
                                )
                            }

                            DrivecheckScreen.Editor -> {
                                val activeDraft = uiState.activeDraft
                                if (activeDraft != null) {
                                    InspectionEditorScreen(
                                        draft = activeDraft,
                                        currentStep = uiState.editorStep,
                                        selectedCategory = uiState.selectedCategory,
                                        pdfReportLayout = prefs.pdfReportLayout,
                                        isGeneratingPdf = uiState.isGeneratingPdf,
                                        mediaStorage = viewModel.mediaStorage,
                                        onBackToDashboard = viewModel::navigateToDashboard,
                                        onSelectStep = viewModel::setEditorStep,
                                        onSelectCategory = viewModel::setSelectedCategory,
                                        onSelectPdfLayout = viewModel::setPdfReportLayout,
                                        onUpdateDraft = viewModel::updateDraft,
                                        onUpdateCheckpointStatus = viewModel::updateCheckpointStatus,
                                        onUpdateCheckpointRemark = viewModel::updateCheckpointRemark,
                                        onMarkCategoryAllOk = viewModel::markCategoryAllOk,
                                        onAddCustomCheckpoint = viewModel::addCustomCheckpointToDraft,
                                        onSaveChecklistAsTemplate = viewModel::saveCurrentChecklistAsTemplate,
                                        onAddCheckpointPhotoFile = { key, file -> viewModel.addCheckpointPhotoFromFile(key, file) },
                                        onAddCheckpointPhotoUri = { key, uri -> viewModel.addCheckpointPhotoFromUri(key, uri) },
                                        onUpdateCheckpointPhotoRemark = viewModel::updateCheckpointPhotoRemark,
                                        onDeleteCheckpointPhoto = viewModel::removeCheckpointPhoto,
                                        onAddGeneralPhotoFile = viewModel::addGeneralPhotoFromFile,
                                        onAddGeneralPhotoUri = viewModel::addGeneralPhotoFromUri,
                                        onUpdateGeneralPhotoRemark = viewModel::updateGeneralPhotoRemark,
                                        onDeleteGeneralPhoto = viewModel::removeGeneralPhoto,
                                        onSaveSignature = viewModel::saveSignature,
                                        onClearSignature = viewModel::clearSignature,
                                        onFinalizeAndGeneratePdf = viewModel::finalizeAndGeneratePdf,
                                        onShowMessage = viewModel::showSnackbar
                                    )
                                } else {
                                    LaunchedEffect(Unit) { viewModel.navigateToDashboard() }
                                }
                            }

                            is DrivecheckScreen.ReportDetail -> {
                                val target = inspections.firstOrNull { it.id == screen.inspectionId }
                                    ?: uiState.activeReport?.takeIf { it.id == screen.inspectionId }
                                if (target != null) {
                                    ReportSummaryScreen(
                                        inspection = target,
                                        selectedPdfLayout = prefs.pdfReportLayout,
                                        isGeneratingPdf = uiState.isGeneratingPdf,
                                        onBack = viewModel::navigateToDashboard,
                                        onOpenPdf = { openPdf(target) },
                                        onSharePdf = { sharePdf(target) },
                                        onRegeneratePdf = { layout -> viewModel.regenerateReportPdf(target, layout) },
                                        onOpenCloudSync = { viewModel.setCloudSyncSheetVisible(true) }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { viewModel.navigateToDashboard() }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.showCloudSyncSheet) {
                val customTemplates = allTemplates.filter { !it.isBuiltIn }
                val pendingCount = inspections.count { it.syncStatus != SyncStatus.SYNCED } +
                    customTemplates.count { it.syncStatus != SyncStatus.SYNCED }
                val syncedCount = inspections.count { it.syncStatus == SyncStatus.SYNCED } +
                    customTemplates.count { it.syncStatus == SyncStatus.SYNCED }
                CloudSyncSheet(
                    currentUser = currentUser,
                    isOnline = isOnline,
                    pendingCount = pendingCount,
                    syncedCount = syncedCount,
                    isSyncing = uiState.isSyncing,
                    syncStatusMessage = uiState.syncStatusMessage,
                    onDismiss = { viewModel.setCloudSyncSheetVisible(false) },
                    onSyncNow = { viewModel.triggerCloudSync(silent = false) },
                    onBeforeSignOut = { viewModel.detachCloudListener() },
                    onAuthFeedback = { msg -> viewModel.showSnackbar(msg) }
                )
            }
        }
    }
}
