package com.justab17.vibeplayer.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.viewmodel.PlayerViewModel

@Composable
fun MiniPlayer(playerViewModel: PlayerViewModel, onClick: () -> Unit) {
    val nowPlaying by playerViewModel.nowPlaying.collectAsState()
    if (nowPlaying.title.isBlank()) return
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (nowPlaying.artist.isBlank()) nowPlaying.title
                else "${nowPlaying.title} • ${nowPlaying.artist}",
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            IconButton(onClick = { playerViewModel.playPause() }) {
                Icon(
                    if (nowPlaying.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play or pause",
                )
            }
        }
    }
}
