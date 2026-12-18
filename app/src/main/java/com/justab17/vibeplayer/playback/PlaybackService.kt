package com.justab17.vibeplayer.playback

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
 * (which drives the notification and lock-screen controls), the equalizer
 * and the sleep timer. The UI talks to it through a MediaController, and
 * sends equalizer / sleep-timer commands as intents.
 *
 * TODO (v0.2): floating window player. Not implemented, not faked.
 * TODO (v0.2): video-to-MP3 conversion with FFmpeg. Not implemented.
 */
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_SET_EQ = "com.justab17.vibeplayer.SET_EQ"
        const val ACTION_SET_SLEEP = "com.justab17.vibeplayer.SET_SLEEP"
        const val EXTRA_EQ_ENABLED = "eq_enabled"
        const val EXTRA_EQ_PRESET = "eq_preset"
        const val EXTRA_BASS_BOOST = "bass_boost"
        const val EXTRA_SLEEP_MINUTES = "sleep_minutes"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val equalizerManager = EqualizerManager()
    private lateinit var sleepTimer: SleepTimer
    private lateinit var prefs: UserPrefs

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
        })
        serviceScope.launch {
            equalizerManager.setEnabled(prefs.eqEnabled.first())
            equalizerManager.applyPreset(prefs.eqPreset.first())
            equalizerManager.setBassBoost(prefs.bassBoost.first())
            equalizerManager.attach(player.audioSessionId)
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
                equalizerManager.setEnabled(enabled)
                runCatching { EqualizerPreset.valueOf(presetName ?: "NORMAL") }
                    .onSuccess { equalizerManager.applyPreset(it) }
                equalizerManager.setBassBoost(bass)
            }
            ACTION_SET_SLEEP -> {
                val minutes = intent.getIntExtra(EXTRA_SLEEP_MINUTES, 0)
                sleepTimer.start(minutes) { player.pause() }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        equalizerManager.release()
        sleepTimer.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
