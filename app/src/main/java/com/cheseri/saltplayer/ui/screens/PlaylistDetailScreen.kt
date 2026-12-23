@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.AddToPlaylistDialog
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.SaltListPage
import com.cheseri.saltplayer.ui.SongRow
import com.cheseri.saltplayer.ui.StandardSongMenu
import com.cheseri.saltplayer.ui.ThinDivider
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.dialog.InputDialog
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.dialog.YesNoDialog

@Composable
fun PlaylistDetailScreen(
    container: AppContainer,
    playlistId: Long,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val playlistState by container.playlistRepository.state.collectAsState()
    val settings by container.settingsStore.settings.collectAsState()
    val playback by container.playerConnection.state.collectAsState()
    val playlist = playlistState.playlists.firstOrNull { it.id == playlistId }

    var menuSong by remember { mutableStateOf<Song?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(playlist?.name ?: "") }
    var showDelete by remember { mutableStateOf(false) }

    val songCount = playlist?.songs?.size ?: 0
    SaltListPage(
        title = playlist?.name ?: stringResource(R.string.playlist),
        onBack = onBack,
        toolButtons = if (playlist != null) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        renameText = playlist.name
                        showRename = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.x_rename),
                            tint = SaltTheme.colors.text
                        )
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.x_delete),
                            tint = SaltTheme.colors.text
                        )
                    }
                }
            }
        } else {
            null
        }
    ) {
        val songs = playlist?.songs.orEmpty()
        if (playlist == null) {
            item {
                Text(
                    text = stringResource(R.string.x_playlist_empty),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else if (songs.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_playlist_empty),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            container.playerConnection.playQueue(songs, 0)
                            navigate(Dest.NowPlaying)
                        },
                        text = stringResource(R.string.play_all, songCount)
                    )
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = {
                            container.playerConnection.playQueue(songs.shuffled(), 0)
                            navigate(Dest.NowPlaying)
                        },
                        text = stringResource(R.string.random_play),
                        appearance = ButtonAppearance.Subtle
                    )
                }
            }
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                val isCurrent = playback.current?.id == song.id
                SongRow(
                    song = song,
                    container = container,
                    showFileName = settings.showFileName,
                    showCover = true,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playback.isPlaying,
                    onClick = {
                        container.playerConnection.playQueue(songs, index)
                        navigate(Dest.NowPlaying)
                    },
                    onMore = { menuSong = song }
                )
                if (index != songs.lastIndex) ThinDivider()
            }
        }
    }

    val removeLabel = stringResource(R.string.remove)
    StandardSongMenu(
        song = menuSong,
        container = container,
        onDismiss = { menuSong = null },
        navigate = navigate,
        onAddToPlaylist = { addToPlaylistSong = it },
        extraActions = listOf(
            removeLabel to {
                menuSong?.let { song ->
                    container.playlistRepository.removeFromPlaylist(playlistId, song.id)
                }
            }
        )
    )
    addToPlaylistSong?.let { song ->
        AddToPlaylistDialog(song = song, container = container, onDismiss = { addToPlaylistSong = null })
    }

    if (showRename && playlist != null) {
        InputDialog(
            onDismissRequest = { showRename = false },
            onConfirm = {
                container.playlistRepository.renamePlaylist(playlist.id, renameText)
                showRename = false
            },
            onChange = { renameText = it },
            title = stringResource(R.string.x_rename),
            text = renameText,
            hint = stringResource(R.string.x_playlist_name)
        )
    }
    if (showDelete && playlist != null) {
        YesNoDialog(
            onDismissRequest = { showDelete = false },
            onConfirm = {
                showDelete = false
                container.playlistRepository.deletePlaylist(playlist.id)
                onBack()
            },
            title = stringResource(R.string.x_delete),
            content = stringResource(R.string.x_delete_playlist_confirm, playlist.name)
        )
    }
}
