package com.justab17.vibeplayer.playback

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.justab17.vibeplayer.R

/**
 * Small draggable overlay player shown over other apps while music plays.
 *
 * It is a plain-View overlay (not Compose) because it lives in the
 * [PlaybackService] process, outside any Activity: a [WindowManager] view
 * needs no Activity and no lifecycle. It only ever appears when the user
 * turned it on in Settings *and* the system "Display over other apps"
 * permission is granted — [show] silently does nothing otherwise.
 *
 * The overlay never owns playback: play/pause and next are forwarded to
 * the ExoPlayer in [PlaybackService], and tapping the overlay (not a
 * button) re-opens the app's full player. Closing it hides it until the
 * next track starts or playback is toggled; the Settings toggle stays on.
 */
class FloatingWindowManager(
    private val context: Context,
    private val onPlayPause: () -> Unit,
    private val onNext: () -> Unit,
    private val onClose: () -> Unit,
    private val onOpenApp: () -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var rootView: LinearLayout? = null
    private var titleView: TextView? = null
    private var playPauseButton: ImageButton? = null
    private var params: WindowManager.LayoutParams? = null

    val isShowing: Boolean get() = rootView != null

    fun show() {
        if (rootView != null) return
        if (!Settings.canDrawOverlays(context)) return
        val layout = buildView()
        val layoutParams = WindowManager.LayoutParams(
            dpToPx(WIDTH_DP),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(16)
            y = dpToPx(120)
        }
        runCatching { windowManager.addView(layout, layoutParams) }
            .onSuccess {
                rootView = layout
                params = layoutParams
            }
    }

    fun hide() {
        val view = rootView ?: return
        runCatching { windowManager.removeView(view) }
        rootView = null
        titleView = null
        playPauseButton = null
        params = null
    }

    /** Updates the title and play/pause icon; a no-op while hidden. */
    fun update(title: String, isPlaying: Boolean) {
        titleView?.text = title.ifBlank { "Vibe Player" }
        playPauseButton?.setImageResource(
            if (isPlaying) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play,
        )
    }

    private fun buildView(): LinearLayout {
        val density = context.resources.displayMetrics.density
        val padding = (12 * density).toInt()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.floating_window_bg)
            setPadding(padding, (8 * density).toInt(), padding, (8 * density).toInt())
            gravity = Gravity.CENTER_VERTICAL
        }

        val closeButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            contentDescription = "Close floating player"
            setOnClickListener { onClose() }
        }
        val title = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val playPause = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_media_play)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            contentDescription = "Play or pause"
            setOnClickListener { onPlayPause() }
        }
        val nextButton = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_media_next)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            contentDescription = "Next track"
            setOnClickListener { onNext() }
        }

        titleView = title
        playPauseButton = playPause
        layout.addView(closeButton)
        layout.addView(title)
        layout.addView(playPause)
        layout.addView(nextButton)
        layout.setOnTouchListener(DragTouchListener())
        return layout
    }

    /**
     * Drags the overlay with the finger; a tap that barely moves (under
     * 10dp and under 300ms) counts as a tap and re-opens the full player.
     */
    private inner class DragTouchListener : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var downParamsX = 0
        private var downParamsY = 0
        private var downTime = 0L
        private var moved = false
        private val slopPx = dpToPx(TAP_SLOP_DP)

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val layoutParams = params ?: return false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downParamsX = layoutParams.x
                    downParamsY = layoutParams.y
                    downTime = event.eventTime
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!moved && (kotlin.math.abs(dx) > slopPx || kotlin.math.abs(dy) > slopPx)) {
                        moved = true
                    }
                    if (moved) {
                        layoutParams.x = downParamsX + dx
                        layoutParams.y = downParamsY + dy
                        runCatching { windowManager.updateViewLayout(view, layoutParams) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && event.eventTime - downTime < TAP_TIMEOUT_MS) {
                        view.performClick()
                        onOpenApp()
                    }
                    return true
                }
                else -> return false
            }
        }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics,
        ).toInt()

    companion object {
        private const val WIDTH_DP = 320
        private const val TAP_SLOP_DP = 10
        private const val TAP_TIMEOUT_MS = 300L

        /** Intent that re-opens the app's main screen from the overlay. */
        fun openAppIntent(context: Context): Intent? =
            context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
