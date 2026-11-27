package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.catalog.IndianCarCatalog
import com.example.data.model.InspectionType
import com.example.data.model.VehicleInspection

@Composable
fun VehicleDetailsStep(
    draft: VehicleInspection,
    onUpdateDraft: ((VehicleInspection) -> VehicleInspection) -> Unit
) {
    var showBrandPicker by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    val modelsForSelectedBrand = remember(draft.brand) { IndianCarCatalog.modelsForBrand(draft.brand) }
    val ownershipOptions = remember(draft.inspectionType) {
        if (draft.inspectionType == InspectionType.NEW_CAR) {
            IndianCarCatalog.ownershipOptionsNew
        } else {
            IndianCarCatalog.ownershipOptionsPreOwned
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Inspection Type Segmented Selector
        item {
            SectionCard(title = "Inspection Type") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InspectionType.entries.forEach { type ->
                        val selected = draft.inspectionType == type
                        Surface(
                            onClick = {
                                val nextOwnership = if (type == InspectionType.NEW_CAR) {
                                    IndianCarCatalog.ownershipOptionsNew.first()
                                } else {
                                    IndianCarCatalog.ownershipOptionsPreOwned.first()
                                }
                                onUpdateDraft { it.copy(inspectionType = type, ownershipType = nextOwnership) }
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("type_${type.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = type.displayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Indian Brand, Model & Specs
        item {
            SectionCard(title = "Indian Vehicle Catalog & Specs") {
                // Brand selector button
                PickerField(
                    label = "Car Brand *",
                    value = draft.brand,
                    onClick = { showBrandPicker = true },
                    testTag = "brand_picker_field"
                )

                // Model selector button + allow custom typing if Other
                PickerField(
                    label = "Car Model *",
                    value = draft.model,
                    onClick = { showModelPicker = true },
                    testTag = "model_picker_field"
                )

                OutlinedTextField(
                    value = draft.variant,
                    onValueChange = { v -> onUpdateDraft { it.copy(variant = v.take(100)) } },
                    label = { Text("Variant / Trim (e.g., ZXi+, SX(O), Fearless+)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variant_input")
                )

                // Fuel Type Quick Chips
                Text("Fuel Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IndianCarCatalog.fuelTypes) { fuel ->
                        FilterChip(
                            selected = draft.fuelType == fuel,
                            onClick = { onUpdateDraft { it.copy(fuelType = fuel) } },
                            label = { Text(fuel) }
                        )
                    }
                }

                // Transmission Quick Chips
                Text("Transmission", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IndianCarCatalog.transmissions) { trans ->
                        FilterChip(
                            selected = draft.transmission == trans,
                            onClick = { onUpdateDraft { it.copy(transmission = trans) } },
                            label = { Text(trans) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = if (draft.manufacturingYear == 0) "" else draft.manufacturingYear.toString(),
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            onUpdateDraft { it.copy(manufacturingYear = digits.toIntOrNull() ?: 2024) }
                        },
                        label = { Text("Mfg Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("year_input")
                    )

                    OutlinedTextField(
                        value = if (draft.odometerKm == 0) "" else draft.odometerKm.toString(),
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(7)
                            onUpdateDraft { it.copy(odometerKm = digits.toIntOrNull() ?: 0) }
                        },
                        label = { Text("Odometer (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("odometer_input")
                    )
                }

                OutlinedTextField(
                    value = draft.registrationNumber,
                    onValueChange = { raw ->
                        onUpdateDraft { it.copy(registrationNumber = raw.uppercase().take(40)) }
                    },
                    label = {
                        Text(
                            if (draft.inspectionType == InspectionType.NEW_CAR) "Temp Reg / Stock No. (Optional)"
                            else "RTO Registration No. (e.g., MH-12-AB-1234)"
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_number_input")
                )

                OutlinedTextField(
                    value = draft.vinChassisNumber,
                    onValueChange = { raw ->
                        onUpdateDraft { it.copy(vinChassisNumber = raw.uppercase().take(60)) }
                    },
                    label = { Text("VIN / Chassis Number (17-digit)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vin_input")
                )

                // Exterior Color Quick Chips + Field
                Text("Exterior Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IndianCarCatalog.commonColors) { colorName ->
                        FilterChip(
                            selected = draft.color.equals(colorName, ignoreCase = true),
                            onClick = { onUpdateDraft { it.copy(color = colorName) } },
                            label = { Text(colorName) }
                        )
                    }
                }

                // Ownership / Stock Chips
                Text(
                    text = if (draft.inspectionType == InspectionType.NEW_CAR) "Vehicle Stock Type" else "Ownership Serial",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ownershipOptions) { opt ->
                        FilterChip(
                            selected = draft.ownershipType == opt,
                            onClick = { onUpdateDraft { it.copy(ownershipType = opt) } },
                            label = { Text(opt) }
                        )
                    }
                }
            }
        }

        // Inspector, Client & Location Details
        item {
            SectionCard(title = "Inspector, Client & Location") {
                OutlinedTextField(
                    value = draft.inspectorName,
                    onValueChange = { v -> onUpdateDraft { it.copy(inspectorName = v.take(120)) } },
                    label = { Text("Inspector Name * (Printed on PDF)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inspector_name_input")
                )

                OutlinedTextField(
                    value = draft.clientName,
                    onValueChange = { v -> onUpdateDraft { it.copy(clientName = v.take(120)) } },
                    label = { Text("Client Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_name_input")
                )

                OutlinedTextField(
                    value = draft.clientPhone,
                    onValueChange = { v -> onUpdateDraft { it.copy(clientPhone = v.take(30)) } },
                    label = { Text("Client Phone / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_phone_input")
                )

                OutlinedTextField(
                    value = draft.dealerOrSellerName,
                    onValueChange = { v -> onUpdateDraft { it.copy(dealerOrSellerName = v.take(120)) } },
                    label = {
                        Text(
                            if (draft.inspectionType == InspectionType.NEW_CAR) "Showroom / Dealership Name"
                            else "Dealer / Seller Name"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draft.cityLocation,
                    onValueChange = { v -> onUpdateDraft { it.copy(cityLocation = v.take(120)) } },
                    label = { Text("Inspection City / Hub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IndianCarCatalog.majorCities) { city ->
                        FilterChip(
                            selected = draft.cityLocation.equals(city, ignoreCase = true),
                            onClick = { onUpdateDraft { it.copy(cityLocation = city) } },
                            label = { Text(city) }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showBrandPicker) {
        SearchableOptionDialog(
            title = "Select Indian Car Brand",
            options = IndianCarCatalog.brands.map { it.brand },
            selectedOption = draft.brand,
            onDismiss = { showBrandPicker = false },
            onSelect = { chosenBrand ->
                val defaultModel = IndianCarCatalog.modelsForBrand(chosenBrand).firstOrNull().orEmpty()
                onUpdateDraft { it.copy(brand = chosenBrand, model = defaultModel) }
                showBrandPicker = false
            }
        )
    }

    if (showModelPicker) {
        SearchableOptionDialog(
            title = "Select ${draft.brand} Model",
            options = modelsForSelectedBrand,
            selectedOption = draft.model,
            allowCustomEntry = true,
            onDismiss = { showModelPicker = false },
            onSelect = { chosenModel ->
                onUpdateDraft { it.copy(model = chosenModel) }
                showModelPicker = false
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value.ifBlank { "Tap to select" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select $label")
        }
    }
}

@Composable
private fun SearchableOptionDialog(
    title: String,
    options: List<String>,
    selectedOption: String,
    allowCustomEntry: Boolean = false,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        if (query.isBlank()) options
        else options.filter { it.contains(query.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search or type model…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    if (allowCustomEntry && query.isNotBlank() && filtered.none { it.equals(query.trim(), ignoreCase = true) }) {
                        item {
                            Text(
                                text = "Use custom: \"${query.trim()}\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(query.trim()) }
                                    .padding(vertical = 12.dp, horizontal = 8.dp)
                            )
                            HorizontalDivider()
                        }
                    }
                    items(filtered) { option ->
                        val isSelected = option.equals(selectedOption, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option) }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option,
                                style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
