package com.justab17.vibeplayer.ui.lyrics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.justab17.vibeplayer.R
import com.justab17.vibeplayer.viewmodel.PlayerViewModel

/** Shows the embedded lyrics of the current track, or a clear no-lyrics note. */
@Composable
fun LyricsScreen(playerViewModel: PlayerViewModel) {
    val lyrics by playerViewModel.lyrics.collectAsState()
    val nowPlaying by playerViewModel.nowPlaying.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(nowPlaying.title.ifBlank { stringResource(R.string.lyrics) })
        Text(lyrics ?: stringResource(R.string.no_lyrics))
    }
}
