@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.ui.Dest
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.moriafly.salt.ui.ItemButton
import com.moriafly.salt.ui.ItemDivider
import com.moriafly.salt.ui.ItemDropdown
import com.moriafly.salt.ui.ItemSlider
import com.moriafly.salt.ui.ItemSwitcher
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.screen.ScreenCard
import com.moriafly.salt.ui.dialog.YesNoDialog
import com.moriafly.salt.ui.popup.PopupMenuItem
import kotlinx.coroutines.launch

private data class LanguageOption(val tag: String, val label: String)

private val languageOptions = listOf(
    LanguageOption("", "系统默认"),
    LanguageOption("en", "English"),
    LanguageOption("zh-CN", "简体中文"),
    LanguageOption("zh-TW", "繁體中文"),
    LanguageOption("ja", "日本語"),
    LanguageOption("ko", "한국어"),
    LanguageOption("de", "Deutsch"),
    LanguageOption("es", "Español"),
    LanguageOption("fr", "Français"),
    LanguageOption("ru", "Русский"),
    LanguageOption("ar", "العربية"),
    LanguageOption("tr", "Türkçe"),
    LanguageOption("pt-BR", "Português (Brasil)"),
    LanguageOption("id", "Bahasa Indonesia"),
    LanguageOption("ku", "کوردی"),
    LanguageOption("ug", "ئۇيغۇرچە")
)

