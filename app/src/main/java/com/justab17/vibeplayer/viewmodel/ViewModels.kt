package com.justab17.vibeplayer.viewmodel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.justab17.vibeplayer.data.model.Playlist
import com.justab17.vibeplayer.data.model.RepeatMode
import com.justab17.vibeplayer.data.model.Track
import com.justab17.vibeplayer.data.model.VideoFile
import com.justab17.vibeplayer.data.prefs.UserPrefs
import com.justab17.vibeplayer.data.repo.Library
import com.justab17.vibeplayer.data.repo.LibraryRepository
import com.justab17.vibeplayer.data.repo.PlaylistRepository
import com.justab17.vibeplayer.playback.AudioExtractor
import com.justab17.vibeplayer.playback.EqualizerPreset
import com.justab17.vibeplayer.playback.ExtractionResult
import com.justab17.vibeplayer.playback.LyricsReader
import com.justab17.vibeplayer.playback.PlaybackService
import com.justab17.vibeplayer.playback.toMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryViewModel(
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    fun scan() {
        viewModelScope.launch {
            _scanning.value = true
            _library.value = repository.scan()
            _scanning.value = false
        }
    }

    fun tracksForArtist(name: String): List<Track> =
        _library.value.tracks.filter { it.artist == name }

    fun tracksForAlbum(albumId: Long): List<Track> =
        _library.value.tracks.filter { it.albumId == albumId }

    fun tracksForGenre(name: String): List<Track> =
        _library.value.tracks.filter { it.genre == name }

    fun tracksForFolder(path: String): List<Track> =
        _library.value.tracks.filter { it.folderPath == path }
}

class PlaylistViewModel(
    private val repository: PlaylistRepository,
) : ViewModel() {
    val playlists = repository.observePlaylists()

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch { repository.deletePlaylist(playlist) }
    }

    fun addTrack(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.addTrack(playlistId, trackId) }
    }

    fun removeTrack(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.removeTrack(playlistId, trackId) }
    }

    fun trackIds(playlistId: Long) = repository.observeTrackIds(playlistId)
}

data class NowPlaying(
    val title: String = "",
    val artist: String = "",
    val albumArtUri: android.net.Uri? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isVideo: Boolean = false,
    val shuffleOn: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
)

/**
 * Connects to [PlaybackService] through a MediaController and exposes
 * playback state to Compose. The queue is built from library entries
 * here, in [playTracks] / [playVideos].
 */
