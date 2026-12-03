package rocks.gorjan.gokixp.wp81

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.core.content.ContextCompat
import rocks.gorjan.gokixp.R
import kotlin.math.roundToInt

class LockFaceActivity : Activity() {
    private lateinit var face: FrameLayout
    private var requestingUnlock = false
    private var downY = 0f
    private val preview get() = intent.getBooleanExtra(PREVIEW, false)
    private val keyguard get() = getSystemService(KeyguardManager::class.java)
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = finishAndRemoveTask()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(!preview)
        ContextCompat.registerReceiver(this, receiver, IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (!preview && !keyguard.isKeyguardLocked) {
            finishAndRemoveTask()
            return
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        face = FrameLayout(this)
        root.addView(face)
        setContentView(root)
        val accent = WP81Settings(this).getWP81Accent()
        face.background = GradientDrawable(GradientDrawable.Orientation.TR_BL, intArrayOf(accent, Color.BLACK))
        val photo = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        face.addView(photo)
        // Decode the small bundled background off the wake-up frame.
        Thread {
            val bitmap = assets.open("wallpapers/Lumia Wallpaper 1.jpg").use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
            runOnUiThread { if (!isDestroyed && !isFinishing) photo.setImageBitmap(bitmap) }
        }.start()
        face.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x14000000, 0x22000000, 0xd9000000.toInt()))
        })
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), 0, dp(28), dp(44))
        }
        face.addView(column, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val locale = resources.configuration.locales[0]
        fun clock(size: Float, short: String, long: String) = TextClock(this).apply {
            format12Hour = DateFormat.getBestDateTimePattern(locale, short)
            format24Hour = DateFormat.getBestDateTimePattern(locale, long)
            textSize = size
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
            setTextColor(Color.WHITE)
        }
        column.addView(clock(76f, "hm", "Hm"))
        column.addView(clock(26f, "MMMMdEEEE", "MMMMdEEEE"))
        column.addView(TextView(this).apply {
            setText(if (preview) R.string.lock_preview_swipe else R.string.lock_swipe)
            textSize = 16f
            setPadding(0, dp(24), 0, 0)
            setTextColor(Color.WHITE)
            isClickable = true
            isFocusable = true
            setOnClickListener { unlock() }
        })
    }

    // Observe the whole sheet, including drags that start on the accessible action.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!::face.isInitialized || requestingUnlock) return super.dispatchTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                face.animate().cancel()
                downY = event.rawY
            }
            MotionEvent.ACTION_MOVE -> face.translationY = (event.rawY - downY).coerceAtMost(0f) * 0.75f
            MotionEvent.ACTION_UP -> if (downY - event.rawY > dp(56)) {
                MotionEvent.obtain(event).also {
                    it.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(it)
                    it.recycle()
                }
                unlock()
                return true
            } else restoreFace()
            MotionEvent.ACTION_CANCEL -> restoreFace()
        }
        super.dispatchTouchEvent(event)
        return true
    }

    private fun unlock() {
        if (requestingUnlock) return
        requestingUnlock = true
        if (preview || !keyguard.isKeyguardLocked) {
            face.animate().translationY(-face.height.toFloat()).setDuration(170)
                .withEndAction { finishAndRemoveTask() }.start()
        } else {
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = finishAndRemoveTask()
                override fun onDismissCancelled() = restoreFace()
                override fun onDismissError() = restoreFace()
            })
        }
    }

    private fun restoreFace() {
        requestingUnlock = false
        face.animate().translationY(0f).setDuration(140).start()
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val PREVIEW = "preview"
        fun intent(context: Context, preview: Boolean) =
            Intent(context, LockFaceActivity::class.java).putExtra(PREVIEW, preview)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
