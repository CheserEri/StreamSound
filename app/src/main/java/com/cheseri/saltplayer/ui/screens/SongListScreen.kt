@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun SongListScreen(
    container: AppContainer,
    title: String,
    songs: List<Song>,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val settings by container.settingsStore.settings.collectAsState()
    val playback by container.playerConnection.state.collectAsState()
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }

    SaltListPage(title = title, onBack = onBack) {
        if (songs.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_no_songs_in_view),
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
                        text = stringResource(R.string.play_all, songs.size)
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
            item { Spacer(Modifier.padding(PaddingValues(bottom = 8.dp))) }
        }
    }

    StandardSongMenu(
        song = menuSong,
        container = container,
        onDismiss = { menuSong = null },
        navigate = navigate,
        onAddToPlaylist = { addToPlaylistSong = it }
    )
    addToPlaylistSong?.let { song ->
        AddToPlaylistDialog(song = song, container = container, onDismiss = { addToPlaylistSong = null })
    }
}
