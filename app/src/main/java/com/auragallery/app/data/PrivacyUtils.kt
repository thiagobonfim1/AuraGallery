package com.auragallery.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PrivacyUtils {

    private fun shareCacheDir(context: Context): File {
        return File(context.cacheDir, "clean_share").apply { mkdirs() }
    }

    suspend fun createCleanShareUri(context: Context, item: MediaItem): Uri? = withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext item.uri

        val input = context.contentResolver.openInputStream(item.uri) ?: return@withContext null
        val safeName = item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outFile = File(shareCacheDir(context), "clean_$safeName.jpg")

        val decoded = input.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
        FileOutputStream(outFile).use { fos ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        decoded.recycle()

        // Garante que tags EXIF/GPS sejam zeradas no arquivo temporário
        runCatching {
            val exif = ExifInterface(outFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
            exif.saveAttributes()
        }

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun buildShareIntent(uri: Uri, mimeType: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
