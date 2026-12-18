package com.justab17.vibeplayer.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.data.model.VideoFile

/** Builds Media3 queue items from library entries, with full metadata. */
fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setUri(contentUri)
    .setMediaId("audio:$id")
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .setDurationMs(durationMs)
            .build(),
    )
    .build()

fun VideoFile.toMediaItem(): MediaItem = MediaItem.Builder()
    .setUri(contentUri)
    .setMediaId("video:$id")
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setDurationMs(durationMs)
            .build(),
    )
    .build()
