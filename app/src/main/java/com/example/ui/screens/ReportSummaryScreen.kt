package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CheckStatus
import com.example.data.model.SyncStatus
import com.example.data.model.VehicleInspection
import com.example.pdf.PdfReportLayout
import com.example.ui.theme.LocalInspectionColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSummaryScreen(
    inspection: VehicleInspection,
    selectedPdfLayout: PdfReportLayout,
    isGeneratingPdf: Boolean,
    onBack: () -> Unit,
    onOpenPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onRegeneratePdf: (PdfReportLayout) -> Unit,
    onOpenCloudSync: () -> Unit
) {
    BackHandler(onBack = onBack)

    val semanticColors = LocalInspectionColors.current
    val istFormatter = remember {
        SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val hasLocalPdf = inspection.pdfFilePath.isNotBlank() && File(inspection.pdfFilePath).exists()
    val scoreColor = when {
        inspection.overallScore >= 85 && inspection.defectCount == 0 -> semanticColors.ok
        inspection.overallScore >= 65 -> semanticColors.minor
        else -> semanticColors.defect
    }
    val scoreBg = when {
        inspection.overallScore >= 85 && inspection.defectCount == 0 -> semanticColors.okContainer
        inspection.overallScore >= 65 -> semanticColors.minorContainer
        else -> semanticColors.defectContainer
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("report_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to dashboard")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Digital PDI Report",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = inspection.vehicleDisplayTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onRegeneratePdf(selectedPdfLayout) },
                        enabled = !isGeneratingPdf,
                        modifier = Modifier.testTag("regenerate_pdf_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate PDF report")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = if (hasLocalPdf) onOpenPdf else ({ onRegeneratePdf(selectedPdfLayout) }),
                        enabled = !isGeneratingPdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_pdf_btn")
                    ) {
                        Icon(
                            imageVector = if (hasLocalPdf) Icons.Default.OpenInNew else Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasLocalPdf) "Open PDF" else "Build PDF")
                    }

                    Button(
                        onClick = if (hasLocalPdf) onSharePdf else ({ onRegeneratePdf(selectedPdfLayout) }),
                        enabled = !isGeneratingPdf,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("share_pdf_client_btn")
                    ) {
                        if (isGeneratingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send PDF to Client")
                        }
                    }
                }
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Score + Cloud Status
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(12.dp), color = scoreBg) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "${inspection.overallScore}/100",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = scoreColor
                                        )
                                        Text("PDI SCORE", style = MaterialTheme.typography.labelSmall, color = scoreColor)
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = inspection.vehicleDisplayTitle,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = inspection.recommendationLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scoreColor
                                    )
                                    Text(
                                        text = "Inspector: ${inspection.inspectorName.ifBlank { "Technician" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = istFormatter.format(Date(inspection.inspectedAtEpochMs)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (hasLocalPdf) "PDF Saved: ${inspection.pdfFileName}"
                                    else "Tap Build PDF to generate local copy",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    onClick = onOpenCloudSync,
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (inspection.syncStatus == SyncStatus.SYNCED) semanticColors.okContainer
                                    else semanticColors.minorContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (inspection.syncStatus == SyncStatus.SYNCED) Icons.Default.CloudDone
                                            else Icons.Default.CloudQueue,
                                            contentDescription = null,
                                            tint = if (inspection.syncStatus == SyncStatus.SYNCED) semanticColors.ok
                                            else semanticColors.minor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = inspection.syncStatus.displayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // PDF Layout Toggle (Compact vs Detailed) with instant regenerate
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("PDF Report Layout", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PdfReportLayout.entries.forEach { option ->
                                    val selected = selectedPdfLayout == option
                                    Surface(
                                        onClick = {
                                            if (!isGeneratingPdf) {
                                                onRegeneratePdf(option)
                                            }
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("report_pdf_layout_${option.name.lowercase()}_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = option.displayLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${selectedPdfLayout.shortDescription}. Tap either layout to rebuild the PDF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Vehicle Specs Summary
                item {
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
                            Text("Vehicle Specifications", style = MaterialTheme.typography.titleMedium)
                            SpecRow("Inspection Type", inspection.inspectionType.displayLabel)
                            SpecRow("Registration No.", inspection.registrationNumber.ifBlank { "New / Unregistered" })
                            SpecRow("VIN / Chassis", inspection.vinChassisNumber.ifBlank { "—" })
                            SpecRow("Fuel & Transmission", "${inspection.fuelType} • ${inspection.transmission}")
                            SpecRow("Year & Odometer", "${inspection.manufacturingYear} • ${inspection.odometerKm} km")
                            SpecRow("Color & Ownership", "${inspection.color} • ${inspection.ownershipType}")
                            SpecRow("Client", "${inspection.clientName.ifBlank { "—" }} ${if (inspection.clientPhone.isNotBlank()) "(${inspection.clientPhone})" else ""}")
                            SpecRow("Location / Dealer", "${inspection.cityLocation.ifBlank { "—" }} • ${inspection.dealerOrSellerName.ifBlank { "—" }}")
                        }
                    }
                }

                // Flagged Defects with Remarks & Photos
                item {
                    Text(
                        text = "Defects & Issues (${inspection.defectsAndMinorItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (inspection.defectsAndMinorItems.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semanticColors.okContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Zero defects or minor issues recorded in this PDI.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = semanticColors.ok,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(inspection.defectsAndMinorItems, key = { it.key }) { item ->
                        val isDefect = item.status == CheckStatus.DEFECT
                        val tint = if (isDefect) semanticColors.defect else semanticColors.minor
                        val bg = if (isDefect) semanticColors.defectContainer else semanticColors.minorContainer
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, tint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            item.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                                        Text(
                                            text = item.status.label.uppercase(Locale.ENGLISH),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tint,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (item.remark.isNotBlank()) {
                                    Text(
                                        text = "Remark: ${item.remark}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (item.photos.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(item.photos, key = { it.id }) { photo ->
                                            Column(
                                                modifier = Modifier.width(120.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                val file = remember(photo.filePath) { File(photo.filePath) }
                                                if (photo.filePath.isNotBlank() && file.exists()) {
                                                    AsyncImage(
                                                        model = file,
                                                        contentDescription = photo.remark.ifBlank { item.title },
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(82.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                    )
                                                }
                                                if (photo.remark.isNotBlank()) {
                                                    Text(
                                                        text = photo.remark,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Signatures preview
                if (inspection.inspectorSignaturePath.isNotBlank() || inspection.clientSignaturePath.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SignaturePreviewColumn(
                                    label = "Inspector Signature",
                                    path = inspection.inspectorSignaturePath,
                                    modifier = Modifier.weight(1f)
                                )
                                SignaturePreviewColumn(
                                    label = "Client Signature",
                                    path = inspection.clientSignaturePath,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(64.dp)) }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SignaturePreviewColumn(
    label: String,
    path: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (path.isNotBlank() && File(path).exists()) {
                AsyncImage(
                    model = File(path),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Not signed", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
            }
        }
    }
}
