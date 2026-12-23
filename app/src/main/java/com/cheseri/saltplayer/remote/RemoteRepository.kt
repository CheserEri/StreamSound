package com.cheseri.saltplayer.remote

import android.content.Context
import android.net.Uri
import com.cheseri.saltplayer.data.RemoteServer
import com.cheseri.saltplayer.data.RemoteServerStore
import com.cheseri.saltplayer.data.Song
import com.cheseri.streamsound.model.LibrarySnapshot
import com.cheseri.streamsound.model.RemoteTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

data class RemoteState(
    val servers: List<RemoteServer> = emptyList(),
    val activeServerId: Long = 0L,
    val snapshot: LibrarySnapshot? = null,
    val loading: Boolean = false,
    val error: String? = null
) {
    val activeServer: RemoteServer?
        get() = servers.firstOrNull { it.id == activeServerId }
}

class RemoteRepository(
    context: Context,
    private val client: StreamSoundClient,
    private val store: RemoteServerStore
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("remote_snapshots", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(RemoteState())
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    init {
        scope.launch {
            store.servers.collect { servers ->
                _state.update { it.copy(servers = servers) }
            }
        }
        scope.launch {
            store.activeServerId.collect { activeId ->
                val cached = loadSnapshot(activeId)
                _state.update { it.copy(activeServerId = activeId, snapshot = cached) }
            }
        }
    }

    private fun loadSnapshot(serverId: Long): LibrarySnapshot? {
        if (serverId == 0L) return null
        val raw = prefs.getString("snapshot_$serverId", null) ?: return null
        return runCatching { json.decodeFromString<LibrarySnapshot>(raw) }.getOrNull()
    }

    private fun persistSnapshot(serverId: Long, snapshot: LibrarySnapshot) {
        prefs.edit().putString("snapshot_$serverId", json.encodeToString(snapshot)).apply()
    }

    fun refreshActive() {
        val id = store.currentActiveServerId()
        if (id != 0L) refresh(id)
    }

    fun refresh(serverId: Long = store.currentActiveServerId()) {
        val server = store.findSync(serverId) ?: return
        scope.launch {
            _state.update { if (it.activeServerId == serverId) it.copy(loading = true, error = null) else it }
            runCatching { client.library(server.baseUrl, server.token) }
                .onSuccess { snapshot ->
                    persistSnapshot(serverId, snapshot)
                    _state.update {
                        if (it.activeServerId == serverId) it.copy(snapshot = snapshot, loading = false, error = null) else it
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.activeServerId == serverId) it.copy(loading = false, error = e.message ?: "Unknown error") else it
                    }
                }
        }
    }

    fun rescan(serverId: Long = store.currentActiveServerId()) {
        val server = store.findSync(serverId) ?: return
        scope.launch {
            _state.update { if (it.activeServerId == serverId) it.copy(loading = true, error = null) else it }
            runCatching { client.rescan(server.baseUrl, server.token) }
                .onSuccess { snapshot ->
                    persistSnapshot(serverId, snapshot)
                    _state.update {
                        if (it.activeServerId == serverId) it.copy(snapshot = snapshot, loading = false, error = null) else it
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.activeServerId == serverId) it.copy(loading = false, error = e.message ?: "Unknown error") else it
                    }
                }
        }
    }

    suspend fun saveServer(id: Long?, name: String, baseUrlInput: String, token: String): Result<RemoteServer> {
        return runCatching {
            val baseUrl = baseUrlInput.trim().trimEnd('/')
            if (baseUrl.isEmpty()) throw IOException("Server address is empty")
            if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
                throw IOException("Server address must start with http:// or https://")
            }
            val info = client.health(baseUrl, token)
            val snapshot = client.library(baseUrl, token)
            val server = RemoteServer(
                id = id ?: System.currentTimeMillis(),
                name = name.trim().ifBlank { info.name },
                baseUrl = baseUrl,
                token = token.trim()
            )
            store.upsert(server)
            persistSnapshot(server.id, snapshot)
            store.setActive(server.id)
            _state.update { it.copy(snapshot = snapshot, loading = false, error = null) }
            server
        }
    }

    fun removeServer(serverId: Long) {
        store.remove(serverId)
        prefs.edit().remove("snapshot_$serverId").apply()
        val active = store.currentActiveServerId()
        _state.update {
            it.copy(
                snapshot = if (active == serverId) loadSnapshot(active) else it.snapshot
            )
        }
    }

    fun setActiveServer(serverId: Long) {
        store.setActive(serverId)
        _state.update { it.copy(activeServerId = serverId, snapshot = loadSnapshot(serverId)) }
        refresh(serverId)
    }

    fun serverName(serverId: Long): String =
        store.findSync(serverId)?.name ?: _state.value.snapshot?.serverName ?: ""

    companion object {
        private const val REMOTE_ID_BASE = 2_000_000_000L

        fun remoteSongId(serverId: Long, remoteId: String): Long {
            val hash = "$serverId:$remoteId".hashCode().toLong() and 0x7fffffffL
            return -(REMOTE_ID_BASE + (hash % 1_000_000_000L))
        }

        fun streamUri(serverId: Long, remoteId: String): String =
            "streamsound://server/$serverId/track/${Uri.encode(remoteId)}"

        fun trackToSong(serverId: Long, track: RemoteTrack): Song = Song(
            id = remoteSongId(serverId, track.id),
            uri = streamUri(serverId, track.id),
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist.ifBlank { track.artist },
            durationMs = track.durationMs,
            sizeBytes = track.sizeBytes,
            path = track.path,
            format = track.format.uppercase(),
            trackNumber = track.trackNumber,
            year = track.year,
            bitrate = track.bitrate,
            sampleRate = track.sampleRate,
            channels = track.channels,
            isRemote = true,
            remoteId = track.id,
            serverId = serverId,
            hasCover = track.hasCover,
            hasLyrics = track.hasLyrics
        )

        fun snapshotToSongs(serverId: Long, snapshot: LibrarySnapshot?): List<Song> =
            snapshot?.tracks?.map { trackToSong(serverId, it) }.orEmpty()
    }
}
