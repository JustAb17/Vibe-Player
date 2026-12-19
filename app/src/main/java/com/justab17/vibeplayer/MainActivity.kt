package com.justab17.vibeplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.justab17.vibeplayer.ui.equalizer.EqualizerScreen
import com.justab17.vibeplayer.ui.library.LibraryScreen
import com.justab17.vibeplayer.ui.lyrics.LyricsScreen
import com.justab17.vibeplayer.ui.player.MiniPlayer
import com.justab17.vibeplayer.ui.player.PlayerScreen
import com.justab17.vibeplayer.ui.playlists.PlaylistsScreen
import com.justab17.vibeplayer.ui.settings.SettingsScreen
import com.justab17.vibeplayer.ui.theme.VibePlayerTheme
import com.justab17.vibeplayer.viewmodel.EqualizerViewModel
import com.justab17.vibeplayer.viewmodel.ExtractionViewModel
import com.justab17.vibeplayer.viewmodel.LibraryViewModel
import com.justab17.vibeplayer.viewmodel.PlayerViewModel
import com.justab17.vibeplayer.viewmodel.PlaylistViewModel
import com.justab17.vibeplayer.viewmodel.VibeViewModelFactory

object Routes {
    const val LIBRARY = "library"
    const val PLAYLISTS = "playlists"
    const val PLAYER = "player"
    const val EQUALIZER = "equalizer"
    const val LYRICS = "lyrics"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) {
            // Permission granted: the LibraryViewModel scan is triggered from
            // the composable below via the hasPermission state.
            hasPermissionState.value = hasMediaPermission()
        }
    }

    // Updated by the permission launcher; read by the composable.
    private val hasPermissionState = mutableStateOf(false)

    private fun mediaPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun hasMediaPermission(): Boolean =
        mediaPermissions().any {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as VibePlayerApp
        val factory = VibeViewModelFactory(app)
        hasPermissionState.value = hasMediaPermission()
        setContent {
            val darkTheme by app.userPrefs.darkTheme.collectAsState(initial = false)
            val scope = rememberCoroutineScope()
            VibePlayerTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                val libraryViewModel: LibraryViewModel = viewModel(factory = factory)
                val playlistViewModel: PlaylistViewModel = viewModel(factory = factory)
                val playerViewModel: PlayerViewModel = viewModel(factory = factory)
                val equalizerViewModel: EqualizerViewModel = viewModel(factory = factory)
                val extractionViewModel: ExtractionViewModel = viewModel(factory = factory)
                var currentRoute by remember { mutableStateOf(Routes.LIBRARY) }

                // Connect to the playback service once, and scan when allowed.
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    playerViewModel.connect()
                    if (hasPermissionState.value) libraryViewModel.scan()
                }
                androidx.compose.runtime.LaunchedEffect(hasPermissionState.value) {
                    if (hasPermissionState.value) libraryViewModel.scan()
                }

                Scaffold(
                    bottomBar = {
                        Column {
                            MiniPlayer(playerViewModel) {
                                navController.navigate(Routes.PLAYER)
                                currentRoute = Routes.PLAYER
                            }
                            NavigationBar {
                                NavigationBarItem(
                                    selected = currentRoute == Routes.LIBRARY,
                                    onClick = { navController.navigate(Routes.LIBRARY); currentRoute = Routes.LIBRARY },
                                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                                    label = { Text("Library") },
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Routes.PLAYLISTS,
                                    onClick = { navController.navigate(Routes.PLAYLISTS); currentRoute = Routes.PLAYLISTS },
                                    icon = { Icon(Icons.Default.PlaylistPlay, contentDescription = null) },
                                    label = { Text("Playlists") },
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Routes.PLAYER,
                                    onClick = { navController.navigate(Routes.PLAYER); currentRoute = Routes.PLAYER },
                                    icon = { Icon(Icons.Default.PlayCircle, contentDescription = null) },
                                    label = { Text("Player") },
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Routes.EQUALIZER,
                                    onClick = { navController.navigate(Routes.EQUALIZER); currentRoute = Routes.EQUALIZER },
                                    icon = { Icon(Icons.Default.Equalizer, contentDescription = null) },
                                    label = { Text("EQ") },
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Routes.SETTINGS,
                                    onClick = { navController.navigate(Routes.SETTINGS); currentRoute = Routes.SETTINGS },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text("Settings") },
                                )
                            }
                        }
                    },
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.LIBRARY,
                        modifier = Modifier.fillMaxSize().padding(padding),
                    ) {
                        composable(Routes.LIBRARY) {
                            LibraryScreen(
                                libraryViewModel = libraryViewModel,
                                playerViewModel = playerViewModel,
                                playlistViewModel = playlistViewModel,
                                extractionViewModel = extractionViewModel,
                                hasPermission = hasPermissionState.value,
                                onRequestPermission = { permissionLauncher.launch(mediaPermissions()) },
                                onOpenPlayer = {
                                    navController.navigate(Routes.PLAYER)
                                    currentRoute = Routes.PLAYER
                                },
                            )
                        }
                        composable(Routes.PLAYLISTS) {
                            PlaylistsScreen(playlistViewModel, libraryViewModel, playerViewModel)
                        }
                        composable(Routes.PLAYER) {
                            PlayerScreen(
                                playerViewModel = playerViewModel,
                                onOpenEqualizer = {
                                    navController.navigate(Routes.EQUALIZER)
                                    currentRoute = Routes.EQUALIZER
                                },
                                onOpenLyrics = {
                                    navController.navigate(Routes.LYRICS)
                                    currentRoute = Routes.PLAYER
                                },
                            )
                        }
                        composable(Routes.EQUALIZER) { EqualizerScreen(equalizerViewModel) }
                        composable(Routes.LYRICS) { LyricsScreen(playerViewModel) }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(app.userPrefs, playerViewModel, scope)
                        }
                    }
                }
            }
        }
    }
}
