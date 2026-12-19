package com.justab17.vibeplayer.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.R
import com.justab17.vibeplayer.data.model.Playlist
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.data.model.VideoFile
import com.justab17.vibeplayer.viewmodel.ExtractionState
import com.justab17.vibeplayer.viewmodel.ExtractionViewModel
import com.justab17.vibeplayer.viewmodel.LibraryViewModel
import com.justab17.vibeplayer.viewmodel.PlayerViewModel
import com.justab17.vibeplayer.viewmodel.PlaylistViewModel

enum class LibraryTab { SONGS, ARTISTS, ALBUMS, GENRES, FOLDERS, VIDEOS }

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
fun LibraryScreen(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    playlistViewModel: PlaylistViewModel,
    extractionViewModel: ExtractionViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val library by libraryViewModel.library.collectAsState()
    val scanning by libraryViewModel.scanning.collectAsState()
    val playlists by playlistViewModel.playlists.collectAsState(initial = emptyList())
    val extractionState by extractionViewModel.state.collectAsState()
    var tab by remember { mutableStateOf(LibraryTab.SONGS) }
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }

    // A successful extraction lands in Music/Vibe Player: rescan so the
    // new file shows up under Songs.
    LaunchedEffect(extractionState) {
        if (extractionState is ExtractionState.Done) libraryViewModel.scan()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab.ordinal) {
            for (value in LibraryTab.values()) {
                Tab(
                    selected = tab == value,
                    onClick = { tab = value },
                    text = { Text(value.name.lowercase().replaceFirstChar { it.uppercase() }) },
                )
            }
        }
        if (!hasPermission) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.permission_needed))
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onRequestPermission) { Text(stringResource(R.string.grant_permission)) }
            }
            return
        }
        if (scanning) {
            CircularProgressIndicator(modifier = Modifier.padding(24.dp).align(Alignment.CenterHorizontally))
        }
        when (tab) {
            LibraryTab.SONGS -> TrackList(
                tracks = library.tracks,
                onPlay = { index ->
                    playerViewModel.playTracks(library.tracks, index)
                    onOpenPlayer()
                },
                onAddToPlaylist = { trackForPlaylist = it },
            )
            LibraryTab.ARTISTS -> SimpleList(
                items = library.artists.map { "${it.name}  •  ${it.trackCount} songs" },
                onClick = { index ->
                    val artist = library.artists[index]
                    val tracks = libraryViewModel.tracksForArtist(artist.name)
                    if (tracks.isNotEmpty()) {
                        playerViewModel.playTracks(tracks, 0)
                        onOpenPlayer()
                    }
                },
            )
            LibraryTab.ALBUMS -> SimpleList(
                items = library.albums.map { "${it.name} — ${it.artist}  •  ${it.trackCount} songs" },
                onClick = { index ->
                    val album = library.albums[index]
                    val tracks = libraryViewModel.tracksForAlbum(album.albumId)
                    if (tracks.isNotEmpty()) {
                        playerViewModel.playTracks(tracks, 0)
                        onOpenPlayer()
                    }
                },
            )
            LibraryTab.GENRES -> SimpleList(
                items = library.genres.map { "${it.name}  •  ${it.trackCount} songs" },
                onClick = { index ->
                    val genre = library.genres[index]
                    val tracks = libraryViewModel.tracksForGenre(genre.name)
                    if (tracks.isNotEmpty()) {
                        playerViewModel.playTracks(tracks, 0)
                        onOpenPlayer()
                    }
                },
            )
            LibraryTab.FOLDERS -> SimpleList(
                items = library.folders.map { "${it.path}  •  ${it.trackCount} songs" },
                onClick = { index ->
                    val folder = library.folders[index]
                    val tracks = libraryViewModel.tracksForFolder(folder.path)
                    if (tracks.isNotEmpty()) {
                        playerViewModel.playTracks(tracks, 0)
                        onOpenPlayer()
                    }
                },
            )
            LibraryTab.VIDEOS -> VideoList(
                videos = library.videos,
                onPlay = { index ->
                    playerViewModel.playVideos(library.videos, index)
                    onOpenPlayer()
                },
                onExtractAudio = { video -> extractionViewModel.extract(video) },
            )
        }
        if (library.tracks.isEmpty() && library.videos.isEmpty() && !scanning) {
            Text(
                stringResource(R.string.no_media_found),
                modifier = Modifier.padding(24.dp),
            )
        }
    }

    trackForPlaylist?.let { track ->
        AddToPlaylistDialog(
            playlists = playlists,
            onPlaylistSelected = { playlist ->
                playlistViewModel.addTrack(playlist.id, track.id)
                trackForPlaylist = null
            },
            onDismiss = { trackForPlaylist = null },
        )
    }

    ExtractionDialog(
        state = extractionState,
        onDismiss = { extractionViewModel.dismiss() },
    )
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    onPlay: (Int) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(tracks) { index, track ->
            var menuOpen by remember { mutableStateOf(false) }
            ListItem(
                headlineContent = { Text(track.title) },
                supportingContent = { Text("${track.artist} • ${formatDuration(track.durationMs)}") },
                leadingContent = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            onClick = { menuOpen = false; onAddToPlaylist(track) },
                        )
                        DropdownMenuItem(
                            text = { Text("Play") },
                            onClick = { menuOpen = false; onPlay(index) },
                        )
                    }
                },
                modifier = Modifier.clickable { onPlay(index) },
            )
        }
    }
}

@Composable
private fun VideoList(
    videos: List<VideoFile>,
    onPlay: (Int) -> Unit,
    onExtractAudio: (VideoFile) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(videos) { index, video ->
            var menuOpen by remember { mutableStateOf(false) }
            ListItem(
                headlineContent = { Text(video.title) },
                supportingContent = { Text(formatDuration(video.durationMs)) },
                leadingContent = { Icon(Icons.Default.VideoLibrary, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Play") },
                            onClick = { menuOpen = false; onPlay(index) },
                        )
                        DropdownMenuItem(
                            text = { Text("Extract audio") },
                            onClick = { menuOpen = false; onExtractAudio(video) },
                        )
                    }
                },
                modifier = Modifier.clickable { onPlay(index) },
            )
        }
    }
}

/**
 * Progress / result dialog for video-to-audio extraction. The copy is
 * extraction, not re-encoding — the dialog says so in the success text.
 */
@Composable
private fun ExtractionDialog(state: ExtractionState, onDismiss: () -> Unit) {
    when (state) {
        is ExtractionState.Idle -> Unit
        is ExtractionState.Running -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Extracting audio…") },
            text = {
                Column {
                    Text("Copying the audio track out of the video.")
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {},
        )
        is ExtractionState.Done -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Audio saved") },
            text = {
                Text(
                    "Saved to Music/Vibe Player/${state.fileName} " +
                        "${state.formatLabel}. It will appear under Songs.",
                )
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
        is ExtractionState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Could not extract audio") },
            text = { Text(state.message) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
    }
}

@Composable
private fun SimpleList(items: List<String>, onClick: (Int) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(items) { index, label ->
            ListItem(
                headlineContent = { Text(label) },
                modifier = Modifier.clickable { onClick(index) }.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    onPlaylistSelected: (Playlist) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            Column {
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Create one from the Playlists tab first.")
                } else {
                    playlists.forEach { playlist ->
                        TextButton(onClick = { onPlaylistSelected(playlist) }) {
                            Text(playlist.name)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
