package com.example.data.repository

import android.content.Context
import com.example.data.local.ChecklistTemplateDao
import com.example.data.local.InspectionDao
import com.example.data.local.MediaStorageManager
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.ChecklistTemplate
import com.example.data.model.CloudChecklistTemplate
import com.example.data.model.CloudInspectionRecord
import com.example.data.model.InspectionStatus
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.ConnectivityObserver
import com.example.pdf.GeneratedPdfResult
import com.example.pdf.InspectionPdfGenerator
import com.example.pdf.PdfReportLayout
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SubmissionOutcome(
    val inspection: VehicleInspection,
    val pdfResult: GeneratedPdfResult,
    val cloudSyncedImmediately: Boolean,
    val syncMessage: String
)

class InspectionRepository(
    private val context: Context,
    private val dao: InspectionDao,
    private val templateDao: ChecklistTemplateDao,
    private val cloudSync: CloudSyncRepository,
    val mediaStorage: MediaStorageManager,
    val connectivityObserver: ConnectivityObserver
) {
    val allInspections: Flow<List<VehicleInspection>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val allCustomTemplates: Flow<List<ChecklistTemplate>> = templateDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getInspectionById(id: String): VehicleInspection? {
        return dao.getById(id)?.toDomain()
    }

    suspend fun saveDraftLocally(inspection: VehicleInspection): VehicleInspection {
        val now = System.currentTimeMillis()
        val pendingSync = if (Firebase.auth.currentUser != null) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY
        val updated = inspection.copy(
            status = InspectionStatus.DRAFT,
            syncStatus = pendingSync,
            updatedAtEpochMs = now
        )
        dao.upsert(updated.toEntity())
        return updated
    }

    suspend fun finalizeAndSubmitInspection(
        inspection: VehicleInspection,
        layout: PdfReportLayout = PdfReportLayout.DETAILED
    ): SubmissionOutcome {
        val now = System.currentTimeMillis()
        val finalizedBase = inspection.copy(
            status = InspectionStatus.SUBMITTED,
            inspectedAtEpochMs = now,
            updatedAtEpochMs = now
        )

        // 1. Always generate and auto-save professional PDF locally first (works 100% offline!)
        val pdfResult = InspectionPdfGenerator.generateInspectionPdfReport(
            context = context,
            inspection = finalizedBase,
            mediaStorageManager = mediaStorage,
            layout = layout
        )

        val readyToSave = finalizedBase.copy(
            pdfFilePath = pdfResult.file.absolutePath,
            pdfFileName = pdfResult.fileName,
            syncStatus = SyncStatus.PENDING_SYNC
        )

        // 2. Save immediately to offline Room DB
        dao.upsert(readyToSave.toEntity())

        // 3. Auto-sync to Firebase Cloud immediately if online and signed in
        val isSignedIn = Firebase.auth.currentUser != null
        val isOnline = connectivityObserver.isCurrentlyOnline()

        return if (isSignedIn && isOnline) {
            val pushResult = cloudSync.pushInspection(readyToSave)
            if (pushResult.isSuccess) {
                val synced = readyToSave.copy(syncStatus = SyncStatus.SYNCED)
                dao.upsert(synced.toEntity())
                SubmissionOutcome(
                    inspection = synced,
                    pdfResult = pdfResult,
                    cloudSyncedImmediately = true,
                    syncMessage = "${layout.displayLabel} PDF saved locally & synced to Cloud."
                )
            } else {
                val retryState = readyToSave.copy(syncStatus = SyncStatus.SYNC_ERROR)
                dao.upsert(retryState.toEntity())
                SubmissionOutcome(
                    inspection = retryState,
                    pdfResult = pdfResult,
                    cloudSyncedImmediately = false,
                    syncMessage = "${layout.displayLabel} PDF saved locally. Cloud sync queued for retry."
                )
            }
        } else {
            val status = if (isSignedIn) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY
            val offlineSaved = readyToSave.copy(syncStatus = status)
            dao.upsert(offlineSaved.toEntity())
            val msg = if (!isSignedIn) {
                "${layout.displayLabel} PDF saved locally & Downloads. Sign in anytime to auto-sync."
            } else {
                "Offline mode: ${layout.displayLabel} PDF saved locally. Will auto-sync when online."
            }
            SubmissionOutcome(
                inspection = offlineSaved,
                pdfResult = pdfResult,
                cloudSyncedImmediately = false,
                syncMessage = msg
            )
        }
    }

    suspend fun regeneratePdf(
        inspection: VehicleInspection,
        layout: PdfReportLayout = PdfReportLayout.DETAILED
    ): Pair<VehicleInspection, GeneratedPdfResult> {
        val pdfResult = InspectionPdfGenerator.generateInspectionPdfReport(
            context = context,
            inspection = inspection,
            mediaStorageManager = mediaStorage,
            layout = layout
        )
        val updated = inspection.copy(
            pdfFilePath = pdfResult.file.absolutePath,
            pdfFileName = pdfResult.fileName,
            updatedAtEpochMs = System.currentTimeMillis(),
            syncStatus = if (Firebase.auth.currentUser != null) SyncStatus.PENDING_SYNC else inspection.syncStatus
        )
        dao.upsert(updated.toEntity())
        if (Firebase.auth.currentUser != null && connectivityObserver.isCurrentlyOnline()) {
            val push = cloudSync.pushInspection(updated)
            if (push.isSuccess) {
                dao.updateSyncStatus(updated.id, SyncStatus.SYNCED.name)
                return updated.copy(syncStatus = SyncStatus.SYNCED) to pdfResult
            }
        }
        return updated to pdfResult
    }

    suspend fun saveCustomTemplate(template: ChecklistTemplate): ChecklistTemplate {
        val now = System.currentTimeMillis()
        val isSignedIn = Firebase.auth.currentUser != null
        val initialSync = if (isSignedIn) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY
        val prepared = template.copy(
            isBuiltIn = false,
            syncStatus = initialSync,
            updatedAtEpochMs = now
        )
        templateDao.upsert(prepared.toEntity())

        if (isSignedIn && connectivityObserver.isCurrentlyOnline()) {
            val pushResult = cloudSync.pushTemplate(prepared)
            return if (pushResult.isSuccess) {
                val synced = prepared.copy(syncStatus = SyncStatus.SYNCED)
                templateDao.upsert(synced.toEntity())
                synced
            } else {
                val retry = prepared.copy(syncStatus = SyncStatus.SYNC_ERROR)
                templateDao.upsert(retry.toEntity())
                retry
            }
        }
        return prepared
    }

    suspend fun deleteCustomTemplate(template: ChecklistTemplate) {
        if (template.isBuiltIn) return
        templateDao.deleteById(template.id)
        if (Firebase.auth.currentUser != null && connectivityObserver.isCurrentlyOnline()) {
            cloudSync.deleteCloudTemplate(template.id)
        }
    }

    suspend fun syncPendingToCloud(): Int {
        if (Firebase.auth.currentUser == null || !connectivityObserver.isCurrentlyOnline()) {
            return 0
        }
        var syncedCount = 0

        val unsyncedInspections = dao.getUnsyncedInspections()
        for (entity in unsyncedInspections) {
            val domain = entity.toDomain()
            val result = cloudSync.pushInspection(domain)
            if (result.isSuccess) {
                dao.updateSyncStatus(domain.id, SyncStatus.SYNCED.name)
                syncedCount++
            } else {
                dao.updateSyncStatus(domain.id, SyncStatus.SYNC_ERROR.name)
            }
        }

        val unsyncedTemplates = templateDao.getUnsyncedTemplates()
        for (entity in unsyncedTemplates) {
            val domain = entity.toDomain()
            val result = cloudSync.pushTemplate(domain)
            if (result.isSuccess) {
                templateDao.updateSyncStatus(domain.id, SyncStatus.SYNCED.name)
                syncedCount++
            } else {
                templateDao.updateSyncStatus(domain.id, SyncStatus.SYNC_ERROR.name)
            }
        }

        return syncedCount
    }

    fun observeCloudInspections(userId: String): Flow<List<CloudInspectionRecord>> {
        return cloudSync.observeCloudInspections(userId)
    }

    fun observeCloudTemplates(userId: String): Flow<List<CloudChecklistTemplate>> {
        return cloudSync.observeCloudTemplates(userId)
    }

    suspend fun mergeCloudRecordsIntoLocal(records: List<CloudInspectionRecord>) {
        for (record in records) {
            val cloudDomain = record.toDomainModel()
            val existingLocal = dao.getById(cloudDomain.id)?.toDomain()
            if (existingLocal == null) {
                dao.upsert(cloudDomain.toEntity())
            } else if (existingLocal.syncStatus == SyncStatus.SYNCED &&
                cloudDomain.updatedAtEpochMs > existingLocal.updatedAtEpochMs
            ) {
                // Keep local photo paths, signatures, and local PDF path intact while updating cloud metadata
                val merged = cloudDomain.copy(
                    checkpoints = existingLocal.checkpoints.ifEmpty { cloudDomain.checkpoints },
                    generalPhotos = existingLocal.generalPhotos.ifEmpty { cloudDomain.generalPhotos },
                    inspectorSignaturePath = existingLocal.inspectorSignaturePath,
                    clientSignaturePath = existingLocal.clientSignaturePath,
                    pdfFilePath = existingLocal.pdfFilePath,
                    pdfFileName = cloudDomain.pdfFileName.ifBlank { existingLocal.pdfFileName }
                )
                dao.upsert(merged.toEntity())
            }
        }
    }

    suspend fun mergeCloudTemplatesIntoLocal(records: List<CloudChecklistTemplate>) {
        for (record in records) {
            val cloudTemplate = record.toDomainModel()
            val existingLocal = templateDao.getById(cloudTemplate.id)?.toDomain()
            if (existingLocal == null) {
                templateDao.upsert(cloudTemplate.toEntity())
            } else if (existingLocal.syncStatus == SyncStatus.SYNCED &&
                cloudTemplate.updatedAtEpochMs > existingLocal.updatedAtEpochMs
            ) {
                templateDao.upsert(cloudTemplate.toEntity())
            }
        }
    }

    suspend fun deleteInspection(inspection: VehicleInspection) {
        dao.deleteById(inspection.id)
        mediaStorage.deleteInspectionMedia(inspection.id, inspection.pdfFilePath)
        if (Firebase.auth.currentUser != null && connectivityObserver.isCurrentlyOnline()) {
            cloudSync.deleteCloudInspection(inspection.id)
        }
    }
}
