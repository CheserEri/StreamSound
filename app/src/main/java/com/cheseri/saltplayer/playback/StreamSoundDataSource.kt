@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cheseri.saltplayer.playback

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import com.cheseri.saltplayer.data.RemoteServerStore
import com.cheseri.saltplayer.data.Song
import com.cheseri.streamsound.model.StreamSoundPaths
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SongMapper {
    private val json = Json { ignoreUnknownKeys = true }

    fun mimeForFormat(format: String): String? = when (format.trim().uppercase()) {
        "MP3" -> "audio/mpeg"
        "FLAC" -> "audio/flac"
        "M4A", "MP4", "ALAC" -> "audio/mp4"
        "AAC" -> "audio/aac"
        "OGG" -> "audio/ogg"
        "OPUS" -> "audio/opus"
        "WAV" -> "audio/wav"
        "AIFF", "AIF" -> "audio/aiff"
        "MKA" -> "audio/x-matroska"
        else -> null
    }

    fun toMediaItem(song: Song): MediaItem {
        val extras = Bundle().apply { putString(KEY_SONG, json.encodeToString(song)) }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.displayTitle)
            .setArtist(song.displayArtist)
            .setAlbumTitle(song.album)
            .setAlbumArtist(song.albumArtist)
            .setExtras(extras)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(metadata)
        mimeForFormat(song.format)?.let { builder.setMimeType(it) }
        return builder.build()
    }

    fun fromMediaItem(item: MediaItem?): Song? {
        if (item == null) return null
        val raw = item.mediaMetadata.extras?.getString(KEY_SONG)
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<Song>(raw) }.getOrNull()?.let { return it }
        }
        val uri = item.localConfiguration?.uri?.toString() ?: ""
        val id = item.mediaId.toLongOrNull() ?: return null
        return Song(
            id = id,
            uri = uri,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            artist = item.mediaMetadata.artist?.toString().orEmpty(),
            album = item.mediaMetadata.albumTitle?.toString().orEmpty()
        )
    }

    private const val KEY_SONG = "streamsound_song"
}

class StreamSoundDataSourceFactory(
    context: Context,
    private val remoteStore: RemoteServerStore
) : DataSource.Factory {
    private val appContext = context.applicationContext

    override fun createDataSource(): DataSource = StreamSoundDataSource(appContext, remoteStore)
}

class StreamSoundDataSource(
    context: Context,
    private val remoteStore: RemoteServerStore
) : DataSource {
    private val appContext = context.applicationContext
    private val listeners = mutableListOf<TransferListener>()
    private var delegate: DefaultHttpDataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
    }

    private fun resolve(spec: DataSpec): DataSpec {
        val uri = spec.uri
        if (uri.scheme != "streamsound") return spec
        val segments = uri.pathSegments
        val serverId = segments.getOrNull(0)?.toLongOrNull()
        val remoteId = segments.getOrNull(2)
        if (serverId == null || remoteId == null) return spec
        val server = remoteStore.findSync(serverId) ?: return spec
        val realUrl = server.baseUrl.trimEnd('/') + StreamSoundPaths.stream(remoteId)
        val headers = mutableMapOf<String, String>()
        if (server.token.isNotBlank()) {
            headers["Authorization"] = "Bearer ${server.token}"
        }
        return spec.withUri(Uri.parse(realUrl)).buildUpon().setHttpRequestHeaders(headers).build()
    }

    override fun open(dataSpec: DataSpec): Long {
        val resolved = resolve(dataSpec)
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .createDataSource()
        listeners.forEach { http.addTransferListener(it) }
        delegate = http
        return http.open(resolved)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        delegate?.read(buffer, offset, length) ?: -1

    override fun getUri(): Uri? = delegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        delegate?.responseHeaders ?: emptyMap()

    override fun close() {
        delegate?.close()
        delegate = null
    }
}
