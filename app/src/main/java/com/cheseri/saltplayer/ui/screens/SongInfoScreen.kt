@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.AddToPlaylistDialog
import com.cheseri.saltplayer.ui.CoverImage
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.cheseri.saltplayer.ui.ThinDivider
import com.cheseri.saltplayer.ui.formatDuration
import com.cheseri.saltplayer.ui.formatSize
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.screen.ScreenCard
import com.moriafly.salt.ui.Text

@Composable
fun SongInfoScreen(
    container: AppContainer,
    song: Song,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val playlistState by container.playlistRepository.state.collectAsState()
    val remoteState by container.remoteRepository.state.collectAsState()
    var showAddToPlaylist by remember { mutableStateOf(false) }
    val unknown = stringResource(R.string.x_unknown_value)
    val favorite = playlistState.favorites.any { it.id == song.id }
    val sourceText = if (song.isRemote) {
        val serverName = container.remoteRepository.serverName(song.serverId)
            .ifBlank { stringResource(R.string.x_unknown_server) }
        "${stringResource(R.string.x_remote_source)} · $serverName"
    } else {
        stringResource(R.string.x_local_source)
    }

    SaltSettingsPage(title = stringResource(R.string.song_info), onBack = onBack) {
        ScreenCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverImage(
                        song = song,
                        container = container,
                        modifier = Modifier.size(96.dp),
                        corner = 12.dp,
                        iconSize = 32.dp
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.displayTitle,
                            color = SaltTheme.colors.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = song.displayArtist.ifBlank { stringResource(R.string.unknown_artist) },
                            color = SaltTheme.colors.subText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song.album.ifBlank { stringResource(R.string.x_unknown_album) },
                            color = SaltTheme.colors.subText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row {
                    Button(
                        onClick = { showAddToPlaylist = true },
                        text = stringResource(R.string.add_to_playlist),
                        appearance = ButtonAppearance.Subtle
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { container.playlistRepository.toggleFavorite(song) },
                        text = stringResource(if (favorite) R.string.x_remove_favorite else R.string.x_add_favorite),
                        appearance = ButtonAppearance.Subtle
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(
                        onClick = { navigate(Dest.LyricsEdit(song)) },
                        text = stringResource(R.string.lyrics_edit),
                        appearance = ButtonAppearance.Subtle
                    )
                    if (!song.isRemote) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { navigate(Dest.EditTags(song)) },
                            text = stringResource(R.string.x_edit_tag),
                            appearance = ButtonAppearance.Subtle
                        )
                    }
                }
            }
        }

        ScreenCard(header = stringResource(R.string.song_info)) {
            InfoRow(stringResource(R.string.title), song.displayTitle)
            ThinDivider()
            InfoRow(stringResource(R.string.artist), song.artist.ifBlank { unknown })
            ThinDivider()
            InfoRow(stringResource(R.string.album), song.album.ifBlank { unknown })
            ThinDivider()
            InfoRow(stringResource(R.string.album_artist), song.albumArtist.ifBlank { unknown })
            ThinDivider()
            InfoRow(stringResource(R.string.source), sourceText)
            ThinDivider()
            InfoRow(stringResource(R.string.path), song.path.ifBlank { song.uri.ifBlank { unknown } })
            ThinDivider()
            InfoRow(stringResource(R.string.format), song.format.ifBlank { unknown })
            ThinDivider()
            InfoRow(stringResource(R.string.size), if (song.sizeBytes > 0) formatSize(song.sizeBytes) else unknown)
            ThinDivider()
            InfoRow(stringResource(R.string.duration), formatDuration(song.durationMs))
            ThinDivider()
            InfoRow(
                stringResource(R.string.bitrate),
                if (song.bitrate > 0) stringResource(R.string.x_bitrate_value, song.bitrate) else unknown
            )
            ThinDivider()
            InfoRow(
                stringResource(R.string.sample_rate),
                if (song.sampleRate > 0) stringResource(R.string.x_sample_rate_value, song.sampleRate) else unknown
            )
            ThinDivider()
            InfoRow(
                stringResource(R.string.channel_count),
                if (song.channels > 0) song.channels.toString() else unknown
            )
            ThinDivider()
            InfoRow(
                stringResource(R.string.x_track_number),
                if (song.trackNumber > 0) song.trackNumber.toString() else unknown
            )
            ThinDivider()
            InfoRow(stringResource(R.string.year), if (song.year > 0) song.year.toString() else unknown)
        }

        if (song.isRemote) {
            ScreenCard {
                Text(
                    text = stringResource(R.string.x_remote_track),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(song = song, container = container, onDismiss = { showAddToPlaylist = false })
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        Text(
            text = label,
            color = SaltTheme.colors.subText,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = SaltTheme.colors.text,
            fontSize = 15.sp
        )
    }
}
