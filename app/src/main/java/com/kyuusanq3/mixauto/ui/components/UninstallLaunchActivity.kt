package com.kyuusanq3.mixauto.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast

/**
 * Opens the system uninstall dialog in a task that is not the home activity.
 * MainActivity is singleTask HOME, so a dialog stacked on it is finished as soon
 * as that task comes forward.
 */
class UninstallLaunchActivity : Activity() {
    private var launched: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            launched = savedInstanceState.getBoolean(STATE_LAUNCHED, false)
            if (!launched) {
                finish()
            }
            return
        }
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        if (packageName.isNullOrBlank()) {
            finish()
            return
        }
        launchUninstall(packageName)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_LAUNCHED, launched)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_UNINSTALL) {
            finish()
        }
    }

    private fun launchUninstall(packageName: String) {
        val packageUri = Uri.fromParts("package", packageName, null)
        val deleteIntent = Intent(Intent.ACTION_DELETE).apply {
            data = packageUri
        }
        try {
            launched = true
            @Suppress("DEPRECATION")
            startActivityForResult(deleteIntent, REQUEST_UNINSTALL)
        } catch (exception: ActivityNotFoundException) {
            launchUninstallFallback(packageName, packageUri)
        } catch (exception: Exception) {
            launched = false
            Log.w(TAG, "Failed to uninstall $packageName", exception)
            showFailureToast()
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun launchUninstallFallback(packageName: String, packageUri: Uri) {
        val uninstallIntent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
            data = packageUri
        }
        try {
            launched = true
            @Suppress("DEPRECATION")
            startActivityForResult(uninstallIntent, REQUEST_UNINSTALL)
        } catch (fallbackException: Exception) {
            launched = false
            Log.w(TAG, "Failed to uninstall $packageName", fallbackException)
            showFailureToast()
            finish()
        }
    }

    private fun showFailureToast() {
        Toast.makeText(
            this,
            "Can't uninstall this app on this device",
            Toast.LENGTH_SHORT,
        ).show()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME: String = "package_name"
        private const val STATE_LAUNCHED: String = "launched"
        private const val REQUEST_UNINSTALL: Int = 1
        private const val TAG: String = "UninstallLaunch"
    }
}

internal fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
