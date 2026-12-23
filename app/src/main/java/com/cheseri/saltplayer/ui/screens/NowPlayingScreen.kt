@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.LrcParser
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.AddToPlaylistDialog
import com.cheseri.saltplayer.ui.CoverImage
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.ThinDivider
import com.cheseri.saltplayer.ui.formatClock
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.ItemSlider
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun NowPlayingScreen(
    container: AppContainer,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val playback by container.playerConnection.state.collectAsState()
    val settings by container.settingsStore.settings.collectAsState()
    val playlistState by container.playlistRepository.state.collectAsState()
    val song = playback.current

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var showLyrics by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var dragMs by remember(song?.id) { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SaltTheme.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.back),
                    tint = SaltTheme.colors.text
                )
            }
            Text(
                text = stringResource(R.string.x_now_playing),
                color = SaltTheme.colors.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Box {
                IconButton(onClick = { showMenu = true }, enabled = song != null) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more),
                        tint = SaltTheme.colors.text
                    )
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (song != null) {
                        val favorite = playlistState.favorites.any { it.id == song.id }
                        DropdownMenuItem(
                            text = {
                                Text(text = stringResource(if (favorite) R.string.x_remove_favorite else R.string.x_add_favorite))
                            },
                            onClick = {
                                showMenu = false
                                container.playlistRepository.toggleFavorite(song)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.add_to_playlist)) },
                            onClick = {
                                showMenu = false
                                showAddToPlaylist = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.song_info)) },
                            onClick = {
                                showMenu = false
                                navigate(Dest.SongInfo(song))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.lyrics_edit)) },
                            onClick = {
                                showMenu = false
                                navigate(Dest.LyricsEdit(song))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.equalizer)) },
                            onClick = {
                                showMenu = false
                                navigate(Dest.Equalizer)
                            }
                        )
                    }
                }
            }
        }

        if (song == null) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.play_queue_is_empty),
                    color = SaltTheme.colors.subText,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (showLyrics) {
                LyricsPane(
                    container = container,
                    song = song,
                    positionMs = playback.positionMs,
                    settings = settings,
                    onEdit = { navigate(Dest.LyricsEdit(song)) }
                )
            } else {
                CoverImage(
                    song = song,
                    container = container,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .aspectRatio(1f),
                    corner = 18.dp,
                    iconSize = 72.dp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.displayTitle,
                    color = SaltTheme.colors.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val artist = song.displayArtist.ifBlank { stringResource(R.string.unknown_artist) }
                val album = song.album.ifBlank { stringResource(R.string.x_unknown_album) }
                Text(
                    text = "$artist · $album",
                    color = SaltTheme.colors.subText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val favorite = playlistState.favorites.any { it.id == song.id }
            IconButton(onClick = { container.playlistRepository.toggleFavorite(song) }) {
                Icon(
                    imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(if (favorite) R.string.x_remove_favorite else R.string.x_add_favorite),
                    tint = if (favorite) SaltTheme.colors.highlight else SaltTheme.colors.subText
                )
            }
        }

        val durationMs = playback.durationMs
        val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
        val sliderValue = ((dragMs ?: playback.positionMs).coerceIn(0L, durationMs.coerceAtLeast(1L))).toFloat()
        Slider(
            value = sliderValue,
            onValueChange = { if (durationMs > 0) dragMs = it.toLong() },
            onValueChangeFinished = {
                dragMs?.let { container.playerConnection.seekTo(it) }
                dragMs = null
            },
            valueRange = 0f..sliderMax,
            enabled = durationMs > 0,
            colors = SliderDefaults.colors(
                thumbColor = SaltTheme.colors.highlight,
                activeTrackColor = SaltTheme.colors.highlight,
                inactiveTrackColor = SaltTheme.colors.stroke
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatClock(dragMs ?: playback.positionMs),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatClock(durationMs),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { container.playerConnection.setShuffle(!playback.shuffle) }) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.x_shuffle),
                    tint = if (playback.shuffle) SaltTheme.colors.highlight else SaltTheme.colors.subText
                )
            }
            IconButton(onClick = { container.playerConnection.previous() }) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.previous),
                    tint = SaltTheme.colors.text,
                    modifier = Modifier.size(34.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(SaltTheme.colors.highlight)
                    .clickable { container.playerConnection.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (playback.isPlaying) R.string.pause_music else R.string.play_music),
                    tint = SaltTheme.colors.onHighlight,
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(onClick = { container.playerConnection.next() }) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.next),
                    tint = SaltTheme.colors.text,
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(onClick = { container.playerConnection.cycleRepeatMode() }) {
                Icon(
                    imageVector = if (playback.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = when (playback.repeatMode) {
                        1 -> stringResource(R.string.x_repeat_all)
                        2 -> stringResource(R.string.x_repeat_one)
                        else -> stringResource(R.string.x_repeat_off)
                    },
                    tint = if (playback.repeatMode != 0) SaltTheme.colors.highlight else SaltTheme.colors.subText
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChipButton(
                text = stringResource(if (showLyrics) R.string.x_cover else R.string.lyrics),
                onClick = { showLyrics = !showLyrics },
                modifier = Modifier.weight(1f)
            )
            ChipButton(
                text = stringResource(R.string.x_speed_value, playback.speed),
                onClick = { showSpeed = true },
                modifier = Modifier.weight(1f)
            )
            ChipButton(
                text = stringResource(R.string.sleep_timer),
                active = (playback.sleepTimerRemainingMs ?: 0L) > 0 || playback.sleepTimerEndOfTrack,
                onClick = { showSleep = true },
                modifier = Modifier.weight(1f)
            )
            ChipButton(
                text = stringResource(R.string.x_queue_count, playback.queue.size),
                onClick = { showQueue = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showSpeed) {
        AlertDialog(
            onDismissRequest = { showSpeed = false },
            title = { Text(text = stringResource(R.string.x_playback_speed), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ItemSlider(
                        value = playback.speed,
                        onValueChange = { container.playerConnection.setSpeed(it) },
                        text = stringResource(R.string.x_playback_speed),
                        sub = stringResource(R.string.x_speed_value, playback.speed),
                        valueRange = 0.5f..2.0f
                    )
                    ItemSlider(
                        value = playback.pitch,
                        onValueChange = { container.playerConnection.setPitch(it) },
                        text = stringResource(R.string.x_pitch),
                        sub = stringResource(R.string.x_speed_value, playback.pitch),
                        valueRange = 0.5f..2.0f
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeed = false }) {
                    Text(text = stringResource(R.string.confirm), color = SaltTheme.colors.highlight)
                }
            },
            dismissButton = {
                TextButton(onClick = { container.playerConnection.resetSpeedAndPitch() }) {
                    Text(text = stringResource(R.string.x_default), color = SaltTheme.colors.subText)
                }
            }
        )
    }

    if (showSleep) {
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text(text = stringResource(R.string.sleep_timer), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val remaining = playback.sleepTimerRemainingMs ?: 0L
                    if (remaining > 0) {
                        Text(
                            text = stringResource(R.string.x_minutes_remaining, formatClock(remaining)),
                            color = SaltTheme.colors.highlight,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    } else if (playback.sleepTimerEndOfTrack) {
                        Text(
                            text = stringResource(R.string.x_sleep_timer_end_of_track),
                            color = SaltTheme.colors.highlight,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    SleepOption(stringResource(R.string.x_sleep_timer_off)) {
                        container.playerConnection.cancelSleepTimer()
                        showSleep = false
                    }
                    listOf(15, 30, 45, 60, 90).forEach { minutes ->
                        SleepOption(stringResource(R.string.x_minutes_value, minutes)) {
                            container.playerConnection.setSleepTimerMinutes(minutes)
                            showSleep = false
                        }
                    }
                    SleepOption(stringResource(R.string.x_sleep_timer_end_of_track)) {
                        container.playerConnection.setSleepTimerEndOfTrack()
                        showSleep = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleep = false }) {
                    Text(text = stringResource(R.string.x_close), color = SaltTheme.colors.highlight)
                }
            }
        )
    }

    if (showQueue) {
        AlertDialog(
            onDismissRequest = { showQueue = false },
            title = {
                Text(
                    text = "${stringResource(R.string.play_queue)} (${playback.queue.size})",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                if (playback.queue.isEmpty()) {
                    Text(text = stringResource(R.string.play_queue_is_empty), color = SaltTheme.colors.subText)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        itemsIndexed(playback.queue, key = { index, item -> "$index-${item.id}" }) { index, item ->
                            val isCurrent = index == playback.currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        container.playerConnection.jumpToQueueItem(index)
                                        showQueue = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isCurrent) "▶ ${item.displayTitle}" else item.displayTitle,
                                        color = if (isCurrent) SaltTheme.colors.highlight else SaltTheme.colors.text,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.displayArtist.ifBlank { stringResource(R.string.unknown_artist) },
                                        color = SaltTheme.colors.subText,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { container.playerConnection.removeFromQueue(index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.x_remove_from_queue),
                                        tint = SaltTheme.colors.subText
                                    )
                                }
                            }
                            if (index != playback.queue.lastIndex) ThinDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQueue = false }) {
                    Text(text = stringResource(R.string.x_close), color = SaltTheme.colors.highlight)
                }
            }
        )
    }

    if (showAddToPlaylist && song != null) {
        AddToPlaylistDialog(song = song, container = container, onDismiss = { showAddToPlaylist = false })
    }
}

@Composable
private fun ChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) SaltTheme.colors.highlight.copy(alpha = 0.16f)
                else SaltTheme.colors.subBackground
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) SaltTheme.colors.highlight else SaltTheme.colors.text,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SleepOption(
    label: String,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = SaltTheme.colors.text,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    )
}

