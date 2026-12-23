@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Playlist
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.AddToPlaylistDialog
import com.cheseri.saltplayer.ui.CoverImage
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.NewPlaylistDialog
import com.cheseri.saltplayer.ui.SongContextMenu
import com.cheseri.saltplayer.ui.SongRow
import com.cheseri.saltplayer.ui.ThinDivider
import com.cheseri.saltplayer.ui.audioPermissionName
import com.cheseri.saltplayer.ui.hasAudioPermission
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.RoundedColumn
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.dialog.YesNoDialog
import kotlinx.coroutines.launch

enum class HomeTab { Songs, Albums, Artists, Folders, Playlists, Remote }

enum class SortOption { Title, Artist, Album, Duration, Year, Size }

private data class AlbumGroup(val name: String, val artist: String, val songs: List<Song>)
private data class ArtistGroup(val name: String, val songs: List<Song>)
private data class FolderGroup(val path: String, val songs: List<Song>)

fun sortSongs(songs: List<Song>, option: SortOption): List<Song> = when (option) {
    SortOption.Title -> songs.sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
    SortOption.Artist -> songs.sortedWith(compareBy({ it.displayArtist.lowercase() }, { it.album.lowercase() }, { it.trackNumber }))
    SortOption.Album -> songs.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }, { it.title.lowercase() }))
    SortOption.Duration -> songs.sortedByDescending { it.durationMs }
    SortOption.Year -> songs.sortedWith(compareByDescending<Song> { it.year }.thenBy { it.title.lowercase() })
    SortOption.Size -> songs.sortedByDescending { it.sizeBytes }
}

