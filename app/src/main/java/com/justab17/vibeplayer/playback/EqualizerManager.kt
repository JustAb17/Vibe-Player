package com.justab17.vibeplayer.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer

/**
 * Equalizer presets, in millibels (-1500..1500) per band, for a 5-band
 * equalizer. Devices report their own band count; levels are truncated or
 * padded with 0 to match, so presets work on 3-, 5- and 7-band hardware.
 */
enum class EqualizerPreset(val displayName: String, val levelsDb: List<Float>) {
    NORMAL("Normal", listOf(0f, 0f, 0f, 0f, 0f)),
    POP("Pop", listOf(-1.5f, 2f, 4f, 2f, -1f)),
    ROCK("Rock", listOf(4f, 2.5f, -2f, 2f, 4.5f)),
    JAZZ("Jazz", listOf(3f, 2f, 0f, 2f, 3.5f)),
    CLASSICAL("Classical", listOf(3.5f, 2f, 0f, 2f, 3f)),
    DANCE("Dance", listOf(4.5f, 2f, 0f, 2.5f, 4f)),
    /**
     * User-adjusted bands. Its [levelsDb] is only a starting point (flat);
     * the real levels live in [EqualizerManager.customLevels] and are
     * persisted in DataStore by the ViewModel. Moving any band slider
     * switches the active preset to CUSTOM.
     */
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f)),
}

/**
 * Wraps Android's [Equalizer] and [BassBoost] effects, attached to the
 * ExoPlayer audio session. Call [attach] whenever the session id changes;
 * call [release] when the player is released. All calls are safe no-ops
 * if the device has no equalizer support.
 */
class EqualizerManager {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var enabled: Boolean = false
    private var preset: EqualizerPreset = EqualizerPreset.NORMAL
    private var customLevels: List<Float>? = null
    private var bassStrength: Int = 0

    val bandCount: Int get() = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)

    /** True when the user has moved a band slider (preset is CUSTOM). */
    val isCustom: Boolean get() = preset == EqualizerPreset.CUSTOM

    /** The persisted custom levels, or null when a built-in preset is active. */
    val customLevelsDb: List<Float>? get() = customLevels

    /** Typical centre frequencies (Hz) of a 5-band equalizer, for UI labels. */
    val typicalFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000)

    fun bandFrequenciesHz(): List<Int> = runCatching {
        val eq = equalizer ?: return emptyList()
        (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()).toInt() / 1000 }
    }.getOrDefault(emptyList())

    fun attach(audioSessionId: Int) {
        if (audioSessionId == 0) return
        release()
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = this@EqualizerManager.enabled }
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = this@EqualizerManager.enabled }
            applyPreset(preset, customLevels)
            setBassBoost(bassStrength)
        }
    }

    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
        }
    }

    fun applyPreset(preset: EqualizerPreset, customLevels: List<Float>? = null) {
        this.preset = preset
        this.customLevels = customLevels
        val eq = equalizer ?: return
        val levels = customLevels ?: preset.levelsDb
        runCatching {
            val bands = eq.numberOfBands.toInt()
            for (i in 0 until bands) {
                val db = levels.getOrElse(i) { 0f }
                // Equalizer band levels are in millibels.
                eq.setBandLevel(i.toShort(), (db * 100).toInt().coerceIn(-1500, 1500).toShort())
            }
        }
    }

    /**
     * Sets one band level (dB, -15..15). This switches the active preset
     * to CUSTOM and remembers the levels, so [attach] re-applies them
     * when the audio session changes.
     */
    fun setBandLevel(index: Int, levelDb: Float) {
        val current = (customLevels ?: preset.levelsDb).toMutableList()
        while (current.size <= index) current += 0f
        current[index] = levelDb.coerceIn(-15f, 15f)
        customLevels = current
        preset = EqualizerPreset.CUSTOM
        runCatching {
            equalizer?.setBandLevel(index.toShort(), (levelDb * 100).toInt().coerceIn(-1500, 1500).toShort())
        }
    }

    /** Clears the custom levels and applies [preset] (a built-in one). */
    fun resetToPreset(preset: EqualizerPreset) {
        applyPreset(preset, null)
    }

    fun currentLevelsDb(): List<Float> {
        val eq = equalizer ?: return customLevels ?: preset.levelsDb
        return runCatching {
            (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()) / 100f }
        }.getOrDefault(customLevels ?: preset.levelsDb)
    }

    fun setBassBoost(strength: Int) {
        bassStrength = strength.coerceIn(0, 1000)
        runCatching { bassBoost?.setStrength(bassStrength.toShort()) }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }
}
