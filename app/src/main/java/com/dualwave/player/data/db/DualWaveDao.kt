package com.dualwave.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DualWaveDao {

    @Query("SELECT * FROM track_meta")
    fun observeAllTrackMeta(): Flow<List<TrackMetaEntity>>

    @Query("SELECT * FROM track_meta WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackMeta(trackId: Long): TrackMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMeta(meta: TrackMetaEntity)

    @Transaction
    suspend fun toggleLike(trackId: Long): Boolean {
        val current = getTrackMeta(trackId)
        val newLiked = !(current?.isLiked ?: false)
        val updated = (current ?: TrackMetaEntity(trackId = trackId)).copy(isLiked = newLiked)
        upsertTrackMeta(updated)
        return newLiked
    }

    @Transaction
    suspend fun incrementPlayCount(trackId: Long, playedAt: Long = System.currentTimeMillis()) {
        val current = getTrackMeta(trackId) ?: TrackMetaEntity(trackId = trackId)
        upsertTrackMeta(
            current.copy(
                playCount = current.playCount + 1,
                lastPlayedAt = playedAt
            )
        )
    }

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks ORDER BY addedAt ASC")
    fun observeAllPlaylistTrackRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun observeTrackIdsForPlaylist(playlistId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)
}
