package com.dualwave.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dualwave.player.data.model.PlaylistType
import com.dualwave.player.data.model.Track
import com.dualwave.player.ui.components.AddToPlaylistDialog
import com.dualwave.player.ui.components.BluetoothSheet
import com.dualwave.player.ui.components.CreatePlaylistDialog
import com.dualwave.player.ui.components.PlayerBottomBar
import com.dualwave.player.ui.screens.LibraryScreen
import com.dualwave.player.ui.screens.PlaylistDetailScreen
import com.dualwave.player.ui.screens.PlaylistsScreen
import com.dualwave.player.ui.theme.AccentBlue
import com.dualwave.player.ui.theme.BackgroundDark
import com.dualwave.player.ui.theme.DualWaveTheme
import com.dualwave.player.ui.theme.SurfaceDark
import com.dualwave.player.ui.theme.TextPrimary
import com.dualwave.player.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as DualWaveApp
        MainViewModel.Factory(app.repository, app.bluetoothManager, app.playerController)
    }

    override fun onStart() {
        super.onStart()
        val app = application as DualWaveApp
        app.playerController.connect()
        app.bluetoothManager.startMonitoring()
    }

    override fun onStop() {
        super.onStop()
        val app = application as DualWaveApp
        app.bluetoothManager.stopMonitoring()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DualWaveTheme {
                val tracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                val customPlaylists by viewModel.customPlaylistEntities.collectAsStateWithLifecycle()
                val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
                val playerState by viewModel.playerState.collectAsStateWithLifecycle()
                val btState by viewModel.bluetoothState.collectAsStateWithLifecycle()
                val btSwitchMessage by viewModel.btSwitchMessage.collectAsStateWithLifecycle()

                var activeTab by remember { mutableIntStateOf(0) }
                var showBluetoothSheet by remember { mutableStateOf(false) }
                var showCreatePlaylist by remember { mutableStateOf(false) }
                var pendingTrackForPlaylist by remember { mutableStateOf<Track?>(null) }

                var hasAudioPerm by remember {
                    mutableStateOf(checkAudioPermission())
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    hasAudioPerm = checkAudioPermission()
                    if (hasAudioPerm) {
                        viewModel.refreshLibrary()
                    }
                    viewModel.bluetoothManager.refreshDevices()
                }

                LaunchedEffect(Unit) {
                    val required = buildRequiredPermissions()
                    val missing = required.filter {
                        ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isEmpty()) {
                        hasAudioPerm = true
                        viewModel.refreshLibrary()
                    } else {
                        permissionLauncher.launch(missing.toTypedArray())
                    }
                }

                Scaffold(
                    containerColor = BackgroundDark,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "DualWave",
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark),
                            actions = {
                                IconButton(onClick = { viewModel.refreshLibrary() }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Rescanner", tint = TextPrimary)
                                }
                                IconButton(onClick = { showBluetoothSheet = true }) {
                                    Icon(
                                        Icons.Outlined.BluetoothAudio,
                                        contentDescription = "Double Bluetooth",
                                        tint = AccentBlue
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        Column {
                            PlayerBottomBar(
                                playerState = playerState,
                                bluetoothRouteLabel = btState.activeAudioRouteLabel,
                                onPlayPause = { viewModel.playerController.togglePlayPause() },
                                onNext = { viewModel.playerController.skipNext() },
                                onPrevious = { viewModel.playerController.skipPrevious() },
                                onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                                onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                                onSeekPreview = { viewModel.playerController.previewSeek(it) },
                                onSeekCommit = { viewModel.playerController.seekTo(it) },
                                onToggleLike = { viewModel.toggleLike(it) },
                                onOpenBluetoothSheet = { showBluetoothSheet = true }
                            )
                            NavigationBar(containerColor = SurfaceDark) {
                                NavigationBarItem(
                                    selected = activeTab == 0,
                                    onClick = {
                                        activeTab = 0
                                        viewModel.openPlaylist(null)
                                    },
                                    icon = { Icon(Icons.Outlined.LibraryMusic, contentDescription = null) },
                                    label = { Text("Bibliothèque") }
                                )
                                NavigationBarItem(
                                    selected = activeTab == 1,
                                    onClick = { activeTab = 1 },
                                    icon = { Icon(Icons.Outlined.QueueMusic, contentDescription = null) },
                                    label = { Text("Playlists") }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        val openPlaylist = selectedPlaylistId?.let { id ->
                            playlists.firstOrNull { it.id == id }
                        }

                        if (activeTab == 0) {
                            LibraryScreen(
                                tracks = tracks,
                                searchQuery = searchQuery,
                                currentTrackId = playerState.currentTrack?.id,
                                hasAudioPermission = hasAudioPerm,
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onRequestAudioPermission = {
                                    permissionLauncher.launch(buildRequiredPermissions().toTypedArray())
                                },
                                onPlayTrack = { track -> viewModel.playTrack(track, tracks) },
                                onToggleLike = viewModel::toggleLike,
                                onAddToPlaylist = { track -> pendingTrackForPlaylist = track }
                            )
                        } else if (openPlaylist != null) {
                            val playlistTracks = viewModel.tracksForPlaylist(openPlaylist.id)
                            PlaylistDetailScreen(
                                summary = openPlaylist,
                                tracks = playlistTracks,
                                currentTrackId = playerState.currentTrack?.id,
                                onBack = { viewModel.openPlaylist(null) },
                                onPlayTrack = viewModel::playTrack,
                                onToggleLike = viewModel::toggleLike,
                                onRemoveTrack = if (openPlaylist.type == PlaylistType.CUSTOM) {
                                    { trackId -> viewModel.removeTrackFromPlaylist(openPlaylist.id, trackId) }
                                } else null
                            )
                        } else {
                            PlaylistsScreen(
                                playlists = playlists,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onCreatePlaylist = { showCreatePlaylist = true },
                                onDeletePlaylist = viewModel::deletePlaylist
                            )
                        }
                    }
                }

                if (showBluetoothSheet) {
                    BluetoothSheet(
                        state = btState,
                        feedbackMessage = btSwitchMessage,
                        onDismiss = {
                            showBluetoothSheet = false
                            viewModel.clearBtSwitchMessage()
                        },
                        onToggleDualMode = viewModel.bluetoothManager::toggleDualMode,
                        onSelectDevice = viewModel.bluetoothManager::toggleDeviceSelection,
                        onSwitchOutput = viewModel::switchBluetoothDevice,
                        onRefresh = viewModel.bluetoothManager::refreshDevices,
                        onOpenSettings = viewModel.bluetoothManager::openSystemBluetoothSettings,
                        onRequestPermission = {
                            permissionLauncher.launch(buildRequiredPermissions().toTypedArray())
                        }
                    )
                }

                if (showCreatePlaylist) {
                    CreatePlaylistDialog(
                        onDismiss = { showCreatePlaylist = false },
                        onConfirm = viewModel::createPlaylist
                    )
                }

                pendingTrackForPlaylist?.let { track ->
                    AddToPlaylistDialog(
                        playlists = customPlaylists,
                        onDismiss = { pendingTrackForPlaylist = null },
                        onSelectPlaylist = { playlistId ->
                            viewModel.addTrackToPlaylist(playlistId, track.id)
                        },
                        onCreateNew = { showCreatePlaylist = true }
                    )
                }
            }
        }
    }

    private fun checkAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun buildRequiredPermissions(): List<String> {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
        }
        return perms
    }
}
