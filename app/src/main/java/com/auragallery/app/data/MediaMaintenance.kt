package com.auragallery.app.data

import android.content.Context
import android.graphics.Bitmap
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

object MediaMaintenance {

    suspend fun findDuplicates(context: Context, items: List<MediaItem>): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val byHash = mutableMapOf<String, MutableList<MediaItem>>()

            for (item in items.filter { !it.isVideo && it.sizeBytes > 0L }) {
                val digest = MessageDigest.getInstance("SHA-256")
                val input = context.contentResolver.openInputStream(item.uri) ?: continue
                input.use { stream ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead = stream.read(buffer)
                    while (bytesRead != -1) {
                        digest.update(buffer, 0, bytesRead)
                        bytesRead = stream.read(buffer)
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                byHash.getOrPut(hash) { mutableListOf() }.add(item)
            }

            byHash.values
                .filter { it.size > 1 }
                .map { group ->
                    DuplicateGroup(
                        hash = "",
                        items = group.sortedByDescending { it.dateAdded }
                    )
                }
                .sortedByDescending { it.wastedBytes }
        }

    suspend fun findBlurryPhotos(
        context: Context,
        items: List<MediaItem>,
        limit: Int = 60,
        threshold: Double = 140.0
    ): List<BlurCandidate> = withContext(Dispatchers.IO) {
        val results = mutableListOf<BlurCandidate>()

        for (item in items.filter { !it.isVideo }.take(limit)) {
            val score = computeLaplacianVariance(context, item)
            if (score in 0.1..threshold) {
                results.add(BlurCandidate(item = item, sharpnessScore = score))
            }
        }

        results.sortedBy { it.sharpnessScore }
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