class PlayerViewModel(
    private val context: Context,
    private val lyricsReader: LyricsReader,
    private val prefs: UserPrefs,
) : ViewModel() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionJob: Job? = null

    private val _nowPlaying = MutableStateFlow(NowPlaying())
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying.asStateFlow()
    private val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics.asStateFlow()
    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()
    private val _controller = MutableStateFlow<MediaController?>(null)
    /** Exposed so the video PlayerView can attach to the same controller. */
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    fun connect() {
        if (controllerFuture != null) return
        val future = MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, PlaybackService::class.java)),
        ).buildAsync()
        controllerFuture = future
        future.addListener({
            controller = future.get()
            _controller.value = controller
            controller?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _nowPlaying.value = _nowPlaying.value.copy(isPlaying = isPlaying)
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    refreshNowPlaying()
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    _nowPlaying.value = _nowPlaying.value.copy(shuffleOn = shuffleModeEnabled)
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    _nowPlaying.value = _nowPlaying.value.copy(
                        repeatMode = when (repeatMode) {
                            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                            else -> RepeatMode.OFF
                        },
                    )
                }
            })
            refreshNowPlaying()
            startPositionPolling()
        }, MoreExecutors.directExecutor())
    }

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = viewModelScope.launch {
            while (true) {
                controller?.let { c ->
                    _nowPlaying.value = _nowPlaying.value.copy(
                        positionMs = c.currentPosition.coerceAtLeast(0),
                        durationMs = c.duration.takeIf { it > 0 } ?: _nowPlaying.value.durationMs,
                        isPlaying = c.isPlaying,
                    )
                }
                delay(500)
            }
        }
    }

    private fun refreshNowPlaying() {
        val c = controller ?: return
        val metadata = c.mediaMetadata
        _nowPlaying.value = _nowPlaying.value.copy(
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString().orEmpty(),
            albumArtUri = metadata.artworkUri,
            durationMs = c.duration.takeIf { it > 0 } ?: 0L,
            isPlaying = c.isPlaying,
            isVideo = c.currentMediaItem?.mediaId?.startsWith("video:") == true,
        )
    }

    fun playTracks(tracks: List<Track>, startIndex: Int) {
        val c = controller ?: return
        _currentTrack.value = tracks.getOrNull(startIndex)
        c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex, 0)
        c.prepare()
        c.play()
        loadLyrics(tracks.getOrNull(startIndex))
    }

    fun playVideos(videos: List<VideoFile>, startIndex: Int) {
        val c = controller ?: return
        _currentTrack.value = null
        c.setMediaItems(videos.map { it.toMediaItem() }, startIndex, 0)
        c.prepare()
        c.play()
    }

    fun playPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() = controller?.seekToNextMediaItem()
    fun previous() = controller?.seekToPreviousMediaItem()
    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs)

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setSleepTimer(minutes: Int) {
        viewModelScope.launch { prefs.setSleepMinutes(minutes) }
        context.startService(
            Intent(context, PlaybackService::class.java).apply {
                action = PlaybackService.ACTION_SET_SLEEP
                putExtra(PlaybackService.EXTRA_SLEEP_MINUTES, minutes)
            },
        )
    }

    /**
     * Turns the floating window player on or off. The preference is
     * persisted; the service only shows the overlay when the system
     * "Display over other apps" permission is also granted.
     */
    fun setFloatingWindow(enabled: Boolean) {
        viewModelScope.launch { prefs.setFloatingWindow(enabled) }
        context.startService(
            Intent(context, PlaybackService::class.java).apply {
                action = PlaybackService.ACTION_SET_FLOATING
                putExtra(PlaybackService.EXTRA_FLOATING_ENABLED, enabled)
            },
        )
    }

    private fun loadLyrics(track: Track?) {
        _lyrics.value = null
        if (track == null) return
        viewModelScope.launch(Dispatchers.IO) {
            val text = lyricsReader.readLyrics(track.contentUri)
            withContext(Dispatchers.Main) { _lyrics.value = text }
        }
    }

    override fun onCleared() {
        positionJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}

