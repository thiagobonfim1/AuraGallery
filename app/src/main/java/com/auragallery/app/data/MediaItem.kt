package com.auragallery.app.data

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateAdded: Long,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L
)
