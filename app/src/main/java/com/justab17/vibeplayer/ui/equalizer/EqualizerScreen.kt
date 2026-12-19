package com.justab17.vibeplayer.ui.equalizer

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.playback.EqualizerPreset
import com.justab17.vibeplayer.viewmodel.EqualizerViewModel

private const val BAND_MIN_DB = -15f
private const val BAND_MAX_DB = 15f

private fun formatFrequencyHz(hz: Int): String =
    if (hz >= 1000) "%.1f kHz".format(hz / 1000f) else "$hz Hz"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel) {
    val enabled by viewModel.eqEnabled.collectAsState(initial = false)
    val preset by viewModel.eqPreset.collectAsState(initial = EqualizerPreset.NORMAL)
    val customLevels by viewModel.customLevels.collectAsState(initial = List(5) { 0f })
    val bass by viewModel.bassBoost.collectAsState(initial = 0)

    // The levels the sliders show: the saved custom levels when the
    // CUSTOM preset is active, otherwise the selected preset's levels.
    val shownLevels = if (preset == EqualizerPreset.CUSTOM) customLevels else preset.levelsDb

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Equalizer")
            Switch(checked = enabled, onCheckedChange = { viewModel.setEnabled(it) })
        }
        Text("Preset")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqualizerPreset.values().forEach { value ->
                FilterChip(
                    selected = preset == value,
                    onClick = { viewModel.setPreset(value) },
                    label = { Text(value.displayName) },
                )
            }
        }
        Text("Bands (dB) — move a slider to switch to the Custom preset")
        viewModel.bandFrequenciesHz.forEachIndexed { index, hz ->
            val level = shownLevels.getOrElse(index) { 0f }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Band ${index + 1} • ${formatFrequencyHz(hz)}")
                Text("%+.1f dB".format(level))
            }
            Slider(
                value = level,
                onValueChange = { viewModel.setBandLevel(index, it) },
                valueRange = BAND_MIN_DB..BAND_MAX_DB,
                // 0.5 dB steps across the 30 dB range.
                steps = 59,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            "Band frequencies are typical values for a 5-band equalizer; " +
                "your device may use slightly different centres.",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Bass boost: $bass / 1000")
            TextButton(
                onClick = { viewModel.resetToPreset(EqualizerPreset.NORMAL) },
                enabled = enabled,
            ) {
                Text("Reset bands to Normal")
            }
        }
        Slider(
            value = bass.toFloat(),
            onValueChange = { viewModel.setBassBoost(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
