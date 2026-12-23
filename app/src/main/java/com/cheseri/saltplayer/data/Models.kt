package com.cheseri.saltplayer.data

import kotlinx.serialization.Serializable

@Serializable
data class Song(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val path: String = "",
    val format: String = "",
    val trackNumber: Int = 0,
    val year: Int = 0,
    val bitrate: Int = 0,
    val sampleRate: Int = 0,
    val channels: Int = 0,
    val isRemote: Boolean = false,
    val remoteId: String = "",
    val serverId: Long = 0L,
    val hasCover: Boolean = false,
    val hasLyrics: Boolean = false
) {
    val displayTitle: String
        get() = title.ifBlank { path.substringAfterLast('/').substringAfterLast('\\') }

    val displayArtist: String
        get() = artist.ifBlank { albumArtist }

    val folderPath: String
        get() = path.replace('\\', '/').substringBeforeLast('/', "")
}
