package com.kyuusanq3.mixauto.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kyuusanq3.mixauto.MainActivity

/** Brings Mix Auto back after an in-place update replaces this process. */
class ManualUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(launch)
    }
}
