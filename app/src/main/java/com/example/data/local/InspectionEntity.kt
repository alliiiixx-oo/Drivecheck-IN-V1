package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CheckStatus
import com.example.data.model.CheckpointItem
import com.example.data.model.InspectionStatus
import com.example.data.model.InspectionType
import com.example.data.model.PhotoAttachment
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "inspections")
data class InspectionEntity(
    @PrimaryKey val id: String,
    val inspectionType: String,
    val status: String,
    val syncStatus: String,
    val brand: String,
    val model: String,
    val variant: String,
    val fuelType: String,
    val transmission: String,
    val manufacturingYear: Int,
    val odometerKm: Int,
    val registrationNumber: String,
    val vinChassisNumber: String,
    val color: String,
    val ownershipType: String,
    val dealerOrSellerName: String,
    val cityLocation: String,
    val clientName: String,
    val clientPhone: String,
    val inspectorName: String,
    val overallRemarks: String,
    val checkpointsJson: String,
    val generalPhotosJson: String,
    val inspectorSignaturePath: String,
    val clientSignaturePath: String,
    val pdfFilePath: String,
    val pdfFileName: String,
    val inspectedAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

fun VehicleInspection.toEntity(): InspectionEntity {
    return InspectionEntity(
        id = id,
        inspectionType = inspectionType.name,
        status = status.name,
        syncStatus = syncStatus.name,
        brand = brand,
        model = model,
        variant = variant,
        fuelType = fuelType,
        transmission = transmission,
        manufacturingYear = manufacturingYear,
        odometerKm = odometerKm,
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
        checkpointsJson = serializeCheckpoints(checkpoints),
        generalPhotosJson = serializePhotos(generalPhotos),
        inspectorSignaturePath = inspectorSignaturePath,
        clientSignaturePath = clientSignaturePath,
        pdfFilePath = pdfFilePath,
        pdfFileName = pdfFileName,
        inspectedAtEpochMs = inspectedAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

fun InspectionEntity.toDomain(): VehicleInspection {
    return VehicleInspection(
        id = id,
        inspectionType = InspectionType.fromRaw(inspectionType),
        status = InspectionStatus.fromRaw(status),
        syncStatus = SyncStatus.fromRaw(syncStatus),
        brand = brand,
        model = model,
        variant = variant,
        fuelType = fuelType,
        transmission = transmission,
        manufacturingYear = manufacturingYear,
        odometerKm = odometerKm,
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
        checkpoints = deserializeCheckpoints(checkpointsJson),
        generalPhotos = deserializePhotos(generalPhotosJson),
        inspectorSignaturePath = inspectorSignaturePath,
        clientSignaturePath = clientSignaturePath,
        pdfFilePath = pdfFilePath,
        pdfFileName = pdfFileName,
        inspectedAtEpochMs = inspectedAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

private fun serializePhotos(photos: List<PhotoAttachment>): String {
    val array = JSONArray()
    photos.forEach { photo ->
        array.put(
            JSONObject().apply {
                put("id", photo.id)
                put("filePath", photo.filePath)
                put("remark", photo.remark)
                put("capturedAtEpochMs", photo.capturedAtEpochMs)
            }
        )
    }
    return array.toString()
}

private fun deserializePhotos(rawJson: String): List<PhotoAttachment> {
    if (rawJson.isBlank()) return emptyList()
    return try {
        val array = JSONArray(rawJson)
        List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            PhotoAttachment(
                id = obj.optString("id", "photo_$index"),
                filePath = obj.optString("filePath", ""),
                remark = obj.optString("remark", ""),
                capturedAtEpochMs = obj.optLong("capturedAtEpochMs", 0L)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun serializeCheckpoints(checkpoints: List<CheckpointItem>): String {
    val array = JSONArray()
    checkpoints.forEach { item ->
        val photosArray = JSONArray()
        item.photos.forEach { photo ->
            photosArray.put(
                JSONObject().apply {
                    put("id", photo.id)
                    put("filePath", photo.filePath)
                    put("remark", photo.remark)
                    put("capturedAtEpochMs", photo.capturedAtEpochMs)
                }
            )
        }
        array.put(
            JSONObject().apply {
                put("key", item.key)
                put("category", item.category)
                put("title", item.title)
                put("guidance", item.guidance)
                put("status", item.status.name)
                put("remark", item.remark)
                put("photos", photosArray)
            }
        )
    }
    return array.toString()
}

private fun deserializeCheckpoints(rawJson: String): List<CheckpointItem> {
    if (rawJson.isBlank()) return emptyList()
    return try {
        val array = JSONArray(rawJson)
        List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            val photosArray = obj.optJSONArray("photos") ?: JSONArray()
            val photos = List(photosArray.length()) { pIndex ->
                val pObj = photosArray.getJSONObject(pIndex)
                PhotoAttachment(
                    id = pObj.optString("id", "photo_${index}_$pIndex"),
                    filePath = pObj.optString("filePath", ""),
                    remark = pObj.optString("remark", ""),
                    capturedAtEpochMs = pObj.optLong("capturedAtEpochMs", 0L)
                )
            }
            CheckpointItem(
                key = obj.optString("key", "item_$index"),
                category = obj.optString("category", ""),
                title = obj.optString("title", ""),
                guidance = obj.optString("guidance", ""),
                status = CheckStatus.fromRaw(obj.optString("status")),
                remark = obj.optString("remark", ""),
                photos = photos
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
