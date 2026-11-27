package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.LocalInspectionColors
import java.io.File

/**
 * Direct on-screen signature canvas component for Inspector and Client PDI sign-off.
 * Consumes pointer gestures immediately so vertical strokes work smoothly inside scrollable lists
 * without accidentally scrolling the parent container.
 */
@Composable
fun InlineSignatureCanvasCard(
    title: String,
    signerName: String,
    savedSignaturePath: String,
    onSaveSignatureBitmap: (Bitmap) -> Unit,
    onClearSavedSignature: () -> Unit,
    testTagPrefix: String
) {
    val semanticColors = LocalInspectionColors.current
    val hasSavedFile = savedSignaturePath.isNotBlank() && File(savedSignaturePath).exists()

    var isEditing by remember(savedSignaturePath) { mutableStateOf(!hasSavedFile) }
    var showFullScreenDialog by remember { mutableStateOf(false) }

    val strokes = remember(savedSignaturePath) { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember(savedSignaturePath) { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 320)) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (hasSavedFile && !isEditing) 1.2.dp else 1.dp,
            color = if (hasSavedFile && !isEditing) semanticColors.ok else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_signature_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = signerName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasSavedFile && !isEditing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Signature saved",
                            tint = semanticColors.ok,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Signed",
                            style = MaterialTheme.typography.labelMedium,
                            color = semanticColors.ok
                        )
                    }
                } else {
                    IconButton(
                        onClick = { showFullScreenDialog = true },
                        modifier = Modifier.testTag("${testTagPrefix}_expand_sig_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Expand signature pad"
                        )
                    }
                }
            }

            if (hasSavedFile && !isEditing) {
                // Saved Signature Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    AsyncImage(
                        model = File(savedSignaturePath),
                        contentDescription = "$title preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            strokes.clear()
                            activeStroke = emptyList()
                            isEditing = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${testTagPrefix}_resign_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-Sign")
                    }

                    TextButton(
                        onClick = {
                            strokes.clear()
                            activeStroke = emptyList()
                            onClearSavedSignature()
                            isEditing = true
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${testTagPrefix}_delete_sig_btn")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                // Direct On-Screen Interactive Signature Canvas
                SignatureDrawingSurface(
                    strokes = strokes,
                    activeStroke = activeStroke,
                    onSizeChanged = { canvasSize = it },
                    onStrokeStart = { pos -> activeStroke = listOf(pos) },
                    onStrokeMove = { pos -> activeStroke = activeStroke + pos },
                    onStrokeEnd = {
                        if (activeStroke.isNotEmpty()) {
                            strokes.add(activeStroke)
                            activeStroke = emptyList()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .testTag("${testTagPrefix}_inline_canvas")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                strokes.removeAt(strokes.lastIndex)
                            }
                        },
                        enabled = strokes.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${testTagPrefix}_undo_sig_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last stroke", modifier = Modifier.size(18.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            strokes.clear()
                            activeStroke = emptyList()
                        },
                        enabled = strokes.isNotEmpty() || activeStroke.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${testTagPrefix}_clear_sig_btn")
                    ) {
                        Text("Clear")
                    }

                    Button(
                        onClick = {
                            val bmp = renderStrokesToBitmap(
                                strokes = strokes.toList(),
                                sourceWidth = canvasSize.width.coerceAtLeast(1),
                                sourceHeight = canvasSize.height.coerceAtLeast(1)
                            )
                            onSaveSignatureBitmap(bmp)
                            isEditing = false
                        },
                        enabled = strokes.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("${testTagPrefix}_save_sig_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirm Sign")
                    }
                }
            }
        }
    }

    if (showFullScreenDialog) {
        SignaturePadDialog(
            title = title,
            subtitle = "Sign clearly for $signerName — embedded on PDF report",
            onDismiss = { showFullScreenDialog = false },
            onSaveBitmap = { bitmap ->
                onSaveSignatureBitmap(bitmap)
                isEditing = false
                showFullScreenDialog = false
            }
        )
    }
}

