package com.justab17.vibeplayer.data.repo

import com.justab17.vibeplayer.data.db.AppDatabase
import com.justab17.vibeplayer.data.db.PlaylistEntity
import com.justab17.vibeplayer.data.db.PlaylistTrackEntity
import com.justab17.vibeplayer.data.media.MediaStoreScanner
import com.justab17.vibeplayer.data.model.Album
import com.justab17.vibeplayer.data.model.Artist
import com.justab17.vibeplayer.data.model.Folder
import com.justab17.vibeplayer.data.model.Genre
import com.justab17.vibeplayer.data.model.Playlist
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.data.model.VideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** The scanned local library, grouped for the Library screen. */
data class Library(
    val tracks: List<Track> = emptyList(),
    val videos: List<VideoFile> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val folders: List<Folder> = emptyList(),
)

class LibraryRepository(private val scanner: MediaStoreScanner) {
    suspend fun scan(): Library = withContext(Dispatchers.IO) {
        val tracks = scanner.scanAudio()
        val videos = scanner.scanVideo()
        Library(
            tracks = tracks,
            videos = videos,
            artists = scanner.artists(tracks),
            albums = scanner.albums(tracks),
            genres = scanner.genres(tracks),
            folders = scanner.folders(tracks),
        )
    }
}

class PlaylistRepository(database: AppDatabase) {
    private val dao = database.playlistDao()

    fun observePlaylists(): Flow<List<Playlist>> =
        dao.observePlaylists().map { entities ->
            entities.map { Playlist(it.id, it.name, it.createdAt) }
        }

    fun observeTrackIds(playlistId: Long): Flow<List<Long>> = dao.observeTrackIds(playlistId)

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        dao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))
    }

    suspend fun deletePlaylist(playlist: Playlist) = withContext(Dispatchers.IO) {
        dao.clearTracks(playlist.id)
        dao.deletePlaylist(PlaylistEntity(playlist.id, playlist.name, playlist.createdAt))
    }

    suspend fun addTrack(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        val position = dao.trackCount(playlistId)
        dao.insertTrack(PlaylistTrackEntity(playlistId, trackId, position))
    }

    suspend fun removeTrack(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        dao.removeTrack(playlistId, trackId)
    }
}
