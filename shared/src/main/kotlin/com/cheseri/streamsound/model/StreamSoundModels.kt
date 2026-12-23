package com.cheseri.streamsound.model

import kotlinx.serialization.Serializable

/** Information returned by `GET /api/health`. */
@Serializable
data class ServerInfo(
    val name: String,
    val version: String,
    val trackCount: Int
)

/** One audio file indexed by a StreamSound server. */
@Serializable
data class RemoteTrack(
    val id: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val durationMs: Long = 0,
    val bitrate: Int = 0,
    val sampleRate: Int = 0,
    val channels: Int = 0,
    val format: String = "",
    val sizeBytes: Long = 0,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val genre: String = "",
    val hasCover: Boolean = false,
    val hasLyrics: Boolean = false,
    val path: String = ""
)

/** Full library snapshot returned by `GET /api/library` and `POST /api/rescan`. */
@Serializable
data class LibrarySnapshot(
    val serverName: String = "StreamSound",
    val generatedAt: Long = 0,
    val tracks: List<RemoteTrack> = emptyList()
)

@Serializable
data class ApiError(
    val message: String
)

object StreamSoundPaths {
    const val HEALTH = "/api/health"
    const val LIBRARY = "/api/library"
    const val RESCAN = "/api/rescan"
    fun stream(trackId: String) = "/api/tracks/$trackId/stream"
    fun cover(trackId: String) = "/api/tracks/$trackId/cover"
    fun lyrics(trackId: String) = "/api/tracks/$trackId/lyrics"
}
