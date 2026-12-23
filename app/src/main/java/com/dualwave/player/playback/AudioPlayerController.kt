package com.dualwave.player.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.dualwave.player.data.model.Track
import com.dualwave.player.data.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatModeUi {
    OFF,
    ALL,
    ONE
}

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeUi = RepeatModeUi.OFF,
    val isUserSeeking: Boolean = false
)

class AudioPlayerController(
    private val context: Context,
    private val repository: MusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var lastCountedTrackId: Long? = null
    private var lastCountedWindowStartMs: Long = 0L

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressLoop() else stopProgressLoop()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val trackId = mediaItem?.mediaId?.toLongOrNull()
            val newTrack = _state.value.queue.firstOrNull { it.id == trackId }
            val controller = mediaController
            _state.update {
                it.copy(
                    currentTrack = newTrack ?: it.currentTrack,
                    positionMs = controller?.currentPosition ?: 0L,
                    durationMs = controller?.duration?.takeIf { d -> d > 0L }
                        ?: newTrack?.durationMs ?: 0L
                )
            }
            if (trackId != null) {
                registerPlayEvent(trackId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                val controller = mediaController ?: return
                _state.update {
                    it.copy(
                        durationMs = controller.duration.takeIf { d -> d > 0L }
                            ?: it.currentTrack?.durationMs ?: 0L
                    )
                }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(isShuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeUi.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeUi.ALL
                else -> RepeatModeUi.OFF
            }
            _state.update { it.copy(repeatMode = mapped) }
        }
    }

    fun connect() {
        if (mediaController != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                syncFromController(controller)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        stopProgressLoop()
        mediaController?.removeListener(playerListener)
        mediaController?.release()
        mediaController = null
    }

    fun playTrack(track: Track, queue: List<Track>) {
        val controller = mediaController ?: run {
            connect()
            return
        }
        val safeQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val mediaItems = safeQueue.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .setArtworkUri(item.albumArtUri)
                        .build()
                )
                .build()
        }
        val startIndex = safeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = safeQueue,
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs
            )
        }
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        registerPlayEvent(track.id)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped, isUserSeeking = false) }
    }

    fun previewSeek(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs, isUserSeeking = true) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _state.update { it.copy(isShuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (_state.value.repeatMode) {
            RepeatModeUi.OFF -> Player.REPEAT_MODE_ALL
            RepeatModeUi.ALL -> Player.REPEAT_MODE_ONE
            RepeatModeUi.ONE -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
    }

    private fun registerPlayEvent(trackId: Long) {
        val now = System.currentTimeMillis()
        // Évite les doublons si le callback Media3 se déclenche deux fois sur le même morceau
        if (lastCountedTrackId == trackId && now - lastCountedWindowStartMs < 1500L) return
        lastCountedTrackId = trackId
        lastCountedWindowStartMs = now
        scope.launch {
            repository.incrementPlayCount(trackId)
        }
    }

    private fun syncFromController(controller: MediaController) {
        _state.update {
            it.copy(
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition,
                durationMs = controller.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                isShuffleEnabled = controller.shuffleModeEnabled
            )
        }
        if (controller.isPlaying) startProgressLoop()
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && !_state.value.isUserSeeking) {
                    _state.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.takeIf { d -> d > 0L } ?: it.durationMs
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }
}
