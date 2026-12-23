package com.cheseri.saltplayer.playback

import android.content.Context
import com.cheseri.saltplayer.data.Song
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersistedQueue(
    val songs: List<Song> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0L
)

object PlaybackQueueStore {
    private const val PREFS = "playback_queue"
    private const val KEY_QUEUE = "queue"
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context): PersistedQueue {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_QUEUE, null) ?: return PersistedQueue()
        return runCatching { json.decodeFromString<PersistedQueue>(raw) }.getOrDefault(PersistedQueue())
    }

    fun save(context: Context, queue: PersistedQueue) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_QUEUE, json.encodeToString(queue)).apply()
    }
}
