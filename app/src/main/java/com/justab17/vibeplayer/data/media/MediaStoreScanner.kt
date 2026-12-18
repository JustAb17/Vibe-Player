package com.justab17.vibeplayer.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.justab17.vibeplayer.data.model.Album
import com.justab17.vibeplayer.data.model.Artist
import com.justab17.vibeplayer.data.model.Folder
import com.justab17.vibeplayer.data.model.Genre
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.data.model.VideoFile
import java.io.File

/**
 * Reads the local library from MediaStore. No network, no downloads.
 *
 * Audio formats handled by the player (ExoPlayer) include MP3, FLAC, AAC,
 * WAV and M4A; video includes MP4, MKV, WEBM and 3GP. The scanner does not
 * filter by extension — MediaStore already only returns media files — but
 * it drops entries shorter than 1 second, which are usually ringtones or
 * notification sounds in disguise.
 */
class MediaStoreScanner(private val context: Context) {

    fun scanAudio(): List<Track> {
        val tracks = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.GENRE,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
            "${MediaStore.Audio.Media.DURATION} > 1000"
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol).orEmpty()
                val albumId = cursor.getLong(albumIdCol)
                tracks += Track(
                    id = id,
                    title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: File(path).nameWithoutExtension,
                    artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() }
                        ?: "<unknown>",
                    album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() }
                        ?: "<unknown>",
                    albumId = albumId,
                    genre = if (genreCol >= 0) cursor.getString(genreCol) else null,
                    durationMs = cursor.getLong(durationCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    path = path,
                    folderPath = File(path).parent ?: "",
                    contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id,
                    ),
                    albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"), albumId,
                    ),
                    dateAdded = cursor.getLong(dateCol),
                )
            }
        }
        return tracks
    }

    fun scanVideo(): List<VideoFile> {
        val videos = mutableListOf<VideoFile>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
        )
        val selection = "${MediaStore.Video.Media.DURATION} > 1000"
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Video.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol).orEmpty()
                videos += VideoFile(
                    id = id,
                    title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: cursor.getString(nameCol)
                        ?: File(path).nameWithoutExtension,
                    durationMs = cursor.getLong(durationCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    path = path,
                    folderPath = File(path).parent ?: "",
                    contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id,
                    ),
                    dateAdded = cursor.getLong(dateCol),
                    width = cursor.getInt(widthCol),
                    height = cursor.getInt(heightCol),
                )
            }
        }
        return videos
    }

    fun artists(tracks: List<Track>): List<Artist> =
        tracks.groupBy { it.artist }
            .map { (name, list) -> Artist(name, list.size) }
            .sortedBy { it.name.lowercase() }

    fun albums(tracks: List<Track>): List<Album> =
        tracks.groupBy { it.albumId }
            .map { (_, list) ->
                Album(list.first().album, list.first().artist, list.first().albumId, list.size)
            }
            .sortedBy { it.name.lowercase() }

    fun genres(tracks: List<Track>): List<Genre> =
        tracks.mapNotNull { it.genre?.takeIf { g -> g.isNotBlank() } }
            .groupingBy { it }.eachCount()
            .map { (name, count) -> Genre(name, count) }
            .sortedBy { it.name.lowercase() }

    fun folders(tracks: List<Track>): List<Folder> =
        tracks.groupBy { it.folderPath }
            .map { (path, list) -> Folder(path, list.size) }
            .sortedBy { it.path.lowercase() }
}