@Composable
fun HomeScreen(container: AppContainer, navigate: (Dest) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val libraryState by container.libraryRepository.state.collectAsState()
    val settings by container.settingsStore.settings.collectAsState()
    val playlistState by container.playlistRepository.state.collectAsState()
    val playback by container.playerConnection.state.collectAsState()

    var tabName by rememberSaveable { mutableStateOf(HomeTab.Songs.name) }
    val tab = runCatching { HomeTab.valueOf(tabName) }.getOrDefault(HomeTab.Songs)
    var sortName by rememberSaveable { mutableStateOf(SortOption.Title.name) }
    val sortOption = runCatching { SortOption.valueOf(sortName) }.getOrDefault(SortOption.Title)

    var sortExpanded by remember { mutableStateOf(false) }
    var songMenuFor by remember { mutableStateOf<Song?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var renamePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var playlistMenuFor by remember { mutableStateOf<Playlist?>(null) }

    var permissionGranted by remember { mutableStateOf(hasAudioPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            scope.launch { container.libraryRepository.refresh() }
        }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            val s = container.libraryRepository.state.value
            if (!s.scanned && !s.scanning) {
                container.libraryRepository.refresh()
            }
        }
    }

    val sortedSongs = remember(libraryState.songs, sortName) {
        sortSongs(libraryState.songs, sortOption)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = SaltTheme.colors.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            if (tab != HomeTab.Playlists && tab != HomeTab.Remote) {
                Box {
                    IconButton(onClick = { sortExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = stringResource(R.string.sort),
                            tint = SaltTheme.colors.text
                        )
                    }
                    DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                        val labels = listOf(
                            SortOption.Title to stringResource(R.string.title),
                            SortOption.Artist to stringResource(R.string.artist),
                            SortOption.Album to stringResource(R.string.album),
                            SortOption.Duration to stringResource(R.string.duration),
                            SortOption.Year to stringResource(R.string.year),
                            SortOption.Size to stringResource(R.string.size)
                        )
                        labels.forEach { (option, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (option == sortOption) SaltTheme.colors.highlight else SaltTheme.colors.text
                                    )
                                },
                                onClick = {
                                    sortName = option.name
                                    sortExpanded = false
                                }
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { navigate(Dest.Search) }) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = SaltTheme.colors.text
                )
            }
            IconButton(onClick = {
                permissionGranted = hasAudioPermission(context)
                if (!permissionGranted) {
                    permissionLauncher.launch(audioPermissionName())
                } else {
                    scope.launch { container.libraryRepository.refresh() }
                }
            }) {
                if (libraryState.scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = SaltTheme.colors.highlight
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.scan_music),
                        tint = SaltTheme.colors.text
                    )
                }
            }
            IconButton(onClick = { navigate(Dest.Settings) }) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.settings),
                    tint = SaltTheme.colors.text
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabLabels = listOf(
                HomeTab.Songs to stringResource(R.string.songs),
                HomeTab.Albums to stringResource(R.string.albums),
                HomeTab.Artists to stringResource(R.string.artists),
                HomeTab.Folders to stringResource(R.string.folders),
                HomeTab.Playlists to stringResource(R.string.playlists),
                HomeTab.Remote to stringResource(R.string.x_remote)
            )
            tabLabels.forEach { (homeTab, label) ->
                val selected = homeTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) SaltTheme.colors.highlight else SaltTheme.colors.subBackground
                        )
                        .clickable { tabName = homeTab.name }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) SaltTheme.colors.onHighlight else SaltTheme.colors.subText,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (tab) {
                HomeTab.Songs -> {
                    if (!permissionGranted) {
                        PermissionCard(onGrant = { permissionLauncher.launch(audioPermissionName()) })
                    } else if (libraryState.scanning && sortedSongs.isEmpty()) {
                        LoadingState(text = stringResource(R.string.x_scanning_progress))
                    } else if (sortedSongs.isEmpty()) {
                        EmptyLibrary(onScan = {
                            scope.launch { container.libraryRepository.refresh() }
                        })
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            container.playerConnection.playQueue(sortedSongs, 0)
                                            navigate(Dest.NowPlaying)
                                        },
                                        text = stringResource(R.string.play_all, sortedSongs.size)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Button(
                                        onClick = {
                                            val shuffled = sortedSongs.shuffled()
                                            container.playerConnection.playQueue(shuffled, 0)
                                            navigate(Dest.NowPlaying)
                                        },
                                        text = stringResource(R.string.random_play),
                                        appearance = com.moriafly.salt.ui.ButtonAppearance.Subtle
                                    )
                                }
                            }
                            itemsIndexed(sortedSongs, key = { _, song -> song.id }) { index, song ->
                                val isCurrent = playback.current?.id == song.id
                                SongRow(
                                    song = song,
                                    container = container,
                                    showFileName = settings.showFileName,
                                    showCover = false,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && playback.isPlaying,
                                    onClick = {
                                        container.playerConnection.playQueue(sortedSongs, index)
                                        navigate(Dest.NowPlaying)
                                    },
                                    onMore = { songMenuFor = song }
                                )
                                if (index != sortedSongs.lastIndex) ThinDivider()
                            }
                        }
                    }
                }

                HomeTab.Albums -> {
                    LibraryGate(
                        permissionGranted = permissionGranted,
                        librarySongs = libraryState.songs,
                        scanning = libraryState.scanning,
                        onGrant = { permissionLauncher.launch(audioPermissionName()) },
                        onScan = { scope.launch { container.libraryRepository.refresh() } }
                    ) {
                        val albums = remember(libraryState.songs) {
                            libraryState.songs
                                .groupBy { it.album to it.albumArtist }
                                .map { (key, songs) ->
                                    AlbumGroup(
                                        name = key.first.ifBlank { "" },
                                        artist = key.second,
                                        songs = songs.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
                                    )
                                }
                                .sortedBy { it.name.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                            itemsIndexed(albums, key = { _, album -> album.name + "|" + album.artist }) { index, album ->
                                val displayName = album.name.ifBlank { stringResource(R.string.x_unknown_album) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            navigate(
                                                Dest.SongList(
                                                    displayName,
                                                    sortSongs(album.songs, sortOption)
                                                )
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverImage(
                                        song = album.songs.firstOrNull(),
                                        container = container,
                                        modifier = Modifier.size(56.dp),
                                        corner = 10.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            color = SaltTheme.colors.text,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val artistName = album.artist.ifBlank { stringResource(R.string.unknown_artist) }
                                        val albumSubtitle = artistName + " · " + stringResource(R.string.x_queue_count, album.songs.size)
                                        Text(
                                            text = albumSubtitle,
                                            color = SaltTheme.colors.subText,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index != albums.lastIndex) ThinDivider()
                            }
                        }
                    }
                }

                HomeTab.Artists -> {
                    LibraryGate(
                        permissionGranted = permissionGranted,
                        librarySongs = libraryState.songs,
                        scanning = libraryState.scanning,
                        onGrant = { permissionLauncher.launch(audioPermissionName()) },
                        onScan = { scope.launch { container.libraryRepository.refresh() } }
                    ) {
                        val artists = remember(libraryState.songs) {
                            libraryState.songs
                                .groupBy { it.displayArtist }
                                .map { (name, songs) -> ArtistGroup(name, songs.sortedBy { it.title.lowercase() }) }
                                .sortedBy { it.name.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                            itemsIndexed(artists, key = { _, artist -> artist.name }) { index, artist ->
                                val displayName = artist.name.ifBlank { stringResource(R.string.unknown_artist) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            navigate(Dest.SongList(displayName, sortSongs(artist.songs, sortOption)))
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(SaltTheme.colors.highlight.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = displayName.take(1).uppercase(),
                                            color = SaltTheme.colors.highlight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            color = SaltTheme.colors.text,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.x_queue_count, artist.songs.size),
                                            color = SaltTheme.colors.subText,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                if (index != artists.lastIndex) ThinDivider()
                            }
                        }
                    }
                }

                HomeTab.Folders -> {
                    LibraryGate(
                        permissionGranted = permissionGranted,
                        librarySongs = libraryState.songs,
                        scanning = libraryState.scanning,
                        onGrant = { permissionLauncher.launch(audioPermissionName()) },
                        onScan = { scope.launch { container.libraryRepository.refresh() } }
                    ) {
                        val folders = remember(libraryState.songs) {
                            libraryState.songs
                                .groupBy { it.folderPath }
                                .map { (path, songs) -> FolderGroup(path, songs.sortedBy { it.title.lowercase() }) }
                                .sortedBy { it.path.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                            itemsIndexed(folders, key = { _, folder -> folder.path }) { index, folder ->
                                val folderName = folder.path.substringAfterLast('/').ifBlank { folder.path.ifBlank { "/" } }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            navigate(Dest.SongList(folderName, sortSongs(folder.songs, sortOption)))
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = SaltTheme.colors.highlight,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folderName,
                                            color = SaltTheme.colors.text,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = folder.path + " · " + stringResource(R.string.x_queue_count, folder.songs.size),
                                            color = SaltTheme.colors.subText,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index != folders.lastIndex) ThinDivider()
                            }
                        }
                    }
                }

                HomeTab.Playlists -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        item {
                            val favoriteTitle = stringResource(R.string.my_favorite_songs)
                            PlaylistEntryRow(
                                icon = Icons.Rounded.Favorite,
                                title = favoriteTitle,
                                subtitle = stringResource(R.string.x_queue_count, playlistState.favorites.size),
                                onClick = {
                                    navigate(Dest.SongList(favoriteTitle, playlistState.favorites))
                                },
                                onMore = null
                            )
                            ThinDivider()
                        }
                        item {
                            val historyTitle = stringResource(R.string.history)
                            PlaylistEntryRow(
                                icon = Icons.Rounded.History,
                                title = historyTitle,
                                subtitle = stringResource(R.string.x_queue_count, playlistState.history.size),
                                onClick = {
                                    navigate(Dest.SongList(historyTitle, playlistState.history.map { it.song }))
                                },
                                onMore = null
                            )
                            ThinDivider()
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.playlists),
                                    color = SaltTheme.colors.subText,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { showNewPlaylist = true },
                                    text = stringResource(R.string.new_playlist),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = SaltTheme.colors.onHighlight
                                        )
                                    }
                                )
                            }
                        }
                        if (playlistState.playlists.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.x_no_playlists),
                                    color = SaltTheme.colors.subText,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                                )
                            }
                        }
                        itemsIndexed(playlistState.playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
                            PlaylistEntryRow(
                                icon = Icons.Rounded.PlaylistPlay,
                                title = playlist.name,
                                subtitle = stringResource(R.string.x_queue_count, playlist.songs.size),
                                onClick = { navigate(Dest.PlaylistDetail(playlist.id)) },
                                onMore = { playlistMenuFor = playlist }
                            )
                            if (index != playlistState.playlists.lastIndex) ThinDivider()
                        }
                    }
                }

                HomeTab.Remote -> RemoteTab(
                    container = container,
                    navigate = navigate,
                    songMenuFor = songMenuFor,
                    onSongMenuChange = { songMenuFor = it },
                    onAddToPlaylist = { addToPlaylistSong = it }
                )
            }
        }
    }

    val menuSong = songMenuFor
    if (menuSong != null) {
        val contextForToast = context
        SongContextMenu(
            expanded = true,
            onDismiss = { songMenuFor = null },
            actions = buildList {
                add(stringResource(R.string.x_play_next) to {
                    container.playerConnection.playNext(menuSong)
                    Toast.makeText(contextForToast, contextForToast.getString(R.string.x_play_next), Toast.LENGTH_SHORT).show()
                })
                add(stringResource(R.string.x_add_to_queue) to {
                    container.playerConnection.addToQueue(menuSong)
                })
                add(stringResource(R.string.add_to_playlist) to { addToPlaylistSong = menuSong })
                val favorite = container.playlistRepository.isFavorite(menuSong)
                add(stringResource(if (favorite) R.string.x_remove_favorite else R.string.x_add_favorite) to {
                    val added = container.playlistRepository.toggleFavorite(menuSong)
                    val msg = if (added) contextForToast.getString(R.string.x_favorite_added) else contextForToast.getString(R.string.x_favorite_removed)
                    Toast.makeText(contextForToast, msg, Toast.LENGTH_SHORT).show()
                })
                add(stringResource(R.string.song_info) to { navigate(Dest.SongInfo(menuSong)) })
                add(stringResource(R.string.lyrics_edit) to { navigate(Dest.LyricsEdit(menuSong)) })
                if (!menuSong.isRemote) {
                    add(stringResource(R.string.x_hide_song) to {
                        container.settingsStore.hideSong(menuSong.id)
                    })
                }
            }
        )
    }

    val pickSong = addToPlaylistSong
    if (pickSong != null) {
        AddToPlaylistDialog(song = pickSong, container = container, onDismiss = { addToPlaylistSong = null })
    }
    if (showNewPlaylist) {
        NewPlaylistDialog(container = container, onDismiss = { showNewPlaylist = false })
    }

    val renameTarget = renamePlaylist
    if (renameTarget != null) {
        var newName by remember(renameTarget.id) { mutableStateOf(renameTarget.name) }
        com.moriafly.salt.ui.dialog.InputDialog(
            onDismissRequest = { renamePlaylist = null },
            onConfirm = {
                container.playlistRepository.renamePlaylist(renameTarget.id, newName)
                renamePlaylist = null
            },
            onChange = { newName = it },
            title = stringResource(R.string.x_rename),
            text = newName,
            hint = stringResource(R.string.x_playlist_name)
        )
    }
    val deleteTarget = deletePlaylist
    if (deleteTarget != null) {
        YesNoDialog(
            onDismissRequest = { deletePlaylist = null },
            onConfirm = {
                container.playlistRepository.deletePlaylist(deleteTarget.id)
                deletePlaylist = null
            },
            title = stringResource(R.string.x_delete),
            content = stringResource(R.string.x_delete_playlist_confirm, deleteTarget.name)
        )
    }
    val playlistMenu = playlistMenuFor
    if (playlistMenu != null) {
        DropdownMenu(expanded = true, onDismissRequest = { playlistMenuFor = null }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.x_rename)) },
                onClick = {
                    playlistMenuFor = null
                    renamePlaylist = playlistMenu
                }
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.x_delete)) },
                onClick = {
                    playlistMenuFor = null
                    deletePlaylist = playlistMenu
                }
            )
        }
    }
}

