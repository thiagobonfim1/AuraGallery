package com.auragallery.app.data

import android.content.Context
import android.net.Uri
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class VaultEntry(
    val fileName: String,
    val file: File
)

class VaultManager(private val context: Context) {

    private val vaultDir: File by lazy {
        File(context.filesDir, "aura_vault").apply { mkdirs() }
    }

    private fun masterKey(): MasterKey {
        return MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    suspend fun importUri(uri: Uri, displayName: String): Boolean = withContext(Dispatchers.IO) {
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val target = File(vaultDir, "${System.currentTimeMillis()}_$safeName.enc")
        if (target.exists()) target.delete()

        val input = context.contentResolver.openInputStream(uri) ?: return@withContext false
        input.use { src ->
            val encryptedFile = EncryptedFile.Builder(
                context,
                target,
                masterKey(),
                EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
            ).build()
            encryptedFile.openFileOutput().use { dst ->
                src.copyTo(dst)
            }
        }
        true
    }

    suspend fun listEntries(): List<VaultEntry> = withContext(Dispatchers.IO) {
        vaultDir.listFiles()
            ?.filter { it.isFile && it.extension == "enc" }
            ?.sortedByDescending { it.lastModified() }
            ?.map { VaultEntry(fileName = it.name.removeSuffix(".enc"), file = it) }
            ?: emptyList()
    }

    suspend fun readDecryptedBytes(entry: VaultEntry): ByteArray? = withContext(Dispatchers.IO) {
        if (!entry.file.exists()) return@withContext null
        val encryptedFile = EncryptedFile.Builder(
            context,
            entry.file,
            masterKey(),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
        encryptedFile.openFileInput().use { it.readBytes() }
    }

    suspend fun deleteEntry(entry: VaultEntry): Boolean = withContext(Dispatchers.IO) {
        entry.file.delete()
    }
}
