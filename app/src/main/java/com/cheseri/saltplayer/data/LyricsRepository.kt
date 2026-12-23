package com.cheseri.saltplayer.data

import android.content.Context
import com.cheseri.saltplayer.remote.StreamSoundClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.abs

data class LrcLine(
    val timeMs: Long,
    val text: String
)

object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): List<LrcLine> {
        if (raw.isBlank()) return emptyList()
        val offsetMs = offsetTag.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val merged = LinkedHashMap<Long, StringBuilder>()
        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.substring(matches.last().range.last + 1).trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { match ->
                val min = match.groupValues[1].toLongOrNull() ?: return@forEach
                val sec = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fracRaw = match.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10
                    else -> (fracRaw.take(3).toLongOrNull() ?: 0L)
                }
                val time = min * 60_000 + sec * 1_000 + fracMs + offsetMs
                val sb = merged.getOrPut(time) { StringBuilder() }
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(text)
            }
        }
        return merged.entries
            .map { LrcLine(it.key.coerceAtLeast(0L), it.value.toString()) }
            .sortedBy { it.timeMs }
    }

    fun currentLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.size - 1
        var result = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return result
    }
}

class LyricsRepository(
    context: Context,
    private val client: StreamSoundClient,
    private val remoteStore: RemoteServerStore
) {
    private val appContext = context.applicationContext
    private val editsDir = File(appContext.filesDir, "lyrics").apply { mkdirs() }
    private val remoteCacheDir = File(appContext.cacheDir, "remote_lyrics").apply { mkdirs() }

    private fun editFile(song: Song): File = File(editsDir, "${song.id}.lrc")

    private fun remoteCacheFile(song: Song): File =
        File(remoteCacheDir, "${song.serverId}_${song.remoteId.hashCode()}.lrc")

    private fun localSidecar(song: Song): File? {
        if (song.path.isBlank()) return null
        val audio = File(song.path)
        val parent = audio.parentFile ?: return null
        val base = audio.nameWithoutExtension
        val candidates = listOf("$base.lrc", "$base.LRC")
        return candidates.map { File(parent, it) }.firstOrNull { it.isFile && it.length() > 0 }
    }

    suspend fun load(song: Song): String? = withContext(Dispatchers.IO) {
        val edit = editFile(song)
        if (edit.isFile) return@withContext edit.readText()
        if (song.isRemote) {
            val cache = remoteCacheFile(song)
            if (cache.isFile && cache.length() > 0) return@withContext cache.readText()
            val server = remoteStore.findSync(song.serverId) ?: return@withContext null
            val text = client.fetchLyrics(server.baseUrl, server.token, song.remoteId)
            if (!text.isNullOrBlank()) {
                runCatching { cache.writeText(text) }
                text
            } else {
                null
            }
        } else {
            val sidecar = localSidecar(song) ?: return@withContext null
            runCatching { sidecar.readText() }.getOrNull()
        }
    }

    suspend fun save(song: Song, text: String) = withContext(Dispatchers.IO) {
        val file = editFile(song)
        if (text.isBlank()) {
            if (file.exists()) file.delete()
        } else {
            file.writeText(text)
        }
    }

    suspend fun clearRemoteCache() = withContext(Dispatchers.IO) {
        remoteCacheDir.listFiles()?.forEach { it.delete() }
    }
}
