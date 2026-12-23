@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "--:--"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "--"
    val kb = 1024.0
    val mb = kb * 1024
    val gb = mb * 1024
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

@Composable
fun CoverImage(
    song: Song?,
    container: AppContainer,
    modifier: Modifier = Modifier,
    corner: Dp = 8.dp,
    iconSize: Dp = 22.dp
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, song?.id, song?.uri) {
        value = if (song != null) container.coverLoader.load(song) else null
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(SaltTheme.colors.stroke.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = song?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = SaltTheme.colors.subText,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    container: AppContainer,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    showFileName: Boolean = false,
    showCover: Boolean = false,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    trailingText: String? = null
) {
    val title = if (showFileName && !song.isRemote && song.path.isNotBlank()) {
        song.path.substringAfterLast('/').substringAfterLast('\\')
    } else {
        song.displayTitle
    }
    val unknownArtist = stringResource(R.string.unknown_artist)
    val unknownAlbum = stringResource(R.string.x_unknown_album)
    val remoteSource = stringResource(R.string.x_remote_source)
    val subtitleParts = buildList {
        add(song.displayArtist.ifBlank { unknownArtist })
        add(song.album.ifBlank { unknownAlbum })
        if (song.isRemote) add(remoteSource)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showCover) {
            CoverImage(
                song = song,
                container = container,
                modifier = Modifier.size(46.dp),
                corner = 8.dp,
                iconSize = 20.dp
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isPlaying) "▶ $title" else title,
                color = if (isCurrent) SaltTheme.colors.highlight else SaltTheme.colors.text,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.size(2.dp))
            Text(
                text = subtitleParts.joinToString(" · "),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (trailingText != null) {
            Text(text = trailingText, color = SaltTheme.colors.subText, fontSize = 12.sp)
        } else {
            Text(
                text = formatDuration(song.durationMs),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp
            )
        }
        IconButton(onClick = onMore) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more),
                tint = SaltTheme.colors.subText
            )
        }
    }
}

@Composable
fun ThinDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .heightIn(min = 0.dp)
            .height(0.5.dp)
            .background(SaltTheme.colors.stroke.copy(alpha = 0.5f))
    )
}

@Composable
fun SongContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: List<Pair<String, () -> Unit>>
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        actions.forEach { (label, action) ->
            DropdownMenuItem(
                text = { Text(text = label) },
                onClick = {
                    onDismiss()
                    action()
                }
            )
        }
    }
}

@Composable
fun StandardSongMenu(
    song: Song?,
    container: AppContainer,
    onDismiss: () -> Unit,
    navigate: (Dest) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    extraActions: List<Pair<String, () -> Unit>> = emptyList()
) {
    if (song == null) return
    val context = LocalContext.current
    val favorite = container.playlistRepository.isFavorite(song)
    val playNextLabel = stringResource(R.string.x_play_next)
    val addQueueLabel = stringResource(R.string.x_add_to_queue)
    val addPlaylistLabel = stringResource(R.string.add_to_playlist)
    val favoriteLabel = stringResource(if (favorite) R.string.x_remove_favorite else R.string.x_add_favorite)
    val songInfoLabel = stringResource(R.string.song_info)
    val lyricsLabel = stringResource(R.string.lyrics_edit)
    val hideLabel = stringResource(R.string.x_hide_song)
    SongContextMenu(
        expanded = true,
        onDismiss = onDismiss,
        actions = buildList {
            addAll(extraActions)
            add(playNextLabel to {
                container.playerConnection.playNext(song)
                Toast.makeText(context, context.getString(R.string.x_play_next), Toast.LENGTH_SHORT).show()
            })
            add(addQueueLabel to {
                container.playerConnection.addToQueue(song)
                Toast.makeText(context, context.getString(R.string.x_add_to_queue), Toast.LENGTH_SHORT).show()
            })
            add(addPlaylistLabel to { onAddToPlaylist(song) })
            add(favoriteLabel to {
                val added = container.playlistRepository.toggleFavorite(song)
                val msg = context.getString(if (added) R.string.x_favorite_added else R.string.x_favorite_removed)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            })
            add(songInfoLabel to { navigate(Dest.SongInfo(song)) })
            add(lyricsLabel to { navigate(Dest.LyricsEdit(song)) })
            if (!song.isRemote) {
                add(hideLabel to {
                    container.settingsStore.hideSong(song.id)
                    Toast.makeText(context, context.getString(R.string.x_hidden), Toast.LENGTH_SHORT).show()
                })
            }
        }
    )
}

@Composable
fun NewPlaylistDialog(
    container: AppContainer,
    onDismiss: () -> Unit,
    onCreated: (Long) -> Unit = {}
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val emptyName = stringResource(R.string.x_empty_name)
    val exists = stringResource(R.string.x_playlist_exists)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.new_playlist), fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text(text = stringResource(R.string.x_playlist_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(text = error ?: "", color = SaltTheme.colors.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) {
                    error = emptyName
                } else {
                    val id = container.playlistRepository.createPlaylist(trimmed)
                    if (id == null) {
                        error = exists
                    } else {
                        onCreated(id)
                        onDismiss()
                    }
                }
            }) {
                Text(text = stringResource(R.string.x_create), color = SaltTheme.colors.highlight)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel), color = SaltTheme.colors.subText)
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    container: AppContainer,
    onDismiss: () -> Unit
) {
    val playlistState by container.playlistRepository.state.collectAsState()
    val context = LocalContext.current
    var showNewPlaylist by remember { mutableStateOf(false) }
    val addedMessage = stringResource(R.string.x_added_to_playlist)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.add_to_playlist), fontWeight = FontWeight.SemiBold) },
        text = {
            if (playlistState.playlists.isEmpty()) {
                Text(text = stringResource(R.string.x_no_playlists), color = SaltTheme.colors.subText)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(playlistState.playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    container.playlistRepository.addToPlaylist(playlist.id, song)
                                    Toast.makeText(context, addedMessage, Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = playlist.name, fontSize = 15.sp)
                                Text(
                                    text = stringResource(R.string.x_queue_count, playlist.songs.size),
                                    color = SaltTheme.colors.subText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel), color = SaltTheme.colors.subText)
            }
        },
        dismissButton = {
            TextButton(onClick = { showNewPlaylist = true }) {
                Text(text = stringResource(R.string.new_playlist), color = SaltTheme.colors.highlight)
            }
        }
    )

    if (showNewPlaylist) {
        NewPlaylistDialog(
            container = container,
            onDismiss = { showNewPlaylist = false },
            onCreated = { id ->
                container.playlistRepository.addToPlaylist(id, song)
                Toast.makeText(context, addedMessage, Toast.LENGTH_SHORT).show()
                showNewPlaylist = false
                onDismiss()
            }
        )
    }
}
