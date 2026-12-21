package com.auragallery.app.data

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateAdded: Long,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val bucketName: String = "Outros",
    val width: Int = 0,
    val height: Int = 0
)

data class MediaAlbum(
    val name: String,
    val coverUri: Uri,
    val coverIsVideo: Boolean,
    val count: Int,
    val items: List<MediaItem>
)
