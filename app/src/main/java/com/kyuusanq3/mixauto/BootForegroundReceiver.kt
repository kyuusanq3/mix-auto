package com.kyuusanq3.mixauto

import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.kyuusanq3.mixauto.ui.settings.LauncherPreferences

/**
 * Brings Max Auto / Mix Auto forward on boot and on screen-on when it is the default home app.
 * The system resumes the previous task first; being the home role does not put this activity
 * on top by itself.
 */
class BootForegroundReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!isDefaultHome(context)) return
        val launch = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        runCatching { context.startActivity(launch) }
    }

    companion object {
        private var screenOnRegistered = false

        fun registerScreenOn(context: Context) {
            if (screenOnRegistered) return
            val app = context.applicationContext
            val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(BootForegroundReceiver(), filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                app.registerReceiver(BootForegroundReceiver(), filter)
            }
            screenOnRegistered = true
        }

        fun isDefaultHome(context: Context): Boolean {
            val prefs = LauncherPreferences(context)
            if (!prefs.isLauncherMode) return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return true
            if (!roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) return true
            return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        }
    }
}
