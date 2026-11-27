package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.PhotoAttachment
import java.io.File

@Composable
fun PhotoEvidenceStrip(
    photos: List<PhotoAttachment>,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onUpdatePhotoRemark: (photoId: String, newRemark: String) -> Unit,
    onDeletePhoto: (photoId: String) -> Unit,
    testTagPrefix: String
) {
    var editingPhoto by remember { mutableStateOf<PhotoAttachment?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCaptureCamera,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .weight(1f)
                    .testTag("${testTagPrefix}_camera_btn")
            ) {
                Icon(Icons.Default.AddAPhoto, contentDescription = "Take photo with camera", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Camera", maxLines = 1)
            }

            OutlinedButton(
                onClick = onPickGallery,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .weight(1f)
                    .testTag("${testTagPrefix}_gallery_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick photo from gallery", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery", maxLines = 1)
            }
        }

        if (photos.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(photos, key = { it.id }) { photo ->
                    PhotoEvidenceCard(
                        photo = photo,
                        onClick = { editingPhoto = photo },
                        onDelete = { onDeletePhoto(photo.id) }
                    )
                }
            }
        }
    }

    editingPhoto?.let { activePhoto ->
        PhotoRemarkDialog(
            photo = activePhoto,
            onDismiss = { editingPhoto = null },
            onSaveRemark = { updatedRemark ->
                onUpdatePhotoRemark(activePhoto.id, updatedRemark)
                editingPhoto = null
            },
            onDelete = {
                onDeletePhoto(activePhoto.id)
                editingPhoto = null
            }
        )
    }
}

@Composable
private fun PhotoEvidenceCard(
    photo: PhotoAttachment,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val file = remember(photo.filePath) { File(photo.filePath) }
                if (photo.filePath.isNotBlank() && file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = photo.remark.ifBlank { "Inspection evidence photo" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "Cloud Photo Note",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .background(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove photo",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = photo.remark.ifBlank { "Add photo remark" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (photo.remark.isBlank()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PhotoRemarkDialog(
    photo: PhotoAttachment,
    onDismiss: () -> Unit,
    onSaveRemark: (String) -> Unit,
    onDelete: () -> Unit
) {
    var remarkText by remember(photo.id) { mutableStateOf(photo.remark) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Photo Evidence & Remark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val file = remember(photo.filePath) { File(photo.filePath) }
                if (photo.filePath.isNotBlank() && file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = "Full photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                OutlinedTextField(
                    value = remarkText,
                    onValueChange = { remarkText = it.take(180) },
                    label = { Text("Photo Remark / Caption") },
                    placeholder = { Text("e.g., 4cm scuff on front left bumper corner") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_remark_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveRemark(remarkText.trim()) },
                modifier = Modifier.testTag("save_photo_remark_btn")
            ) {
                Text("Save Remark")
            }
        }
    )
}
