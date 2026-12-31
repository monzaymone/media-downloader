package com.mediaflow.downloader.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.mediaflow.downloader.domain.ExportedMedia
import com.mediaflow.downloader.domain.OutputFormat
import com.mediaflow.downloader.domain.UrlAndFormatUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

class MediaStorageExporter(private val context: Context) {

    fun exportToDownloads(
        sourceFile: File,
        desiredTitleStem: String,
        outputFormat: OutputFormat
    ): ExportedMedia {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            throw IOException("Processed output file is missing or empty.")
        }

        val sanitizedStem = UrlAndFormatUtils.sanitizeFileName(desiredTitleStem)
        val extension = outputFormat.extension
        val fileName = "$sanitizedStem.$extension"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportWithMediaStore(sourceFile, fileName, outputFormat.mimeType)
        } else {
            exportLegacyDownloads(sourceFile, sanitizedStem, extension, outputFormat.mimeType)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun exportWithMediaStore(
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): ExportedMedia {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/MediaFlow"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Failed to create MediaStore entry for $fileName")

        try {
            val bytesCopied = resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IOException("Unable to open MediaStore output stream.")

            val finalizeValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, finalizeValues, null, null)

            return ExportedMedia(
                contentUriString = uri.toString(),
                displayPath = "Downloads/MediaFlow/$fileName",
                sizeBytes = bytesCopied
            )
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun exportLegacyDownloads(
        sourceFile: File,
        sanitizedStem: String,
        extension: String,
        mimeType: String
    ): ExportedMedia {
        val downloadsDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "MediaFlow"
        )
        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
            throw IOException("Unable to create Downloads/MediaFlow directory.")
        }

        var destination = File(downloadsDir, "$sanitizedStem.$extension")
        var suffix = 1
        while (destination.exists()) {
            destination = File(downloadsDir, "${sanitizedStem}_$suffix.$extension")
            suffix++
        }

        val bytesCopied = FileInputStream(sourceFile).use { input ->
            FileOutputStream(destination).use { out ->
                input.copyTo(out, bufferSize = 64 * 1024)
            }
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(destination.absolutePath),
            arrayOf(mimeType),
            null
        )

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            destination
        )

        return ExportedMedia(
            contentUriString = uri.toString(),
            displayPath = "Downloads/MediaFlow/${destination.name}",
            sizeBytes = bytesCopied
        )
    }
}
