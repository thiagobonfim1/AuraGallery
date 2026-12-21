package com.auragallery.app.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class TrashEntry(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val originalBucket: String,
    val originalRelativePath: String,
    val sizeBytes: Long,
    val trashedAtMs: Long,
    val file: File
) {
    val daysRemaining: Int
        get() {
            val elapsedDays = ((System.currentTimeMillis() - trashedAtMs) / (1000L * 60L * 60L * 24L)).toInt()
            return (30 - elapsedDays).coerceAtLeast(0)
        }
}

class TrashManager(private val context: Context) {

    private val trashDir: File by lazy {
        File(context.filesDir, "aura_trash").apply { mkdirs() }
    }
    private val indexFile: File by lazy {
        File(trashDir, "trash_index.json")
    }

    suspend fun moveToTrash(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = "${System.currentTimeMillis()}_${item.id}_${item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val destFile = File(trashDir, safeName)
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            } ?: return@withContext false

            val relativePath = "DCIM/${item.bucketName}"
            val arr = readIndex()
            val obj = JSONObject().apply {
                put("id", safeName)
                put("displayName", item.displayName)
                put("mimeType", item.mimeType)
                put("originalBucket", item.bucketName)
                put("originalRelativePath", relativePath)
                put("sizeBytes", destFile.length())
                put("trashedAtMs", System.currentTimeMillis())
                put("fileName", safeName)
            }
            arr.put(obj)
            indexFile.writeText(arr.toString())
            true
        }.getOrDefault(false)
    }

    suspend fun listEntriesAndPurgeExpired(): List<TrashEntry> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val maxAgeMs = 30L * 24L * 60L * 60L * 1000L
        val arr = readIndex()
        val keptArr = JSONArray()
        val result = mutableListOf<TrashEntry>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val fileName = obj.optString("fileName")
            val file = File(trashDir, fileName)
            val trashedAt = obj.optLong("trashedAtMs", now)
            if (!file.exists() || (now - trashedAt) >= maxAgeMs) {
                runCatching { file.delete() }
                continue
            }
            keptArr.put(obj)
            result.add(
                TrashEntry(
                    id = obj.optString("id"),
                    displayName = obj.optString("displayName"),
                    mimeType = obj.optString("mimeType", "image/jpeg"),
                    originalBucket = obj.optString("originalBucket", "AuraGallery"),
                    originalRelativePath = obj.optString("originalRelativePath", "DCIM/AuraGallery"),
                    sizeBytes = obj.optLong("sizeBytes", file.length()),
                    trashedAtMs = trashedAt,
                    file = file
                )
            )
        }
        indexFile.writeText(keptArr.toString())
        result.sortedByDescending { it.trashedAtMs }
    }

    fun originalFolderExists(entry: TrashEntry): Boolean {
        val publicDir = Environment.getExternalStorageDirectory()
        val candidate = File(publicDir, entry.originalRelativePath)
        return candidate.exists() && candidate.isDirectory
    }

    suspend fun restoreEntry(entry: TrashEntry, targetRelativePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = File(Environment.getExternalStorageDirectory(), targetRelativePath.trim('/'))
            if (!targetDir.exists()) targetDir.mkdirs()
            val outFile = File(targetDir, entry.displayName)
            entry.file.inputStream().use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            removeEntryInternal(entry)
            "Restaurado em $targetRelativePath/${entry.displayName}"
        }
    }

    suspend fun deletePermanently(entry: TrashEntry): Boolean = withContext(Dispatchers.IO) {
        runCatching { removeEntryInternal(entry); true }.getOrDefault(false)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val current = listEntriesAndPurgeExpired()
        current.forEach { runCatching { it.file.delete() } }
        indexFile.writeText("[]")
        current.size
    }

    private fun removeEntryInternal(entry: TrashEntry) {
        runCatching { entry.file.delete() }
        val arr = readIndex()
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optString("id") != entry.id) kept.put(obj)
        }
        indexFile.writeText(kept.toString())
    }

    private fun readIndex(): JSONArray {
        return runCatching {
            if (!indexFile.exists()) JSONArray() else JSONArray(indexFile.readText())
        }.getOrDefault(JSONArray())
    }
}
