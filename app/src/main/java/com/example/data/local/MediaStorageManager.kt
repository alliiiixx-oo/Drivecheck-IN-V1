package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaStorageManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val authority: String = "${appContext.packageName}.fileprovider"

    private fun mediaDir(inspectionId: String): File {
        val safeId = inspectionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(appContext.filesDir, "inspection_media/$safeId").apply {
            if (!exists()) mkdirs()
        }
    }

    fun reportsDir(): File {
        return File(appContext.filesDir, "reports").apply {
            if (!exists()) mkdirs()
        }
    }

    fun createCameraCaptureTarget(): Pair<File, Uri> {
        val cacheDir = File(appContext.cacheDir, "camera_capture").apply {
            if (!exists()) mkdirs()
        }
        val tempFile = File(cacheDir, "cap_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}.jpg")
        val uri = FileProvider.getUriForFile(appContext, authority, tempFile)
        return tempFile to uri
    }

    suspend fun importAndCompressImage(inspectionId: String, sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val inputStream = appContext.contentResolver.openInputStream(sourceUri) ?: return@withContext null
            val bytes = inputStream.use { it.readBytes() }
            saveCompressedBytes(inspectionId, bytes)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun importAndCompressFile(inspectionId: String, sourceFile: File): String? = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
            val bytes = sourceFile.readBytes()
            val savedPath = saveCompressedBytes(inspectionId, bytes)
            sourceFile.delete()
            savedPath
        } catch (_: Exception) {
            null
        }
    }

    private fun saveCompressedBytes(inspectionId: String, rawBytes: ByteArray): String? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val maxDim = 1280
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim * 2 || boundsOpts.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        val targetFile = File(mediaDir(inspectionId), "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}.jpg")
        FileOutputStream(targetFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        scaled.recycle()
        return targetFile.absolutePath
    }

    suspend fun saveSignatureBitmap(inspectionId: String, roleKey: String, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val targetFile = File(mediaDir(inspectionId), "sig_${roleKey}_${System.currentTimeMillis()}.png")
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                targetFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun copyPdfToPublicDownloads(sourcePdfFile: File, displayFileName: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!sourcePdfFile.exists()) return@withContext false
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, displayFileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DrivecheckIN")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = appContext.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    resolver.openOutputStream(uri)?.use { out ->
                        sourcePdfFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } else {
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

    fun getShareableUri(file: File): Uri {
        return FileProvider.getUriForFile(appContext, authority, file)
    }

    fun buildSharePdfIntent(pdfFile: File, vehicleTitle: String): Intent {
        val uri = getShareableUri(pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Drivecheck IN PDI Report — $vehicleTitle")
            putExtra(
                Intent.EXTRA_TEXT,
                "Please find attached the Drivecheck IN certified vehicle PDI inspection report for $vehicleTitle."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Send PDI Report PDF to Client")
    }

    fun buildOpenPdfIntent(pdfFile: File): Intent {
        val uri = getShareableUri(pdfFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun deleteInspectionMedia(inspectionId: String, pdfFilePath: String) = withContext(Dispatchers.IO) {
        try {
            mediaDir(inspectionId).deleteRecursively()
            if (pdfFilePath.isNotBlank()) {
                File(pdfFilePath).delete()
            }
        } catch (_: Exception) {
        }
    }
}
