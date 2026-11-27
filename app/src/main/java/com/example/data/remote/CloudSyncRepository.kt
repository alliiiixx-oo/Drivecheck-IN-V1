package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.ChecklistTemplate
import com.example.data.model.CloudChecklistTemplate
import com.example.data.model.CloudInspectionRecord
import com.example.data.model.InspectionStatus
import com.example.data.model.VehicleInspection
import com.example.data.model.toCloudCreateMap
import com.example.data.model.toCloudDraftUpdateMap
import com.example.data.model.toCloudUpdateMap
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Cloud Sync.")
        }
        return uid
    }

    private fun sanitizeDocId(rawId: String, fallback: String = "pdi_01"): String {
        return rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { fallback }
    }

    fun observeCloudInspections(userId: String): Flow<List<CloudInspectionRecord>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/inspections"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("inspections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudInspectionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushInspection(inspection: VehicleInspection): Result<Unit> {
        val safeDocId = sanitizeDocId(inspection.id)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inspections/$safeDocId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("inspections")
                .document(safeDocId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = inspection.copy(id = safeDocId).toCloudCreateMap(uid)
                docRef.set(createPayload).await()
            } else {
                val existingStatus = existingSnap.getString("status") ?: InspectionStatus.DRAFT.name
                if (existingStatus == InspectionStatus.SUBMITTED.name) {
                    // Terminal SUBMITTED record in rules only permits updating pdfFileName + updatedAt
                    docRef.update(
                        mapOf(
                            "pdfFileName" to inspection.pdfFileName.take(200),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val updatePayload = inspection.copy(id = safeDocId).toCloudDraftUpdateMap()
                    docRef.update(updatePayload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudInspection(inspectionId: String): Result<Unit> {
        val safeDocId = sanitizeDocId(inspectionId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inspections/$safeDocId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("inspections")
                .document(safeDocId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCloudTemplates(userId: String): Flow<List<CloudChecklistTemplate>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/checklist_templates"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("checklist_templates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudChecklistTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushTemplate(template: ChecklistTemplate): Result<Unit> {
        val safeDocId = sanitizeDocId(template.id, fallback = "tpl_01")
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checklist_templates/$safeDocId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("checklist_templates")
                .document(safeDocId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = template.copy(id = safeDocId).toCloudCreateMap(uid)
                docRef.set(createPayload).await()
            } else {
                val updatePayload = template.copy(id = safeDocId).toCloudUpdateMap()
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudTemplate(templateId: String): Result<Unit> {
        val safeDocId = sanitizeDocId(templateId, fallback = "tpl_01")
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checklist_templates/$safeDocId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("checklist_templates")
                .document(safeDocId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
