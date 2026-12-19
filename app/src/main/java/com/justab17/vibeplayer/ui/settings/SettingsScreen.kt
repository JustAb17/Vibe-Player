package com.justab17.vibeplayer.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val darkTheme by userPrefs.darkTheme.collectAsState(initial = false)
    val sleepMinutes by userPrefs.sleepMinutes.collectAsState(initial = 0)
    val floatingWindow by userPrefs.floatingWindow.collectAsState(initial = false)
    // Re-read on every composition, so coming back from the system
    // permission screen shows the new state.
    val canDrawOverlays = Settings.canDrawOverlays(context)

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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Floating window player")
            Switch(
                checked = floatingWindow,
                onCheckedChange = { enabled ->
                    if (enabled && !canDrawOverlays) {
                        // The system permission is granted in system
                        // settings, not here: open that screen. The
                        // toggle stays off until the user grants it and
                        // turns it on again.
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    } else {
                        playerViewModel.setFloatingWindow(enabled)
                    }
                },
            )
        }
        if (floatingWindow && !canDrawOverlays) {
            Text(
                "Floating window is on, but the system permission is missing, " +
                    "so nothing is showing. Grant “Display over other apps” below.",
            )
        } else if (!canDrawOverlays) {
            Text(
                "Shows a small draggable player over other apps while music " +
                    "plays. Needs the “Display over other apps” permission.",
            )
        } else {
            Text(
                "A small draggable player appears over other apps while music " +
                    "plays. Tap it to return to the full player, or ✕ to hide it.",
            )
        }
        if (!canDrawOverlays) {
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            ) {
                Text("Open overlay permission settings")
            }
        }
        Text("Vibe Player 0.2.0 — offline player. No account, no streaming, no ads.")
        Text("TODO (v0.3): set a song as ringtone.")
    }
}
