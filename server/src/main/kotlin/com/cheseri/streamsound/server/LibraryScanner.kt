package com.cheseri.streamsound.server

import com.cheseri.streamsound.model.RemoteTrack
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.security.MessageDigest

class LibraryScanner(
    private val musicDir: File,
    private val cacheDir: File,
    private val coverCacheDir: File = File(cacheDir, "covers"),
    private val lyricsCacheDir: File = File(cacheDir, "lyrics")
) {
    private val audioExtensions = setOf(
        "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "mp4", "wma", "ape", "aiff", "aif"
    )

    fun scan(): List<IndexedTrack> {
        if (!musicDir.isDirectory) return emptyList()
        return musicDir.walkTopDown()
            .onEnter { dir -> !dir.name.startsWith(".") }
            .filter { it.isFile && it.extension.lowercase() in audioExtensions }
            .mapNotNull { runCatching { scanFile(it) }.getOrNull() }
            .toList()
    }

    private fun scanFile(file: File): IndexedTrack? {
        val relativePath = file.relativeTo(musicDir).path.replace('\\', '/')
        val id = sha1(relativePath)
        val format = file.extension.lowercase()
        val baseTitle = file.nameWithoutExtension

        var title = ""
        var artist = ""
        var album = ""
        var albumArtist = ""
        var genre = ""
        var trackNumber = 0
        var year = 0
        var durationMs = 0L
        var bitrate = 0
        var sampleRate = 0
        var channels = 0
        var embeddedCover: ByteArray? = null
        var embeddedLyrics: String? = null

        runCatching {
            val audioFile = AudioFileIO.read(file)
            val header = audioFile.audioHeader
            durationMs = header.trackLength.toLong() * 1000L
            bitrate = header.bitRate.toIntOrNull() ?: 0
            sampleRate = header.sampleRate.toIntOrNull() ?: 0
            channels = header.channels.toIntOrNull() ?: 0
        }

        runCatching {
            val tag = AudioFileIO.read(file).tag
            if (tag != null) {
                title = readTag(tag, FieldKey.TITLE)
                artist = readTag(tag, FieldKey.ARTIST)
                album = readTag(tag, FieldKey.ALBUM)
                albumArtist = readTag(tag, FieldKey.ALBUM_ARTIST)
                genre = readTag(tag, FieldKey.GENRE)
                trackNumber = readTag(tag, FieldKey.TRACK).toIntOrNull() ?: 0
                year = readTag(tag, FieldKey.YEAR).take(4).toIntOrNull() ?: 0
                embeddedLyrics = readTag(tag, FieldKey.LYRICS).ifBlank { null }
                embeddedCover = runCatching {
                    tag.firstArtwork?.binaryData
                }.getOrNull()
            }
        }

        if (title.isBlank()) title = baseTitle
        if (artist.isBlank()) artist = UNKNOWN_ARTIST
        if (album.isBlank()) album = UNKNOWN_ALBUM

        val coverFile = resolveCover(file, id, embeddedCover)
        val lyricsFile = resolveLyrics(file, id, embeddedLyrics)

        val track = RemoteTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            durationMs = durationMs,
            bitrate = bitrate,
            sampleRate = sampleRate,
            channels = channels,
            format = format,
            sizeBytes = file.length(),
            trackNumber = trackNumber,
            year = year,
            genre = genre,
            hasCover = coverFile != null,
            hasLyrics = lyricsFile != null,
            path = relativePath
        )
        return IndexedTrack(
            track = track,
            file = file,
            coverFile = coverFile,
            lyricsFile = lyricsFile
        )
    }

    private fun resolveCover(file: File, id: String, embeddedCover: ByteArray?): File? {
        if (embeddedCover != null && embeddedCover.isNotEmpty()) {
            coverCacheDir.mkdirs()
            val target = File(coverCacheDir, "$id.img")
            if (!target.isFile || target.length() != embeddedCover.size.toLong()) {
                runCatching { target.writeBytes(embeddedCover) }
            }
            if (target.isFile) return target
        }
        val candidates = listOf("cover", "folder", "front", "albumart", "album")
        for (name in candidates) {
            for (ext in listOf("jpg", "jpeg", "png", "webp")) {
                val candidate = File(file.parentFile, "$name.$ext")
                if (candidate.isFile) return candidate
            }
        }
        return null
    }

    private fun resolveLyrics(file: File, id: String, embeddedLyrics: String?): File? {
        val sidecar = File(file.parentFile, file.nameWithoutExtension + ".lrc")
        if (sidecar.isFile) return sidecar
        if (!embeddedLyrics.isNullOrBlank()) {
            lyricsCacheDir.mkdirs()
            val target = File(lyricsCacheDir, "$id.lrc")
            if (!target.isFile) {
                runCatching { target.writeText(embeddedLyrics) }
            }
            if (target.isFile) return target
        }
        return null
    }

    private fun readTag(tag: org.jaudiotagger.tag.Tag, key: FieldKey): String =
        runCatching { tag.getFirst(key).orEmpty().trim() }.getOrDefault("")

    private fun sha1(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    companion object {
        const val UNKNOWN_ARTIST = "Unknown Artist"
        const val UNKNOWN_ALBUM = "Unknown Album"
    }
}
