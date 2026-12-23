@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.data.Song
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import kotlinx.coroutines.launch

@Composable
fun LyricsEditScreen(
    container: AppContainer,
    song: Song,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember(song.id) { mutableStateOf("") }
    var loaded by remember(song.id) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(song.id) {
        text = container.lyricsRepository.load(song).orEmpty()
        loaded = true
    }

    SaltSettingsPage(title = stringResource(R.string.lyrics_edit), onBack = onBack) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = song.displayTitle,
                color = SaltTheme.colors.text,
                fontSize = 16.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.x_lyrics_edit_hint),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                enabled = loaded && !saving,
                textStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                placeholder = { Text(text = stringResource(R.string.x_lyrics_edit_hint)) }
            )
            Spacer(Modifier.height(12.dp))
            Row {
                Button(
                    onClick = {
                        saving = true
                        scope.launch {
                            container.lyricsRepository.save(song, text)
                            saving = false
                            Toast.makeText(
                                context,
                                context.getString(R.string.x_lyrics_saved),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    text = stringResource(R.string.x_save_lyrics),
                    enabled = loaded && !saving
                )
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = { text = "" },
                    text = stringResource(R.string.x_clear_lyrics),
                    appearance = ButtonAppearance.Subtle,
                    enabled = loaded && !saving
                )
            }
        }
    }
}
