package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.MediaStorageManager
import com.example.data.model.CheckStatus
import com.example.data.model.CheckpointItem
import com.example.data.model.PhotoAttachment
import com.example.data.model.VehicleInspection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class PdfReportLayout(
    val displayLabel: String,
    val shortDescription: String
) {
    COMPACT(
        displayLabel = "Compact",
        shortDescription = "Concise 1–2 page executive summary, category scorecard, defect thumbnails & signatures"
    ),
    DETAILED(
        displayLabel = "Detailed",
        shortDescription = "Full multi-page report with every checklist item, large photo grids & all vehicle photos"
    );

    companion object {
        fun fromRaw(raw: String?): PdfReportLayout =
            entries.firstOrNull { it.name == raw } ?: DETAILED
    }
}

data class GeneratedPdfResult(
    val file: File,
    val fileName: String,
    val generatedTimestampDisplay: String,
    val savedToPublicDownloads: Boolean,
    val layout: PdfReportLayout = PdfReportLayout.DETAILED
)

/**
 * Generates a professional, client-ready A4 PDF inspection report for Drivecheck IN.
 * Supports both 'Detailed' (full checklist + large photos) and 'Compact' (executive category
 * scorecard + dense thumbnail grids) layouts while always displaying vehicle details,
 * flagged defects with remarks and photos, inspector name, current timestamp, and signatures.
 */
object InspectionPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)
    private const val FOOTER_RESERVED = 42f
    private const val MAX_Y = PAGE_HEIGHT - FOOTER_RESERVED

    // Palette matching Drivecheck IN high-contrast automotive visual identity
    private val COLOR_NAVY = Color.parseColor("#0F172A")
    private val COLOR_NAVY_SUBTLE = Color.parseColor("#1E293B")
    private val COLOR_COBALT = Color.parseColor("#1D4ED8")
    private val COLOR_SLATE_TEXT = Color.parseColor("#1E293B")
    private val COLOR_MUTED_TEXT = Color.parseColor("#475569")
    private val COLOR_LIGHT_BG = Color.parseColor("#F8FAFC")
    private val COLOR_CARD_BG = Color.parseColor("#F1F5F9")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_OK = Color.parseColor("#059669")
    private val COLOR_OK_BG = Color.parseColor("#D1FAE5")
    private val COLOR_MINOR = Color.parseColor("#B45309")
    private val COLOR_MINOR_BG = Color.parseColor("#FEF3C7")
    private val COLOR_DEFECT = Color.parseColor("#DC2626")
    private val COLOR_DEFECT_BG = Color.parseColor("#FEE2E2")
    private val COLOR_NA = Color.parseColor("#64748B")
    private val COLOR_NA_BG = Color.parseColor("#E2E8F0")

    suspend fun generateInspectionPdfReport(
        context: Context,
        inspection: VehicleInspection,
        mediaStorageManager: MediaStorageManager,
        layout: PdfReportLayout = PdfReportLayout.DETAILED
    ): GeneratedPdfResult = withContext(Dispatchers.IO) {
        val generatedNow = Date()
        val istZone = TimeZone.getTimeZone("Asia/Kolkata")
        val displayFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH).apply {
            timeZone = istZone
        }
        val fileStampFormatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).apply {
            timeZone = istZone
        }
        val timestampText = displayFormatter.format(generatedNow)
        val inspectorDisplay = inspection.inspectorName.ifBlank { "Certified Technician" }

        val regOrModel = inspection.registrationNumber
            .ifBlank { "${inspection.brand}_${inspection.model}" }
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "Vehicle" }
        val layoutTag = if (layout == PdfReportLayout.COMPACT) "Compact" else "Detailed"
        val fileName = "DrivecheckIN_${regOrModel}_${layoutTag}_${fileStampFormatter.format(generatedNow)}.pdf"
        val outFile = File(mediaStorageManager.reportsDir(), fileName)

        val document = PdfDocument()
        val renderer = PdfReportRenderer(
            document = document,
            inspection = inspection,
            inspectorName = inspectorDisplay,
            timestampText = timestampText,
            layout = layout
        )

        try {
            renderer.renderFullReport()
            FileOutputStream(outFile).use { output ->
                document.writeTo(output)
            }
        } finally {
            document.close()
        }

        val copiedToDownloads = mediaStorageManager.copyPdfToPublicDownloads(outFile, fileName)
        GeneratedPdfResult(
            file = outFile,
            fileName = fileName,
            generatedTimestampDisplay = timestampText,
            savedToPublicDownloads = copiedToDownloads,
            layout = layout
        )
    }

    private class PdfReportRenderer(
        private val document: PdfDocument,
        private val inspection: VehicleInspection,
        private val inspectorName: String,
        private val timestampText: String,
        private val layout: PdfReportLayout
    ) {
        private val isCompact: Boolean = layout == PdfReportLayout.COMPACT
        private var currentPageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = 0f

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_BORDER
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE_TEXT
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        fun renderFullReport() {
            startNewPage(isCoverHeader = true)
            drawExecutiveSummaryCard()
            if (isCompact) {
                drawCompactVehicleDetailsGrid()
                drawDefectsAndEvidenceSection()
                drawCompactCategorySummaryTable()
                drawAdditionalPhotosSection()
            } else {
                drawVehicleDetailsGrid()
                drawDefectsAndEvidenceSection()
                drawFullChecklistSection()
                drawAdditionalPhotosSection()
            }
            drawRemarksAndSignaturesSection()
            finishCurrentPage()
        }

        private fun startNewPage(isCoverHeader: Boolean) {
            finishCurrentPage()
            currentPageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas

            val c = page.canvas
            fillPaint.color = Color.WHITE
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), fillPaint)

            if (isCoverHeader) {
                drawCoverBanner(c)
                y = 114f
            } else {
                drawContinuationHeader(c)
                y = 58f
            }
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = page.canvas
            // Page footer with inspector name & timestamp repeated cleanly on every page
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.8f
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 32f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 32f, strokePaint)

            textPaint.color = COLOR_MUTED_TEXT
            textPaint.textSize = 8f
            c.drawText(
                "Drivecheck IN  •  Inspector: $inspectorName  •  Generated: $timestampText",
                MARGIN_X,
                PAGE_HEIGHT - 18f,
                textPaint
            )
            val pageLabel = "Page $currentPageNumber"
            val labelWidth = boldPaint.apply { textSize = 8f; color = COLOR_NAVY }.measureText(pageLabel)
            c.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - labelWidth, PAGE_HEIGHT - 18f, boldPaint)

            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun ensureSpace(requiredHeight: Float) {
            if (y + requiredHeight > MAX_Y) {
                startNewPage(isCoverHeader = false)
            }
        }

        private fun drawCoverBanner(c: Canvas) {
            fillPaint.color = COLOR_NAVY
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 98f, fillPaint)

            // Emerald accent bar along bottom edge of header
            fillPaint.color = COLOR_OK
            c.drawRect(0f, 94f, PAGE_WIDTH.toFloat(), 98f, fillPaint)

            // Brand wordmark & subtitle
            boldPaint.color = Color.WHITE
            boldPaint.textSize = 20f
            c.drawText("DRIVECHECK IN", MARGIN_X, 34f, boldPaint)

            textPaint.color = Color.parseColor("#CBD5E1")
            textPaint.textSize = 9.5f
            val layoutLabel = if (isCompact) "COMPACT SUMMARY" else "DETAILED REPORT"
            c.drawText(
                "CERTIFIED VEHICLE PDI  •  ${inspection.inspectionType.displayLabel.uppercase(Locale.ENGLISH)}  •  $layoutLabel",
                MARGIN_X,
                50f,
                textPaint
            )

            // Prominent Inspector Name & Current Timestamp strip directly inside header
            fillPaint.color = COLOR_NAVY_SUBTLE
            c.drawRoundRect(RectF(MARGIN_X, 59f, PAGE_WIDTH - MARGIN_X, 86f), 6f, 6f, fillPaint)

            boldPaint.color = Color.parseColor("#34D399")
            boldPaint.textSize = 8.5f
            c.drawText("INSPECTOR:", MARGIN_X + 10f, 75f, boldPaint)
            boldPaint.color = Color.WHITE
            boldPaint.textSize = 9.5f
            c.drawText(inspectorName.take(32), MARGIN_X + 68f, 75f, boldPaint)

            val stampPrefix = "TIMESTAMP: "
            val fullStamp = "$stampPrefix$timestampText"
            monoPaint.color = Color.parseColor("#E2E8F0")
            monoPaint.textSize = 8.5f
            val stampW = monoPaint.measureText(fullStamp)
            c.drawText(fullStamp, PAGE_WIDTH - MARGIN_X - 10f - stampW, 75f, monoPaint)

            // Report ID top right
            monoPaint.color = Color.parseColor("#94A3B8")
            monoPaint.textSize = 8.5f
            val reportCode = "REPORT #${inspection.id.takeLast(10).uppercase(Locale.ENGLISH)}"
            val codeW = monoPaint.measureText(reportCode)
            c.drawText(reportCode, PAGE_WIDTH - MARGIN_X - codeW, 30f, monoPaint)
        }

        private fun drawContinuationHeader(c: Canvas) {
            fillPaint.color = COLOR_LIGHT_BG
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, fillPaint)
            strokePaint.color = COLOR_BORDER
            c.drawLine(0f, 44f, PAGE_WIDTH.toFloat(), 44f, strokePaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 11f
            c.drawText("DRIVECHECK IN  —  ${inspection.vehicleDisplayTitle}", MARGIN_X, 27f, boldPaint)

            monoPaint.color = COLOR_MUTED_TEXT
            monoPaint.textSize = 8.5f
            val regText = inspection.registrationNumber.ifBlank { inspection.vinChassisNumber.take(17) }
            val w = monoPaint.measureText(regText)
            c.drawText(regText, PAGE_WIDTH - MARGIN_X - w, 27f, monoPaint)
        }

        private fun drawSectionTitle(title: String, badgeText: String? = null, badgeColor: Int = COLOR_COBALT) {
            ensureSpace(32f)
            val c = canvas ?: return
            fillPaint.color = COLOR_COBALT
            c.drawRect(MARGIN_X, y + 2f, MARGIN_X + 3.5f, y + 17f, fillPaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 12f
            c.drawText(title, MARGIN_X + 10f, y + 14f, boldPaint)

            if (!badgeText.isNullOrBlank()) {
                boldPaint.textSize = 8.5f
                val tw = boldPaint.measureText(badgeText)
                val pillRect = RectF(PAGE_WIDTH - MARGIN_X - tw - 16f, y, PAGE_WIDTH - MARGIN_X, y + 18f)
                fillPaint.color = badgeColor
                c.drawRoundRect(pillRect, 9f, 9f, fillPaint)
                boldPaint.color = Color.WHITE
                c.drawText(badgeText, pillRect.left + 8f, pillRect.top + 12f, boldPaint)
            }

            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.7f
            c.drawLine(MARGIN_X, y + 22f, PAGE_WIDTH - MARGIN_X, y + 22f, strokePaint)
            y += 30f
        }

        private fun drawExecutiveSummaryCard() {
            ensureSpace(88f)
            val c = canvas ?: return
            val cardRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 78f)
            fillPaint.color = COLOR_LIGHT_BG
            c.drawRoundRect(cardRect, 8f, 8f, fillPaint)
            strokePaint.color = COLOR_BORDER
            c.drawRoundRect(cardRect, 8f, 8f, strokePaint)

            val score = inspection.overallScore
            val (scoreColor, scoreBg) = when {
                score >= 85 && inspection.defectCount == 0 -> COLOR_OK to COLOR_OK_BG
                score >= 65 -> COLOR_MINOR to COLOR_MINOR_BG
                else -> COLOR_DEFECT to COLOR_DEFECT_BG
            }

            // Score box left
            val scoreRect = RectF(cardRect.left + 10f, cardRect.top + 10f, cardRect.left + 98f, cardRect.bottom - 10f)
            fillPaint.color = scoreBg
            c.drawRoundRect(scoreRect, 6f, 6f, fillPaint)

            boldPaint.color = scoreColor
            boldPaint.textSize = 24f
            val scoreStr = "$score"
            val scoreW = boldPaint.measureText(scoreStr)
            c.drawText(scoreStr, scoreRect.centerX() - (scoreW / 2f) - 8f, scoreRect.top + 34f, boldPaint)
            textPaint.color = scoreColor
            textPaint.textSize = 10f
            c.drawText("/100", scoreRect.centerX() + (scoreW / 2f) - 6f, scoreRect.top + 34f, textPaint)

            boldPaint.textSize = 7.5f
            val subScore = "PDI SCORE"
            val subW = boldPaint.measureText(subScore)
            c.drawText(subScore, scoreRect.centerX() - subW / 2f, scoreRect.bottom - 10f, boldPaint)

            // Vehicle Headline + Verdict middle/right
            val infoLeft = scoreRect.right + 14f
            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 13.5f
            c.drawText(inspection.vehicleDisplayTitle.take(42), infoLeft, cardRect.top + 24f, boldPaint)

            // Verdict pill
            val verdict = inspection.recommendationLabel
            boldPaint.textSize = 8.5f
            val verdictW = boldPaint.measureText(verdict)
            val verdictRect = RectF(infoLeft, cardRect.top + 31f, infoLeft + verdictW + 16f, cardRect.top + 47f)
            fillPaint.color = scoreColor
            c.drawRoundRect(verdictRect, 4f, 4f, fillPaint)
            boldPaint.color = Color.WHITE
            c.drawText(verdict, verdictRect.left + 8f, verdictRect.top + 11f, boldPaint)

            // KPI counts row
            val kpiY = cardRect.bottom - 11f
            drawInlineKpi(c, infoLeft, kpiY, "OK: ${inspection.okCount}", COLOR_OK)
            drawInlineKpi(c, infoLeft + 74f, kpiY, "Minor: ${inspection.minorCount}", COLOR_MINOR)
            drawInlineKpi(c, infoLeft + 152f, kpiY, "Defects: ${inspection.defectCount}", COLOR_DEFECT)
            drawInlineKpi(c, infoLeft + 244f, kpiY, "Photos: ${inspection.totalPhotosCount}", COLOR_COBALT)

            y = cardRect.bottom + 16f
        }

        private fun drawInlineKpi(c: Canvas, x: Float, baselineY: Float, label: String, color: Int) {
            fillPaint.color = color
            c.drawCircle(x + 3.5f, baselineY - 3f, 3.5f, fillPaint)
            boldPaint.color = COLOR_SLATE_TEXT
            boldPaint.textSize = 9f
            c.drawText(label, x + 11f, baselineY, boldPaint)
        }

        private fun drawVehicleDetailsGrid() {
            drawSectionTitle("VEHICLE & INSPECTION DETAILS")
            val formattedOdo = "${NumberFormat.getIntegerInstance(Locale("en", "IN")).format(inspection.odometerKm)} km"
            val rows = listOf(
                ("Brand & Model" to "${inspection.brand} ${inspection.model}") to
                    ("Variant / Trim" to inspection.variant.ifBlank { "Standard" }),
                ("Registration No." to inspection.registrationNumber.ifBlank { "Unregistered / New" }) to
                    ("VIN / Chassis No." to inspection.vinChassisNumber.ifBlank { "Not Recorded" }),
                ("Fuel & Gearbox" to "${inspection.fuelType} • ${inspection.transmission}") to
                    ("Mfg Year / Odometer" to "${inspection.manufacturingYear} • $formattedOdo"),
                ("Exterior Color" to inspection.color.ifBlank { "—" }) to
                    ("Ownership / Stock" to inspection.ownershipType.ifBlank { "—" }),
                ("Client Name" to inspection.clientName.ifBlank { "—" }) to
                    ("Client Phone" to inspection.clientPhone.ifBlank { "—" }),
                ("Dealer / Seller" to inspection.dealerOrSellerName.ifBlank { "—" }) to
                    ("Inspection City" to inspection.cityLocation.ifBlank { "—" }),
                ("Inspector Name" to inspectorName) to
                    ("Report Timestamp" to timestampText)
            )

            val halfWidth = CONTENT_WIDTH / 2f
            val rowHeight = 26f
            rows.forEachIndexed { index, (leftPair, rightPair) ->
                ensureSpace(rowHeight + 2f)
                val c = canvas ?: return
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight)
                fillPaint.color = if (index % 2 == 0) COLOR_LIGHT_BG else Color.WHITE
                c.drawRect(rect, fillPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.6f
                c.drawRect(rect, strokePaint)
                c.drawLine(MARGIN_X + halfWidth, y, MARGIN_X + halfWidth, y + rowHeight, strokePaint)

                drawKeyValueCell(c, MARGIN_X + 8f, y, leftPair.first, leftPair.second, halfWidth - 16f)
                drawKeyValueCell(c, MARGIN_X + halfWidth + 8f, y, rightPair.first, rightPair.second, halfWidth - 16f)
                y += rowHeight
            }
            y += 16f
        }

        private fun drawCompactVehicleDetailsGrid() {
            drawSectionTitle("VEHICLE & INSPECTION SUMMARY")
            val formattedOdo = "${NumberFormat.getIntegerInstance(Locale("en", "IN")).format(inspection.odometerKm)} km"
            val rows = listOf(
                listOf(
                    "Vehicle" to inspection.vehicleDisplayTitle,
                    "Registration" to inspection.registrationNumber.ifBlank { "New / Unregistered" },
                    "VIN / Chassis" to inspection.vinChassisNumber.ifBlank { "Not Recorded" }
                ),
                listOf(
                    "Fuel & Gearbox" to "${inspection.fuelType} • ${inspection.transmission}",
                    "Year & Odometer" to "${inspection.manufacturingYear} • $formattedOdo",
                    "Color & Stock" to "${inspection.color.ifBlank { "—" }} • ${inspection.ownershipType.ifBlank { "—" }}"
                ),
                listOf(
                    "Client" to "${inspection.clientName.ifBlank { "—" }} ${if (inspection.clientPhone.isNotBlank()) "(${inspection.clientPhone})" else ""}".trim(),
                    "Dealer / City" to "${inspection.dealerOrSellerName.ifBlank { "—" }} • ${inspection.cityLocation.ifBlank { "—" }}",
                    "Inspector" to inspectorName
                )
            )

            val colWidth = CONTENT_WIDTH / 3f
            val rowHeight = 23f
            rows.forEachIndexed { index, triple ->
                ensureSpace(rowHeight + 2f)
                val c = canvas ?: return
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight)
                fillPaint.color = if (index % 2 == 0) COLOR_LIGHT_BG else Color.WHITE
                c.drawRect(rect, fillPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.6f
                c.drawRect(rect, strokePaint)
                c.drawLine(MARGIN_X + colWidth, y, MARGIN_X + colWidth, y + rowHeight, strokePaint)
                c.drawLine(MARGIN_X + colWidth * 2f, y, MARGIN_X + colWidth * 2f, y + rowHeight, strokePaint)

                triple.forEachIndexed { colIdx, (label, value) ->
                    val cellX = MARGIN_X + (colIdx * colWidth) + 6f
                    textPaint.color = COLOR_MUTED_TEXT
                    textPaint.textSize = 6.8f
                    c.drawText(label.uppercase(Locale.ENGLISH), cellX, y + 8.5f, textPaint)

                    boldPaint.color = COLOR_NAVY
                    boldPaint.textSize = 8.4f
                    c.drawText(ellipsizeText(value, boldPaint, colWidth - 12f), cellX, y + 18.5f, boldPaint)
                }
                y += rowHeight
            }
            y += 12f
        }

        private fun drawKeyValueCell(
            c: Canvas,
            x: Float,
            topY: Float,
            label: String,
            value: String,
            maxWidth: Float
        ) {
            textPaint.color = COLOR_MUTED_TEXT
            textPaint.textSize = 7.5f
            c.drawText(label.uppercase(Locale.ENGLISH), x, topY + 10f, textPaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 9.2f
            val clipped = ellipsizeText(value, boldPaint, maxWidth)
            c.drawText(clipped, x, topY + 21f, boldPaint)
        }

        private fun drawDefectsAndEvidenceSection() {
            val issues = inspection.defectsAndMinorItems
            val badge = if (issues.isEmpty()) "0 ISSUES" else "${issues.size} FLAGGED"
            val badgeColor = if (issues.isEmpty()) COLOR_OK else COLOR_DEFECT
            drawSectionTitle("DEFECTS, REMARKS & PHOTO EVIDENCE", badge, badgeColor)

            if (issues.isEmpty()) {
                ensureSpace(36f)
                val c = canvas ?: return
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 30f)
                fillPaint.color = COLOR_OK_BG
                c.drawRoundRect(rect, 6f, 6f, fillPaint)
                boldPaint.color = COLOR_OK
                boldPaint.textSize = 10f
                c.drawText("No major defects or minor issues were recorded during this PDI inspection.", rect.left + 12f, rect.top + 19f, boldPaint)
                y = rect.bottom + 14f
                return
            }

            issues.forEach { item ->
                drawDefectItemCard(item)
            }
            y += 6f
        }

        private fun drawDefectItemCard(item: CheckpointItem) {
            val remarkText = item.remark.ifBlank { "Flagged by technician during physical inspection." }
            textPaint.textSize = 9.5f
            val wrappedRemarks = wrapText("Remark: $remarkText", textPaint, CONTENT_WIDTH - 24f)
            val headerAndRemarkHeight = 30f + (wrappedRemarks.size * 13f) + 8f

            ensureSpace(headerAndRemarkHeight + 8f)
            val c = canvas ?: return
            val isDefect = item.status == CheckStatus.DEFECT
            val accentColor = if (isDefect) COLOR_DEFECT else COLOR_MINOR
            val badgeBg = if (isDefect) COLOR_DEFECT_BG else COLOR_MINOR_BG

            val boxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + headerAndRemarkHeight)
            fillPaint.color = COLOR_LIGHT_BG
            c.drawRoundRect(boxRect, 6f, 6f, fillPaint)
            strokePaint.color = accentColor
            strokePaint.strokeWidth = 0.9f
            c.drawRoundRect(boxRect, 6f, 6f, strokePaint)

            // Left severity stripe
            fillPaint.color = accentColor
            c.drawRoundRect(RectF(boxRect.left, boxRect.top, boxRect.left + 4f, boxRect.bottom), 2f, 2f, fillPaint)

            // Title & category
            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 10.5f
            c.drawText(item.title, boxRect.left + 12f, boxRect.top + 16f, boldPaint)

            textPaint.color = COLOR_MUTED_TEXT
            textPaint.textSize = 8f
            c.drawText(item.category.uppercase(Locale.ENGLISH), boxRect.left + 12f, boxRect.top + 27f, textPaint)

            // Severity badge top-right
            val statusLabel = item.status.label.uppercase(Locale.ENGLISH)
            boldPaint.textSize = 8.5f
            val pillW = boldPaint.measureText(statusLabel) + 14f
            val pillRect = RectF(boxRect.right - pillW - 10f, boxRect.top + 8f, boxRect.right - 10f, boxRect.top + 23f)
            fillPaint.color = badgeBg
            c.drawRoundRect(pillRect, 4f, 4f, fillPaint)
            boldPaint.color = accentColor
            c.drawText(statusLabel, pillRect.left + 7f, pillRect.top + 11f, boldPaint)

            // Wrapped remark lines
            var lineY = boxRect.top + 41f
            textPaint.color = COLOR_SLATE_TEXT
            textPaint.textSize = 9.5f
            wrappedRemarks.forEach { line ->
                c.drawText(line, boxRect.left + 12f, lineY, textPaint)
                lineY += 13f
            }

            y = boxRect.bottom + 8f

            // Render all photos attached to this defect right beneath the remark card
            if (item.photos.isNotEmpty()) {
                drawPhotoGrid(item.photos, defaultCaptionPrefix = item.title)
            }
        }

        private fun drawPhotoGrid(photos: List<PhotoAttachment>, defaultCaptionPrefix: String) {
            val validPhotos = photos.filter { it.filePath.isNotBlank() && File(it.filePath).exists() }
            val captionOnlyPhotos = photos.filter { it.filePath.isBlank() || !File(it.filePath).exists() }

            val columns = if (isCompact) 3 else 2
            val colGap = if (isCompact) 8f else 12f
            val cellWidth = (CONTENT_WIDTH - (colGap * (columns - 1))) / columns.toFloat()
            val imageHeight = if (isCompact) 84f else 132f
            val captionHeight = if (isCompact) 22f else 26f
            val cellTotalHeight = imageHeight + captionHeight

            validPhotos.chunked(columns).forEach { rowPhotos ->
                ensureSpace(cellTotalHeight + 8f)
                val c = canvas ?: return
                rowPhotos.forEachIndexed { colIndex, photo ->
                    val left = MARGIN_X + (colIndex * (cellWidth + colGap))
                    val cardRect = RectF(left, y, left + cellWidth, y + cellTotalHeight)
                    fillPaint.color = Color.WHITE
                    c.drawRoundRect(cardRect, 5f, 5f, fillPaint)
                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.8f
                    c.drawRoundRect(cardRect, 5f, 5f, strokePaint)

                    val imgRect = RectF(left + 3f, y + 3f, left + cellWidth - 3f, y + imageHeight)
                    drawScaledPhotoIntoRect(c, photo.filePath, imgRect)

                    val caption = photo.remark.ifBlank { "$defaultCaptionPrefix — Photo" }
                    textPaint.color = COLOR_SLATE_TEXT
                    textPaint.textSize = if (isCompact) 7.4f else 8.2f
                    val wrappedCaption = wrapText(caption, textPaint, cellWidth - 10f).take(2)
                    var capY = imgRect.bottom + if (isCompact) 9.5f else 11f
                    wrappedCaption.forEach { capLine ->
                        c.drawText(capLine, left + 5f, capY, textPaint)
                        capY += if (isCompact) 8.8f else 10f
                    }
                }
                y += cellTotalHeight + if (isCompact) 8f else 10f
            }

            if (captionOnlyPhotos.isNotEmpty()) {
                captionOnlyPhotos.forEach { photo ->
                    ensureSpace(16f)
                    val c = canvas ?: return
                    textPaint.color = COLOR_MUTED_TEXT
                    textPaint.textSize = 8.5f
                    val text = "• Photo Note: ${photo.remark.ifBlank { defaultCaptionPrefix }} (local image stored on original device)"
                    c.drawText(ellipsizeText(text, textPaint, CONTENT_WIDTH - 12f), MARGIN_X + 8f, y + 10f, textPaint)
                    y += 15f
                }
            }
        }

        private fun drawScaledPhotoIntoRect(c: Canvas, filePath: String, targetRect: RectF) {
            val bitmap = decodeSampledBitmap(filePath, 600, 420)
            if (bitmap == null) {
                fillPaint.color = COLOR_CARD_BG
                c.drawRect(targetRect, fillPaint)
                textPaint.color = COLOR_MUTED_TEXT
                textPaint.textSize = 8.5f
                c.drawText("Image unavailable", targetRect.left + 12f, targetRect.centerY(), textPaint)
                return
            }
            try {
                // Center-crop fit to preserve natural aspect ratio without stretching
                val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
                val dstRatio = targetRect.width() / targetRect.height()
                val srcRect = if (srcRatio > dstRatio) {
                    val cropWidth = (bitmap.height * dstRatio).toInt()
                    val leftOffset = ((bitmap.width - cropWidth) / 2).coerceAtLeast(0)
                    Rect(leftOffset, 0, leftOffset + cropWidth, bitmap.height)
                } else {
                    val cropHeight = (bitmap.width / dstRatio).toInt()
                    val topOffset = ((bitmap.height - cropHeight) / 2).coerceAtLeast(0)
                    Rect(0, topOffset, bitmap.width, topOffset + cropHeight)
                }
                c.drawBitmap(bitmap, srcRect, targetRect, null)
            } finally {
                bitmap.recycle()
            }
        }

        private fun drawFullChecklistSection() {
            drawSectionTitle("COMPLETE QUALITY INSPECTION CHECKLIST")
            val grouped = inspection.checkpoints.groupBy { it.category }

            grouped.forEach { (category, items) ->
                ensureSpace(44f)
                val c = canvas ?: return
                val catRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 20f)
                fillPaint.color = COLOR_CARD_BG
                c.drawRect(catRect, fillPaint)
                boldPaint.color = COLOR_NAVY
                boldPaint.textSize = 9.5f
                c.drawText(category.uppercase(Locale.ENGLISH), catRect.left + 8f, catRect.top + 13.5f, boldPaint)
                y += 22f

                items.forEach { item ->
                    val hasRemark = item.remark.isNotBlank()
                    val rowH = if (hasRemark) 30f else 20f
                    ensureSpace(rowH + 2f)
                    val pageCanvas = canvas ?: return

                    strokePaint.color = COLOR_BORDER
                    strokePaint.strokeWidth = 0.5f
                    pageCanvas.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, strokePaint)

                    textPaint.color = COLOR_SLATE_TEXT
                    textPaint.textSize = 9f
                    val photoTag = if (item.photos.isNotEmpty()) "  [${item.photos.size} photo${if (item.photos.size > 1) "s" else ""}]" else ""
                    pageCanvas.drawText(
                        ellipsizeText(item.title + photoTag, textPaint, CONTENT_WIDTH - 80f),
                        MARGIN_X + 6f,
                        y + 13f,
                        textPaint
                    )

                    if (hasRemark) {
                        textPaint.color = COLOR_MUTED_TEXT
                        textPaint.textSize = 8f
                        pageCanvas.drawText(
                            ellipsizeText("Note: ${item.remark}", textPaint, CONTENT_WIDTH - 80f),
                            MARGIN_X + 6f,
                            y + 25f,
                            textPaint
                        )
                    }

                    // Status pill on right
                    val (stColor, stBg) = when (item.status) {
                        CheckStatus.OK -> COLOR_OK to COLOR_OK_BG
                        CheckStatus.MINOR -> COLOR_MINOR to COLOR_MINOR_BG
                        CheckStatus.DEFECT -> COLOR_DEFECT to COLOR_DEFECT_BG
                        CheckStatus.NA, CheckStatus.PENDING -> COLOR_NA to COLOR_NA_BG
                    }
                    val pillRect = RectF(PAGE_WIDTH - MARGIN_X - 58f, y + 3f, PAGE_WIDTH - MARGIN_X - 4f, y + 16.5f)
                    fillPaint.color = stBg
                    pageCanvas.drawRoundRect(pillRect, 3f, 3f, fillPaint)
                    boldPaint.color = stColor
                    boldPaint.textSize = 7.8f
                    val stText = item.status.label.uppercase(Locale.ENGLISH)
                    val stW = boldPaint.measureText(stText)
                    pageCanvas.drawText(stText, pillRect.centerX() - stW / 2f, pillRect.top + 10f, boldPaint)

                    y += rowH
                }
                y += 10f
            }
        }

        private fun drawCompactCategorySummaryTable() {
            drawSectionTitle(
                title = "CATEGORY SCORECARD SUMMARY",
                badgeText = "${inspection.checkpoints.size} CHECKS",
                badgeColor = COLOR_NAVY
            )
            val grouped = inspection.checkpoints.groupBy { it.category }

            // Header row
            ensureSpace(24f)
            val headerCanvas = canvas ?: return
            val headerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 19f)
            fillPaint.color = COLOR_CARD_BG
            headerCanvas.drawRect(headerRect, fillPaint)
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.6f
            headerCanvas.drawRect(headerRect, strokePaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 8f
            headerCanvas.drawText("INSPECTION CATEGORY", MARGIN_X + 8f, y + 12.5f, boldPaint)
            headerCanvas.drawText("OK", MARGIN_X + 270f, y + 12.5f, boldPaint)
            headerCanvas.drawText("MINOR", MARGIN_X + 322f, y + 12.5f, boldPaint)
            headerCanvas.drawText("DEFECT", MARGIN_X + 382f, y + 12.5f, boldPaint)
            headerCanvas.drawText("RESULT", PAGE_WIDTH - MARGIN_X - 58f, y + 12.5f, boldPaint)
            y += 19f

            val rowH = 19f
            grouped.entries.forEachIndexed { idx, (category, items) ->
                ensureSpace(rowH + 2f)
                val c = canvas ?: return
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH)
                fillPaint.color = if (idx % 2 == 0) Color.WHITE else COLOR_LIGHT_BG
                c.drawRect(rect, fillPaint)
                strokePaint.color = COLOR_BORDER
                strokePaint.strokeWidth = 0.5f
                c.drawRect(rect, strokePaint)

                val ok = items.count { it.status == CheckStatus.OK }
                val minor = items.count { it.status == CheckStatus.MINOR }
                val defect = items.count { it.status == CheckStatus.DEFECT }
                val checked = items.count { it.status != CheckStatus.PENDING }

                textPaint.color = COLOR_SLATE_TEXT
                textPaint.textSize = 8.6f
                c.drawText(
                    ellipsizeText("$category ($checked/${items.size})", textPaint, 250f),
                    MARGIN_X + 8f,
                    y + 12.5f,
                    textPaint
                )

                boldPaint.textSize = 8.5f
                boldPaint.color = COLOR_OK
                c.drawText("$ok", MARGIN_X + 272f, y + 12.5f, boldPaint)

                boldPaint.color = if (minor > 0) COLOR_MINOR else COLOR_MUTED_TEXT
                c.drawText("$minor", MARGIN_X + 332f, y + 12.5f, boldPaint)

                boldPaint.color = if (defect > 0) COLOR_DEFECT else COLOR_MUTED_TEXT
                c.drawText("$defect", MARGIN_X + 394f, y + 12.5f, boldPaint)

                val (resLabel, resColor, resBg) = when {
                    defect > 0 -> Triple("DEFECT", COLOR_DEFECT, COLOR_DEFECT_BG)
                    minor > 0 -> Triple("MINOR", COLOR_MINOR, COLOR_MINOR_BG)
                    ok > 0 -> Triple("PASS", COLOR_OK, COLOR_OK_BG)
                    else -> Triple("N/A", COLOR_NA, COLOR_NA_BG)
                }
                val pillRect = RectF(PAGE_WIDTH - MARGIN_X - 58f, y + 2.5f, PAGE_WIDTH - MARGIN_X - 4f, y + 16f)
                fillPaint.color = resBg
                c.drawRoundRect(pillRect, 3f, 3f, fillPaint)
                boldPaint.color = resColor
                boldPaint.textSize = 7.5f
                val w = boldPaint.measureText(resLabel)
                c.drawText(resLabel, pillRect.centerX() - w / 2f, pillRect.top + 9.8f, boldPaint)

                y += rowH
            }
            y += 12f
        }

        private fun drawAdditionalPhotosSection() {
            val okPhotos = inspection.checkpoints
                .filter { it.status != CheckStatus.DEFECT && it.status != CheckStatus.MINOR }
                .flatMap { cp ->
                    cp.photos.map { p ->
                        p.copy(remark = if (p.remark.isBlank()) cp.title else "${cp.title}: ${p.remark}")
                    }
                }
            val combined = if (isCompact) {
                inspection.generalPhotos.take(6)
            } else {
                inspection.generalPhotos + okPhotos
            }
            if (combined.isEmpty()) return

            val sectionLabel = if (isCompact) "KEY VEHICLE PHOTOS" else "ADDITIONAL VEHICLE & DOCUMENTATION PHOTOS"
            drawSectionTitle(sectionLabel, "${combined.size} PHOTOS", COLOR_COBALT)
            drawPhotoGrid(combined, defaultCaptionPrefix = "Vehicle View")
        }

        private fun drawRemarksAndSignaturesSection() {
            drawSectionTitle("FINAL REMARKS & DIGITAL SIGN-OFF")

            val summaryText = inspection.overallRemarks.ifBlank {
                "Physical and mechanical inspection completed as per Drivecheck IN PDI protocol."
            }
            textPaint.textSize = 9.5f
            val wrapped = wrapText(summaryText, textPaint, CONTENT_WIDTH - 20f)
            val remarksHeight = 20f + wrapped.size * 13f + 8f
            ensureSpace(remarksHeight + 125f)

            val c = canvas ?: return
            val remarksRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + remarksHeight)
            fillPaint.color = COLOR_LIGHT_BG
            c.drawRoundRect(remarksRect, 6f, 6f, fillPaint)
            strokePaint.color = COLOR_BORDER
            c.drawRoundRect(remarksRect, 6f, 6f, strokePaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 8.5f
            c.drawText("INSPECTOR SUMMARY NOTES", remarksRect.left + 10f, remarksRect.top + 14f, boldPaint)

            var rY = remarksRect.top + 28f
            textPaint.color = COLOR_SLATE_TEXT
            textPaint.textSize = 9.5f
            wrapped.forEach { line ->
                c.drawText(line, remarksRect.left + 10f, rY, textPaint)
                rY += 13f
            }
            y = remarksRect.bottom + 14f

            // Dual Signature Cards side by side
            val sigGap = 14f
            val sigW = (CONTENT_WIDTH - sigGap) / 2f
            val sigH = 104f
            ensureSpace(sigH + 16f)
            val sigCanvas = canvas ?: return

            drawSignatureBox(
                c = sigCanvas,
                rect = RectF(MARGIN_X, y, MARGIN_X + sigW, y + sigH),
                roleTitle = "INSPECTOR SIGNATURE",
                signerName = inspectorName,
                subCaption = "Signed: $timestampText",
                signaturePath = inspection.inspectorSignaturePath
            )
            drawSignatureBox(
                c = sigCanvas,
                rect = RectF(MARGIN_X + sigW + sigGap, y, PAGE_WIDTH - MARGIN_X, y + sigH),
                roleTitle = "CLIENT / DEALER ACKNOWLEDGEMENT",
                signerName = inspection.clientName.ifBlank { inspection.dealerOrSellerName.ifBlank { "Client Representative" } },
                subCaption = "Drivecheck IN Certified PDI",
                signaturePath = inspection.clientSignaturePath
            )
            y += sigH + 10f
        }

        private fun drawSignatureBox(
            c: Canvas,
            rect: RectF,
            roleTitle: String,
            signerName: String,
            subCaption: String,
            signaturePath: String
        ) {
            fillPaint.color = Color.WHITE
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            strokePaint.color = COLOR_BORDER
            strokePaint.strokeWidth = 0.9f
            c.drawRoundRect(rect, 6f, 6f, strokePaint)

            boldPaint.color = COLOR_MUTED_TEXT
            boldPaint.textSize = 7.5f
            c.drawText(roleTitle, rect.left + 10f, rect.top + 14f, boldPaint)

            val sigArea = RectF(rect.left + 10f, rect.top + 20f, rect.right - 10f, rect.bottom - 32f)
            if (signaturePath.isNotBlank() && File(signaturePath).exists()) {
                val bmp = decodeSampledBitmap(signaturePath, 420, 160)
                if (bmp != null) {
                    try {
                        val ratio = minOf(sigArea.width() / bmp.width.toFloat(), sigArea.height() / bmp.height.toFloat())
                        val drawW = bmp.width * ratio
                        val drawH = bmp.height * ratio
                        val dst = RectF(
                            sigArea.centerX() - drawW / 2f,
                            sigArea.centerY() - drawH / 2f,
                            sigArea.centerX() + drawW / 2f,
                            sigArea.centerY() + drawH / 2f
                        )
                        c.drawBitmap(bmp, null, dst, null)
                    } finally {
                        bmp.recycle()
                    }
                }
            } else {
                textPaint.color = Color.parseColor("#94A3B8")
                textPaint.textSize = 8.5f
                c.drawText("No digital signature captured", sigArea.left + 4f, sigArea.centerY() + 3f, textPaint)
            }

            strokePaint.color = COLOR_BORDER
            c.drawLine(rect.left + 10f, rect.bottom - 28f, rect.right - 10f, rect.bottom - 28f, strokePaint)

            boldPaint.color = COLOR_NAVY
            boldPaint.textSize = 9f
            c.drawText(ellipsizeText(signerName, boldPaint, rect.width() - 20f), rect.left + 10f, rect.bottom - 16f, boldPaint)

            textPaint.color = COLOR_MUTED_TEXT
            textPaint.textSize = 7.5f
            c.drawText(ellipsizeText(subCaption, textPaint, rect.width() - 20f), rect.left + 10f, rect.bottom - 6f, textPaint)
        }

        private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
            return try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, opts)
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
                var inSampleSize = 1
                if (opts.outHeight > reqHeight || opts.outWidth > reqWidth) {
                    val halfH = opts.outHeight / 2
                    val halfW = opts.outWidth / 2
                    while ((halfH / inSampleSize) >= reqHeight && (halfW / inSampleSize) >= reqWidth) {
                        inSampleSize *= 2
                    }
                }
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            } catch (_: Exception) {
                null
            }
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
            val words = text.replace("\n", " \n ").split(Regex(" +"))
            val lines = mutableListOf<String>()
            var current = StringBuilder()

            words.forEach { word ->
                if (word == "\n") {
                    lines.add(current.toString().trim())
                    current = StringBuilder()
                } else {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (paint.measureText(candidate) <= maxWidth) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) lines.add(current.toString())
                        current = StringBuilder(word)
                    }
                }
            }
            if (current.isNotEmpty()) lines.add(current.toString())
            return if (lines.isEmpty()) listOf("") else lines
        }

        private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            var end = text.length
            while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
                end--
            }
            return text.substring(0, end.coerceAtLeast(1)) + ellipsis
        }
    }
}
