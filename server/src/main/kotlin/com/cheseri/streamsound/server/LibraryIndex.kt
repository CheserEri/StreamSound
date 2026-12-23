package com.cheseri.streamsound.server

import com.cheseri.streamsound.model.LibrarySnapshot
import com.cheseri.streamsound.model.RemoteTrack
import java.io.File
import java.util.concurrent.atomic.AtomicReference

data class IndexedTrack(
    val track: RemoteTrack,
    val file: File,
    val coverFile: File?,
    val lyricsFile: File?
)

class LibraryIndex {
    private val current = AtomicReference<List<IndexedTrack>>(emptyList())
    private val byId = AtomicReference<Map<String, IndexedTrack>>(emptyMap())

    fun replace(tracks: List<IndexedTrack>) {
        current.set(tracks)
        byId.set(tracks.associateBy { it.track.id })
    }

    fun find(id: String): IndexedTrack? = byId.get()[id]

    fun size(): Int = current.get().size

    fun snapshot(serverName: String = "StreamSound"): LibrarySnapshot =
        LibrarySnapshot(
            serverName = serverName,
            generatedAt = System.currentTimeMillis(),
            tracks = current.get().sortedBy { it.track.title.lowercase() }.map { it.track }
        )
}
