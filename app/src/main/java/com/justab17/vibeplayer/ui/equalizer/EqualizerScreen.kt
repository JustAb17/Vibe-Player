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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.playback.EqualizerPreset
import com.justab17.vibeplayer.viewmodel.EqualizerViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel) {
    val enabled by viewModel.eqEnabled.collectAsState(initial = false)
    val preset by viewModel.eqPreset.collectAsState(initial = EqualizerPreset.NORMAL)
    val bass by viewModel.bassBoost.collectAsState(initial = 0)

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
        Text("Preset levels (dB): ${preset.levelsDb.joinToString(", ")}")
        Text("Bass boost: $bass / 1000")
        Slider(
            value = bass.toFloat(),
            onValueChange = { viewModel.setBassBoost(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Band sliders are per-preset in v0.1: choosing a preset applies " +
                "its 5 band levels to the Android equalizer. Custom per-band " +
                "sliders are planned for v0.2.",
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