@Composable
private fun SignatureDrawingSurface(
    strokes: List<List<Offset>>,
    activeStroke: List<Offset>,
    onSizeChanged: (IntSize) -> Unit,
    onStrokeStart: (Offset) -> Unit,
    onStrokeMove: (Offset) -> Unit,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
            .border(
                BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                RoundedCornerShape(6.dp)
            )
            .onSizeChanged(onSizeChanged)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()
                    onStrokeStart(down.position)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            onStrokeEnd()
                            break
                        }
                        change.consume()
                        onStrokeMove(change.position)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle signature baseline guide
            val guideY = size.height * 0.78f
            drawLine(
                color = Color(0xFFD6D6D6),
                start = Offset(20f, guideY),
                end = Offset(size.width - 20f, guideY),
                strokeWidth = 2f
            )

            val allLines = strokes + listOf(activeStroke)
            allLines.forEach { points ->
                if (points.size > 1) {
                    val path = buildSmoothComposePath(points)
                    drawPath(
                        path = path,
                        color = Color(0xFF111827),
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                } else if (points.size == 1) {
                    drawCircle(
                        color = Color(0xFF111827),
                        radius = 3f,
                        center = points.first()
                    )
                }
            }
        }

        if (strokes.isEmpty() && activeStroke.isEmpty()) {
            Text(
                text = "Sign directly here with finger or stylus",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9E9E9E),
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

private fun buildSmoothComposePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 1 until points.size - 1) {
        val midX = (points[i].x + points[i + 1].x) / 2f
        val midY = (points[i].y + points[i + 1].y) / 2f
        path.quadraticTo(points[i].x, points[i].y, midX, midY)
    }
    path.lineTo(points.last().x, points.last().y)
    return path
}

@Composable
fun SignaturePadDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 320)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(8.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close signature pad")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SignatureDrawingSurface(
                    strokes = strokes,
                    activeStroke = activeStroke,
                    onSizeChanged = { canvasSize = it },
                    onStrokeStart = { pos -> activeStroke = listOf(pos) },
                    onStrokeMove = { pos -> activeStroke = activeStroke + pos },
                    onStrokeEnd = {
                        if (activeStroke.isNotEmpty()) {
                            strokes.add(activeStroke)
                            activeStroke = emptyList()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .testTag("signature_canvas")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            strokes.clear()
                            activeStroke = emptyList()
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clear_signature_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear")
                    }

                    Button(
                        onClick = {
                            val bmp = renderStrokesToBitmap(
                                strokes = strokes.toList(),
                                sourceWidth = canvasSize.width.coerceAtLeast(1),
                                sourceHeight = canvasSize.height.coerceAtLeast(1)
                            )
                            onSaveBitmap(bmp)
                        },
                        enabled = strokes.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("save_signature_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Signature")
                    }
                }
            }
        }
    }
}

private fun renderStrokesToBitmap(
    strokes: List<List<Offset>>,
    sourceWidth: Int,
    sourceHeight: Int
): Bitmap {
    val targetW = 840
    val targetH = 340
    val scaleX = targetW.toFloat() / sourceWidth.toFloat()
    val scaleY = targetH.toFloat() / sourceHeight.toFloat()

    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(AndroidColor.WHITE)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#111827")
        style = AndroidPaint.Style.STROKE
        strokeWidth = 6.5f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    strokes.forEach { points ->
        if (points.size > 1) {
            val path = AndroidPath()
            path.moveTo(points.first().x * scaleX, points.first().y * scaleY)
            if (points.size == 2) {
                path.lineTo(points[1].x * scaleX, points[1].y * scaleY)
            } else {
                for (i in 1 until points.size - 1) {
                    val midX = (points[i].x + points[i + 1].x) / 2f * scaleX
                    val midY = (points[i].y + points[i + 1].y) / 2f * scaleY
                    path.quadTo(points[i].x * scaleX, points[i].y * scaleY, midX, midY)
                }
                path.lineTo(points.last().x * scaleX, points.last().y * scaleY)
            }
            canvas.drawPath(path, paint)
        } else if (points.size == 1) {
            paint.style = AndroidPaint.Style.FILL
            canvas.drawCircle(points.first().x * scaleX, points.first().y * scaleY, 3.5f, paint)
            paint.style = AndroidPaint.Style.STROKE
        }
    }
    return bitmap
}
