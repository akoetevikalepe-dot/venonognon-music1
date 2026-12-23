package com.dualwave.player.data.model

import android.net.Uri

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val mimeType: String,
    val sizeBytes: Long,
    val isLiked: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
) {
    val formattedDuration: String
        get() = formatTimeMs(durationMs)
}

fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
