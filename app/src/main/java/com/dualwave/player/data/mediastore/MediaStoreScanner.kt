package com.dualwave.player.data.mediastore

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import com.dualwave.player.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val contentResolver: ContentResolver) {

    private val supportedExtensions = setOf("mp3", "wav", "aac", "flac", "m4a", "ogg", "opus")

    suspend fun scanAudioFiles(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 1000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

            while (cursor.moveToNext()) {
                val displayName = cursor.getString(displayNameCol).orEmpty()
                val extension = displayName.substringAfterLast('.', "").lowercase()
                val mimeType = cursor.getString(mimeCol).orEmpty()

                val isSupported = extension in supportedExtensions ||
                    mimeType.startsWith("audio/")
                if (!isSupported) continue

                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.')
                val rawArtist = cursor.getString(artistCol).orEmpty()
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Artiste inconnu" else rawArtist
                val rawAlbum = cursor.getString(albumCol).orEmpty()
                val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Album inconnu" else rawAlbum
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol)
                val sizeBytes = cursor.getLong(sizeCol)

                val contentUri = ContentUris.withAppendedId(collection, id)
                val albumArtUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(albumArtBaseUri, albumId)
                } else {
                    null
                }

                tracks += Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    contentUri = contentUri,
                    albumArtUri = albumArtUri,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes
                )
            }
        }
        tracks
    }
}
