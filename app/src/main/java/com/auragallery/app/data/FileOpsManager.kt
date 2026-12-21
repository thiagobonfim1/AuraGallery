package com.auragallery.app.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class FileClipboardMode { COPY, MOVE }

data class FileClipboard(
    val items: List<MediaItem>,
    val mode: FileClipboardMode
)

object FileOpsManager {

    suspend fun copyOrMoveToFolder(
        context: Context,
        items: List<MediaItem>,
        targetFolderName: String,
        move: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFolder = targetFolderName.trim().ifBlank { "AuraGallery" }
            val destDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), safeFolder)
            if (!destDir.exists()) destDir.mkdirs()

            var count = 0
            items.forEach { item ->
                val outFile = File(destDir, uniqueName(destDir, item.displayName))
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    count++
                }
            }
            count
        }
    }

    private fun uniqueName(dir: File, original: String): String {
        val candidate = File(dir, original)
        if (!candidate.exists()) return original
        val dot = original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        var i = 1
        while (File(dir, "${base}_$i$ext").exists()) i++
        return "${base}_$i$ext"
    }
}
