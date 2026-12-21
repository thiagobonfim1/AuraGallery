package com.auragallery.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class FileClipboardMode { COPY, MOVE }

data class FileClipboard(
    val items: List<MediaItem>,
    val mode: FileClipboardMode
)

data class FileOpResult(
    val processedCount: Int,
    val deletedSourceIds: Set<Long>,
    val targetFolder: String
)

object FileOpsManager {

    suspend fun copyItemsToFolder(
        context: Context,
        items: List<MediaItem>,
        targetFolderName: String
    ): Result<FileOpResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFolder = targetFolderName.trim().ifBlank { "AuraGallery" }
            var count = 0
            items.forEach { item ->
                if (insertIntoMediaStoreOrFile(context, item, safeFolder)) {
                    count++
                }
            }
            if (count == 0 && items.isNotEmpty()) {
                error("Não foi possível gravar os arquivos em DCIM/$safeFolder.")
            }
            FileOpResult(processedCount = count, deletedSourceIds = emptySet(), targetFolder = safeFolder)
        }
    }

    fun deleteItemsNow(context: Context, items: List<MediaItem>): Pair<Set<Long>, List<MediaItem>> {
        val deletedIds = mutableSetOf<Long>()
        val remaining = mutableListOf<MediaItem>()
        items.forEach { item ->
            val removed = runCatching {
                context.contentResolver.delete(item.uri, null, null) > 0
            }.getOrDefault(false)
            if (removed) {
                deletedIds.add(item.id)
            } else {
                remaining.add(item)
            }
        }
        return deletedIds to remaining
    }

    private fun insertIntoMediaStoreOrFile(context: Context, item: MediaItem, folder: String): Boolean {
        val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() } ?: return false
        val relativePath = "${Environment.DIRECTORY_DCIM}/$folder/"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (item.isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val outUri = context.contentResolver.insert(collection, values) ?: return false
            return runCatching {
                context.contentResolver.openOutputStream(outUri)?.use { it.write(bytes) } ?: error("stream null")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(outUri, values, null, null)
                true
            }.getOrElse {
                runCatching { context.contentResolver.delete(outUri, null, null) }
                false
            }
        } else {
            val destDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), folder)
            if (!destDir.exists()) destDir.mkdirs()
            val outFile = File(destDir, uniqueName(destDir, item.displayName))
            return runCatching {
                FileOutputStream(outFile).use { it.write(bytes) }
                true
            }.getOrDefault(false)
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
