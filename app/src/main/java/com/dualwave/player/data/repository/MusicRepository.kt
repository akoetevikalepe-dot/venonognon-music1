package com.dualwave.player.data.repository

import com.dualwave.player.data.db.DualWaveDao
import com.dualwave.player.data.db.PlaylistEntity
import com.dualwave.player.data.db.PlaylistTrackCrossRef
import com.dualwave.player.data.mediastore.MediaStoreScanner
import com.dualwave.player.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val scanner: MediaStoreScanner,
    private val dao: DualWaveDao
) {
    private val rawTracks = MutableStateFlow<List<Track>>(emptyList())

    val tracks: Flow<List<Track>> = combine(
        rawTracks,
        dao.observeAllTrackMeta()
    ) { localTracks, metas ->
        val metaMap = metas.associateBy { it.trackId }
        localTracks.map { track ->
            val meta = metaMap[track.id]
            track.copy(
                isLiked = meta?.isLiked ?: false,
                playCount = meta?.playCount ?: 0,
                lastPlayedAt = meta?.lastPlayedAt ?: 0L
            )
        }
    }

    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()

    val playlistTrackRefs: Flow<Map<Long, List<Long>>> = dao.observeAllPlaylistTrackRefs()
        .map { refs ->
            refs.groupBy({ it.playlistId }, { it.trackId })
        }

    suspend fun refreshLibrary(): List<Track> {
        val scanned = scanner.scanAudioFiles()
        rawTracks.value = scanned
        return scanned
    }

    suspend fun toggleLike(trackId: Long): Boolean = dao.toggleLike(trackId)

    suspend fun incrementPlayCount(trackId: Long) = dao.incrementPlayCount(trackId)

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Le nom de la playlist ne peut pas être vide." }
        return dao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
    }
}
