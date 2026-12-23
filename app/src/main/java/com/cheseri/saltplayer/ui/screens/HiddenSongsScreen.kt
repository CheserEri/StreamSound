@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.ui.CoverImage
import com.cheseri.saltplayer.ui.SaltListPage
import com.cheseri.saltplayer.ui.ThinDivider
import com.cheseri.saltplayer.ui.formatDuration
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@Composable
fun HiddenSongsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val libraryState by container.libraryRepository.state.collectAsState()
    val hidden = libraryState.hiddenSongs
    SaltListPage(title = stringResource(R.string.hidden_songs), onBack = onBack) {
        if (hidden.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.x_no_hidden_songs),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            items(hidden, key = { it.id }) { song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverImage(
                        song = song,
                        container = container,
                        modifier = Modifier.size(44.dp),
                        corner = 8.dp,
                        iconSize = 18.dp
                    )
                    Spacer(Modifier.width(12.dp))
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
                            text = song.displayArtist.ifBlank { stringResource(R.string.unknown_artist) } +
                                " · " + formatDuration(song.durationMs),
                            color = SaltTheme.colors.subText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { container.settingsStore.unhideSong(song.id) },
                        text = stringResource(R.string.x_unhide_song),
                        appearance = ButtonAppearance.Subtle
                    )
                }
                ThinDivider()
            }
        }
    }
}
