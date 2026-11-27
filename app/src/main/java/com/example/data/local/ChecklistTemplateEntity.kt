package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.catalog.PdiChecklistTemplate
import com.example.data.model.ChecklistTemplate
import com.example.data.model.ChecklistTemplateItem
import com.example.data.model.SyncStatus
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "checklist_templates")
data class ChecklistTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val carType: String,
    val description: String,
    val itemsJson: String,
    val syncStatus: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

fun ChecklistTemplate.toEntity(): ChecklistTemplateEntity {
    return ChecklistTemplateEntity(
        id = id,
        name = name,
        carType = carType,
        description = description,
        itemsJson = serializeTemplateItems(items),
        syncStatus = syncStatus.name,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

fun ChecklistTemplateEntity.toDomain(): ChecklistTemplate {
    return ChecklistTemplate(
        id = id,
        name = name,
        carType = carType,
        description = description,
        items = deserializeTemplateItems(itemsJson),
        isBuiltIn = false,
        syncStatus = SyncStatus.fromRaw(syncStatus),
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

private fun serializeTemplateItems(items: List<ChecklistTemplateItem>): String {
    val array = JSONArray()
    items.forEach { item ->
        array.put(
            JSONObject().apply {
                put("key", item.key)
                put("category", item.category)
                put("title", item.title)
                put("guidance", item.guidance)
            }
        )
    }
    return array.toString()
}

private fun deserializeTemplateItems(rawJson: String): List<ChecklistTemplateItem> {
    if (rawJson.isBlank()) return emptyList()
    return try {
        val array = JSONArray(rawJson)
        List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            ChecklistTemplateItem(
                key = obj.optString("key", "item_$index"),
                category = obj.optString("category", PdiChecklistTemplate.CAT_EXTERIOR),
                title = obj.optString("title", "Checkpoint ${index + 1}"),
                guidance = obj.optString("guidance", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
