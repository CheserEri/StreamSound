@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.AddToPlaylistDialog
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.SaltListPage
import com.cheseri.saltplayer.ui.SongRow
import com.cheseri.saltplayer.ui.StandardSongMenu
import com.cheseri.saltplayer.ui.ThinDivider
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun SearchScreen(
    container: AppContainer,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val libraryState by container.libraryRepository.state.collectAsState()
    val settings by container.settingsStore.settings.collectAsState()
    val playback by container.playerConnection.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }

    val results = remember(query, libraryState.songs) {
        val q = query.trim()
        if (q.isEmpty()) emptyList() else libraryState.songs.filter { song ->
            song.title.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true) ||
                song.album.contains(q, ignoreCase = true) ||
                song.albumArtist.contains(q, ignoreCase = true) ||
                song.path.contains(q, ignoreCase = true)
        }
    }

    SaltListPage(title = stringResource(R.string.search), onBack = onBack) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(text = stringResource(R.string.search), color = SaltTheme.colors.subText) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = SaltTheme.colors.subText
                        )
                    }
                )
                if (query.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.x_queue_count, results.size),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        if (query.isBlank()) {
            item {
                Text(
                    text = stringResource(R.string.x_empty_library_hint),
                    color = SaltTheme.colors.subText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                )
            }
        } else if (results.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_no_songs_in_view),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                )
            }
        } else {
            itemsIndexed(results, key = { _, song -> song.id }) { index, song ->
                val isCurrent = playback.current?.id == song.id
                SongRow(
                    song = song,
                    container = container,
                    showFileName = settings.showFileName,
                    showCover = true,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playback.isPlaying,
                    onClick = {
                        container.playerConnection.playQueue(results, index)
                        navigate(Dest.NowPlaying)
                    },
                    onMore = { menuSong = song }
                )
                if (index != results.lastIndex) ThinDivider()
            }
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
