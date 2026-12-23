package com.cheseri.saltplayer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class Playlist(
    val id: Long,
    val name: String,
    val songs: List<Song> = emptyList(),
    val createdAt: Long = 0L
)

@Serializable
data class HistoryEntry(
    val song: Song,
    val playedAt: Long = 0L
)

@Serializable
data class PlaylistState(
    val playlists: List<Playlist> = emptyList(),
    val favorites: List<Song> = emptyList(),
    val history: List<HistoryEntry> = emptyList()
)

class PlaylistRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("playlists", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(read())
    val state: StateFlow<PlaylistState> = _state.asStateFlow()

    private fun read(): PlaylistState {
        val raw = prefs.getString(KEY_DATA, null) ?: return PlaylistState()
        return runCatching { json.decodeFromString<PlaylistState>(raw) }.getOrDefault(PlaylistState())
    }

    private fun write(state: PlaylistState) {
        _state.value = state
        prefs.edit().putString(KEY_DATA, json.encodeToString(state)).apply()
    }

    fun createPlaylist(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val current = _state.value
        if (current.playlists.any { it.name.equals(trimmed, ignoreCase = true) }) return null
        val id = System.currentTimeMillis()
        write(current.copy(playlists = current.playlists + Playlist(id, trimmed, emptyList(), id)))
        return id
    }

    fun renamePlaylist(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _state.value
        write(current.copy(playlists = current.playlists.map { if (it.id == id) it.copy(name = trimmed) else it }))
    }

    fun deletePlaylist(id: Long) {
        val current = _state.value
        write(current.copy(playlists = current.playlists.filterNot { it.id == id }))
    }

    fun addToPlaylist(playlistId: Long, song: Song): Boolean {
        val current = _state.value
        var added = false
        val updated = current.playlists.map { playlist ->
            if (playlist.id == playlistId && playlist.songs.none { it.id == song.id && it.uri == song.uri }) {
                added = true
                playlist.copy(songs = playlist.songs + song)
            } else {
                playlist
            }
        }
        if (added) write(current.copy(playlists = updated))
        return added
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        val current = _state.value
        write(
            current.copy(
                playlists = current.playlists.map { playlist ->
                    if (playlist.id == playlistId) {
                        playlist.copy(songs = playlist.songs.filterNot { it.id == songId })
                    } else {
                        playlist
                    }
                }
            )
        )
    }

    fun toggleFavorite(song: Song): Boolean {
        val current = _state.value
        val exists = current.favorites.any { it.id == song.id && it.uri == song.uri }
        val updated = if (exists) {
            current.favorites.filterNot { it.id == song.id && it.uri == song.uri }
        } else {
            listOf(song) + current.favorites
        }
        write(current.copy(favorites = updated))
        return !exists
    }

    fun isFavorite(song: Song): Boolean =
        _state.value.favorites.any { it.id == song.id && it.uri == song.uri }

    fun addHistory(song: Song) {
        val current = _state.value
        val entry = HistoryEntry(song, System.currentTimeMillis())
        val updated = listOf(entry) + current.history.filterNot { it.song.id == song.id && it.song.uri == song.uri }
        write(current.copy(history = updated.take(200)))
    }

    fun clearHistory() {
        write(_state.value.copy(history = emptyList()))
    }

    companion object {
        private const val KEY_DATA = "data"
    }
}
