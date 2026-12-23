@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package com.cheseri.saltplayer.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cheseri.saltplayer.AppContainer
import com.cheseri.saltplayer.R
import com.cheseri.saltplayer.ui.SaltSettingsPage
import com.moriafly.salt.ui.ItemDivider
import com.moriafly.salt.ui.ItemDropdown
import com.moriafly.salt.ui.ItemSlider
import com.moriafly.salt.ui.ItemSwitcher
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.screen.ScreenCard
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.popup.PopupMenuItem

@Composable
fun EqualizerScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val eqState by container.equalizerController.state.collectAsState()
    val pageTitle = stringResource(R.string.equalizer)

    SaltSettingsPage(title = pageTitle, onBack = onBack) {
        if (!eqState.available) {
            ScreenCard {
                Text(
                    text = stringResource(R.string.x_equalizer_unavailable),
                    color = SaltTheme.colors.subText,
                    modifier = Modifier.padding(16.dp)
                )
            }
            return@SaltSettingsPage
        }
        val customLabel = stringResource(R.string.x_custom)
        val presetOptions = eqState.presets
        val presetValue = if (eqState.preset == -1) customLabel else eqState.presets.getOrElse(eqState.preset) { customLabel }
        ScreenCard(header = stringResource(R.string.equalizer)) {
            ItemSwitcher(
                state = eqState.enabled,
                onChange = { container.equalizerController.setEnabled(it) },
                text = stringResource(R.string.x_equalizer_enabled),
                sub = stringResource(R.string.equalizer)
            )
            ItemDivider()
            ItemDropdown(
                text = stringResource(R.string.x_preset),
                value = presetValue,
                enabled = eqState.enabled
            ) {
                PopupMenuItem(
                    onClick = { state.dismiss() },
                    selected = eqState.preset == -1,
                    text = customLabel
                )
                presetOptions.forEachIndexed { index, name ->
                    PopupMenuItem(
                        onClick = {
                            container.equalizerController.setPreset(index)
                            state.dismiss()
                        },
                        selected = eqState.preset == index,
                        text = name
                    )
                }
            }
        }

        if (eqState.bassSupported) {
            ScreenCard(header = stringResource(R.string.x_bass_boost)) {
                ItemSwitcher(
                    state = eqState.bassEnabled,
                    onChange = { container.equalizerController.setBassEnabled(it) },
                    text = stringResource(R.string.x_bass_boost),
                    enabled = eqState.enabled
                )
                ItemDivider()
                ItemSlider(
                    value = eqState.bassStrength.toFloat(),
                    onValueChange = { container.equalizerController.setBassStrength(it.toInt()) },
                    text = stringResource(R.string.x_bass_boost),
                    sub = "${eqState.bassStrength}",
                    valueRange = 0f..1000f,
                    enabled = eqState.enabled && eqState.bassEnabled
                )
            }
        }

        ScreenCard(header = stringResource(R.string.equalizer)) {
            eqState.bandLevels.forEachIndexed { index, level ->
                if (index > 0) ItemDivider()
                val freq = eqState.centerFreqsHz.getOrElse(index) { 0 }
                ItemSlider(
                    value = level.toFloat(),
                    onValueChange = { container.equalizerController.setBandLevel(index, it.toInt()) },
                    text = stringResource(R.string.x_band_hz, freq),
                    sub = "${level / 100} dB",
                    valueRange = eqState.minLevel.toFloat()..eqState.maxLevel.toFloat(),
                    enabled = eqState.enabled
                )
            }
        }
    }
}
