package com.justab17.vibeplayer.playback

import android.content.Context
import android.net.Uri
import java.io.InputStream

/**
 * Reads embedded lyrics from a local audio file, without any network.
 *
 * Supported, in order:
 * - MP3 ID3v2 USLT (unsynchronised lyrics) frames.
 * - FLAC Vorbis comments, the LYRICS field.
 *
 * Anything else returns null, and the UI shows "no lyrics". This is
 * deliberate: Vibe Player never invents lyrics and never fetches them
 * from the internet in v0.1.
 */
class LyricsReader(private val context: Context) {

    fun readLyrics(contentUri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(contentUri)?.use { input ->
                val head = ByteArray(256 * 1024)
                val read = input.read(head)
                if (read <= 0) return null
                val bytes = head.copyOf(read)
                readId3Uslt(bytes) ?: readFlacLyrics(bytes)
            }
        }.getOrNull()
    }

    private fun readId3Uslt(bytes: ByteArray): String? {
        if (bytes.size < 10 || bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) return null
        // Sync-safe tag size: 4 bytes, 7 bits each.
        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)
        var offset = 10
        val end = minOf(10 + tagSize, bytes.size)
        while (offset + 10 <= end) {
            val frameId = String(bytes, offset, 4, Charsets.ISO_8859_1)
            val frameSize = ((bytes[offset + 4].toInt() and 0xFF) shl 24) or
                ((bytes[offset + 5].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 6].toInt() and 0xFF) shl 8) or
                (bytes[offset + 7].toInt() and 0xFF)
            if (frameSize <= 0 || offset + 10 + frameSize > end) break
            if (frameId == "USLT") {
                val body = bytes.copyOfRange(offset + 10, offset + 10 + frameSize)
                return decodeUslt(body)
            }
            offset += 10 + frameSize
        }
        return null
    }

    private fun decodeUslt(body: ByteArray): String? {
        if (body.isEmpty()) return null
        // USLT: [encoding 1 byte][language 3 bytes][descriptor, null-terminated][lyrics]
        val encoding = body[0].toInt()
        var start = 4
        // Skip the content descriptor, terminated by 0x00 (or 0x00 0x00 for UTF-16).
        while (start < body.size && body[start] != 0.toByte()) start++
        if (encoding == 1 || encoding == 2) start++ // second null byte of a UTF-16 terminator
        start++
        if (start >= body.size) return null
        val text = when (encoding) {
            1 -> String(body, start, body.size - start, Charsets.UTF_16)
            2 -> String(body, start, body.size - start, Charsets.UTF_16BE)
            3 -> String(body, start, body.size - start, Charsets.UTF_8)
            else -> String(body, start, body.size - start, Charsets.ISO_8859_1)
        }
        return text.trim().takeIf { it.isNotEmpty() }
    }

    private fun readFlacLyrics(bytes: ByteArray): String? {
        if (bytes.size < 4 || bytes[0] != 'f'.code.toByte() || bytes[1] != 'L'.code.toByte() ||
            bytes[2] != 'a'.code.toByte() || bytes[3] != 'C'.code.toByte()
        ) return null
        val text = String(bytes, Charsets.ISO_8859_1)
        val marker = "LYRICS="
        val index = text.indexOf(marker, ignoreCase = true)
        if (index < 0) return null
        val rest = text.substring(index + marker.length)
        // Vorbis comments are length-prefixed; the raw text after the value
        // is binary, so cut at the first control character.
        val cleaned = rest.takeWhile { it.code >= 0x20 && it.code != 0x7F }
        return cleaned.trim().takeIf { it.isNotEmpty() }
    }
}
