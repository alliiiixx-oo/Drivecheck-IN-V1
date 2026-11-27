package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChecklistTemplate
import com.example.data.model.InspectionStatus
import com.example.data.model.InspectionType
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import com.example.ui.theme.LocalInspectionColors
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DashboardFilter(val label: String) {
    ALL("All"),
    SUBMITTED("Submitted"),
    DRAFTS("Drafts"),
    PENDING_SYNC("Pending Sync")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    inspections: List<VehicleInspection>,
    templates: List<ChecklistTemplate>,
    selectedTemplateId: String,
    isOnline: Boolean,
    currentUser: FirebaseUser?,
    isDarkTheme: Boolean,
    isSyncing: Boolean,
    onToggleTheme: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onSelectTemplate: (String) -> Unit,
    onOpenTemplates: () -> Unit,
    onStartNewInspection: (InspectionType) -> Unit,
    onOpenInspection: (VehicleInspection) -> Unit,
    onSharePdf: (VehicleInspection) -> Unit,
    onDeleteInspection: (VehicleInspection) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(DashboardFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<VehicleInspection?>(null) }
    var showTemplatePickerDialog by remember { mutableStateOf(false) }

    val activeTemplate = remember(templates, selectedTemplateId) {
        templates.firstOrNull { it.id == selectedTemplateId } ?: templates.firstOrNull()
    }

    val semanticColors = LocalInspectionColors.current
    val pendingSyncCount = remember(inspections) { inspections.count { it.syncStatus != SyncStatus.SYNCED } }
    val submittedCount = remember(inspections) { inspections.count { it.status == InspectionStatus.SUBMITTED } }
    val draftCount = remember(inspections) { inspections.count { it.status == InspectionStatus.DRAFT } }

    val filteredList = remember(inspections, searchQuery, selectedFilter) {
        inspections.filter { item ->
            val matchesFilter = when (selectedFilter) {
                DashboardFilter.ALL -> true
                DashboardFilter.SUBMITTED -> item.status == InspectionStatus.SUBMITTED
                DashboardFilter.DRAFTS -> item.status == InspectionStatus.DRAFT
                DashboardFilter.PENDING_SYNC -> item.syncStatus != SyncStatus.SYNCED
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                item.brand.contains(q, ignoreCase = true) ||
                item.model.contains(q, ignoreCase = true) ||
                item.registrationNumber.contains(q, ignoreCase = true) ||
                item.clientName.contains(q, ignoreCase = true) ||
                item.inspectorName.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_drivecheck_emblem),
                                contentDescription = "Drivecheck IN logo",
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Column {
                                Text(
                                    text = "Drivecheck IN",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isOnline) "Online • Local DB Ready" else "Offline Mode • Local DB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOnline) semanticColors.ok else semanticColors.minor
                                )
                            }
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onOpenCloudSync,
                            modifier = Modifier.testTag("cloud_sync_button")
                        ) {
                            Icon(
                                imageVector = when {
                                    isSyncing -> Icons.Default.CloudSync
                                    !isOnline -> Icons.Default.CloudOff
                                    currentUser != null && pendingSyncCount == 0 -> Icons.Default.CloudDone
                                    else -> Icons.Default.CloudQueue
                                },
                                contentDescription = "Cloud sync status",
                                tint = when {
                                    currentUser != null && pendingSyncCount == 0 -> semanticColors.ok
                                    pendingSyncCount > 0 -> semanticColors.minor
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isSyncing -> "Syncing"
                                    currentUser == null -> "Sync"
                                    pendingSyncCount > 0 -> "Sync ($pendingSyncCount)"
                                    else -> "Synced"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode"
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Classic Start Inspection Panel
                item(key = "actions_panel") {
                    ClassicActionPanel(
                        activeTemplate = activeTemplate,
                        submittedCount = submittedCount,
                        draftCount = draftCount,
                        pendingSyncCount = pendingSyncCount,
                        onOpenTemplatePicker = { showTemplatePickerDialog = true },
                        onOpenTemplates = onOpenTemplates,
                        onStartNewCar = { onStartNewInspection(InspectionType.NEW_CAR) },
                        onStartPreOwned = { onStartNewInspection(InspectionType.PRE_OWNED) }
                    )
                }

                // Classic Search & Filter Bar
                item(key = "search_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search brand, model, reg no., or client") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_inspections_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DashboardFilter.entries) { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    shape = RoundedCornerShape(6.dp),
                                    label = {
                                        val count = when (filter) {
                                            DashboardFilter.ALL -> inspections.size
                                            DashboardFilter.SUBMITTED -> submittedCount
                                            DashboardFilter.DRAFTS -> draftCount
                                            DashboardFilter.PENDING_SYNC -> pendingSyncCount
                                        }
                                        Text("${filter.label} ($count)")
                                    },
                                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Section Title
                item(key = "list_header") {
                    Text(
                        text = "Inspection Records",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (filteredList.isEmpty()) {
                    item(key = "empty") {
                        EmptyInspectionsCard(
                            hasSearch = searchQuery.isNotBlank() || selectedFilter != DashboardFilter.ALL,
                            onStartPreOwned = { onStartNewInspection(InspectionType.PRE_OWNED) }
                        )
                    }
                } else {
                    items(filteredList, key = { it.id }) { inspection ->
                        ClassicInspectionRowCard(
                            inspection = inspection,
                            onClick = { onOpenInspection(inspection) },
                            onSharePdf = { onSharePdf(inspection) },
                            onDelete = { pendingDelete = inspection }
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showTemplatePickerDialog) {
        AlertDialog(
            onDismissRequest = { showTemplatePickerDialog = false },
            title = { Text("Select Checklist Template") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(templates, key = { it.id }) { tpl ->
                        val isSelected = tpl.id == activeTemplate?.id
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectTemplate(tpl.id)
                                    showTemplatePickerDialog = false
                                }
                                .testTag("pick_template_${tpl.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        onSelectTemplate(tpl.id)
                                        showTemplatePickerDialog = false
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tpl.carType} • ${tpl.items.size} checks${if (!tpl.isBuiltIn) " • Custom" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showTemplatePickerDialog = false
                        onOpenTemplates()
                    },
                    modifier = Modifier.testTag("dialog_manage_templates_btn")
                ) {
                    Text("Manage / Create")
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatePickerDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Inspection?") },
            text = {
                Text("Delete the local inspection, photos, and PDF report for ${target.vehicleDisplayTitle}?")
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInspection(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            }
        )
    }
}

@Composable
private fun ClassicActionPanel(
    activeTemplate: ChecklistTemplate?,
    submittedCount: Int,
    draftCount: Int,
    pendingSyncCount: Int,
    onOpenTemplatePicker: () -> Unit,
    onOpenTemplates: () -> Unit,
    onStartNewCar: () -> Unit,
    onStartPreOwned: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Start Vehicle PDI Inspection",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onOpenTemplates,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("manage_templates_btn")
                ) {
                    Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Templates", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Active Checklist Template Selector Row
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenTemplatePicker)
                    .testTag("dashboard_template_selector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Checklist Template (${activeTemplate?.carType ?: "General"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${activeTemplate?.name ?: "Standard 41-Point PDI"} (${activeTemplate?.items?.size ?: 41} pts)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change checklist template",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartPreOwned,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_preowned_pdi_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pre-Owned Car", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onStartNewCar,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_new_car_pdi_btn")
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Car PDI", maxLines = 1)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ClassicCountCell("Completed", submittedCount)
                ClassicCountCell("Drafts", draftCount)
                ClassicCountCell("Pending Sync", pendingSyncCount)
            }
        }
    }
}

@Composable
private fun ClassicCountCell(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ClassicInspectionRowCard(
    inspection: VehicleInspection,
    onClick: () -> Unit,
    onSharePdf: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalInspectionColors.current
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
    val scoreColor = when {
        inspection.overallScore >= 85 && inspection.defectCount == 0 -> semanticColors.ok
        inspection.overallScore >= 65 -> semanticColors.minor
        else -> semanticColors.defect
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("inspection_card_${inspection.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = inspection.vehicleDisplayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val regPart = if (inspection.registrationNumber.isNotBlank()) {
                        "${inspection.registrationNumber.uppercase(Locale.ENGLISH)} • "
                    } else ""
                    Text(
                        text = "$regPart${inspection.inspectionType.displayLabel} • ${inspection.manufacturingYear} • ${inspection.odometerKm} km",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${inspection.overallScore}/100",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scoreColor
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val statusLabel = if (inspection.status == InspectionStatus.SUBMITTED) {
                        "Submitted (PDF Ready)"
                    } else {
                        "Draft (${inspection.checkedCount}/${inspection.checkpoints.size} checked)"
                    }
                    val syncColor = when (inspection.syncStatus) {
                        SyncStatus.SYNCED -> semanticColors.ok
                        SyncStatus.PENDING_SYNC, SyncStatus.LOCAL_ONLY -> semanticColors.minor
                        SyncStatus.SYNC_ERROR -> semanticColors.defect
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• ${inspection.syncStatus.displayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = syncColor
                        )
                    }
                    Text(
                        text = "Inspector: ${inspection.inspectorName.ifBlank { "Unassigned" }} • ${inspection.defectCount} defects • ${dateFormatter.format(Date(inspection.updatedAtEpochMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (inspection.status == InspectionStatus.SUBMITTED && inspection.pdfFilePath.isNotBlank()) {
                        IconButton(onClick = onSharePdf) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share PDF report",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete inspection",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInspectionsCard(
    hasSearch: Boolean,
    onStartPreOwned: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (hasSearch) "No Matching Inspections" else "No Inspections Recorded",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasSearch) {
                    "Try a different search term or filter."
                } else {
                    "Start a New Car or Pre-Owned PDI inspection above. All data is saved offline and syncs automatically when online."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasSearch) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onStartPreOwned,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_start_pdi_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start PDI Inspection")
                }
            }
        }
    }
}
