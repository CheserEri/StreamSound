@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.screen.ScreenCard
import com.moriafly.salt.ui.Text

@Composable
fun AboutScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val versionName = rememberVersionName()
    SaltSettingsPage(title = stringResource(R.string.about), onBack = onBack) {
        ScreenCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = SaltTheme.colors.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.x_app_version, versionName),
                    color = SaltTheme.colors.subText,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.x_about_desc),
                    color = SaltTheme.colors.text,
                    fontSize = 14.sp
                )
            }
        }
        ScreenCard(header = stringResource(R.string.x_about_section_source)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.x_license_text),
                    color = SaltTheme.colors.text,
                    fontSize = 13.sp
                )
            }
        }
        ScreenCard(header = stringResource(R.string.x_about_section_privacy)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.x_privacy_text),
                    color = SaltTheme.colors.text,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun rememberVersionName(): String {
    val context = LocalContext.current
    return androidx.compose.runtime.remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }
}