@Composable
private fun PlaylistEntryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onMore: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SaltTheme.colors.highlight,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = SaltTheme.colors.text,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = SaltTheme.colors.subText,
                fontSize = 12.sp
            )
        }
        if (onMore != null) {
            IconButton(onClick = onMore) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.more),
                    tint = SaltTheme.colors.subText
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun LibraryGate(
    permissionGranted: Boolean,
    librarySongs: List<Song>,
    scanning: Boolean,
    onGrant: () -> Unit,
    onScan: () -> Unit,
    content: @Composable () -> Unit
) {
    when {
        !permissionGranted -> PermissionCard(onGrant = onGrant)
        scanning && librarySongs.isEmpty() -> LoadingState(text = stringResource(R.string.x_scanning_progress))
        librarySongs.isEmpty() -> EmptyLibrary(onScan = onScan)
        else -> content()
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = SaltTheme.colors.subText,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.x_permission_required),
            color = SaltTheme.colors.subText,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onGrant,
            text = stringResource(R.string.x_grant_permission)
        )
    }
}

@Composable
private fun LoadingState(text: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = SaltTheme.colors.highlight)
        Spacer(Modifier.height(16.dp))
        Text(text = text, color = SaltTheme.colors.subText, fontSize = 14.sp)
    }
}

@Composable
private fun EmptyLibrary(onScan: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = SaltTheme.colors.subText,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.x_empty_library),
            color = SaltTheme.colors.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.x_empty_library_hint),
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onScan, text = stringResource(R.string.start_scan))
    }
}
