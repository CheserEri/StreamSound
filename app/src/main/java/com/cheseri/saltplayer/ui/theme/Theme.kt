package com.cheseri.saltplayer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.cheseri.saltplayer.data.AppSettings
import com.moriafly.salt.ui.SaltColors
import com.moriafly.salt.ui.SaltConfigs
import com.moriafly.salt.ui.SaltDynamicColors
import com.moriafly.salt.ui.SaltTheme

val accentPalette: List<Color?> = listOf(
    null,
    Color(0xFFE53935),
    Color(0xFFFB8C00),
    Color(0xFF43A047),
    Color(0xFF1E88E5),
    Color(0xFF8E24AA),
    Color(0xFFD81B60),
    Color(0xFF00897B)
)

@Composable
fun isDarkTheme(settings: AppSettings): Boolean = when (settings.themeMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun SaltPlayerTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = isDarkTheme(settings)
    val context = LocalContext.current
    val accent = accentPalette.getOrNull(settings.accentIndex)

    val dynamicLight = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { dynamicLightColorScheme(context).primary }.getOrNull()
    } else {
        null
    }
    val dynamicDark = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { dynamicDarkColorScheme(context).primary }.getOrNull()
    } else {
        null
    }

    var lightColors = SaltColors.defaultLight()
    var darkColors = SaltColors.defaultDark()
    if (dynamicLight != null) lightColors = lightColors.copy(highlight = dynamicLight)
    if (dynamicDark != null) darkColors = darkColors.copy(highlight = dynamicDark)
    if (accent != null && dynamicLight == null) lightColors = lightColors.copy(highlight = accent)
    if (accent != null && dynamicDark == null) darkColors = darkColors.copy(highlight = accent)

    SaltTheme(
        configs = SaltConfigs.default(isDarkTheme = dark),
        dynamicColors = SaltDynamicColors(light = lightColors, dark = darkColors),
        content = content
    )
}
