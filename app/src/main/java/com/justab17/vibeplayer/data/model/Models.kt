package com.justab17.vibeplayer.data.model

import android.net.Uri

/** One local audio file found through MediaStore. */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val genre: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val path: String,
    val folderPath: String,
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val dateAdded: Long,
)

/** One local video file found through MediaStore. */
data class VideoFile(
    val id: Long,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val path: String,
    val folderPath: String,
    val contentUri: Uri,
    val dateAdded: Long,
    val width: Int,
    val height: Int,
)

data class Artist(val name: String, val trackCount: Int)
data class Album(val name: String, val artist: String, val albumId: Long, val trackCount: Int)
data class Genre(val name: String, val trackCount: Int)
data class Folder(val path: String, val trackCount: Int)

/** A user playlist. Tracks are stored in Room as a cross-reference table. */
data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackIds: List<Long> = emptyList(),
)

enum class RepeatMode { OFF, ALL, ONE }
