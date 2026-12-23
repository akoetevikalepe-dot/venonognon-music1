package com.dualwave.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dualwave.player.data.model.formatTimeMs
import com.dualwave.player.playback.PlayerUiState
import com.dualwave.player.playback.RepeatModeUi
import com.dualwave.player.ui.theme.AccentBlue
import com.dualwave.player.ui.theme.SurfaceDark
import com.dualwave.player.ui.theme.SurfaceElevated
import com.dualwave.player.ui.theme.TextPrimary
import com.dualwave.player.ui.theme.TextSecondary

@Composable
fun PlayerBottomBar(
    playerState: PlayerUiState,
    bluetoothRouteLabel: String,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onToggleLike: (Long) -> Unit,
    onOpenBluetoothSheet: () -> Unit
) {
    val track = playerState.currentTrack ?: return
    val duration = playerState.durationMs.coerceAtLeast(1L)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val displayPositionMs = if (isDragging) {
        (dragFraction * duration).toLong()
    } else {
        playerState.positionMs.coerceIn(0L, duration)
    }
    val sliderValue = if (isDragging) {
        dragFraction
    } else {
        (playerState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
    ) {
        HorizontalDivider(color = SurfaceElevated, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} · $bluetoothRouteLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { onToggleLike(track.id) }) {
                    Icon(
                        imageVector = if (track.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (track.isLiked) AccentBlue else TextSecondary
                    )
                }

                IconButton(onClick = onOpenBluetoothSheet) {
                    Icon(
                        imageVector = Icons.Outlined.BluetoothAudio,
                        contentDescription = "Sortie double Bluetooth",
                        tint = AccentBlue
                    )
                }
            }

            // Seekbar tactile permettant de sauter directement à n'importe quelle position (ex: 01:30 / 02:00)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatTimeMs(displayPositionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.width(42.dp)
                )
                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        isDragging = true
                        dragFraction = fraction
                        onSeekPreview((fraction * duration).toLong())
                    },
                    onValueChangeFinished = {
                        val target = (dragFraction * duration).toLong()
                        isDragging = false
                        onSeekCommit(target)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = AccentBlue,
                        inactiveTrackColor = SurfaceElevated
                    )
                )
                Text(
                    text = formatTimeMs(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.width(42.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Lecture aléatoire",
                        tint = if (playerState.isShuffleEnabled) AccentBlue else TextSecondary
                    )
                }

                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Précédent",
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AccentBlue)
                ) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Lecture",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Suivant",
                        tint = TextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(onClick = onCycleRepeat) {
                    val icon = if (playerState.repeatMode == RepeatModeUi.ONE) {
                        Icons.Filled.RepeatOne
                    } else {
                        Icons.Filled.Repeat
                    }
                    val tint = if (playerState.repeatMode != RepeatModeUi.OFF) AccentBlue else TextSecondary
                    Icon(
                        imageVector = icon,
                        contentDescription = "Mode boucle",
                        tint = tint
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
