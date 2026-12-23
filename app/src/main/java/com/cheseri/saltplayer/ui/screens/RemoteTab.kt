@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.remote.RemoteRepository
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.SongRow
import com.cheseri.saltplayer.ui.ThinDivider
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun RemoteTab(
    container: AppContainer,
    navigate: (Dest) -> Unit,
    songMenuFor: Song?,
    onSongMenuChange: (Song?) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val remote by container.remoteRepository.state.collectAsState()
    val playback by container.playerConnection.state.collectAsState()
    var serverMenuExpanded by remember { mutableStateOf(false) }
    val active = remote.activeServer

    if (remote.servers.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Cloud,
                contentDescription = null,
                tint = SaltTheme.colors.subText,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.x_no_servers),
                color = SaltTheme.colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.x_no_servers_hint),
                color = SaltTheme.colors.subText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            com.moriafly.salt.ui.Button(
                onClick = { navigate(Dest.RemoteServers) },
                text = stringResource(R.string.x_add_server)
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .clickable { serverMenuExpanded = true }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = active?.name ?: stringResource(R.string.x_no_server_selected),
                        color = SaltTheme.colors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = active?.baseUrl ?: "",
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(
                    expanded = serverMenuExpanded,
                    onDismissRequest = { serverMenuExpanded = false }
                ) {
                    remote.servers.forEach { server ->
                        val selected = server.id == remote.activeServerId
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (selected) "${server.name} ✓" else server.name,
                                    color = if (selected) SaltTheme.colors.highlight else SaltTheme.colors.text
                                )
                            },
                            onClick = {
                                serverMenuExpanded = false
                                container.remoteRepository.setActiveServer(server.id)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = { navigate(Dest.RemoteServers) }) {
                Icon(
                    imageVector = Icons.Rounded.Cloud,
                    contentDescription = stringResource(R.string.x_remote_manage),
                    tint = SaltTheme.colors.text
                )
            }
            IconButton(onClick = {
                if (active != null) container.remoteRepository.refresh(active.id)
            }) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.x_refresh),
                    tint = SaltTheme.colors.text
                )
            }
        }

        if (remote.loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = SaltTheme.colors.highlight
            )
        }

        remote.error?.let { error ->
            Text(
                text = stringResource(R.string.x_server_connection_failed, error),
                color = SaltTheme.colors.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        val snapshot = remote.snapshot
        val songs = remember(snapshot, remote.activeServerId) {
            RemoteRepository.snapshotToSongs(remote.activeServerId, snapshot)
                .sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
        }

        when {
            snapshot == null && remote.loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SaltTheme.colors.highlight)
                }
            }
            snapshot == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.x_no_server_selected),
                        color = SaltTheme.colors.subText,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    com.moriafly.salt.ui.Button(
                        onClick = { active?.let { container.remoteRepository.refresh(it.id) } },
                        text = stringResource(R.string.x_connect)
                    )
                }
            }
            songs.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.x_remote_library_empty),
                        color = SaltTheme.colors.subText,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    com.moriafly.salt.ui.Button(
                        onClick = { active?.let { container.remoteRepository.rescan(it.id) } },
                        text = stringResource(R.string.x_rescan)
                    )
                }
            }
            else -> {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.moriafly.salt.ui.Button(
                                onClick = {
                                    container.playerConnection.playQueue(songs, 0)
                                    navigate(Dest.NowPlaying)
                                },
                                text = stringResource(R.string.play_all, songs.size)
                            )
                            Spacer(Modifier.width(12.dp))
                            com.moriafly.salt.ui.Button(
                                onClick = {
                                    active?.let { container.remoteRepository.rescan(it.id) }
                                },
                                text = stringResource(R.string.x_rescan),
                                appearance = com.moriafly.salt.ui.ButtonAppearance.Subtle
                            )
                        }
                    }
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        val isCurrent = playback.current?.id == song.id
                        SongRow(
                            song = song,
                            container = container,
                            showCover = true,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playback.isPlaying,
                            onClick = {
                                container.playerConnection.playQueue(songs, index)
                                navigate(Dest.NowPlaying)
                            },
                            onMore = { onSongMenuChange(song) }
                        )
                        if (index != songs.lastIndex) ThinDivider()
                    }
                }
            }
        }
    }
}
