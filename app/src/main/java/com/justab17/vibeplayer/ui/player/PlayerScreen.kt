package com.justab17.vibeplayer.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.justab17.vibeplayer.R
import com.justab17.vibeplayer.data.model.RepeatMode
import com.justab17.vibeplayer.ui.library.formatDuration
import com.justab17.vibeplayer.viewmodel.PlayerViewModel

@Composable
fun PlayerScreen(
    playerViewModel: PlayerViewModel,
    onOpenEqualizer: () -> Unit,
    onOpenLyrics: () -> Unit,
) {
    val nowPlaying by playerViewModel.nowPlaying.collectAsState()
    val controller by playerViewModel.controller.collectAsState()
    val lyrics by playerViewModel.lyrics.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (nowPlaying.isVideo && controller != null) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { player = controller } },
                update = { view -> view.player = controller },
                modifier = Modifier.fillMaxWidth().height(240.dp),
            )
        } else {
            if (nowPlaying.albumArtUri != null) {
                AsyncImage(
                    model = nowPlaying.albumArtUri,
                    contentDescription = "Album art",
                    modifier = Modifier.size(280.dp),
                )
            } else {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(200.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(nowPlaying.title.ifBlank { stringResource(R.string.now_playing) }, style = MaterialTheme.typography.titleLarge)
        Text(nowPlaying.artist, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Slider(
            value = nowPlaying.positionMs.toFloat(),
            onValueChange = { playerViewModel.seekTo(it.toLong()) },
            valueRange = 0f..(nowPlaying.durationMs.coerceAtLeast(1).toFloat()),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatDuration(nowPlaying.positionMs))
            Text(formatDuration(nowPlaying.durationMs))
        }
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { playerViewModel.toggleShuffle() }) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (nowPlaying.shuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = { playerViewModel.previous() }) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = { playerViewModel.playPause() }) {
                Icon(
                    if (nowPlaying.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play or pause",
                    modifier = Modifier.size(56.dp),
                )
            }
            IconButton(onClick = { playerViewModel.next() }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = { playerViewModel.cycleRepeat() }) {
                Icon(
                    if (nowPlaying.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = if (nowPlaying.repeatMode == RepeatMode.OFF) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onOpenEqualizer) { Text("EQ") }
            IconButton(onClick = onOpenLyrics) { Text(stringResource(R.string.lyrics)) }
            IconButton(onClick = { playerViewModel.setSleepTimer(30) }) {
                Icon(Icons.Default.Timer, contentDescription = "Sleep timer: 30 minutes")
            }
        }
        if (lyrics != null) {
            Text(lyrics ?: "", modifier = Modifier.padding(top = 16.dp))
        }
    }
}
