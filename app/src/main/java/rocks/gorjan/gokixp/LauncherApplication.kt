package rocks.gorjan.gokixp

import android.app.Application
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.UserManager
import androidx.core.content.ContextCompat
import rocks.gorjan.gokixp.wp81.LockFaceActivity
import rocks.gorjan.gokixp.wp81.WP81Settings

class LauncherApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (getProcessName() != packageName) return
        try {
            grantUriPermission("com.android.systemui", android.net.Uri.parse("content://$packageName.theme/theme"),
                Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: RuntimeException) {
            // Vendor SystemUI packages can have a different name.
        }
        val wakeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Intent.ACTION_SCREEN_ON) return
                if (!getSystemService(UserManager::class.java).isUserUnlocked ||
                    !getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
                    !WP81Settings(context).lockFaceEnabled ||
                    !getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
                ) return
                val mode = getSystemService(AudioManager::class.java).mode
                if (mode != AudioManager.MODE_NORMAL) return
                startActivity(LockFaceActivity.intent(context, preview = false))
            }
        }
        ContextCompat.registerReceiver(this, wakeReceiver, IntentFilter(Intent.ACTION_SCREEN_ON),
            ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
