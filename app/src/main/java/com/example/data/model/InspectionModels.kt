package com.example.data.model

import androidx.annotation.Keep
import com.example.data.catalog.PdiChecklistTemplate
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class InspectionType(val displayLabel: String) {
    NEW_CAR("New Car PDI"),
    PRE_OWNED("Pre-Owned PDI");

    companion object {
        fun fromRaw(raw: String?): InspectionType =
            entries.firstOrNull { it.name == raw } ?: PRE_OWNED
    }
}

enum class InspectionStatus(val displayLabel: String) {
    DRAFT("Draft"),
    SUBMITTED("Submitted");

    companion object {
        fun fromRaw(raw: String?): InspectionStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class SyncStatus(val displayLabel: String) {
    LOCAL_ONLY("Local Offline"),
    PENDING_SYNC("Pending Sync"),
    SYNCED("Cloud Synced"),
    SYNC_ERROR("Sync Retry");

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: LOCAL_ONLY
    }
}

enum class CheckStatus(val label: String) {
    PENDING("Pending"),
    OK("OK"),
    MINOR("Minor"),
    DEFECT("Defect"),
    NA("N/A");

    companion object {
        fun fromRaw(raw: String?): CheckStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

data class PhotoAttachment(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String = "",
    val remark: String = "",
    val capturedAtEpochMs: Long = System.currentTimeMillis()
)

data class CheckpointItem(
    val key: String,
    val category: String,
    val title: String,
    val guidance: String = "",
    val status: CheckStatus = CheckStatus.PENDING,
    val remark: String = "",
    val photos: List<PhotoAttachment> = emptyList()
)

data class VehicleInspection(
    val id: String = "pdi_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
    val inspectionType: InspectionType = InspectionType.PRE_OWNED,
    val status: InspectionStatus = InspectionStatus.DRAFT,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val brand: String = "Maruti Suzuki",
    val model: String = "Swift",
    val variant: String = "",
    val fuelType: String = "Petrol",
    val transmission: String = "Manual",
    val manufacturingYear: Int = 2024,
    val odometerKm: Int = 0,
    val registrationNumber: String = "",
    val vinChassisNumber: String = "",
    val color: String = "White",
    val ownershipType: String = "1st Owner",
    val dealerOrSellerName: String = "",
    val cityLocation: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val inspectorName: String = "",
    val overallRemarks: String = "",
    val checkpoints: List<CheckpointItem> = PdiChecklistTemplate.createDefaultCheckpoints(),
    val generalPhotos: List<PhotoAttachment> = emptyList(),
    val inspectorSignaturePath: String = "",
    val clientSignaturePath: String = "",
    val pdfFilePath: String = "",
    val pdfFileName: String = "",
    val inspectedAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val okCount: Int get() = checkpoints.count { it.status == CheckStatus.OK }
    val minorCount: Int get() = checkpoints.count { it.status == CheckStatus.MINOR }
    val defectCount: Int get() = checkpoints.count { it.status == CheckStatus.DEFECT }
    val naCount: Int get() = checkpoints.count { it.status == CheckStatus.NA }
    val checkedCount: Int get() = checkpoints.count { it.status != CheckStatus.PENDING }
    val totalPhotosCount: Int get() = generalPhotos.size + checkpoints.sumOf { it.photos.size }

    val defectsAndMinorItems: List<CheckpointItem>
        get() = checkpoints.filter { it.status == CheckStatus.DEFECT || it.status == CheckStatus.MINOR }

    val overallScore: Int
        get() {
            val scoredItems = okCount + minorCount + defectCount
            if (scoredItems == 0) return 100
            val rawScore = ((okCount * 100.0) + (minorCount * 60.0)) / scoredItems
            return rawScore.toInt().coerceIn(0, 100)
        }

    val recommendationLabel: String
        get() = when {
            defectCount >= 3 || overallScore < 65 -> "MAJOR DEFECTS FOUND"
            defectCount > 0 || minorCount >= 3 || overallScore < 85 -> "MINOR ATTENTION NEEDED"
            else -> "RECOMMENDED FOR DELIVERY"
        }

    val vehicleDisplayTitle: String
        get() = buildString {
            append(brand.ifBlank { "Vehicle" })
            if (model.isNotBlank()) {
                append(" ")
                append(model)
            }
            if (variant.isNotBlank()) {
                append(" ")
                append(variant)
            }
        }
}

@Keep
@IgnoreExtraProperties
data class CloudInspectionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: String = "",
    val inspectionType: String = InspectionType.PRE_OWNED.name,
    val status: String = InspectionStatus.DRAFT.name,
    val brand: String = "",
    val model: String = "",
    val variant: String = "",
    val fuelType: String = "Petrol",
    val transmission: String = "Manual",
    val manufacturingYear: Long = 2024L,
    val odometerKm: Long = 0L,
    val registrationNumber: String = "",
    val vinChassisNumber: String = "",
    val color: String = "",
    val ownershipType: String = "",
    val dealerOrSellerName: String = "",
    val cityLocation: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val inspectorName: String = "",
    val overallRemarks: String = "",
    val overallScore: Long = 100L,
    val okCount: Long = 0L,
    val minorCount: Long = 0L,
    val defectCount: Long = 0L,
    val totalPhotosCount: Long = 0L,
    val checkpointSummaries: List<Map<String, Any>> = emptyList(),
    val generalPhotoRemarks: List<String> = emptyList(),
    val inspectorSigned: Boolean = false,
    val clientSigned: Boolean = false,
    val pdfFileName: String = "",
    val inspectedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomainModel(): VehicleInspection {
        val baseTemplate = PdiChecklistTemplate.createDefaultCheckpoints().associateBy { it.key }
        val restoredCheckpoints = if (checkpointSummaries.isEmpty()) {
            PdiChecklistTemplate.createDefaultCheckpoints()
        } else {
            checkpointSummaries.mapIndexed { index, cloudMap ->
                val key = (cloudMap["key"] as? String).orEmpty().ifBlank { "cp_$index" }
                val defaultMatch = baseTemplate[key]
                val photoRemarks = (cloudMap["photoRemarks"] as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?: emptyList()
                CheckpointItem(
                    key = key,
                    category = (cloudMap["category"] as? String).orEmpty()
                        .ifBlank { defaultMatch?.category ?: PdiChecklistTemplate.CAT_EXTERIOR },
                    title = (cloudMap["title"] as? String).orEmpty()
                        .ifBlank { defaultMatch?.title ?: "Checkpoint ${index + 1}" },
                    guidance = defaultMatch?.guidance.orEmpty(),
                    status = CheckStatus.fromRaw(cloudMap["status"] as? String),
                    remark = (cloudMap["remark"] as? String).orEmpty(),
                    photos = photoRemarks.mapIndexed { idx, caption ->
                        PhotoAttachment(
                            id = "${localId}_${key}_cloud_$idx",
                            filePath = "",
                            remark = caption,
                            capturedAtEpochMs = inspectedAtEpochMs
                        )
                    }
                )
            }
        }
        val safeLocalId = localId.ifBlank { id.ifBlank { "pdi_${System.currentTimeMillis()}" } }
        return VehicleInspection(
            id = safeLocalId,
            inspectionType = InspectionType.fromRaw(inspectionType),
            status = InspectionStatus.fromRaw(status),
            syncStatus = SyncStatus.SYNCED,
            brand = brand.ifBlank { "Maruti Suzuki" },
            model = model.ifBlank { "Swift" },
            variant = variant,
            fuelType = fuelType.ifBlank { "Petrol" },
            transmission = transmission.ifBlank { "Manual" },
            manufacturingYear = manufacturingYear.toInt().coerceIn(1980, 2035),
            odometerKm = odometerKm.toInt().coerceAtLeast(0),
            registrationNumber = registrationNumber,
            vinChassisNumber = vinChassisNumber,
            color = color,
            ownershipType = ownershipType,
            dealerOrSellerName = dealerOrSellerName,
            cityLocation = cityLocation,
            clientName = clientName,
            clientPhone = clientPhone,
            inspectorName = inspectorName,
            overallRemarks = overallRemarks,
            checkpoints = restoredCheckpoints,
            generalPhotos = generalPhotoRemarks.mapIndexed { idx, caption ->
                PhotoAttachment(
                    id = "${safeLocalId}_gen_cloud_$idx",
                    filePath = "",
                    remark = caption,
                    capturedAtEpochMs = inspectedAtEpochMs
                )
            },
            inspectorSignaturePath = "",
            clientSignaturePath = "",
            pdfFilePath = "",
            pdfFileName = pdfFileName,
            inspectedAtEpochMs = if (inspectedAtEpochMs > 0L) inspectedAtEpochMs else System.currentTimeMillis(),
            updatedAtEpochMs = updatedAt?.toDate()?.time ?: inspectedAtEpochMs
        )
    }
}

fun VehicleInspection.toCloudCreateMap(userId: String): Map<String, Any> {
    val sanitizedLocalId = id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "pdi_01" }
    val summaries = checkpoints.take(100).map { item ->
        mapOf(
            "key" to item.key.take(60),
            "category" to item.category.take(60),
            "title" to item.title.take(100),
            "status" to item.status.name,
            "remark" to item.remark.take(400),
            "photoCount" to item.photos.size,
            "photoRemarks" to item.photos.take(10).map { it.remark.take(160) }
        )
    }
    return mapOf(
        "userId" to userId,
        "localId" to sanitizedLocalId,
        "inspectionType" to inspectionType.name,
        "status" to status.name,
        "brand" to brand.ifBlank { "Other" }.take(80),
        "model" to model.ifBlank { "Unknown" }.take(100),
        "variant" to variant.take(100),
        "fuelType" to fuelType.ifBlank { "Petrol" }.take(40),
        "transmission" to transmission.ifBlank { "Manual" }.take(40),
        "manufacturingYear" to manufacturingYear.coerceIn(1980, 2035),
        "odometerKm" to odometerKm.coerceIn(0, 2_000_000),
        "registrationNumber" to registrationNumber.take(40),
        "vinChassisNumber" to vinChassisNumber.take(60),
        "color" to color.take(50),
        "ownershipType" to ownershipType.take(50),
        "dealerOrSellerName" to dealerOrSellerName.take(120),
        "cityLocation" to cityLocation.take(120),
        "clientName" to clientName.take(120),
        "clientPhone" to clientPhone.take(30),
        "inspectorName" to inspectorName.ifBlank { "Inspector" }.take(120),
        "overallRemarks" to overallRemarks.take(2000),
        "overallScore" to overallScore.coerceIn(0, 100),
        "okCount" to okCount.coerceIn(0, 500),
        "minorCount" to minorCount.coerceIn(0, 500),
        "defectCount" to defectCount.coerceIn(0, 500),
        "totalPhotosCount" to totalPhotosCount.coerceIn(0, 500),
        "checkpointSummaries" to summaries,
        "generalPhotoRemarks" to generalPhotos.take(50).map { it.remark.ifBlank { "Vehicle Photo" }.take(160) },
        "inspectorSigned" to inspectorSignaturePath.isNotBlank(),
        "clientSigned" to clientSignaturePath.isNotBlank(),
        "pdfFileName" to pdfFileName.take(200),
        "inspectedAtEpochMs" to inspectedAtEpochMs.coerceAtLeast(1L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

fun VehicleInspection.toCloudDraftUpdateMap(): Map<String, Any> {
    val summaries = checkpoints.take(100).map { item ->
        mapOf(
            "key" to item.key.take(60),
            "category" to item.category.take(60),
            "title" to item.title.take(100),
            "status" to item.status.name,
            "remark" to item.remark.take(400),
            "photoCount" to item.photos.size,
            "photoRemarks" to item.photos.take(10).map { it.remark.take(160) }
        )
    }
    return mapOf(
        "inspectionType" to inspectionType.name,
        "status" to status.name,
        "brand" to brand.ifBlank { "Other" }.take(80),
        "model" to model.ifBlank { "Unknown" }.take(100),
        "variant" to variant.take(100),
        "fuelType" to fuelType.ifBlank { "Petrol" }.take(40),
        "transmission" to transmission.ifBlank { "Manual" }.take(40),
        "manufacturingYear" to manufacturingYear.coerceIn(1980, 2035),
        "odometerKm" to odometerKm.coerceIn(0, 2_000_000),
        "registrationNumber" to registrationNumber.take(40),
        "vinChassisNumber" to vinChassisNumber.take(60),
        "color" to color.take(50),
        "ownershipType" to ownershipType.take(50),
        "dealerOrSellerName" to dealerOrSellerName.take(120),
        "cityLocation" to cityLocation.take(120),
        "clientName" to clientName.take(120),
        "clientPhone" to clientPhone.take(30),
        "inspectorName" to inspectorName.ifBlank { "Inspector" }.take(120),
        "overallRemarks" to overallRemarks.take(2000),
        "overallScore" to overallScore.coerceIn(0, 100),
        "okCount" to okCount.coerceIn(0, 500),
        "minorCount" to minorCount.coerceIn(0, 500),
        "defectCount" to defectCount.coerceIn(0, 500),
        "totalPhotosCount" to totalPhotosCount.coerceIn(0, 500),
        "checkpointSummaries" to summaries,
        "generalPhotoRemarks" to generalPhotos.take(50).map { it.remark.ifBlank { "Vehicle Photo" }.take(160) },
        "inspectorSigned" to inspectorSignaturePath.isNotBlank(),
        "clientSigned" to clientSignaturePath.isNotBlank(),
        "pdfFileName" to pdfFileName.take(200),
        "inspectedAtEpochMs" to inspectedAtEpochMs.coerceAtLeast(1L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