@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    navigate: (Dest) -> Unit
) {
    val settings by container.settingsStore.settings.collectAsState()
    val libraryState by container.libraryRepository.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showClearCache by remember { mutableStateOf(false) }

    val accentLabels = listOf(
        stringResource(R.string.x_default),
        stringResource(R.string.x_red),
        stringResource(R.string.x_orange),
        stringResource(R.string.x_green),
        stringResource(R.string.x_blue),
        stringResource(R.string.x_purple),
        stringResource(R.string.x_pink),
        stringResource(R.string.x_teal)
    )
    val themeLabels = listOf(
        stringResource(R.string.follow_system),
        stringResource(R.string.light),
        stringResource(R.string.dark)
    )
    val currentLanguage = languageOptions.firstOrNull { it.tag == settings.language }
        ?: languageOptions.first()
    val languageTitle = stringResource(R.string.follow_system)

    SaltSettingsPage(
        title = stringResource(R.string.settings),
        onBack = onBack
    ) {
        ScreenCard(header = stringResource(R.string.theme)) {
            ItemDropdown(
                text = stringResource(R.string.theme),
                value = themeLabels.getOrElse(settings.themeMode) { themeLabels[0] }
            ) {
                themeLabels.forEachIndexed { index, label ->
                    PopupMenuItem(
                        onClick = {
                            container.settingsStore.setThemeMode(index)
                            state.dismiss()
                        },
                        selected = settings.themeMode == index,
                        text = label
                    )
                }
            }
            ItemDivider()
            ItemDropdown(
                text = stringResource(R.string.x_accent_color),
                value = accentLabels.getOrElse(settings.accentIndex) { accentLabels[0] }
            ) {
                accentLabels.forEachIndexed { index, label ->
                    PopupMenuItem(
                        onClick = {
                            container.settingsStore.setAccentIndex(index)
                            state.dismiss()
                        },
                        selected = settings.accentIndex == index,
                        text = label
                    )
                }
            }
            ItemDivider()
            ItemSwitcher(
                state = settings.dynamicColor,
                onChange = { container.settingsStore.setDynamicColor(it) },
                text = stringResource(R.string.dynamic_color_theme),
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            )
            ItemDivider()
            ItemDropdown(
                text = stringResource(R.string.language),
                value = if (currentLanguage.tag.isEmpty()) languageTitle else currentLanguage.label
            ) {
                languageOptions.forEach { option ->
                    PopupMenuItem(
                        onClick = {
                            container.settingsStore.setLanguage(option.tag)
                            state.dismiss()
                        },
                        selected = settings.language == option.tag,
                        text = if (option.tag.isEmpty()) languageTitle else option.label
                    )
                }
            }
        }

        ScreenCard(header = stringResource(R.string.x_settings_playback)) {
            ItemSwitcher(
                state = settings.fadeInOut,
                onChange = { container.settingsStore.setFadeInOut(it) },
                text = stringResource(R.string.fade_in_out)
            )
            ItemDivider()
            ItemSwitcher(
                state = settings.keepScreenOn,
                onChange = { container.settingsStore.setKeepScreenOn(it) },
                text = stringResource(R.string.player_ui_keep_screen_on)
            )
            ItemDivider()
            ItemButton(
                onClick = { navigate(Dest.Equalizer) },
                text = stringResource(R.string.equalizer)
            )
        }

        ScreenCard(header = stringResource(R.string.local_music)) {
            ItemButton(
                onClick = { scope.launch { container.libraryRepository.refresh() } },
                text = stringResource(if (libraryState.scanning) R.string.x_scanning else R.string.scan_music),
                enabled = !libraryState.scanning
            )
            ItemDivider()
            ItemSlider(
                value = settings.minDurationSec.toFloat(),
                onValueChange = { container.settingsStore.setMinDurationSec(it.toInt()) },
                text = stringResource(R.string.do_not_scan_audio_below_60_seconds),
                sub = stringResource(R.string.x_seconds_value, settings.minDurationSec),
                valueRange = 0f..300f,
                steps = 29
            )
            ItemDivider()
            ItemSwitcher(
                state = settings.ignoreMediaStoreCover,
                onChange = { container.settingsStore.setIgnoreMediaStoreCover(it) },
                text = stringResource(R.string.ignore_media_store_cover)
            )
            ItemDivider()
            ItemSwitcher(
                state = settings.showFileName,
                onChange = { container.settingsStore.setShowFileName(it) },
                text = stringResource(R.string.display_song_file_name_in_list)
            )
            ItemDivider()
            ItemButton(
                onClick = { navigate(Dest.HiddenSongs) },
                text = "${stringResource(R.string.hidden_songs)} (${settings.hiddenSongIds.size})"
            )
            ItemDivider()
            ItemButton(
                onClick = { navigate(Dest.CustomFolders) },
                text = "${stringResource(R.string.custom_folders)} (${settings.customFolders.size})"
            )
        }

        ScreenCard(header = stringResource(R.string.x_settings_lyrics)) {
            ItemSlider(
                value = settings.lyricsTextSize,
                onValueChange = { container.settingsStore.setLyricsTextSize(it) },
                text = stringResource(R.string.lyrics_view_text_size),
                sub = "${settings.lyricsTextSize.toInt()} sp",
                valueRange = 12f..40f
            )
            ItemDivider()
            ItemSwitcher(
                state = settings.lyricsBold,
                onChange = { container.settingsStore.setLyricsBold(it) },
                text = stringResource(R.string.lyrics_view_text_bold)
            )
            ItemDivider()
            ItemSwitcher(
                state = settings.lyricsCenter,
                onChange = { container.settingsStore.setLyricsCenter(it) },
                text = stringResource(R.string.lyrics_view_text_align_center)
            )
        }

        ScreenCard(
            header = stringResource(R.string.x_settings_remote),
            footer = stringResource(R.string.x_remote_streaming_note)
        ) {
            ItemButton(
                onClick = { navigate(Dest.RemoteServers) },
                text = stringResource(R.string.x_remote_servers)
            )
        }

        ScreenCard(header = stringResource(R.string.cache)) {
            ItemButton(
                onClick = {
                    container.coverLoader.clearMemory()
                    Toast.makeText(context, context.getString(R.string.x_cache_cleared), Toast.LENGTH_SHORT).show()
                },
                text = stringResource(R.string.image_cache)
            )
            ItemDivider()
            ItemButton(
                onClick = { showClearCache = true },
                text = stringResource(R.string.clear)
            )
        }

        ScreenCard(header = stringResource(R.string.about)) {
            ItemButton(
                onClick = { navigate(Dest.About) },
                text = stringResource(R.string.about)
            )
        }
    }

    if (showClearCache) {
        YesNoDialog(
            onDismissRequest = { showClearCache = false },
            onConfirm = {
                showClearCache = false
                scope.launch {
                    container.clearCache()
                    Toast.makeText(context, context.getString(R.string.x_cache_cleared), Toast.LENGTH_SHORT).show()
                }
            },
            title = stringResource(R.string.cache),
            content = stringResource(R.string.x_clear_cache_confirm)
        )
    }
}
