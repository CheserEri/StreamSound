@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.screens.AboutScreen
import com.cheseri.saltplayer.ui.screens.CustomFoldersScreen
import com.cheseri.saltplayer.ui.screens.EditTagsScreen
import com.cheseri.saltplayer.ui.screens.EqualizerScreen
import com.cheseri.saltplayer.ui.screens.HiddenSongsScreen
import com.cheseri.saltplayer.ui.screens.HomeScreen
import com.cheseri.saltplayer.ui.screens.LyricsEditScreen
import com.cheseri.saltplayer.ui.screens.NowPlayingScreen
import com.cheseri.saltplayer.ui.screens.PlaylistDetailScreen
import com.cheseri.saltplayer.ui.screens.RemoteServersScreen
import com.cheseri.saltplayer.ui.screens.SearchScreen
import com.cheseri.saltplayer.ui.screens.SettingsScreen
import com.cheseri.saltplayer.ui.screens.SongInfoScreen
import com.cheseri.saltplayer.ui.screens.SongListScreen
import com.cheseri.saltplayer.ui.theme.isDarkTheme
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

sealed interface Dest {
    data object Home : Dest
    data object Search : Dest
    data object Settings : Dest
    data object NowPlaying : Dest
    data object Equalizer : Dest
    data object About : Dest
    data object HiddenSongs : Dest
    data object CustomFolders : Dest
    data object RemoteServers : Dest
    data class SongList(val title: String, val songs: List<Song>) : Dest
    data class PlaylistDetail(val playlistId: Long) : Dest
    data class LyricsEdit(val song: Song) : Dest
    data class SongInfo(val song: Song) : Dest
    data class EditTags(val song: Song) : Dest
}

fun hasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

fun audioPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Composable
fun SaltPlayerRoot(container: AppContainer) {
    val backStack = remember { mutableStateListOf<Dest>(Dest.Home) }
    val navigate: (Dest) -> Unit = { dest -> backStack.add(dest) }
    val goBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    BackHandler(enabled = backStack.size > 1) { goBack() }

    val playback by container.playerConnection.state.collectAsState()
    val settings by container.settingsStore.settings.collectAsState()
    val libraryState by container.libraryRepository.state.collectAsState()
    val dark = isDarkTheme(settings)
    val view = LocalView.current
    LaunchedEffect(dark) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    LaunchedEffect(Unit) {
        container.remoteRepository.refreshActive()
        if (hasAudioPermission(container.appContext) && !libraryState.scanned && !libraryState.scanning) {
            container.libraryRepository.refresh()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaltTheme.colors.background)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (val dest = backStack.last()) {
                Dest.Home -> HomeScreen(container, navigate)
                Dest.Search -> SearchScreen(container, goBack, navigate)
                Dest.Settings -> SettingsScreen(container, goBack, navigate)
                Dest.NowPlaying -> NowPlayingScreen(container, goBack, navigate)
                Dest.Equalizer -> EqualizerScreen(container, goBack)
                Dest.About -> AboutScreen(container, goBack)
                Dest.HiddenSongs -> HiddenSongsScreen(container, goBack)
                Dest.CustomFolders -> CustomFoldersScreen(container, goBack)
                Dest.RemoteServers -> RemoteServersScreen(container, goBack)
                is Dest.SongList -> SongListScreen(container, dest.title, dest.songs, goBack, navigate)
                is Dest.PlaylistDetail -> PlaylistDetailScreen(container, dest.playlistId, goBack, navigate)
                is Dest.LyricsEdit -> LyricsEditScreen(container, dest.song, goBack)
                is Dest.SongInfo -> SongInfoScreen(container, dest.song, goBack, navigate)
                is Dest.EditTags -> EditTagsScreen(container, dest.song, goBack)
            }
        }
        val currentSong = playback.current
        if (backStack.last() !is Dest.NowPlaying && currentSong != null) {
            MiniPlayer(container, currentSong, onClick = { navigate(Dest.NowPlaying) })
        }
    }
}

@Composable
private fun MiniPlayer(
    container: AppContainer,
    song: Song,
    onClick: () -> Unit
) {
    val playback by container.playerConnection.state.collectAsState()
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(SaltTheme.shapes.medium)
            .background(SaltTheme.colors.subBackground)
            .border(1.dp, SaltTheme.colors.stroke, SaltTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverImage(
                song = song,
                container = container,
                modifier = Modifier.size(44.dp),
                corner = 8.dp,
                iconSize = 20.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.displayTitle,
                    color = SaltTheme.colors.text,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.displayArtist.ifBlank { stringResource(R.string.unknown_artist) },
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { container.playerConnection.togglePlayPause() }) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (playback.isPlaying) R.string.pause_music else R.string.play_music
                    ),
                    tint = SaltTheme.colors.highlight
                )
            }
            IconButton(onClick = { container.playerConnection.next() }) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.next),
                    tint = SaltTheme.colors.text
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(SaltTheme.colors.stroke)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .background(SaltTheme.colors.highlight)
            )
        }
    }
}
