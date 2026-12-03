package rocks.gorjan.gokixp.wp81

import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.Looper
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.view.doOnLayout
import rocks.gorjan.gokixp.NotificationListenerService
import java.lang.ref.WeakReference

/** A transient task over the app that requested the shade. SystemUI owns the pull gesture. */
class GlobalActionCenterActivity : Activity() {
    companion object {
        private const val PULL = "rocks.gorjan.gokiwp.PANEL_PULL"
        private const val DRAG_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        internal fun available(context: Context): Boolean =
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked &&
                context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(
                    ComponentName(context, NotificationListenerService::class.java))
    }

    private var source: Messenger? = null
    private var death: IBinder.DeathRecipient? = null
    private val origin = IntArray(2)
    private lateinit var panel: WP81ActionCenter
    private lateinit var media: MediaSessions
    private val main = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            if (!available(this@GlobalActionCenterActivity)) { finish(); return }
            panel.setNotifications(personalEntries())
            panel.refreshChrome()
            main.postDelayed(this, 500)
        }
    }

    private fun personalEntries() = NotificationListenerService.shade().filter { it.personal }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!available(this@GlobalActionCenterActivity)) { finish(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val palette = WP81Palette.from(WP81Settings(this))
        media = MediaSessions(this)
        panel = WP81ActionCenter(this, palette, MonochromeIconProvider(this))
        panel.setOnApplyWindowInsetsListener { view, insets ->
            @Suppress("DEPRECATION")
            view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
        if (android.os.Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        if (!palette.isDark) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        panel.setNotificationAccess(true)
        panel.onOpenChanged = { open -> if (!open) finish() }
        panel.onOpenNotification = { entry ->
            if (available(this@GlobalActionCenterActivity)) {
                val opening = entry.opening
                if (opening != null) opening.openFrom(this) { openApp(entry.packageName) }
                else openApp(entry.packageName)
            }
            finish()
        }
        panel.onDismissNotification = { if (available(this@GlobalActionCenterActivity) && it.clearable) NotificationListenerService.dismiss(it.key) }
        panel.onClearAll = { if (available(this@GlobalActionCenterActivity)) personalEntries().filter { it.clearable }.forEach { NotificationListenerService.dismiss(it.key) } }
        panel.onOpenApp = { openApp(it); finish() }
        panel.onAllSettings = {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
        panel.onMediaPlayPause = media::togglePlayPause
        panel.onMediaPrevious = media::previous
        panel.onMediaNext = media::next
        panel.onMediaSeek = media::seekTo
        setContentView(panel)
        @Suppress("DEPRECATION")
        val sender = intent.getParcelableExtra<Messenger>(PULL)
        showPanel(sender)
    }

    private fun showPanel(sender: Messenger?) {
        source = sender
        if (sender != null) window.addFlags(DRAG_FLAGS) else window.clearFlags(DRAG_FLAGS)
        panel.visibility = View.INVISIBLE
        panel.doOnLayout {
            if (isFinishing) return@doOnLayout
            if (sender == null) {
                panel.open()
                return@doOnLayout
            }
            panel.beginPull()
            val host = WeakReference(this)
            val receiver = Messenger(Handler(Looper.getMainLooper()) { message ->
                host.get()?.takeIf { it.source != null && !it.isFinishing }?.updatePull(message)
                true
            })
            val onDeath = IBinder.DeathRecipient { main.post { if (source === sender) finish() } }
            try {
                sender.binder.linkToDeath(onDeath, 0)
                death = onDeath
                sender.send(Message.obtain().apply { replyTo = receiver })
            } catch (_: RemoteException) {
                finish()
            }
        }
    }

    private fun updatePull(message: Message) {
        panel.getLocationOnScreen(origin)
        val distance = (message.arg1 - origin[1] - panel.paddingTop).coerceAtLeast(0).toFloat()
        panel.pullTo(distance)
        if (message.what == MotionEvent.ACTION_MOVE) return
        detachDrag()
        intent.removeExtra(PULL)
        window.clearFlags(DRAG_FLAGS)
        if (message.what == MotionEvent.ACTION_UP) panel.endPull(distance, message.arg2.toFloat())
        else panel.close()
    }

    private fun detachDrag() {
        death?.let { source?.binder?.unlinkToDeath(it, 0) }
        death = null
        source = null
    }

    override fun onDestroy() {
        detachDrag()
        super.onDestroy()
    }

    private fun openApp(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    override fun onStart() {
        super.onStart()
        if (!::panel.isInitialized || isFinishing) return
        media.startUpdates { runOnUiThread { if (!isFinishing) panel.setMedia(media.active().values) } }
        panel.setMedia(media.active().values)
        refresh.run()
    }

    override fun onStop() {
        main.removeCallbacks(refresh)
        if (::media.isInitialized) media.stopUpdates()
        super.onStop()
    }
}
