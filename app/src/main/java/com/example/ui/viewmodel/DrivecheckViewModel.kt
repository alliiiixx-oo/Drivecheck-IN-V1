package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.catalog.IndianCarCatalog
import com.example.data.catalog.PdiChecklistTemplate
import com.example.data.local.AppPreferences
import com.example.data.local.CrashRecoveryManager
import com.example.data.local.DrivecheckDatabase
import com.example.data.local.MediaStorageManager
import com.example.data.local.SessionRecoveryState
import com.example.data.local.TechnicianPrefs
import com.example.data.local.ThemePreference
import com.example.data.model.CheckStatus
import com.example.data.model.ChecklistTemplate
import com.example.data.model.ChecklistTemplateItem
import com.example.data.model.CheckpointItem
import com.example.data.model.InspectionStatus
import com.example.data.model.InspectionType
import com.example.data.model.PhotoAttachment
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.authStateFlow
import com.example.data.repository.InspectionRepository
import com.example.pdf.PdfReportLayout
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

sealed interface DrivecheckScreen {
    data object Dashboard : DrivecheckScreen
    data object Templates : DrivecheckScreen
    data object Editor : DrivecheckScreen
    data class ReportDetail(val inspectionId: String) : DrivecheckScreen
}

data class DrivecheckUiState(
    val currentScreen: DrivecheckScreen = DrivecheckScreen.Dashboard,
    val activeDraft: VehicleInspection? = null,
    val activeReport: VehicleInspection? = null,
    val selectedTemplateId: String = PdiChecklistTemplate.DEFAULT_STANDARD_TEMPLATE_ID,
    val editorStep: Int = 0,
    val selectedCategory: String = PdiChecklistTemplate.CAT_EXTERIOR,
    val isRestoringSession: Boolean = true,
    val isSyncing: Boolean = false,
    val isGeneratingPdf: Boolean = false,
    val showCloudSyncSheet: Boolean = false,
    val syncStatusMessage: String? = null,
    val snackbarMessage: String? = null
)

