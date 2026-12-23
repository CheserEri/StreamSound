package com.cheseri.saltplayer.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class LibraryState(
    val songs: List<Song> = emptyList(),
    val hiddenSongs: List<Song> = emptyList(),
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val error: String? = null
)

class LibraryRepository(
    context: Context,
    private val settingsStore: SettingsStore
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var allSongs: List<Song> = emptyList()
    private var lastFilterSettings: AppSettings? = null

    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    init {
        scope.launch {
            settingsStore.settings.collect { settings ->
                val previous = lastFilterSettings
                lastFilterSettings = settings
                if (previous != null && (previous.minDurationSec != settings.minDurationSec || previous.customFolders != settings.customFolders)) {
                    refresh()
                } else {
                    applyFilter()
                }
            }
        }
    }

    suspend fun refresh() {
        _state.update { it.copy(scanning = true, error = null) }
        val result = runCatching { withContext(Dispatchers.IO) { scanAll() } }
        result.onSuccess { songs ->
            allSongs = songs
            applyFilter(scanned = true, scanning = false)
        }.onFailure { e ->
            _state.update { it.copy(scanning = false, error = e.message ?: "Scan failed") }
        }
    }

    private fun applyFilter(scanned: Boolean? = null, scanning: Boolean? = null) {
        val settings = settingsStore.current
        val minMs = settings.minDurationSec * 1000L
        val hiddenFolders = settings.hiddenFolders.map { normalizePath(it) }.filter { it.isNotEmpty() }
        val visible = mutableListOf<Song>()
        val hidden = mutableListOf<Song>()
        for (song in allSongs) {
            val folder = normalizePath(song.folderPath)
            val isHidden = song.id in settings.hiddenSongIds || hiddenFolders.any { h ->
                folder == h || folder.startsWith("$h/") || (song.path.isNotBlank() && normalizePath(song.path).startsWith("$h/"))
            }
            if (isHidden) {
                hidden.add(song)
                continue
            }
            if (minMs > 0 && song.durationMs > 0 && song.durationMs < minMs) continue
            visible.add(song)
        }
        _state.update { state ->
            state.copy(
                songs = visible,
                hiddenSongs = hidden,
                scanning = scanning ?: state.scanning,
                scanned = scanned ?: state.scanned
            )
        }
    }

    private fun scanAll(): List<Song> {
        val result = LinkedHashMap<String, Song>()
        scanMediaStore().forEach { song ->
            result[normalizePath(song.path).ifEmpty { "ms:${song.id}" }] = song
        }
        scanCustomFolders().forEach { song ->
            val key = normalizePath(song.path)
            if (key.isNotEmpty() && !result.containsKey(key)) {
                result[key] = song
            }
        }
        return result.values.sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
    }

    private fun scanMediaStore(): List<Song> {
        val songs = mutableListOf<Song>()
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.Media.ALBUM_ARTIST)
        }
        val cursor = try {
            appContext.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                null
            )
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        } ?: return songs

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistIdx = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumIdx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val durationIdx = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeIdx = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val trackIdx = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearIdx = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val mimeIdx = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val albumArtistIdx = c.getColumnIndex("album_artist")

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val path = if (dataIdx >= 0) c.getString(dataIdx) ?: "" else ""
                val rawTitle = if (titleIdx >= 0) c.getString(titleIdx) else null
                val rawArtist = if (artistIdx >= 0) c.getString(artistIdx) else null
                val rawAlbum = if (albumIdx >= 0) c.getString(albumIdx) else null
                val rawAlbumArtist = if (albumArtistIdx >= 0) c.getString(albumArtistIdx) else null
                val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                val title = rawTitle?.takeUnless { it.equals("<unknown>", true) || it.isBlank() }
                    ?: path.substringAfterLast('/').substringBeforeLast('.')
                val artist = cleanTag(rawArtist)
                val album = cleanTag(rawAlbum)
                val albumArtist = cleanTag(rawAlbumArtist).ifBlank { artist }
                val duration = if (durationIdx >= 0) c.getLong(durationIdx) else 0L
                val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                val trackRaw = if (trackIdx >= 0) c.getInt(trackIdx) else 0
                val trackNumber = if (trackRaw > 1000) trackRaw / 1000 else trackRaw
                val year = if (yearIdx >= 0) c.getInt(yearIdx) else 0
                val format = path.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.uppercase()
                    ?: mime?.substringAfterLast('/')?.uppercase()
                    ?: ""
                songs.add(
                    Song(
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        albumArtist = albumArtist,
                        durationMs = duration,
                        sizeBytes = size,
                        path = path,
                        format = format,
                        trackNumber = trackNumber,
                        year = year
                    )
                )
            }
        }
        return songs
    }

    private fun scanCustomFolders(): List<Song> {
        val songs = mutableListOf<Song>()
        val folders = settingsStore.current.customFolders
        for (folderPath in folders) {
            val dir = File(folderPath)
            if (!dir.isDirectory) continue
            dir.walkTopDown().maxDepth(6).forEach { file ->
                if (file.isFile && file.extension.lowercase() in AUDIO_EXTENSIONS) {
                    val song = customFileToSong(file)
                    if (song != null) songs.add(song)
                }
            }
        }
        return songs
    }

    private fun customFileToSong(file: File): Song? {
        val path = file.absolutePath
        var title = file.nameWithoutExtension
        var artist = ""
        var album = ""
        var albumArtist = ""
        var duration = 0L
        var track = 0
        var year = 0
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(path)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { artist = cleanTag(it) }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { album = cleanTag(it) }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.let { albumArtist = cleanTag(it) }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.toIntOrNull()?.let { track = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.toIntOrNull()?.let { year = it }
            } finally {
                runCatching { retriever.release() }
            }
        }
        val hash = path.lowercase().hashCode().toLong() and 0x7fffffffL
        val id = -(1_000_000L + (hash % 900_000_000L))
        return Song(
            id = id,
            uri = Uri.fromFile(file).toString(),
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist.ifBlank { artist },
            durationMs = duration,
            sizeBytes = file.length(),
            path = path,
            format = file.extension.uppercase(),
            trackNumber = track,
            year = year
        )
    }

    private fun cleanTag(value: String?): String {
        if (value.isNullOrBlank()) return ""
        if (value.equals("<unknown>", true)) return ""
        return value.trim()
    }

    private fun normalizePath(path: String): String =
        path.replace('\\', '/').trimEnd('/')

    companion object {
        val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "mp4", "wma", "ape", "aiff", "aif", "alac", "mka"
        )
    }
}
