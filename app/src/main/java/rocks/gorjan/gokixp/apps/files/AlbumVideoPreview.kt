package rocks.gorjan.gokixp.apps.files

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.media.MediaPlayer
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Toast
import android.widget.VideoView
import rocks.gorjan.gokixp.R
import java.io.File

/** A video page owns a player only after the user presses Play. */
internal class AlbumVideoPreview(
    context: Context,
    private val file: File,
    private val poster: ImageView,
    accent: Int
) : FrameLayout(context) {
    private val stage = FrameLayout(context)
    private val play = ImageButton(context)
    private val seek = SeekBar(context)
    private var player: VideoView? = null
    private var prepared = false
    private var wantsPlay = false
    private var scrubbing = false
    private var position = 0

    private val tick = object : Runnable {
        override fun run() {
            val view = player ?: return
            if (!scrubbing && prepared) seek.progress = view.currentPosition
            if (wantsPlay) postDelayed(this, 250)
        }
    }

    init {
        val controlsHeight = dp(52)
        addView(stage, LayoutParams(-1, -1).apply { bottomMargin = controlsHeight })
        stage.addView(poster, LayoutParams(-1, -1))
        stage.setOnClickListener { togglePlayback() }
        val controls = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(12), 0)
        }
        play.setBackgroundColor(Color.TRANSPARENT)
        play.imageTintList = ColorStateList.valueOf(Color.WHITE)
        play.setOnClickListener { togglePlayback() }
        controls.addView(play, LinearLayout.LayoutParams(dp(52), -1))
        seek.contentDescription = context.getString(R.string.album_seek)
        seek.progressTintList = ColorStateList.valueOf(accent)
        seek.thumbTintList = ColorStateList.valueOf(accent)
        seek.progressBackgroundTintList = ColorStateList.valueOf(Color.DKGRAY)
        seek.isEnabled = false
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) {
                scrubbing = true
                bar.parent.requestDisallowInterceptTouchEvent(true)
            }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (fromUser) {
                    position = value
                    if (!scrubbing && prepared) player?.seekTo(value)
                }
            }
            override fun onStopTrackingTouch(bar: SeekBar) {
                scrubbing = false
                if (prepared) player?.seekTo(position)
                bar.parent.requestDisallowInterceptTouchEvent(false)
            }
        })
        controls.addView(seek, LinearLayout.LayoutParams(0, -1, 1f))
        addView(controls, LayoutParams(-1, controlsHeight, Gravity.BOTTOM))
        updateButton()
    }

    private fun togglePlayback() {
        if (wantsPlay) {
            pause()
            return
        }
        wantsPlay = true
        updateButton()
        val existing = player
        if (existing != null) {
            if (prepared) existing.start()
            removeCallbacks(tick)
            post(tick)
            return
        }
        val view = VideoView(context)
        player = view
        stage.addView(view, 0, LayoutParams(-1, -1, Gravity.CENTER))
        view.setOnPreparedListener {
            if (player !== view) return@setOnPreparedListener
            prepared = true
            seek.max = view.duration.coerceAtLeast(1)
            seek.isEnabled = view.duration > 0
            if (position > 0) view.seekTo(position)
            if (wantsPlay && isShown && hasWindowFocus()) {
                view.start()
                post(tick)
            } else pause()
        }
        view.setOnInfoListener { _, what, _ ->
            if (player === view && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                poster.visibility = View.INVISIBLE
            }
            false
        }
        view.setOnCompletionListener {
            if (player === view) {
                stop()
                position = 0
                seek.progress = 0
            }
        }
        view.setOnErrorListener { _, _, _ ->
            if (player === view) {
                stop()
                Toast.makeText(context, R.string.album_video_error, Toast.LENGTH_LONG).show()
            }
            true
        }
        view.setVideoPath(file.absolutePath)
    }

    private fun updateButton() {
        play.setImageResource(if (wantsPlay) R.drawable.wp81_media_pause else R.drawable.wp81_media_play)
        play.contentDescription = context.getString(if (wantsPlay) R.string.album_pause else R.string.album_play)
    }

    fun pause() {
        wantsPlay = false
        if (prepared) player?.pause()
        removeCallbacks(tick)
        updateButton()
    }

    fun stop() {
        val view = player ?: return
        if (prepared && !scrubbing) position = view.currentPosition
        player = null
        prepared = false
        wantsPlay = false
        scrubbing = false
        removeCallbacks(tick)
        view.stopPlayback()
        stage.removeView(view)
        poster.visibility = View.VISIBLE
        updateButton()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (!isVisible) stop()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) stop()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