class DrivecheckViewModel(
    private val repository: InspectionRepository,
    private val appPreferences: AppPreferences,
    private val crashRecovery: CrashRecoveryManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DrivecheckUiState())
    val uiState: StateFlow<DrivecheckUiState> = _uiState.asStateFlow()

    val inspections: StateFlow<List<VehicleInspection>> = repository.allInspections
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val allTemplates: StateFlow<List<ChecklistTemplate>> = repository.allCustomTemplates
        .map { customList -> customList + PdiChecklistTemplate.builtInTemplates }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PdiChecklistTemplate.builtInTemplates
        )

    val isOnline: StateFlow<Boolean> = repository.connectivityObserver.isOnlineFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = repository.connectivityObserver.isCurrentlyOnline()
        )

    val currentUser: StateFlow<FirebaseUser?> = Firebase.auth.authStateFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = Firebase.auth.currentUser
        )

    val technicianPrefs: StateFlow<TechnicianPrefs> = appPreferences.prefsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TechnicianPrefs()
        )

    val mediaStorage: MediaStorageManager get() = repository.mediaStorage

    private var cloudObserverJob: Job? = null
    private var cloudTemplatesObserverJob: Job? = null
    private var debouncedAutoSaveJob: Job? = null

    init {
        crashRecovery.registerEmergencyFlush {
            flushPendingProgressBlocking()
        }
        restoreSessionOnStartup()
        observeConnectivityAndAuthForAutoSync()
    }

    private fun restoreSessionOnStartup() {
        viewModelScope.launch {
            try {
                val saved = crashRecovery.loadSession()
                when (saved.screenType) {
                    SessionRecoveryState.SCREEN_EDITOR -> {
                        val restoredDraft = if (saved.activeInspectionId.isNotBlank()) {
                            repository.getInspectionById(saved.activeInspectionId)
                        } else null

                        if (restoredDraft != null && restoredDraft.status == InspectionStatus.DRAFT) {
                            val validCategory = restoredDraft.checkpoints
                                .firstOrNull { it.category == saved.selectedCategory }?.category
                                ?: restoredDraft.checkpoints.firstOrNull()?.category
                                ?: PdiChecklistTemplate.CAT_EXTERIOR
                            _uiState.update {
                                it.copy(
                                    currentScreen = DrivecheckScreen.Editor,
                                    activeDraft = restoredDraft,
                                    activeReport = null,
                                    selectedTemplateId = saved.selectedTemplateId,
                                    editorStep = saved.editorStep.coerceIn(0, 3),
                                    selectedCategory = validCategory,
                                    isRestoringSession = false,
                                    snackbarMessage = "Restored in-progress PDI: ${restoredDraft.vehicleDisplayTitle}"
                                )
                            }
                            return@launch
                        } else if (restoredDraft != null && restoredDraft.status == InspectionStatus.SUBMITTED) {
                            _uiState.update {
                                it.copy(
                                    currentScreen = DrivecheckScreen.ReportDetail(restoredDraft.id),
                                    activeDraft = null,
                                    activeReport = restoredDraft,
                                    selectedTemplateId = saved.selectedTemplateId,
                                    isRestoringSession = false
                                )
                            }
                            return@launch
                        }
                    }

                    SessionRecoveryState.SCREEN_REPORT_DETAIL -> {
                        val restoredReport = if (saved.activeInspectionId.isNotBlank()) {
                            repository.getInspectionById(saved.activeInspectionId)
                        } else null

                        if (restoredReport != null) {
                            _uiState.update {
                                it.copy(
                                    currentScreen = DrivecheckScreen.ReportDetail(restoredReport.id),
                                    activeDraft = null,
                                    activeReport = restoredReport,
                                    selectedTemplateId = saved.selectedTemplateId,
                                    isRestoringSession = false
                                )
                            }
                            return@launch
                        }
                    }

                    SessionRecoveryState.SCREEN_TEMPLATES -> {
                        _uiState.update {
                            it.copy(
                                currentScreen = DrivecheckScreen.Templates,
                                selectedTemplateId = saved.selectedTemplateId,
                                isRestoringSession = false
                            )
                        }
                        return@launch
                    }
                }

                _uiState.update {
                    it.copy(
                        selectedTemplateId = saved.selectedTemplateId,
                        isRestoringSession = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not restore previous session cleanly", e)
                _uiState.update { it.copy(isRestoringSession = false) }
            }
        }
    }

    private fun buildCurrentSessionSnapshot(state: DrivecheckUiState = _uiState.value): SessionRecoveryState {
        return when (val screen = state.currentScreen) {
            DrivecheckScreen.Dashboard -> SessionRecoveryState(
                screenType = SessionRecoveryState.SCREEN_DASHBOARD,
                activeInspectionId = "",
                editorStep = 0,
                selectedCategory = state.selectedCategory,
                selectedTemplateId = state.selectedTemplateId
            )

            DrivecheckScreen.Templates -> SessionRecoveryState(
                screenType = SessionRecoveryState.SCREEN_TEMPLATES,
                activeInspectionId = "",
                editorStep = 0,
                selectedCategory = state.selectedCategory,
                selectedTemplateId = state.selectedTemplateId
            )

            DrivecheckScreen.Editor -> SessionRecoveryState(
                screenType = SessionRecoveryState.SCREEN_EDITOR,
                activeInspectionId = state.activeDraft?.id.orEmpty(),
                editorStep = state.editorStep,
                selectedCategory = state.selectedCategory,
                selectedTemplateId = state.selectedTemplateId
            )

            is DrivecheckScreen.ReportDetail -> SessionRecoveryState(
                screenType = SessionRecoveryState.SCREEN_REPORT_DETAIL,
                activeInspectionId = screen.inspectionId,
                editorStep = 0,
                selectedCategory = state.selectedCategory,
                selectedTemplateId = state.selectedTemplateId
            )
        }
    }

    private fun persistSessionSnapshot(synchronous: Boolean = false) {
        crashRecovery.saveSession(buildCurrentSessionSnapshot(), synchronous = synchronous)
    }

    fun flushPendingProgressAsync() {
        debouncedAutoSaveJob?.cancel()
        persistSessionSnapshot(synchronous = true)
        val draft = _uiState.value.activeDraft
        if (draft != null && draft.status == InspectionStatus.DRAFT) {
            viewModelScope.launch(NonCancellable) {
                try {
                    repository.saveDraftLocally(draft)
                    if (draft.inspectorName.isNotBlank() || draft.cityLocation.isNotBlank()) {
                        appPreferences.saveTechnicianDefaults(draft.inspectorName, draft.cityLocation)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Background draft flush failed", e)
                }
            }
        }
    }

    private fun flushPendingProgressBlocking() {
        persistSessionSnapshot(synchronous = true)
        val draft = _uiState.value.activeDraft ?: return
        if (draft.status != InspectionStatus.DRAFT) return
        try {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(1500L) {
                    repository.saveDraftLocally(draft)
                }
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Emergency blocking draft flush failed", e)
        }
    }

    override fun onCleared() {
        flushPendingProgressBlocking()
        crashRecovery.clearEmergencyFlush()
        super.onCleared()
    }

    private fun observeConnectivityAndAuthForAutoSync() {
        viewModelScope.launch {
            combine(isOnline, currentUser) { online, user -> online to user }
                .collectLatest { (online, user) ->
                    if (user != null) {
                        attachCloudListener(user.uid)
                        if (online) {
                            triggerCloudSync(silent = true)
                        }
                    } else {
                        detachCloudListener()
                    }
                }
        }
    }

    private fun attachCloudListener(userId: String) {
        if (userId.isBlank()) return
        cloudObserverJob?.cancel()
        cloudObserverJob = viewModelScope.launch {
            repository.observeCloudInspections(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Cloud observer error", root)
                    _uiState.update {
                        it.copy(syncStatusMessage = root.localizedMessage ?: "Cloud listener paused")
                    }
                }
                .collect { cloudRecords ->
                    repository.mergeCloudRecordsIntoLocal(cloudRecords)
                }
        }

        cloudTemplatesObserverJob?.cancel()
        cloudTemplatesObserverJob = viewModelScope.launch {
            repository.observeCloudTemplates(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Cloud template observer error", firestoreError ?: error)
                }
                .collect { cloudTemplates ->
                    repository.mergeCloudTemplatesIntoLocal(cloudTemplates)
                }
        }
    }

    fun detachCloudListener() {
        cloudObserverJob?.cancel()
        cloudObserverJob = null
        cloudTemplatesObserverJob?.cancel()
        cloudTemplatesObserverJob = null
    }

    fun triggerCloudSync(silent: Boolean = false) {
        if (Firebase.auth.currentUser == null) {
            if (!silent) {
                showSnackbar("Sign in with Google to enable automatic Cloud Sync.")
            }
            return
        }
        if (!isOnline.value) {
            if (!silent) {
                showSnackbar("Device is offline. Pending inspections will sync automatically once online.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                val syncedCount = repository.syncPendingToCloud()
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncStatusMessage = if (syncedCount > 0) {
                            "Synced $syncedCount report${if (syncedCount > 1) "s" else ""} to Cloud"
                        } else {
                            "All inspections up to date"
                        }
                    )
                }
                if (!silent) {
                    showSnackbar(
                        if (syncedCount > 0) "Synced $syncedCount inspection(s) to Cloud."
                        else "Cloud backup is already up to date."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSyncing = false, syncStatusMessage = "Sync retry queued")
                }
                if (!silent) {
                    showSnackbar("Cloud sync queued for retry: ${e.localizedMessage ?: "Network issue"}")
                }
            }
        }
    }

    fun openTemplatesScreen() {
        _uiState.update { it.copy(currentScreen = DrivecheckScreen.Templates) }
        persistSessionSnapshot()
    }

    fun selectTemplateForNewInspection(templateId: String) {
        _uiState.update { it.copy(selectedTemplateId = templateId) }
        persistSessionSnapshot()
        val chosen = allTemplates.value.firstOrNull { it.id == templateId }
        if (chosen != null) {
            showSnackbar("Active template: ${chosen.name} (${chosen.items.size} checks)")
        }
    }

    fun saveCustomTemplate(template: ChecklistTemplate) {
        viewModelScope.launch {
            val saved = repository.saveCustomTemplate(template)
            _uiState.update { it.copy(selectedTemplateId = saved.id) }
            persistSessionSnapshot()
            val syncSuffix = when (saved.syncStatus) {
                SyncStatus.SYNCED -> " & synced to Cloud."
                SyncStatus.PENDING_SYNC -> " (queued for Cloud sync)."
                else -> " offline."
            }
            showSnackbar("Saved template \"${saved.name}\"$syncSuffix")
        }
    }

    fun deleteCustomTemplate(template: ChecklistTemplate) {
        if (template.isBuiltIn) return
        viewModelScope.launch {
            repository.deleteCustomTemplate(template)
            _uiState.update { state ->
                val resetSelected = if (state.selectedTemplateId == template.id) {
                    PdiChecklistTemplate.DEFAULT_STANDARD_TEMPLATE_ID
                } else state.selectedTemplateId
                state.copy(selectedTemplateId = resetSelected)
            }
            persistSessionSnapshot()
            showSnackbar("Deleted template \"${template.name}\".")
        }
    }

    fun saveCurrentChecklistAsTemplate(name: String, carType: String, description: String) {
        val draft = _uiState.value.activeDraft ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            showSnackbar("Please enter a name for the template.")
            return
        }
        val templateItems = draft.checkpoints.map { item ->
            ChecklistTemplateItem(
                key = item.key,
                category = item.category,
                title = item.title,
                guidance = item.guidance
            )
        }
        if (templateItems.isEmpty()) {
            showSnackbar("Checklist has no items to save.")
            return
        }
        val newTemplate = ChecklistTemplate(
            name = cleanName.take(80),
            carType = carType.ifBlank { "General" }.take(40),
            description = description.trim().take(300),
            items = templateItems,
            isBuiltIn = false
        )
        saveCustomTemplate(newTemplate)
    }

    fun addCustomCheckpointToDraft(category: String, title: String, guidance: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val targetCat = category.ifBlank { PdiChecklistTemplate.CAT_EXTERIOR }
        val newKey = "custom_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val newCheckpoint = CheckpointItem(
            key = newKey,
            category = targetCat,
            title = cleanTitle.take(100),
            guidance = guidance.trim().take(240),
            status = CheckStatus.PENDING,
            remark = "",
            photos = emptyList()
        )
        updateDraft { draft ->
            if (draft.checkpoints.size >= 100) draft
            else draft.copy(checkpoints = draft.checkpoints + newCheckpoint)
        }
        _uiState.update { it.copy(selectedCategory = targetCat) }
        persistSessionSnapshot()
        persistCurrentDraft()
        showSnackbar("Added custom check \"$cleanTitle\" to $targetCat.")
    }

    fun startNewInspection(type: InspectionType, explicitTemplate: ChecklistTemplate? = null) {
        val prefs = technicianPrefs.value
        val defaultOwnership = if (type == InspectionType.NEW_CAR) {
            IndianCarCatalog.ownershipOptionsNew.first()
        } else {
            IndianCarCatalog.ownershipOptionsPreOwned.first()
        }
        val chosenTemplate = explicitTemplate
            ?: allTemplates.value.firstOrNull { it.id == _uiState.value.selectedTemplateId }
            ?: PdiChecklistTemplate.builtInTemplates.first()
        val templateCheckpoints = chosenTemplate.toFreshCheckpoints()
            .ifEmpty { PdiChecklistTemplate.createDefaultCheckpoints() }
        val firstCategory = templateCheckpoints.firstOrNull()?.category ?: PdiChecklistTemplate.CAT_EXTERIOR

        val freshDraft = VehicleInspection(
            inspectionType = type,
            status = InspectionStatus.DRAFT,
            syncStatus = SyncStatus.LOCAL_ONLY,
            ownershipType = defaultOwnership,
            inspectorName = prefs.defaultInspectorName.ifBlank { currentUser.value?.displayName.orEmpty() },
            cityLocation = prefs.defaultCity,
            checkpoints = templateCheckpoints
        )
        viewModelScope.launch {
            val saved = repository.saveDraftLocally(freshDraft)
            _uiState.update {
                it.copy(
                    currentScreen = DrivecheckScreen.Editor,
                    activeDraft = saved,
                    activeReport = null,
                    selectedTemplateId = chosenTemplate.id,
                    editorStep = 0,
                    selectedCategory = firstCategory
                )
            }
            persistSessionSnapshot(synchronous = true)
        }
    }

    fun openInspection(inspection: VehicleInspection) {
        if (inspection.status == InspectionStatus.SUBMITTED) {
            _uiState.update {
                it.copy(
                    currentScreen = DrivecheckScreen.ReportDetail(inspection.id),
                    activeDraft = null,
                    activeReport = inspection
                )
            }
        } else {
            val firstCategory = inspection.checkpoints.firstOrNull()?.category ?: PdiChecklistTemplate.CAT_EXTERIOR
            _uiState.update {
                it.copy(
                    currentScreen = DrivecheckScreen.Editor,
                    activeDraft = inspection,
                    activeReport = null,
                    editorStep = 0,
                    selectedCategory = firstCategory
                )
            }
        }
        persistSessionSnapshot(synchronous = true)
    }

    fun navigateToDashboard() {
        debouncedAutoSaveJob?.cancel()
        val draft = _uiState.value.activeDraft
        if (draft != null && draft.status == InspectionStatus.DRAFT) {
            viewModelScope.launch(NonCancellable) {
                repository.saveDraftLocally(draft)
            }
        }
        _uiState.update {
            it.copy(
                currentScreen = DrivecheckScreen.Dashboard,
                activeDraft = null,
                activeReport = null
            )
        }
        persistSessionSnapshot(synchronous = true)
    }

    fun setEditorStep(step: Int) {
        _uiState.update { it.copy(editorStep = step.coerceIn(0, 3)) }
        persistSessionSnapshot()
        persistCurrentDraft()
    }

    fun setSelectedCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
        persistSessionSnapshot()
    }

    fun updateDraft(transform: (VehicleInspection) -> VehicleInspection) {
        _uiState.update { state ->
            val current = state.activeDraft ?: return@update state
            state.copy(activeDraft = transform(current).copy(updatedAtEpochMs = System.currentTimeMillis()))
        }
        scheduleDebouncedDraftSave()
    }

    private fun scheduleDebouncedDraftSave() {
        debouncedAutoSaveJob?.cancel()
        debouncedAutoSaveJob = viewModelScope.launch {
            delay(250L)
            val draft = _uiState.value.activeDraft ?: return@launch
            if (draft.status == InspectionStatus.DRAFT) {
                repository.saveDraftLocally(draft)
                if (draft.inspectorName.isNotBlank() || draft.cityLocation.isNotBlank()) {
                    appPreferences.saveTechnicianDefaults(draft.inspectorName, draft.cityLocation)
                }
            }
        }
    }

    fun persistCurrentDraft() {
        debouncedAutoSaveJob?.cancel()
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch(NonCancellable) {
            repository.saveDraftLocally(draft)
            if (draft.inspectorName.isNotBlank() || draft.cityLocation.isNotBlank()) {
                appPreferences.saveTechnicianDefaults(draft.inspectorName, draft.cityLocation)
            }
        }
    }

    fun updateCheckpointStatus(key: String, status: CheckStatus) {
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.key == key) item.copy(status = status) else item
                }
            )
        }
        persistCurrentDraft()
    }

    fun updateCheckpointRemark(key: String, remark: String) {
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.key == key) item.copy(remark = remark) else item
                }
            )
        }
    }

    fun markCategoryAllOk(category: String) {
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.category == category && item.status == CheckStatus.PENDING) {
                        item.copy(status = CheckStatus.OK)
                    } else item
                }
            )
        }
        persistCurrentDraft()
        showSnackbar("Marked remaining items in $category as OK.")
    }

    fun addCheckpointPhotoFromFile(checkpointKey: String, tempFile: File, initialRemark: String = "") {
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch {
            val savedPath = repository.mediaStorage.importAndCompressFile(draft.id, tempFile)
            if (savedPath != null) {
                attachPhotoToCheckpoint(checkpointKey, savedPath, initialRemark)
            } else {
                showSnackbar("Could not save captured photo.")
            }
        }
    }

    fun addCheckpointPhotoFromUri(checkpointKey: String, uri: Uri, initialRemark: String = "") {
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch {
            val savedPath = repository.mediaStorage.importAndCompressImage(draft.id, uri)
            if (savedPath != null) {
                attachPhotoToCheckpoint(checkpointKey, savedPath, initialRemark)
            } else {
                showSnackbar("Could not import selected photo.")
            }
        }
    }

    private fun attachPhotoToCheckpoint(checkpointKey: String, filePath: String, remark: String) {
        val attachment = PhotoAttachment(filePath = filePath, remark = remark)
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.key == checkpointKey) item.copy(photos = item.photos + attachment) else item
                }
            )
        }
        persistCurrentDraft()
    }

    fun updateCheckpointPhotoRemark(checkpointKey: String, photoId: String, newRemark: String) {
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.key == checkpointKey) {
                        item.copy(
                            photos = item.photos.map { p ->
                                if (p.id == photoId) p.copy(remark = newRemark) else p
                            }
                        )
                    } else item
                }
            )
        }
        persistCurrentDraft()
    }

    fun removeCheckpointPhoto(checkpointKey: String, photoId: String) {
        updateDraft { draft ->
            draft.copy(
                checkpoints = draft.checkpoints.map { item ->
                    if (item.key == checkpointKey) {
                        item.copy(photos = item.photos.filterNot { it.id == photoId })
                    } else item
                }
            )
        }
        persistCurrentDraft()
    }

    fun addGeneralPhotoFromFile(tempFile: File, initialRemark: String) {
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch {
            val savedPath = repository.mediaStorage.importAndCompressFile(draft.id, tempFile)
            if (savedPath != null) {
                val attachment = PhotoAttachment(filePath = savedPath, remark = initialRemark)
                updateDraft { it.copy(generalPhotos = it.generalPhotos + attachment) }
                persistCurrentDraft()
            } else {
                showSnackbar("Could not save captured photo.")
            }
        }
    }

    fun addGeneralPhotoFromUri(uri: Uri, initialRemark: String) {
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch {
            val savedPath = repository.mediaStorage.importAndCompressImage(draft.id, uri)
            if (savedPath != null) {
                val attachment = PhotoAttachment(filePath = savedPath, remark = initialRemark)
                updateDraft { it.copy(generalPhotos = it.generalPhotos + attachment) }
                persistCurrentDraft()
            } else {
                showSnackbar("Could not import selected photo.")
            }
        }
    }

    fun updateGeneralPhotoRemark(photoId: String, newRemark: String) {
        updateDraft { draft ->
            draft.copy(
                generalPhotos = draft.generalPhotos.map { p ->
                    if (p.id == photoId) p.copy(remark = newRemark) else p
                }
            )
        }
        persistCurrentDraft()
    }

    fun removeGeneralPhoto(photoId: String) {
        updateDraft { draft ->
            draft.copy(generalPhotos = draft.generalPhotos.filterNot { it.id == photoId })
        }
        persistCurrentDraft()
    }

    fun saveSignature(isInspector: Boolean, bitmap: Bitmap) {
        val draft = _uiState.value.activeDraft ?: return
        viewModelScope.launch {
            val roleKey = if (isInspector) "inspector" else "client"
            val path = repository.mediaStorage.saveSignatureBitmap(draft.id, roleKey, bitmap)
            if (path != null) {
                updateDraft { current ->
                    if (isInspector) current.copy(inspectorSignaturePath = path)
                    else current.copy(clientSignaturePath = path)
                }
                persistCurrentDraft()
            } else {
                showSnackbar("Failed to save signature.")
            }
        }
    }

    fun clearSignature(isInspector: Boolean) {
        updateDraft { current ->
            if (isInspector) current.copy(inspectorSignaturePath = "")
            else current.copy(clientSignaturePath = "")
        }
        persistCurrentDraft()
    }

    fun finalizeAndGeneratePdf() {
        val draft = _uiState.value.activeDraft ?: return
        if (draft.brand.isBlank() || draft.model.isBlank()) {
            showSnackbar("Please select the vehicle brand and model before finalizing.")
            setEditorStep(0)
            return
        }
        if (draft.inspectorName.isBlank()) {
            showSnackbar("Please enter the Inspector Name so it appears clearly on the PDF report.")
            setEditorStep(0)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingPdf = true) }
            try {
                val chosenLayout = technicianPrefs.value.pdfReportLayout
                appPreferences.saveTechnicianDefaults(draft.inspectorName, draft.cityLocation)
                val outcome = repository.finalizeAndSubmitInspection(draft, chosenLayout)
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        activeDraft = null,
                        activeReport = outcome.inspection,
                        currentScreen = DrivecheckScreen.ReportDetail(outcome.inspection.id),
                        snackbarMessage = outcome.syncMessage
                    )
                }
                persistSessionSnapshot(synchronous = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to finalize inspection PDF", e)
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        snackbarMessage = "PDF generation failed: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun setPdfReportLayout(layout: PdfReportLayout) {
        viewModelScope.launch {
            appPreferences.setPdfReportLayout(layout)
        }
    }

    fun regenerateReportPdf(
        inspection: VehicleInspection,
        explicitLayout: PdfReportLayout? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingPdf = true) }
            try {
                val chosenLayout = explicitLayout ?: technicianPrefs.value.pdfReportLayout
                if (explicitLayout != null) {
                    appPreferences.setPdfReportLayout(explicitLayout)
                }
                val (updated, pdfResult) = repository.regeneratePdf(inspection, chosenLayout)
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        activeReport = if (it.activeReport?.id == updated.id) updated else it.activeReport,
                        snackbarMessage = "${chosenLayout.displayLabel} PDF generated (${pdfResult.fileName})."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        snackbarMessage = "Could not regenerate PDF: ${e.localizedMessage ?: "Error"}"
                    )
                }
            }
        }
    }

    fun deleteInspection(inspection: VehicleInspection) {
        viewModelScope.launch {
            repository.deleteInspection(inspection)
            if ((_uiState.value.currentScreen as? DrivecheckScreen.ReportDetail)?.inspectionId == inspection.id) {
                _uiState.update {
                    it.copy(
                        currentScreen = DrivecheckScreen.Dashboard,
                        activeReport = null
                    )
                }
                persistSessionSnapshot(synchronous = true)
            }
            showSnackbar("Deleted inspection for ${inspection.vehicleDisplayTitle}.")
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            val next = if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
            appPreferences.setThemePreference(next)
        }
    }

    fun setCloudSyncSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCloudSyncSheet = visible) }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        private const val TAG = "DrivecheckVM"

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                } as Application
                val db = DrivecheckDatabase.getInstance(app)
                val cloudSync = CloudSyncRepository(app)
                val mediaStorage = MediaStorageManager(app)
                val connectivity = ConnectivityObserver(app)
                val repo = InspectionRepository(
                    context = app,
                    dao = db.inspectionDao(),
                    templateDao = db.checklistTemplateDao(),
                    cloudSync = cloudSync,
                    mediaStorage = mediaStorage,
                    connectivityObserver = connectivity
                )
                return DrivecheckViewModel(
                    repository = repo,
                    appPreferences = AppPreferences(app),
                    crashRecovery = CrashRecoveryManager(app)
                ) as T
            }
        }
    }
}