@Composable
private fun LyricsPane(
    container: AppContainer,
    song: Song,
    positionMs: Long,
    settings: com.cheseri.saltplayer.data.AppSettings,
    onEdit: () -> Unit
) {
    var raw by remember(song.id) { mutableStateOf<String?>(null) }
    var loaded by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
        raw = container.lyricsRepository.load(song)
        loaded = true
    }
    val lines = remember(raw) { LrcParser.parse(raw ?: "") }
    val currentIndex = remember(lines, positionMs) { LrcParser.currentLineIndex(lines, positionMs) }
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex, lines.size) {
        if (currentIndex >= 0 && lines.isNotEmpty()) {
            listState.animateScrollToItem(currentIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !loaded -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.x_loading_lyrics),
                        color = SaltTheme.colors.subText
                    )
                }
            }
            lines.isNotEmpty() -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 120.dp, bottom = 120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isCurrent = index == currentIndex
                        Text(
                            text = line.text.ifBlank { "♪" },
                            color = if (isCurrent) SaltTheme.colors.highlight else SaltTheme.colors.subText,
                            fontSize = settings.lyricsTextSize.sp,
                            fontWeight = if (settings.lyricsBold || isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = if (settings.lyricsCenter) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { container.playerConnection.seekTo(line.timeMs) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            !raw.isNullOrBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = if (settings.lyricsCenter) Alignment.CenterHorizontally else Alignment.Start
                ) {
                    Text(
                        text = raw.orEmpty(),
                        color = SaltTheme.colors.text,
                        fontSize = settings.lyricsTextSize.sp,
                        fontWeight = if (settings.lyricsBold) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = if (settings.lyricsCenter) TextAlign.Center else TextAlign.Start
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.no_lyrics),
                        color = SaltTheme.colors.subText,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onEdit,
                        text = stringResource(R.string.lyrics_edit),
                        appearance = ButtonAppearance.Subtle
                    )
                }
            }
        }
        if (lines.isNotEmpty() || !raw.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SaltTheme.colors.subBackground.copy(alpha = 0.85f))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.lyrics_edit),
                    color = SaltTheme.colors.highlight,
                    fontSize = 12.sp
                )
            }
        }
    }
}
