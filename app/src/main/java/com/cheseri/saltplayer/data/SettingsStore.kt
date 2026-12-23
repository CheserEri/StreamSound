package com.cheseri.saltplayer.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val themeMode: Int = 0,
    val accentIndex: Int = 0,
    val dynamicColor: Boolean = false,
    val language: String = "",
    val minDurationSec: Int = 60,
    val ignoreMediaStoreCover: Boolean = false,
    val showFileName: Boolean = false,
    val fadeInOut: Boolean = false,
    val keepScreenOn: Boolean = false,
    val lyricsTextSize: Float = 20f,
    val lyricsBold: Boolean = false,
    val lyricsCenter: Boolean = false,
    val hiddenSongIds: Set<Long> = emptySet(),
    val hiddenFolders: Set<String> = emptySet(),
    val customFolders: Set<String> = emptySet()
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings get() = _settings.value

    private fun read(): AppSettings = AppSettings(
        themeMode = prefs.getInt(KEY_THEME_MODE, 0),
        accentIndex = prefs.getInt(KEY_ACCENT_INDEX, 0),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
        language = prefs.getString(KEY_LANGUAGE, "") ?: "",
        minDurationSec = prefs.getInt(KEY_MIN_DURATION, 60),
        ignoreMediaStoreCover = prefs.getBoolean(KEY_IGNORE_MS_COVER, false),
        showFileName = prefs.getBoolean(KEY_SHOW_FILE_NAME, false),
        fadeInOut = prefs.getBoolean(KEY_FADE_IN_OUT, false),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
        lyricsTextSize = prefs.getFloat(KEY_LYRICS_SIZE, 20f),
        lyricsBold = prefs.getBoolean(KEY_LYRICS_BOLD, false),
        lyricsCenter = prefs.getBoolean(KEY_LYRICS_CENTER, false),
        hiddenSongIds = prefs.getStringSet(KEY_HIDDEN_SONGS, emptySet())?.mapNotNull { it.toLongOrNull() }?.toSet().orEmpty(),
        hiddenFolders = prefs.getStringSet(KEY_HIDDEN_FOLDERS, emptySet())?.toSet().orEmpty(),
        customFolders = prefs.getStringSet(KEY_CUSTOM_FOLDERS, emptySet())?.toSet().orEmpty()
    )

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putInt(KEY_THEME_MODE, next.themeMode)
            .putInt(KEY_ACCENT_INDEX, next.accentIndex)
            .putBoolean(KEY_DYNAMIC_COLOR, next.dynamicColor)
            .putString(KEY_LANGUAGE, next.language)
            .putInt(KEY_MIN_DURATION, next.minDurationSec)
            .putBoolean(KEY_IGNORE_MS_COVER, next.ignoreMediaStoreCover)
            .putBoolean(KEY_SHOW_FILE_NAME, next.showFileName)
            .putBoolean(KEY_FADE_IN_OUT, next.fadeInOut)
            .putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
            .putFloat(KEY_LYRICS_SIZE, next.lyricsTextSize)
            .putBoolean(KEY_LYRICS_BOLD, next.lyricsBold)
            .putBoolean(KEY_LYRICS_CENTER, next.lyricsCenter)
            .putStringSet(KEY_HIDDEN_SONGS, next.hiddenSongIds.map { it.toString() }.toSet())
            .putStringSet(KEY_HIDDEN_FOLDERS, next.hiddenFolders)
            .putStringSet(KEY_CUSTOM_FOLDERS, next.customFolders)
            .apply()
    }

    fun setThemeMode(value: Int) = update { it.copy(themeMode = value) }
    fun setAccentIndex(value: Int) = update { it.copy(accentIndex = value) }
    fun setDynamicColor(value: Boolean) = update { it.copy(dynamicColor = value) }
    fun setLanguage(value: String) = update { it.copy(language = value) }
    fun setMinDurationSec(value: Int) = update { it.copy(minDurationSec = value) }
    fun setIgnoreMediaStoreCover(value: Boolean) = update { it.copy(ignoreMediaStoreCover = value) }
    fun setShowFileName(value: Boolean) = update { it.copy(showFileName = value) }
    fun setFadeInOut(value: Boolean) = update { it.copy(fadeInOut = value) }
    fun setKeepScreenOn(value: Boolean) = update { it.copy(keepScreenOn = value) }
    fun setLyricsTextSize(value: Float) = update { it.copy(lyricsTextSize = value) }
    fun setLyricsBold(value: Boolean) = update { it.copy(lyricsBold = value) }
    fun setLyricsCenter(value: Boolean) = update { it.copy(lyricsCenter = value) }

    fun hideSong(id: Long) = update { it.copy(hiddenSongIds = it.hiddenSongIds + id) }
    fun unhideSong(id: Long) = update { it.copy(hiddenSongIds = it.hiddenSongIds - id) }
    fun addHiddenFolder(path: String) = update { it.copy(hiddenFolders = it.hiddenFolders + path) }
    fun removeHiddenFolder(path: String) = update { it.copy(hiddenFolders = it.hiddenFolders - path) }
    fun addCustomFolder(path: String) = update { it.copy(customFolders = it.customFolders + path) }
    fun removeCustomFolder(path: String) = update { it.copy(customFolders = it.customFolders - path) }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_INDEX = "accent_index"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_MIN_DURATION = "min_duration_sec"
        private const val KEY_IGNORE_MS_COVER = "ignore_ms_cover"
        private const val KEY_SHOW_FILE_NAME = "show_file_name"
        private const val KEY_FADE_IN_OUT = "fade_in_out"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_LYRICS_SIZE = "lyrics_size"
        private const val KEY_LYRICS_BOLD = "lyrics_bold"
        private const val KEY_LYRICS_CENTER = "lyrics_center"
        private const val KEY_HIDDEN_SONGS = "hidden_songs"
        private const val KEY_HIDDEN_FOLDERS = "hidden_folders"
        private const val KEY_CUSTOM_FOLDERS = "custom_folders"
    }
}
