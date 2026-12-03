package rocks.gorjan.gokixp.wp81

import android.app.KeyguardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Picture
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import java.lang.ref.WeakReference
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** Draws only Start's own views for the short, passwordless lock-screen reveal. */
class StartPreviewProvider : ContentProvider() {
    companion object {
        internal var start = WeakReference<WP81Shell>(null)

        // ColorOS can strip custom activity options before Shell sees the transition.
        private var tileTarget: String? = null
        private var launchedAt = 0L

        @Synchronized internal fun markTileLaunch(target: String?) {
            tileTarget = target
            launchedAt = android.os.SystemClock.elapsedRealtime()
        }

        @Synchronized private fun consumeTileLaunch(target: String?): Boolean {
            if (target == null || target != tileTarget) return false
            tileTarget = null
            return android.os.SystemClock.elapsedRealtime() - launchedAt < 3000
        }
    }

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        if (Build.VERSION.SDK_INT < 30) return null
        val caller = Binder.getCallingUid()
        if (ctx.packageManager.getApplicationInfo("com.android.systemui", 0).uid != caller ||
            ctx.checkCallingPermission("android.permission.STATUS_BAR_SERVICE") !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) return null
        if (method == "consumeTileLaunch") return Bundle().apply {
            putBoolean("tile", consumeTileLaunch(arg))
        }
        if (method != "start") return null
        val job = FutureTask {
            val shell = start.get()
            val keyguard = ctx.getSystemService(KeyguardManager::class.java)
            if (shell == null || keyguard.isDeviceSecure || !keyguard.isKeyguardLocked ||
                !shell.isAttachedToWindow || !shell.isOnStartPage() || shell.startScreen.isEditMode ||
                shell.actionCenter.isOpen() || shell.width <= 0 || shell.height <= 0) return@FutureTask null
            val bounds = shell.context.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
            val scale = minOf(1f, 640f / bounds.width().coerceAtLeast(1))
            val xy = IntArray(2)
            shell.getLocationOnScreen(xy)
            val picture = Picture()
            val canvas = picture.beginRecording((bounds.width()*scale).toInt(), (bounds.height()*scale).toInt())
            try {
                canvas.drawColor(if (WP81Settings(ctx).isWP81Dark()) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                canvas.scale(scale, scale)
                canvas.translate((xy[0]-bounds.left).toFloat(), (xy[1]-bounds.top).toFloat())
                shell.draw(canvas)
            } finally { picture.endRecording() }
            val image = Bitmap.createBitmap(picture)
            Bundle().apply { putParcelable("tiles", image) }
        }
        Handler(Looper.getMainLooper()).post(job)
        return try { job.get(700, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(false); null }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
