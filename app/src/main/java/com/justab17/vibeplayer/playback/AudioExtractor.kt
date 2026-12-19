package com.justab17.vibeplayer.playback

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * Result of extracting the audio track out of a video file.
 */
sealed class ExtractionResult {
    /** Saved file, with the name the user will see in Music/Vibe Player. */
    data class Success(val uri: Uri, val displayName: String, val formatLabel: String) : ExtractionResult()
    data class Failure(val reason: String) : ExtractionResult()
}

/**
 * Extracts the audio track from a local video file and saves it under
 * Music/Vibe Player, so it can be played as a song.
 *
 * This is extraction, not re-encoding: the audio bytes are copied
 * untouched, so there is no quality loss and no FFmpeg is needed — which
 * keeps the app offline, dependency-free and small. What it means in
 * practice:
 *
 * - AAC audio (what Android cameras and most MP4s use) is re-wrapped in
 *   an .m4a file with [MediaMuxer]. Same audio, new container.
 * - MP3 audio is copied frame-by-frame into a plain .mp3 file.
 * - Anything else (Opus, Vorbis, AC3, …) cannot be saved without
 *   re-encoding, so [extract] reports a failure that says so plainly
 *   instead of producing a broken file.
 */
class AudioExtractor(private val context: Context) {

    /**
     * Extracts the audio from [videoUri]. [onProgress] is called with
     * 0..1 while copying, only when the video reports a duration.
     * Runs on Dispatchers.IO; safe to call from a ViewModel.
     */
    suspend fun extract(
        videoUri: Uri,
        title: String,
        onProgress: (Float) -> Unit = {},
    ): ExtractionResult = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, videoUri, null)
        } catch (e: Exception) {
            return@withContext ExtractionResult.Failure(
                "Could not open this video: ${e.message ?: "unknown error"}",
            )
        }

        val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            mime.startsWith("audio/")
        } ?: run {
            extractor.release()
            return@withContext ExtractionResult.Failure(
                "This video has no audio track to extract.",
            )
        }

        val format = extractor.getTrackFormat(audioTrackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        val durationUs = format.getLongOrNull(MediaFormat.KEY_DURATION) ?: 0L
        val baseName = title.trim().ifBlank { "audio" }.sanitizeFileName()
        extractor.selectTrack(audioTrackIndex)

        return@withContext when (mime) {
            MIME_AAC -> extractToM4a(extractor, format, baseName, durationUs, onProgress)
            MIME_MP3 -> extractToMp3(extractor, baseName, durationUs, onProgress)
            else -> {
                extractor.release()
                ExtractionResult.Failure(
                    "Audio format $mime can't be saved without re-encoding, " +
                        "and Vibe Player does not re-encode (no FFmpeg). " +
                        "AAC videos save as .m4a, MP3 audio as .mp3.",
                )
            }
        }
    }

    /** AAC: re-wrap the samples in an .m4a (MP4) container via MediaMuxer. */
    private fun extractToM4a(
        extractor: MediaExtractor,
        format: MediaFormat,
        baseName: String,
        durationUs: Long,
        onProgress: (Float) -> Unit,
    ): ExtractionResult {
        val displayName = "$baseName.m4a"
        val uri = insertMediaStoreEntry(displayName, "audio/mp4")
            ?: return ExtractionResult.Failure("Could not create the output file.")
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "w") }.getOrNull()
            ?: return ExtractionResult.Failure("Could not open the output file.")
        val muxer: MediaMuxer
        try {
            muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        } catch (e: Exception) {
            runCatching { pfd.close() }
            deleteMediaStoreEntry(uri)
            return ExtractionResult.Failure("Could not create the output file: ${e.message}")
        }
        return try {
            val trackIndex = muxer.addTrack(format)
            muxer.start()
            val buffer = ByteBuffer.allocate(BUFFER_BYTES)
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = extractor.sampleTime
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(trackIndex, buffer, info)
                if (durationUs > 0) {
                    onProgress((extractor.sampleTime.toFloat() / durationUs).coerceIn(0f, 1f))
                }
                extractor.advance()
            }
            muxer.stop()
            markDone(uri)
            ExtractionResult.Success(uri, displayName, ".m4a (AAC, copied, not re-encoded)")
        } catch (e: Exception) {
            deleteMediaStoreEntry(uri)
            ExtractionResult.Failure("Extraction failed: ${e.message ?: "unknown error"}")
        } finally {
            runCatching { muxer.release() }
            runCatching { pfd.close() }
            extractor.release()
        }
    }

    /** MP3: copy the raw frames into a plain .mp3 file. */
    private fun extractToMp3(
        extractor: MediaExtractor,
        baseName: String,
        durationUs: Long,
        onProgress: (Float) -> Unit,
    ): ExtractionResult {
        val displayName = "$baseName.mp3"
        val uri = insertMediaStoreEntry(displayName, "audio/mpeg")
            ?: return ExtractionResult.Failure("Could not create the output file.")
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteBuffer.allocate(BUFFER_BYTES)
                while (true) {
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    out.write(buffer.array(), 0, size)
                    if (durationUs > 0) {
                        onProgress((extractor.sampleTime.toFloat() / durationUs).coerceIn(0f, 1f))
                    }
                    extractor.advance()
                }
            } ?: return ExtractionResult.Failure("Could not open the output file.")
            markDone(uri)
            ExtractionResult.Success(uri, displayName, ".mp3 (copied, not re-encoded)")
        } catch (e: Exception) {
            deleteMediaStoreEntry(uri)
            ExtractionResult.Failure("Extraction failed: ${e.message ?: "unknown error"}")
        } finally {
            extractor.release()
        }
    }

    private fun insertMediaStoreEntry(displayName: String, mimeType: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            // RELATIVE_PATH and IS_PENDING only exist on API 29+; on older
            // devices the file lands in the default Music folder instead.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MUSIC + "/Vibe Player",
                )
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        return runCatching {
            context.contentResolver.insert(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                values,
            )
        }.getOrNull()
    }

    private fun markDone(uri: Uri) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return
        runCatching {
            context.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) },
                null,
                null,
            )
        }
    }

    private fun deleteMediaStoreEntry(uri: Uri) {
        runCatching { context.contentResolver.delete(uri, null, null) }
    }

    private fun MediaFormat.getLongOrNull(key: String): Long? =
        runCatching { getLong(key) }.getOrNull()

    private fun String.sanitizeFileName(): String =
        replace(Regex("[\\\\/:*?\"<>|]"), "_").take(100)

    companion object {
        private const val MIME_AAC = "audio/mp4a-latm"
        private const val MIME_MP3 = "audio/mpeg"
        private const val BUFFER_BYTES = 1024 * 1024
    }
}
