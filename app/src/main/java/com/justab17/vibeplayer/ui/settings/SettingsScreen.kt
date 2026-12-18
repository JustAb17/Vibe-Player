package com.justab17.vibeplayer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.R
import com.justab17.vibeplayer.data.prefs.UserPrefs
import com.justab17.vibeplayer.viewmodel.PlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    userPrefs: UserPrefs,
    playerViewModel: PlayerViewModel,
    scope: CoroutineScope,
) {
    val darkTheme by userPrefs.darkTheme.collectAsState(initial = false)
    val sleepMinutes by userPrefs.sleepMinutes.collectAsState(initial = 0)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.dark_theme))
            Switch(
                checked = darkTheme,
                onCheckedChange = { scope.launch { userPrefs.setDarkTheme(it) } },
            )
        }
        Text(stringResource(R.string.sleep_timer))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 15, 30, 45, 60).forEach { minutes ->
                FilterChip(
                    selected = sleepMinutes == minutes,
                    onClick = { playerViewModel.setSleepTimer(minutes) },
                    label = { Text(if (minutes == 0) "Off" else "$minutes min") },
                )
            }
        }
        Text("Vibe Player 0.1.0 — offline player. No account, no streaming, no ads in v0.1.")
        Text("TODO (v0.2): floating window player, video-to-MP3 conversion with FFmpeg.")
    }
}
