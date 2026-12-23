package com.cheseri.saltplayer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.cheseri.saltplayer.remote.StreamSoundClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class CoverLoader(
    context: Context,
    private val settingsStore: SettingsStore,
    private val client: StreamSoundClient,
    private val remoteStore: RemoteServerStore
) {
    private val appContext = context.applicationContext
    private val remoteCacheDir = File(appContext.cacheDir, "remote_covers").apply { mkdirs() }
    private val memory = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun cacheKey(song: Song): String =
        if (song.isRemote) "r:${song.serverId}:${song.remoteId}" else "l:${song.id}:${song.path}"

    suspend fun load(song: Song): Bitmap? = withContext(Dispatchers.IO) {
        val key = cacheKey(song)
        memory.get(key)?.let { return@withContext it }
        val bitmap = if (song.isRemote) loadRemote(song) else loadLocal(song)
        if (bitmap != null) {
            memory.put(key, bitmap)
        }
        bitmap
    }

    private suspend fun loadRemote(song: Song): Bitmap? {
        val file = File(remoteCacheDir, "${song.serverId}_${song.remoteId.hashCode()}.img")
        val bytes = if (file.isFile && file.length() > 0) {
            runCatching { file.readBytes() }.getOrNull()
        } else {
            val server = remoteStore.findSync(song.serverId) ?: return null
            val fetched = client.fetchCover(server.baseUrl, server.token, song.remoteId) ?: return null
            runCatching { file.writeBytes(fetched) }
            fetched
        } ?: return null
        return decode(bytes)
    }

    private fun loadLocal(song: Song): Bitmap? {
        val settings = settingsStore.current
        // 1. Embedded artwork, unless the user asked to ignore MediaStore data.
        if (song.path.isNotBlank()) {
            val file = File(song.path)
            val sidecar = sidecarCover(file)
            if (sidecar != null) {
                decodeFile(sidecar)?.let { return it }
            }
        }
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                if (song.path.isNotBlank() && File(song.path).isFile) {
                    retriever.setDataSource(song.path)
                } else {
                    retriever.setDataSource(appContext, Uri.parse(song.uri))
                }
                val bytes = retriever.embeddedPicture
                if (bytes != null && bytes.isNotEmpty()) {
                    return decode(bytes)
                }
            } finally {
                runCatching { retriever.release() }
            }
        }
        if (!settings.ignoreMediaStoreCover && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val uri = Uri.parse(song.uri)
                val bitmap = appContext.contentResolver.loadThumbnail(uri, Size(512, 512), null)
                if (bitmap != null) return bitmap
            }
        }
        return null
    }

    private fun sidecarCover(audioFile: File): File? {
        val dir = audioFile.parentFile ?: return null
        val names = listOf("cover", "folder", "front", "albumart", "album")
        val exts = listOf("jpg", "jpeg", "png", "webp")
        for (name in names) {
            for (ext in exts) {
                val candidate = File(dir, "$name.$ext")
                if (candidate.isFile && candidate.length() > 0) return candidate
            }
        }
        return null
    }

    private fun decodeFile(file: File): Bitmap? =
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()

    private fun decode(bytes: ByteArray): Bitmap? =
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()

    fun clearMemory() {
        memory.evictAll()
    }

    suspend fun clearDisk() = withContext(Dispatchers.IO) {
        remoteCacheDir.listFiles()?.forEach { it.delete() }
    }
}
