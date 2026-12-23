package com.dualwave.player.data.model

enum class PlaylistType {
    LIKED,
    MOST_PLAYED,
    CUSTOM
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val type: PlaylistType,
    val trackCount: Int,
    val description: String = ""
)

object SystemPlaylistIds {
    const val LIKED = -1L
    const val MOST_PLAYED = -2L
    const val MOST_PLAYED_LIMIT = 20
}
