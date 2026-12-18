package com.justab17.vibeplayer.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Stops playback after a chosen delay. Minutes are 0 (off), 15, 30, 45 or 60.
 * The timer lives in the playback service, so it keeps running while the
 * app is in the background.
 */
class SleepTimer(private val scope: CoroutineScope) {
    private var job: Job? = null
    var minutesRemaining: Int = 0
        private set

    fun start(minutes: Int, onFinish: () -> Unit) {
        cancel()
        if (minutes <= 0) return
        minutesRemaining = minutes
        job = scope.launch {
            delay(minutes * 60_000L)
            minutesRemaining = 0
            onFinish()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        minutesRemaining = 0
    }
}
