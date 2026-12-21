package com.auragallery.app.data

import android.content.Context
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class DuplicateGroup(
    val hash: String,
    val items: List<MediaItem>
) {
    val wastedBytes: Long
        get() = items.drop(1).sumOf { it.sizeBytes.coerceAtLeast(0L) }
}

data class BlurCandidate(
    val item: MediaItem,
    val sharpnessScore: Double
)

data class ScanReport(
    val duplicates: List<DuplicateGroup>,
    val blurCandidates: List<BlurCandidate>,
    val scannedItems: Int,
    val reclaimableBytes: Long
)

object MediaMaintenance {

    suspend fun scanWithProgress(
        context: Context,
        items: List<MediaItem>,
        onProgress: (Float, String) -> Unit
    ): ScanReport = withContext(Dispatchers.IO) {
        val images = items.filter { !it.isVideo }
        val total = images.size.coerceAtLeast(1)

        // 1. Pré-agrupamento rápido por tamanho para evitar SHA-256 em arquivos únicos
        onProgress(0.05f, "Agrupando arquivos por tamanho...")
        val bySize = images.filter { it.sizeBytes > 0L }.groupBy { it.sizeBytes }
        val hashCandidates = bySize.values.filter { it.size > 1 }.flatten()

        val byHash = mutableMapOf<String, MutableList<MediaItem>>()
        var processed = 0
        for (item in hashCandidates) {
            processed++
            val digest = MessageDigest.getInstance("SHA-256")
            val input = context.contentResolver.openInputStream(item.uri) ?: continue
            input.use { stream ->
                val buffer = ByteArray(128 * 1024)
                var bytesRead = stream.read(buffer)
                while (bytesRead != -1) {
                    digest.update(buffer, 0, bytesRead)
                    bytesRead = stream.read(buffer)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            byHash.getOrPut(hash) { mutableListOf() }.add(item)

            val ratio = (processed.toFloat() / hashCandidates.size.coerceAtLeast(1))
            onProgress(0.10f + ratio * 0.40f, "Verificando duplicatas ($processed/${hashCandidates.size})...")
        }

        val duplicates = byHash.entries
            .filter { it.value.size > 1 }
            .map { (hash, group) ->
                DuplicateGroup(hash = hash, items = group.sortedByDescending { it.dateAdded })
            }
            .sortedByDescending { it.wastedBytes }

        // 2. Análise de nitidez em amostra limitada para preservar bateria e tempo
        val blurTarget = images.take(80)
        val blurCandidates = mutableListOf<BlurCandidate>()
        for ((idx, item) in blurTarget.withIndex()) {
            val score = computeLaplacianVariance(context, item)
            if (score in 0.1..140.0) {
                blurCandidates.add(BlurCandidate(item = item, sharpnessScore = score))
            }
            val ratio = (idx + 1).toFloat() / blurTarget.size.coerceAtLeast(1)
            onProgress(0.50f + ratio * 0.50f, "Analisando nitidez (${idx + 1}/${blurTarget.size})...")
        }

        val reclaimable = duplicates.sumOf { it.wastedBytes }
        onProgress(1f, "Auditoria concluída.")

        ScanReport(
            duplicates = duplicates,
            blurCandidates = blurCandidates.sortedBy { it.sharpnessScore },
            scannedItems = total,
            reclaimableBytes = reclaimable
        )
    }

    private fun computeLaplacianVariance(context: Context, item: MediaItem): Double {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 8
        }
        val bitmap = context.contentResolver.openInputStream(item.uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return 0.0

        val w = bitmap.width
        val h = bitmap.height
        if (w < 8 || h < 8) {
            bitmap.recycle()
            return 0.0
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.recycle()

        val gray = DoubleArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            gray[i] = 0.299 * r + 0.587 * g + 0.114 * b
        }

        val lap = DoubleArray((w - 2) * (h - 2))
        var idx = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val center = gray[y * w + x]
                val value = -4.0 * center +
                    gray[(y - 1) * w + x] +
                    gray[(y + 1) * w + x] +
                    gray[y * w + (x - 1)] +
                    gray[y * w + (x + 1)]
                lap[idx++] = value
            }
        }

        if (lap.isEmpty()) return 0.0
        val mean = lap.average()
        return lap.sumOf { (it - mean) * (it - mean) } / lap.size
    }
}
