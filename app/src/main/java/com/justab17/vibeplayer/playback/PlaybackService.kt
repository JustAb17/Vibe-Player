package com.justab17.vibeplayer.playback

import android.content.Intent
import android.provider.Settings
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.justab17.vibeplayer.data.prefs.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground playback service. It owns the ExoPlayer, the MediaSession
 * (which drives the notification and lock-screen controls), the equalizer,
 * the sleep timer and the floating window overlay. The UI talks to it
 * through a MediaController, and sends equalizer / sleep-timer /
 * floating-window commands as intents.
 */
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_SET_EQ = "com.justab17.vibeplayer.SET_EQ"
        const val ACTION_SET_SLEEP = "com.justab17.vibeplayer.SET_SLEEP"
        const val ACTION_SET_FLOATING = "com.justab17.vibeplayer.SET_FLOATING"
        const val EXTRA_EQ_ENABLED = "eq_enabled"
        const val EXTRA_EQ_PRESET = "eq_preset"
        /** Float array of custom band levels (dB), only for the CUSTOM preset. */
        const val EXTRA_EQ_CUSTOM_LEVELS = "eq_custom_levels"
        const val EXTRA_BASS_BOOST = "bass_boost"
        const val EXTRA_SLEEP_MINUTES = "sleep_minutes"
        const val EXTRA_FLOATING_ENABLED = "floating_enabled"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val equalizerManager = EqualizerManager()
    private lateinit var sleepTimer: SleepTimer
    private lateinit var prefs: UserPrefs
    private var floatingWindowManager: FloatingWindowManager? = null
    private var floatingWindowEnabled = false

    override fun onCreate() {
        super.onCreate()
        prefs = UserPrefs(applicationContext)
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        sleepTimer = SleepTimer(serviceScope)
        mediaSession = MediaSession.Builder(this, player).build()
        setMediaNotificationProvider(
            androidx.media3.session.DefaultMediaNotificationProvider(this),
        )
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                equalizerManager.attach(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) maybeShowFloatingWindow()
                updateFloatingWindow()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (player.isPlaying) maybeShowFloatingWindow()
                updateFloatingWindow()
            }
        })
        serviceScope.launch {
            equalizerManager.setEnabled(prefs.eqEnabled.first())
            val preset = prefs.eqPreset.first()
            val customLevels = if (preset == EqualizerPreset.CUSTOM) {
                prefs.customLevels.first()
            } else {
                null
            }
            equalizerManager.applyPreset(preset, customLevels)
            equalizerManager.setBassBoost(prefs.bassBoost.first())
            equalizerManager.attach(player.audioSessionId)
            floatingWindowEnabled = prefs.floatingWindow.first()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SET_EQ -> {
                val enabled = intent.getBooleanExtra(EXTRA_EQ_ENABLED, false)
                val presetName = intent.getStringExtra(EXTRA_EQ_PRESET)
                val bass = intent.getIntExtra(EXTRA_BASS_BOOST, 0)
                val customLevels = intent.getFloatArrayExtra(EXTRA_EQ_CUSTOM_LEVELS)?.toList()
                equalizerManager.setEnabled(enabled)
                runCatching { EqualizerPreset.valueOf(presetName ?: "NORMAL") }
                    .onSuccess { preset ->
                        if (preset == EqualizerPreset.CUSTOM && customLevels != null) {
                            equalizerManager.applyPreset(preset, customLevels)
                        } else {
                            equalizerManager.applyPreset(preset)
                        }
                    }
                equalizerManager.setBassBoost(bass)
            }
            ACTION_SET_SLEEP -> {
                val minutes = intent.getIntExtra(EXTRA_SLEEP_MINUTES, 0)
                sleepTimer.start(minutes) { player.pause() }
            }
            ACTION_SET_FLOATING -> {
                floatingWindowEnabled = intent.getBooleanExtra(EXTRA_FLOATING_ENABLED, false)
                if (floatingWindowEnabled) {
                    maybeShowFloatingWindow()
                } else {
                    hideFloatingWindow()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Shows the floating overlay if the user enabled it and the system
     * overlay permission is granted; otherwise does nothing. The overlay
     * only appears while something is playing.
     */
    private fun maybeShowFloatingWindow() {
        if (!floatingWindowEnabled) return
        if (!player.isPlaying) return
        if (!Settings.canDrawOverlays(this)) return
        if (floatingWindowManager == null) {
            floatingWindowManager = FloatingWindowManager(
                context = this,
                onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
                onNext = { player.seekToNextMediaItem() },
                onClose = { hideFloatingWindow() },
                onOpenApp = {
                    FloatingWindowManager.openAppIntent(this)?.let { startActivity(it) }
                },
            )
        }
        floatingWindowManager?.show()
        updateFloatingWindow()
    }

    private fun updateFloatingWindow() {
        val manager = floatingWindowManager ?: return
        if (!manager.isShowing) return
        val title = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty()
        manager.update(title, player.isPlaying)
    }

    private fun hideFloatingWindow() {
        floatingWindowManager?.hide()
        floatingWindowManager = null
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        hideFloatingWindow()
        equalizerManager.release()
        sleepTimer.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