class EqualizerViewModel(
    private val context: Context,
    private val prefs: UserPrefs,
) : ViewModel() {
    val eqEnabled = prefs.eqEnabled
    val eqPreset = prefs.eqPreset
    val bassBoost = prefs.bassBoost
    /** The 5 persisted custom band levels (dB), for the CUSTOM preset. */
    val customLevels = prefs.customLevels

    /** Typical centre frequencies (Hz) of the 5 bands, for slider labels. */
    val bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000)

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setEqEnabled(enabled)
            sendToService(enabled, prefs.eqPreset.first(), prefs.bassBoost.first())
        }
    }

    fun setPreset(preset: EqualizerPreset) {
        viewModelScope.launch {
            val levels = if (preset == EqualizerPreset.CUSTOM) {
                prefs.customLevels.first()
            } else {
                preset.levelsDb
            }
            prefs.setEqPreset(preset, levels)
            sendToService(prefs.eqEnabled.first(), preset, prefs.bassBoost.first(), levels)
        }
    }

    /**
     * Moves one band slider (-15..15 dB). This switches the active preset
     * to CUSTOM and persists the new levels, so they survive restarts.
     */
    fun setBandLevel(index: Int, levelDb: Float) {
        viewModelScope.launch {
            // Start from the active preset's levels, so moving a slider
            // while Rock (say) is selected keeps Rock's other bands.
            val currentPreset = prefs.eqPreset.first()
            val base = if (currentPreset == EqualizerPreset.CUSTOM) {
                prefs.customLevels.first()
            } else {
                currentPreset.levelsDb
            }
            val levels = base.toMutableList()
            while (levels.size <= index) levels += 0f
            levels[index] = levelDb.coerceIn(-15f, 15f)
            prefs.setEqPreset(EqualizerPreset.CUSTOM, levels)
            sendToService(prefs.eqEnabled.first(), EqualizerPreset.CUSTOM, prefs.bassBoost.first(), levels)
        }
    }

    /** Resets the bands to a built-in preset (Normal by default). */
    fun resetToPreset(preset: EqualizerPreset = EqualizerPreset.NORMAL) {
        setPreset(preset)
    }

    fun setBassBoost(strength: Int) {
        viewModelScope.launch {
            prefs.setBassBoost(strength)
            val preset = prefs.eqPreset.first()
            val levels = if (preset == EqualizerPreset.CUSTOM) prefs.customLevels.first() else null
            sendToService(prefs.eqEnabled.first(), preset, strength, levels)
        }
    }

    private suspend fun sendToService(
        enabled: Boolean,
        preset: EqualizerPreset,
        bass: Int,
        customLevels: List<Float>? = null,
    ) {
        withContext(Dispatchers.Main) {
            context.startService(
                Intent(context, PlaybackService::class.java).apply {
                    action = PlaybackService.ACTION_SET_EQ
                    putExtra(PlaybackService.EXTRA_EQ_ENABLED, enabled)
                    putExtra(PlaybackService.EXTRA_EQ_PRESET, preset.name)
                    putExtra(PlaybackService.EXTRA_BASS_BOOST, bass)
                    if (preset == EqualizerPreset.CUSTOM && customLevels != null) {
                        putExtra(
                            PlaybackService.EXTRA_EQ_CUSTOM_LEVELS,
                            customLevels.toFloatArray(),
                        )
                    }
                },
            )
        }
    }
}

/** State of one video-to-audio extraction, shown in the library. */
sealed interface ExtractionState {
    data object Idle : ExtractionState
    data class Running(val progress: Float) : ExtractionState
    data class Done(val fileName: String, val formatLabel: String) : ExtractionState
    data class Error(val message: String) : ExtractionState
}

/**
 * Extracts the audio track from a video file (see AudioExtractor) and
 * reports progress. The library rescans after a successful extraction
 * so the new file shows up under Songs.
 */
class ExtractionViewModel(
    private val context: Context,
) : ViewModel() {
    private val _state = MutableStateFlow<ExtractionState>(ExtractionState.Idle)
    val state: StateFlow<ExtractionState> = _state.asStateFlow()
    private var job: Job? = null

    fun extract(video: VideoFile) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = ExtractionState.Running(0f)
            val result = AudioExtractor(context)
                .extract(video.contentUri, video.title) { progress ->
                    _state.value = ExtractionState.Running(progress.coerceIn(0f, 1f))
                }
            // If the user dismissed mid-extraction, don't overwrite Idle
            // with a stale result.
            ensureActive()
            _state.value = when (result) {
                is ExtractionResult.Success ->
                    ExtractionState.Done(result.displayName, result.formatLabel)
                is ExtractionResult.Failure ->
                    ExtractionState.Error(result.reason)
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        _state.value = ExtractionState.Idle
    }
}

class VibeViewModelFactory(
    private val app: com.justab17.vibeplayer.VibePlayerApp,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        LibraryViewModel::class.java -> LibraryViewModel(app.libraryRepository) as T
        PlaylistViewModel::class.java -> PlaylistViewModel(app.playlistRepository) as T
        PlayerViewModel::class.java -> PlayerViewModel(app, app.lyricsReader, app.userPrefs) as T
        EqualizerViewModel::class.java -> EqualizerViewModel(app, app.userPrefs) as T
        ExtractionViewModel::class.java -> ExtractionViewModel(app) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
