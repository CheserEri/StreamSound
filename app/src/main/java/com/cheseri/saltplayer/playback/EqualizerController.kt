package com.cheseri.saltplayer.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EqualizerState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val preset: Int = 0,
    val presets: List<String> = emptyList(),
    val bandLevels: List<Int> = emptyList(),
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val centerFreqsHz: List<Int> = emptyList(),
    val bassSupported: Boolean = false,
    val bassEnabled: Boolean = false,
    val bassStrength: Int = 0
)

class EqualizerController(
    context: Context,
    audioSessionId: Int
) {
    private val prefs = context.applicationContext.getSharedPreferences("equalizer", Context.MODE_PRIVATE)
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    init {
        attach(audioSessionId)
    }

    private fun attach(sessionId: Int) {
        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val range = eq.bandLevelRange
            val numberOfBands = eq.numberOfBands.toInt()
            val numberOfPresets = eq.numberOfPresets.toInt()
            val presets = mutableListOf<String>()
            for (i in 0 until numberOfPresets) {
                presets.add(runCatching { eq.getPresetName(i.toShort()) }.getOrDefault("Preset $i"))
            }
            val freqs = (0 until numberOfBands).map { runCatching { eq.getCenterFreq(it.toShort()) / 1000 }.getOrDefault(0) }
            val savedPreset = prefs.getInt(KEY_PRESET, 0).coerceIn(-1, (numberOfPresets - 1).coerceAtLeast(0))
            var bands = (0 until numberOfBands).map { eq.getBandLevel(it.toShort()).toInt() }
            if (savedPreset >= 0) {
                runCatching {
                    eq.usePreset(savedPreset.toShort())
                    bands = (0 until numberOfBands).map { eq.getBandLevel(it.toShort()).toInt() }
                }
            } else {
                val saved = prefs.getString(KEY_BANDS, null)
                if (!saved.isNullOrBlank()) {
                    val parsed = saved.split(',').mapNotNull { it.trim().toIntOrNull() }
                    if (parsed.size == numberOfBands) bands = parsed
                }
                bands.forEachIndexed { index, level ->
                    runCatching { eq.setBandLevel(index.toShort(), level.toShort()) }
                }
            }
            val enabled = prefs.getBoolean(KEY_ENABLED, false)
            val bassEnabled = prefs.getBoolean(KEY_BASS_ENABLED, false)
            val bassStrength = prefs.getInt(KEY_BASS_STRENGTH, 0)
            val bass = runCatching { BassBoost(0, sessionId) }.getOrNull()
            bassBoost = bass
            val bassSupported = bass != null && runCatching { bass.strengthSupported }.getOrDefault(false)
            _state.value = EqualizerState(
                available = true,
                enabled = enabled,
                preset = savedPreset,
                presets = presets,
                bandLevels = bands,
                minLevel = range[0].toInt(),
                maxLevel = range[1].toInt(),
                centerFreqsHz = freqs,
                bassSupported = bassSupported,
                bassEnabled = bassEnabled,
                bassStrength = bassStrength
            )
            apply()
        } catch (_: Throwable) {
            runCatching { equalizer?.release() }
            runCatching { bassBoost?.release() }
            equalizer = null
            bassBoost = null
            _state.value = EqualizerState(available = false)
        }
    }

    private fun apply() {
        val state = _state.value
        val eq = equalizer ?: return
        val bass = bassBoost
        runCatching {
            if (state.enabled) {
                state.bandLevels.forEachIndexed { index, level ->
                    eq.setBandLevel(index.toShort(), level.toShort())
                }
                eq.enabled = true
            } else {
                eq.enabled = false
            }
        }
        runCatching {
            if (state.bassSupported && bass != null) {
                if (state.enabled && state.bassEnabled) {
                    bass.setStrength(state.bassStrength.toShort())
                    bass.enabled = true
                } else {
                    bass.enabled = false
                }
            }
        }
    }

    private fun persist() {
        val state = _state.value
        prefs.edit()
            .putBoolean(KEY_ENABLED, state.enabled)
            .putInt(KEY_PRESET, state.preset)
            .putString(KEY_BANDS, state.bandLevels.joinToString(","))
            .putBoolean(KEY_BASS_ENABLED, state.bassEnabled)
            .putInt(KEY_BASS_STRENGTH, state.bassStrength)
            .apply()
    }

    fun setEnabled(value: Boolean) {
        _state.update { it.copy(enabled = value) }
        apply()
        persist()
    }

    fun setPreset(index: Int) {
        val eq = equalizer ?: return
        val state = _state.value
        if (index < 0 || index >= state.presets.size) return
        runCatching { eq.usePreset(index.toShort()) }
        val bands = state.bandLevels.indices.map { band ->
            runCatching { eq.getBandLevel(band.toShort()).toInt() }.getOrDefault(state.bandLevels[band])
        }
        _state.update { it.copy(preset = index, bandLevels = bands) }
        apply()
        persist()
    }

    fun setBandLevel(band: Int, level: Int) {
        val state = _state.value
        if (band !in state.bandLevels.indices) return
        val clamped = level.coerceIn(state.minLevel, state.maxLevel)
        val bands = state.bandLevels.toMutableList()
        bands[band] = clamped
        _state.update { it.copy(preset = -1, bandLevels = bands) }
        apply()
        persist()
    }

    fun setBassEnabled(value: Boolean) {
        _state.update { it.copy(bassEnabled = value) }
        apply()
        persist()
    }

    fun setBassStrength(strength: Int) {
        val max = 1000
        _state.update { it.copy(bassStrength = strength.coerceIn(0, max)) }
        apply()
        persist()
    }

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PRESET = "preset"
        private const val KEY_BANDS = "bands"
        private const val KEY_BASS_ENABLED = "bass_enabled"
        private const val KEY_BASS_STRENGTH = "bass_strength"
    }
}
