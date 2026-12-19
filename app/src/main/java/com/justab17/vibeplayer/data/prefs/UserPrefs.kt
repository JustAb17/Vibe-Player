package com.justab17.vibeplayer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.justab17.vibeplayer.playback.EqualizerPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vibe_prefs")

/**
 * Persisted user settings: theme, equalizer preset and band levels, bass
 * boost, and the last sleep-timer choice. Playback state itself is not
 * persisted — the player always starts stopped.
 */
class UserPrefs(private val context: Context) {

    companion object {
        private val DARK_THEME = booleanPreferencesKey("dark_theme")
        private val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        private val EQ_PRESET = stringPreferencesKey("eq_preset")
        private val BASS_BOOST = intPreferencesKey("bass_boost")
        private val SLEEP_MINUTES = intPreferencesKey("sleep_minutes")
        private val FLOATING_WINDOW = booleanPreferencesKey("floating_window")

        fun bandKey(index: Int) = floatPreferencesKey("eq_band_$index")
    }

    val darkTheme: Flow<Boolean> = context.dataStore.data
        .map { it[DARK_THEME] ?: false }

    val eqEnabled: Flow<Boolean> = context.dataStore.data
        .map { it[EQ_ENABLED] ?: false }

    val eqPreset: Flow<EqualizerPreset> = context.dataStore.data
        .map { prefs ->
            runCatching { EqualizerPreset.valueOf(prefs[EQ_PRESET] ?: "NORMAL") }
                .getOrDefault(EqualizerPreset.NORMAL)
        }

    val bassBoost: Flow<Int> = context.dataStore.data
        .map { it[BASS_BOOST] ?: 0 }

    val sleepMinutes: Flow<Int> = context.dataStore.data
        .map { it[SLEEP_MINUTES] ?: 0 }

    val floatingWindow: Flow<Boolean> = context.dataStore.data
        .map { it[FLOATING_WINDOW] ?: false }

    fun bandLevel(index: Int): Flow<Float> = context.dataStore.data
        .map { it[bandKey(index)] ?: 0f }

    /** The 5 persisted custom band levels (dB), for the CUSTOM preset. */
    val customLevels: Flow<List<Float>> = combine(
        bandLevel(0), bandLevel(1), bandLevel(2), bandLevel(3), bandLevel(4),
    ) { levels -> levels.toList() }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[DARK_THEME] = enabled }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.dataStore.edit { it[EQ_ENABLED] = enabled }
    }

    suspend fun setEqPreset(preset: EqualizerPreset, bandLevels: List<Float>) {
        context.dataStore.edit { prefs ->
            prefs[EQ_PRESET] = preset.name
            bandLevels.forEachIndexed { index, level -> prefs[bandKey(index)] = level }
        }
    }

    suspend fun setBandLevel(index: Int, level: Float) {
        context.dataStore.edit { it[bandKey(index)] = level }
    }

    suspend fun setBassBoost(strength: Int) {
        context.dataStore.edit { it[BASS_BOOST] = strength.coerceIn(0, 1000) }
    }

    suspend fun setSleepMinutes(minutes: Int) {
        context.dataStore.edit { it[SLEEP_MINUTES] = minutes }
    }

    suspend fun setFloatingWindow(enabled: Boolean) {
        context.dataStore.edit { it[FLOATING_WINDOW] = enabled }
    }
}
