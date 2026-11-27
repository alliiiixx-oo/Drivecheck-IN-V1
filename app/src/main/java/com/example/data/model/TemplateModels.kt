package com.example.data.model

import androidx.annotation.Keep
import com.example.data.catalog.PdiChecklistTemplate
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

data class ChecklistTemplateItem(
    val key: String,
    val category: String,
    val title: String,
    val guidance: String = ""
)

data class ChecklistTemplate(
    val id: String = "tpl_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
    val name: String,
    val carType: String,
    val description: String = "",
    val items: List<ChecklistTemplateItem>,
    val isBuiltIn: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toFreshCheckpoints(): List<CheckpointItem> {
        return items.map { entry ->
            CheckpointItem(
                key = entry.key,
                category = entry.category,
                title = entry.title,
                guidance = entry.guidance,
                status = CheckStatus.PENDING,
                remark = "",
                photos = emptyList()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudChecklistTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: String = "",
    val name: String = "",
    val carType: String = "",
    val description: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomainModel(): ChecklistTemplate {
        val safeLocalId = localId.ifBlank { id.ifBlank { "tpl_${System.currentTimeMillis()}" } }
        val parsedItems = items.mapIndexedNotNull { idx, map ->
            val title = (map["title"] as? String).orEmpty().trim()
            if (title.isBlank()) return@mapIndexedNotNull null
            val key = (map["key"] as? String).orEmpty().ifBlank { "custom_${idx}_$safeLocalId".take(60) }
            val category = (map["category"] as? String).orEmpty().ifBlank { PdiChecklistTemplate.CAT_EXTERIOR }
            val guidance = (map["guidance"] as? String).orEmpty()
            ChecklistTemplateItem(
                key = key,
                category = category,
                title = title,
                guidance = guidance
            )
        }.ifEmpty {
            PdiChecklistTemplate.entries.take(1).map {
                ChecklistTemplateItem(it.key, it.category, it.title, it.guidance)
            }
        }
        val createdMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = updatedAt?.toDate()?.time ?: createdMs
        return ChecklistTemplate(
            id = safeLocalId,
            name = name.ifBlank { "Custom PDI Template" },
            carType = carType.ifBlank { "General" },
            description = description,
            items = parsedItems,
            isBuiltIn = false,
            syncStatus = SyncStatus.SYNCED,
            createdAtEpochMs = createdMs,
            updatedAtEpochMs = updatedMs
        )
    }
}

private fun ChecklistTemplate.toCloudItemsList(): List<Map<String, Any>> {
    val safeItems = items.ifEmpty {
        listOf(
            ChecklistTemplateItem(
                key = "ext_front_bumper",
                category = PdiChecklistTemplate.CAT_EXTERIOR,
                title = "Front Bumper & Grille",
                guidance = "General visual inspection"
            )
        )
    }
    return safeItems.take(100).mapIndexed { idx, item ->
        mapOf(
            "key" to item.key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(60).ifBlank { "item_$idx" },
            "category" to item.category.ifBlank { PdiChecklistTemplate.CAT_EXTERIOR }.take(60),
            "title" to item.title.ifBlank { "Checkpoint ${idx + 1}" }.take(100),
            "guidance" to item.guidance.take(240)
        )
    }
}

fun ChecklistTemplate.toCloudCreateMap(userId: String): Map<String, Any> {
    val sanitizedLocalId = id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "tpl_01" }
    return mapOf(
        "userId" to userId,
        "localId" to sanitizedLocalId,
        "name" to name.trim().ifBlank { "Custom Template" }.take(80),
        "carType" to carType.trim().ifBlank { "General" }.take(40),
        "description" to description.trim().take(300),
        "items" to toCloudItemsList(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

fun ChecklistTemplate.toCloudUpdateMap(): Map<String, Any> {
    return mapOf(
        "name" to name.trim().ifBlank { "Custom Template" }.take(80),
        "carType" to carType.trim().ifBlank { "General" }.take(40),
        "description" to description.trim().take(300),
        "items" to toCloudItemsList(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
