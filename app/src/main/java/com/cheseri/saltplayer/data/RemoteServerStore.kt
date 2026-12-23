package com.cheseri.saltplayer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RemoteServer(
    val id: Long,
    val name: String,
    val baseUrl: String,
    val token: String = ""
)

class RemoteServerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("remote_servers", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _servers = MutableStateFlow(readServers())
    val servers: StateFlow<List<RemoteServer>> = _servers.asStateFlow()

    private val _activeServerId = MutableStateFlow(prefs.getLong(KEY_ACTIVE, 0L))
    val activeServerId: StateFlow<Long> = _activeServerId.asStateFlow()

    fun currentServers(): List<RemoteServer> = _servers.value
    fun currentActiveServerId(): Long = _activeServerId.value

    fun findSync(serverId: Long): RemoteServer? = _servers.value.firstOrNull { it.id == serverId }

    private fun readServers(): List<RemoteServer> {
        val raw = prefs.getString(KEY_SERVERS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RemoteServer>>(raw) }.getOrDefault(emptyList())
    }

    private fun persist(servers: List<RemoteServer>) {
        prefs.edit().putString(KEY_SERVERS, json.encodeToString(servers)).apply()
    }

    fun upsert(server: RemoteServer) {
        val existing = _servers.value
        val updated = if (existing.any { it.id == server.id }) {
            existing.map { if (it.id == server.id) server else it }
        } else {
            existing + server
        }
        _servers.value = updated
        persist(updated)
        if (_activeServerId.value == 0L) {
            setActive(server.id)
        }
    }

    fun remove(serverId: Long) {
        val updated = _servers.value.filterNot { it.id == serverId }
        _servers.value = updated
        persist(updated)
        if (_activeServerId.value == serverId) {
            setActive(updated.firstOrNull()?.id ?: 0L)
        }
    }

    fun setActive(serverId: Long) {
        _activeServerId.value = serverId
        prefs.edit().putLong(KEY_ACTIVE, serverId).apply()
    }

    companion object {
        private const val KEY_SERVERS = "servers"
        private const val KEY_ACTIVE = "active_server"
    }
}
