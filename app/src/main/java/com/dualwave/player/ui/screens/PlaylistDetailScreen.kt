package com.dualwave.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dualwave.player.data.model.PlaylistSummary
import com.dualwave.player.data.model.PlaylistType
import com.dualwave.player.data.model.Track
import com.dualwave.player.ui.components.TrackRow
import com.dualwave.player.ui.theme.AccentBlue
import com.dualwave.player.ui.theme.SurfaceElevated
import com.dualwave.player.ui.theme.TextPrimary
import com.dualwave.player.ui.theme.TextSecondary

@Composable
fun PlaylistDetailScreen(
    summary: PlaylistSummary,
    tracks: List<Track>,
    currentTrackId: Long?,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Long) -> Unit,
    onRemoveTrack: ((Long) -> Unit)?
) {
    val isMostPlayed = summary.type == PlaylistType.MOST_PLAYED

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "${tracks.size} titre${if (tracks.size > 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (tracks.isNotEmpty()) {
                Button(
                    onClick = { onPlayTrack(tracks.first(), tracks) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lire")
                }
            }
        }

        if (tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val emptyText = when (summary.type) {
                    PlaylistType.LIKED -> "Aucun titre liké pour le moment. Touchez le cœur d’une chanson pour l’ajouter."
                    PlaylistType.MOST_PLAYED -> "Écoutez des morceaux pour construire votre Top 20 des titres les plus joués."
                    PlaylistType.CUSTOM -> "Cette playlist est vide. Ajoutez des morceaux depuis votre bibliothèque."
                }
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    showPlayCount = isMostPlayed,
                    rankIndex = if (isMostPlayed) index + 1 else null,
                    onPlay = { onPlayTrack(track, tracks) },
                    onToggleLike = { onToggleLike(track.id) },
                    onRemoveFromPlaylist = if (onRemoveTrack != null) {
                        { onRemoveTrack(track.id) }
                    } else null
                )
                HorizontalDivider(color = SurfaceElevated.copy(alpha = 0.45f), thickness = 1.dp)
            }
        }
    }
}
