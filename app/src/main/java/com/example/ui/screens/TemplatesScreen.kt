package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.catalog.IndianCarCatalog
import com.example.data.catalog.PdiChecklistTemplate
import com.example.data.model.ChecklistTemplate
import com.example.data.model.ChecklistTemplateItem
import com.example.data.model.InspectionType
import com.example.data.model.SyncStatus
import com.example.ui.theme.LocalInspectionColors
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    templates: List<ChecklistTemplate>,
    selectedTemplateId: String,
    onBack: () -> Unit,
    onSelectDefaultTemplate: (String) -> Unit,
    onStartInspectionWithTemplate: (InspectionType, ChecklistTemplate) -> Unit,
    onSaveTemplate: (ChecklistTemplate) -> Unit,
    onDeleteTemplate: (ChecklistTemplate) -> Unit
) {
    BackHandler { onBack() }

    var selectedCarTypeFilter by remember { mutableStateOf("All") }
    var editingTemplate by remember { mutableStateOf<ChecklistTemplate?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var startPromptTemplate by remember { mutableStateOf<ChecklistTemplate?>(null) }
    var pendingDeleteTemplate by remember { mutableStateOf<ChecklistTemplate?>(null) }

    val carTypeFilterOptions = remember { listOf("All") + IndianCarCatalog.carBodyTypes }

    val filteredTemplates = remember(templates, selectedCarTypeFilter) {
        if (selectedCarTypeFilter == "All") templates
        else templates.filter { it.carType.equals(selectedCarTypeFilter, ignoreCase = true) }
    }
    val customTemplates = remember(filteredTemplates) { filteredTemplates.filter { !it.isBuiltIn } }
    val builtInTemplates = remember(filteredTemplates) { filteredTemplates.filter { it.isBuiltIn } }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("templates_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to dashboard")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "PDI Checklist Templates",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Reusable car-type inspection flows",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        Button(
                            onClick = {
                                isCreatingNew = true
                                editingTemplate = ChecklistTemplate(
                                    name = "",
                                    carType = if (selectedCarTypeFilter == "All") "Hatchback" else selectedCarTypeFilter,
                                    description = "",
                                    items = PdiChecklistTemplate.entries.map {
                                        ChecklistTemplateItem(it.key, it.category, it.title, it.guidance)
                                    },
                                    isBuiltIn = false
                                )
                            },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .height(40.dp)
                                .testTag("create_template_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New")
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
                item(key = "car_type_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(carTypeFilterOptions) { type ->
                            FilterChip(
                                selected = selectedCarTypeFilter == type,
                                onClick = { selectedCarTypeFilter = type },
                                shape = RoundedCornerShape(6.dp),
                                label = { Text(type) },
                                modifier = Modifier.testTag("tpl_filter_${type.take(8).lowercase()}")
                            )
                        }
                    }
                }

                // My Saved Custom Templates Section
                item(key = "custom_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Custom Templates (${customTemplates.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                if (customTemplates.isEmpty()) {
                    item(key = "empty_custom") {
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
                                Text(
                                    text = "No custom templates yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap '+ New' above, customize a car-type preset below, or save any active inspection checklist as a reusable template.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(customTemplates, key = { it.id }) { template ->
                        TemplateRowCard(
                            template = template,
                            isDefaultSelected = template.id == selectedTemplateId,
                            onSelectAsDefault = { onSelectDefaultTemplate(template.id) },
                            onStartInspection = { startPromptTemplate = template },
                            onEdit = {
                                isCreatingNew = false
                                editingTemplate = template
                            },
                            onDuplicate = {
                                isCreatingNew = true
                                editingTemplate = template.copy(
                                    id = "tpl_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                                    name = "${template.name} Copy".take(80),
                                    isBuiltIn = false,
                                    syncStatus = SyncStatus.LOCAL_ONLY
                                )
                            },
                            onDelete = { pendingDeleteTemplate = template }
                        )
                    }
                }

                // Built-In Car-Type Presets Section
                item(key = "builtin_header") {
                    Text(
                        text = "Built-In Car-Type Presets (${builtInTemplates.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(builtInTemplates, key = { it.id }) { template ->
                    TemplateRowCard(
                        template = template,
                        isDefaultSelected = template.id == selectedTemplateId,
                        onSelectAsDefault = { onSelectDefaultTemplate(template.id) },
                        onStartInspection = { startPromptTemplate = template },
                        onEdit = null,
                        onDuplicate = {
                            isCreatingNew = true
                            editingTemplate = template.copy(
                                id = "tpl_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                                name = "Custom ${template.carType} PDI".take(80),
                                isBuiltIn = false,
                                syncStatus = SyncStatus.LOCAL_ONLY
                            )
                        },
                        onDelete = null
                    )
                }

                item(key = "spacer_bottom") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // Start inspection type picker dialog when tapping "Use Now" on any template
    startPromptTemplate?.let { chosen ->
        AlertDialog(
            onDismissRequest = { startPromptTemplate = null },
            title = { Text("Start PDI with Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${chosen.name} (${chosen.carType} • ${chosen.items.size} checkpoints)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Select inspection type to start immediately:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val tpl = chosen
                            startPromptTemplate = null
                            onStartInspectionWithTemplate(InspectionType.NEW_CAR, tpl)
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("tpl_start_new_car_btn")
                    ) {
                        Text("New Car")
                    }
                    Button(
                        onClick = {
                            val tpl = chosen
                            startPromptTemplate = null
                            onStartInspectionWithTemplate(InspectionType.PRE_OWNED, tpl)
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("tpl_start_preowned_btn")
                    ) {
                        Text("Pre-Owned")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { startPromptTemplate = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Confirmation Dialog
    pendingDeleteTemplate?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTemplate = null },
            title = { Text("Delete Template?") },
            text = { Text("Delete custom template \"${target.name}\"? Existing inspections created from it will not be affected.") },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTemplate = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTemplate(target)
                        pendingDeleteTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            }
        )
    }

    // Create / Edit Template Dialog
    editingTemplate?.let { tpl ->
        TemplateEditorDialog(
            initialTemplate = tpl,
            isNew = isCreatingNew,
            onDismiss = { editingTemplate = null },
            onSave = { updated ->
                onSaveTemplate(updated)
                editingTemplate = null
            }
        )
    }
}

@Composable
private fun TemplateRowCard(
    template: ChecklistTemplate,
    isDefaultSelected: Boolean,
    onSelectAsDefault: () -> Unit,
    onStartInspection: () -> Unit,
    onEdit: (() -> Unit)?,
    onDuplicate: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val semanticColors = LocalInspectionColors.current
    val categoryCount = remember(template.items) { template.items.map { it.category }.distinct().size }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isDefaultSelected) 1.5.dp else 1.dp,
            color = if (isDefaultSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("template_card_${template.id}")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDefaultSelected) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${template.carType} • ${template.items.size} checkpoints • $categoryCount categories",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (template.description.isNotBlank()) {
                        Text(
                            text = template.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!template.isBuiltIn) {
                        val syncColor = when (template.syncStatus) {
                            SyncStatus.SYNCED -> semanticColors.ok
                            SyncStatus.SYNC_ERROR -> semanticColors.defect
                            else -> semanticColors.minor
                        }
                        Text(
                            text = "Custom • ${template.syncStatus.displayLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = syncColor
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onStartInspection,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("use_template_${template.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Start PDI")
                    }

                    if (!isDefaultSelected) {
                        OutlinedButton(
                            onClick = onSelectAsDefault,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("set_default_template_${template.id}")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Set Active")
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onEdit != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_template_${template.id}")) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit template",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.testTag("copy_template_${template.id}")) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = if (template.isBuiltIn) "Customize copy of preset" else "Duplicate template",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_template_${template.id}")) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete template",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    initialTemplate: ChecklistTemplate,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ChecklistTemplate) -> Unit
) {
    var name by remember(initialTemplate.id) { mutableStateOf(initialTemplate.name) }
    var carType by remember(initialTemplate.id) { mutableStateOf(initialTemplate.carType.ifBlank { "Hatchback" }) }
    var description by remember(initialTemplate.id) { mutableStateOf(initialTemplate.description) }
    var activeCategory by remember { mutableStateOf(PdiChecklistTemplate.CAT_EXTERIOR) }
    var customItemTitle by remember { mutableStateOf("") }
    var customItemGuidance by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedItems = remember(initialTemplate.id) {
        mutableStateListOf<ChecklistTemplateItem>().apply {
            addAll(initialTemplate.items)
        }
    }

    val standardKeys = remember { PdiChecklistTemplate.entries.map { it.key }.toSet() }
    val standardForCategory = remember(activeCategory) {
        PdiChecklistTemplate.entries.filter { it.category == activeCategory }
    }
    val customItemsForCategory = selectedItems.filter {
        it.category == activeCategory && it.key !in standardKeys
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNew) "Create Checklist Template" else "Edit Checklist Template",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${selectedItems.size} checkpoints selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "meta_fields") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    name = it.take(80)
                                    validationError = null
                                },
                                label = { Text("Template Name *") },
                                placeholder = { Text("e.g., SUV Off-Road PDI or Compact Hatchback Check") },
                                singleLine = true,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tpl_editor_name_input")
                            )

                            Text(
                                text = "Car Type *",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(IndianCarCatalog.carBodyTypes) { type ->
                                    FilterChip(
                                        selected = carType == type,
                                        onClick = { carType = type },
                                        shape = RoundedCornerShape(6.dp),
                                        label = { Text(type) },
                                        modifier = Modifier.testTag("tpl_editor_type_${type.take(6).lowercase()}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it.take(300) },
                                label = { Text("Description (Optional)") },
                                placeholder = { Text("Short note on when inspectors should use this flow") },
                                maxLines = 2,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tpl_editor_desc_input")
                            )
                        }
                    }

                    item(key = "category_picker") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Select Checkpoints by Category",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(PdiChecklistTemplate.categories) { cat ->
                                    val countInCat = selectedItems.count { it.category == cat }
                                    FilterChip(
                                        selected = activeCategory == cat,
                                        onClick = { activeCategory = cat },
                                        shape = RoundedCornerShape(6.dp),
                                        label = { Text("$cat ($countInCat)") }
                                    )
                                }
                            }
                        }
                    }

                    // Add custom checkpoint inline box
                    item(key = "add_custom_box") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Add Custom Check to \"$activeCategory\"",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                OutlinedTextField(
                                    value = customItemTitle,
                                    onValueChange = { customItemTitle = it.take(100) },
                                    placeholder = { Text("Checkpoint title (e.g., 4x4 Low Range / CNG Valve)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tpl_custom_item_title_input")
                                )
                                OutlinedTextField(
                                    value = customItemGuidance,
                                    onValueChange = { customItemGuidance = it.take(240) },
                                    placeholder = { Text("Inspection guidance (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tpl_custom_item_guidance_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val cleanTitle = customItemTitle.trim()
                                            if (cleanTitle.isNotEmpty() && selectedItems.size < 100) {
                                                selectedItems.add(
                                                    ChecklistTemplateItem(
                                                        key = "custom_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                                                        category = activeCategory,
                                                        title = cleanTitle,
                                                        guidance = customItemGuidance.trim()
                                                    )
                                                )
                                                customItemTitle = ""
                                                customItemGuidance = ""
                                                validationError = null
                                            }
                                        },
                                        enabled = customItemTitle.isNotBlank() && selectedItems.size < 100,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("tpl_add_custom_item_btn")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Check")
                                    }
                                }
                            }
                        }
                    }

                    // Custom items already in this category
                    items(customItemsForCategory, key = { it.key }) { item ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.title} (Custom)",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    if (item.guidance.isNotBlank()) {
                                        Text(
                                            text = item.guidance,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { selectedItems.removeAll { it.key == item.key } }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove custom check",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Standard checkpoints checkboxes for active category
                    items(standardForCategory, key = { it.key }) { entry ->
                        val isChecked = selectedItems.any { it.key == entry.key }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChecked) {
                                        selectedItems.removeAll { it.key == entry.key }
                                    } else if (selectedItems.size < 100) {
                                        selectedItems.add(
                                            ChecklistTemplateItem(entry.key, entry.category, entry.title, entry.guidance)
                                        )
                                        validationError = null
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!selectedItems.any { it.key == entry.key } && selectedItems.size < 100) {
                                            selectedItems.add(
                                                ChecklistTemplateItem(entry.key, entry.category, entry.title, entry.guidance)
                                            )
                                            validationError = null
                                        }
                                    } else {
                                        selectedItems.removeAll { it.key == entry.key }
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = entry.guidance,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            when {
                                cleanName.isBlank() -> {
                                    validationError = "Please enter a template name."
                                }
                                selectedItems.isEmpty() -> {
                                    validationError = "Select or add at least 1 checkpoint."
                                }
                                else -> {
                                    onSave(
                                        initialTemplate.copy(
                                            name = cleanName,
                                            carType = carType.ifBlank { "General" },
                                            description = description.trim(),
                                            items = selectedItems.toList(),
                                            isBuiltIn = false
                                        )
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_template_confirm_btn")
                    ) {
                        Text(if (isNew) "Save Template (${selectedItems.size} Checks)" else "Update Template (${selectedItems.size} Checks)")
                    }
                }
            }
        }
    }
}
