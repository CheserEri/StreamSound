@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditTagsScreen(
    container: AppContainer,
    song: Song,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    var albumArtist by remember(song.id) { mutableStateOf(song.albumArtist) }
    var year by remember(song.id) { mutableStateOf(if (song.year > 0) song.year.toString() else "") }
    var track by remember(song.id) { mutableStateOf(if (song.trackNumber > 0) song.trackNumber.toString() else "") }
    var saving by remember { mutableStateOf(false) }
    val editable = !song.isRemote && song.id > 0

    SaltSettingsPage(title = stringResource(R.string.x_edit_tag), onBack = onBack) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (!editable) {
                Text(
                    text = stringResource(R.string.x_tag_save_failed),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(text = stringResource(R.string.title)) },
                singleLine = true,
                enabled = editable && !saving,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text(text = stringResource(R.string.artist)) },
                singleLine = true,
                enabled = editable && !saving,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text(text = stringResource(R.string.album)) },
                singleLine = true,
                enabled = editable && !saving,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = albumArtist,
                onValueChange = { albumArtist = it },
                label = { Text(text = stringResource(R.string.album_artist)) },
                singleLine = true,
                enabled = editable && !saving,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = year,
                onValueChange = { year = it.filter { ch -> ch.isDigit() } },
                label = { Text(text = stringResource(R.string.year)) },
                singleLine = true,
                enabled = editable && !saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = track,
                onValueChange = { track = it.filter { ch -> ch.isDigit() } },
                label = { Text(text = stringResource(R.string.x_track_number)) },
                singleLine = true,
                enabled = editable && !saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                val values = ContentValues().apply {
                                    put(MediaStore.Audio.Media.TITLE, title.trim())
                                    put(MediaStore.Audio.Media.ARTIST, artist.trim())
                                    put(MediaStore.Audio.Media.ALBUM, album.trim())
                                    put("album_artist", albumArtist.trim())
                                    put(MediaStore.Audio.Media.YEAR, year.toIntOrNull() ?: 0)
                                    put(MediaStore.Audio.Media.TRACK, track.toIntOrNull() ?: 0)
                                }
                                val uri: Uri = ContentUris.withAppendedId(
                                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                    song.id
                                )
                                val rows = context.contentResolver.update(uri, values, null, null)
                                rows > 0
                            }.getOrDefault(false)
                        }
                        if (ok) {
                            container.libraryRepository.refresh()
                        }
                        saving = false
                        Toast.makeText(
                            context,
                            context.getString(if (ok) R.string.x_tag_saved else R.string.x_tag_save_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                        if (ok) onBack()
                    }
                },
                text = stringResource(R.string.x_save_tag),
                enabled = editable && !saving
            )
        }
    }
}
