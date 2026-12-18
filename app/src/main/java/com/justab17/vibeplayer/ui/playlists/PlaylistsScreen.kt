package com.justab17.vibeplayer.ui.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.R
import com.justab17.vibeplayer.data.model.Playlist
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.viewmodel.LibraryViewModel
import com.justab17.vibeplayer.viewmodel.PlayerViewModel
import com.justab17.vibeplayer.viewmodel.PlaylistViewModel

@Composable
fun PlaylistsScreen(
    playlistViewModel: PlaylistViewModel,
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
) {
    val playlists by playlistViewModel.playlists.collectAsState(initial = emptyList())
    val library by libraryViewModel.library.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var openPlaylist by remember { mutableStateOf<Playlist?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { showCreate = true }) { Text(stringResource(R.string.new_playlist)) }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(playlists) { playlist ->
                ListItem(
                    headlineContent = { Text(playlist.name) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { openPlaylist = playlist }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Open")
                            }
                            IconButton(onClick = { playlistViewModel.deletePlaylist(playlist) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    },
                    modifier = Modifier.clickable { openPlaylist = playlist }.fillMaxWidth(),
                )
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(stringResource(R.string.new_playlist)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    playlistViewModel.createPlaylist(name)
                    name = ""
                    showCreate = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    openPlaylist?.let { playlist ->
        PlaylistDetailDialog(
            playlist = playlist,
            playlistViewModel = playlistViewModel,
            tracks = library.tracks,
            onPlay = { tracks ->
                if (tracks.isNotEmpty()) playerViewModel.playTracks(tracks, 0)
            },
            onDismiss = { openPlaylist = null },
        )
    }
}

@Composable
private fun PlaylistDetailDialog(
    playlist: Playlist,
    playlistViewModel: PlaylistViewModel,
    tracks: List<Track>,
    onPlay: (List<Track>) -> Unit,
    onDismiss: () -> Unit,
) {
    val trackIds by playlistViewModel.trackIds(playlist.id).collectAsState(initial = emptyList())
    val playlistTracks = trackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(playlist.name) },
        text = {
            Column {
                if (playlistTracks.isEmpty()) {
                    Text("Empty. Add songs from the Library tab, using the menu on a song.")
                } else {
                    playlistTracks.forEach { track ->
                        ListItem(
                            headlineContent = { Text(track.title) },
                            supportingContent = { Text(track.artist) },
                            trailingContent = {
                                IconButton(onClick = { playlistViewModel.removeTrack(playlist.id, track.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPlay(playlistTracks); onDismiss() }) { Text("Play all") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
