package com.dualwave.player.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dualwave.player.bluetooth.DualBluetoothManager
import com.dualwave.player.data.model.BluetoothOutputState
import com.dualwave.player.data.model.PlaylistSummary
import com.dualwave.player.data.model.PlaylistType
import com.dualwave.player.data.model.SystemPlaylistIds
import com.dualwave.player.data.model.Track
import com.dualwave.player.data.repository.MusicRepository
import com.dualwave.player.playback.AudioPlayerController
import com.dualwave.player.playback.PlayerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: MusicRepository,
    val bluetoothManager: DualBluetoothManager,
    val playerController: AudioPlayerController
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId

    private val _btSwitchMessage = MutableStateFlow<String?>(null)
    val btSwitchMessage: StateFlow<String?> = _btSwitchMessage

    val allTracks: StateFlow<List<Track>> = repository.tracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTracks: StateFlow<List<Track>> = combine(allTracks, _searchQuery) { tracks, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            tracks
        } else {
            tracks.filter { track ->
                track.title.lowercase().contains(q) ||
                    track.artist.lowercase().contains(q) ||
                    track.album.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedTracks: StateFlow<List<Track>> = allTracks
        .map { tracks -> tracks.filter { it.isLiked } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayedTracks: StateFlow<List<Track>> = allTracks
        .map { tracks ->
            tracks
                .filter { it.playCount > 0 }
                .sortedWith(compareByDescending<Track> { it.playCount }.thenByDescending { it.lastPlayedAt })
                .take(SystemPlaylistIds.MOST_PLAYED_LIMIT)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customPlaylistEntities = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val playlistRefs = repository.playlistTrackRefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playlists: StateFlow<List<PlaylistSummary>> = combine(
        likedTracks,
        mostPlayedTracks,
        customPlaylistEntities,
        playlistRefs
    ) { liked, topPlayed, custom, refs ->
        val mandatory = listOf(
            PlaylistSummary(
                id = SystemPlaylistIds.LIKED,
                name = "Likés",
                type = PlaylistType.LIKED,
                trackCount = liked.size,
                description = "Vos morceaux favoris"
            ),
            PlaylistSummary(
                id = SystemPlaylistIds.MOST_PLAYED,
                name = "Plus joués",
                type = PlaylistType.MOST_PLAYED,
                trackCount = topPlayed.size,
                description = "Top 20 des titres les plus écoutés"
            )
        )
        val userPlaylists = custom.map { entity ->
            PlaylistSummary(
                id = entity.id,
                name = entity.name,
                type = PlaylistType.CUSTOM,
                trackCount = refs[entity.id]?.size ?: 0,
                description = "Playlist personnalisée"
            )
        }
        mandatory + userPlaylists
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerState: StateFlow<PlayerUiState> = combine(
        playerController.state,
        allTracks
    ) { pState, tracks ->
        val freshCurrent = pState.currentTrack?.let { current ->
            tracks.firstOrNull { it.id == current.id } ?: current
        }
        pState.copy(currentTrack = freshCurrent)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerUiState())

    val bluetoothState: StateFlow<BluetoothOutputState> = bluetoothManager.state

    fun tracksForPlaylist(playlistId: Long): List<Track> {
        return when (playlistId) {
            SystemPlaylistIds.LIKED -> likedTracks.value
            SystemPlaylistIds.MOST_PLAYED -> mostPlayedTracks.value
            else -> {
                val trackMap = allTracks.value.associateBy { it.id }
                playlistRefs.value[playlistId].orEmpty().mapNotNull { trackMap[it] }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching { repository.refreshLibrary() }
            _isScanning.value = false
        }
    }

    fun openPlaylist(playlistId: Long?) {
        _selectedPlaylistId.value = playlistId
    }

    fun playTrack(track: Track, queue: List<Track>) {
        playerController.playTrack(track, queue)
    }

    fun toggleLike(trackId: Long) {
        viewModelScope.launch {
            repository.toggleLike(trackId)
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun switchBluetoothDevice(deviceId: String, deviceName: String) {
        val ok = bluetoothManager.switchActiveOutputTo(deviceId)
        _btSwitchMessage.value = if (ok) {
            "Sortie basculée vers $deviceName."
        } else {
            "Impossible de forcer la bascule automatique vers $deviceName. Utilisez les paramètres Bluetooth du système."
        }
    }

    fun clearBtSwitchMessage() {
        _btSwitchMessage.value = null
    }

    class Factory(
        private val repository: MusicRepository,
        private val bluetoothManager: DualBluetoothManager,
        private val playerController: AudioPlayerController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, bluetoothManager, playerController) as T
        }
    }
}
