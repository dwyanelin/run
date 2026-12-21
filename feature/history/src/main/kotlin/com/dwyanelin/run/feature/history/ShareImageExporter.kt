package com.dwyanelin.run.feature.history

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

internal object ShareImageExporter {
    private const val SHARE_CACHE_SUBDIR = "shares"
    private const val GALLERY_SUBFOLDER = "PureRun"
    private const val PNG_MIME_TYPE = "image/png"
    private const val PNG_QUALITY = 100

    fun sharePng(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        chooserTitle: String
    ): Boolean = runCatching {
        val sharesDir = File(context.cacheDir, SHARE_CACHE_SUBDIR)
        if (!sharesDir.exists()) {
            sharesDir.mkdirs()
        }
        sharesDir.listFiles()?.forEach { stale -> stale.delete() }

        val targetFile = File(sharesDir, fileName)
        FileOutputStream(targetFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)
            stream.flush()
        }

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, targetFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = PNG_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri("", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    fun savePngToGallery(context: Context, bitmap: Bitmap, fileName: String): Boolean =
        runCatching {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_PICTURES}/$GALLERY_SUBFOLDER"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, PNG_MIME_TYPE)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val itemUri = resolver.insert(collection, values) ?: return false

            val wrote = resolver.openOutputStream(itemUri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)
            } ?: false

            if (wrote) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
                true
            } else {
                resolver.delete(itemUri, null, null)
                false
            }
        }.getOrDefault(false)
}
