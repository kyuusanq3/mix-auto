package com.kyuusanq3.mixauto.data.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.session.MediaControllerCompat
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object BackgroundAudioLauncher {
    private const val TAG = "BackgroundAudioLauncher"
    private const val CONNECT_TIMEOUT_MS = 5_000L
    private const val REFOCUS_DELAY_MS = 300L
    private const val NEXT_KEY_UP_DELAY_MS = 50L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun findMediaBrowserComponent(context: Context, packageName: String): ComponentName? {
        val intent = Intent("android.media.browse.MediaBrowserService").apply {
            setPackage(packageName)
        }
        @Suppress("DEPRECATION")
        val services = context.packageManager.queryIntentServices(intent, PackageManager.MATCH_ALL)
        val serviceInfo = services.firstOrNull()?.serviceInfo ?: return null
        return ComponentName(serviceInfo.packageName, serviceInfo.name)
    }

    fun wakeInBackground(
        context: Context,
        packageName: String,
        onComplete: (success: Boolean) -> Unit,
    ) {
        val appContext = context.applicationContext
        val component = findMediaBrowserComponent(appContext, packageName)
        if (component == null) {
            Log.w(TAG, "No MediaBrowserService for $packageName")
            onComplete(false)
            return
        }

        var completed = false
        lateinit var browser: MediaBrowserCompat

        fun finish(success: Boolean) {
            if (completed) return
            completed = true
            runCatching { browser.disconnect() }
            onComplete(success)
        }

        browser = MediaBrowserCompat(
            appContext,
            component,
            object : MediaBrowserCompat.ConnectionCallback() {
                override fun onConnected() {
                    Log.i(TAG, "MediaBrowser connected for $packageName")
                    runCatching {
                        val controller = MediaControllerCompat(appContext, browser.sessionToken)
                        controller.transportControls.play()
                    }.onFailure { error ->
                        Log.w(TAG, "Play via MediaBrowser failed for $packageName", error)
                        finish(false)
                        return
                    }
                    finish(true)
                }

                override fun onConnectionFailed() {
                    Log.w(TAG, "MediaBrowser connection failed for $packageName")
                    finish(false)
                }

                override fun onConnectionSuspended() {
                    if (!completed) {
                        Log.w(TAG, "MediaBrowser connection suspended for $packageName")
                        finish(false)
                    }
                }
            },
            null,
        )

        scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            if (!completed) {
                Log.w(TAG, "MediaBrowser connect timeout for $packageName")
                finish(false)
            }
        }

        browser.connect()
    }

    /**
     * Same system path as a head-unit Next key: MediaSessionService delivers it to the
     * last media-button receiver and can start that app. Down and up are one press.
     */
    fun dispatchNextMediaKey(context: Context): Unit {
        val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
        if (audioManager == null) {
            Log.w(TAG, "AudioManager missing; media next not sent")
            return
        }
        val downTime = SystemClock.uptimeMillis()
        val down = KeyEvent(
            downTime,
            downTime,
            KeyEvent.ACTION_DOWN,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            0,
        ).also { event -> event.source = InputDevice.SOURCE_KEYBOARD }
        audioManager.dispatchMediaKeyEvent(down)
        Log.i(TAG, "Dispatched KEYCODE_MEDIA_NEXT")
        scope.launch {
            delay(NEXT_KEY_UP_DELAY_MS)
            val up = KeyEvent(
                downTime,
                SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP,
                KeyEvent.KEYCODE_MEDIA_NEXT,
                0,
            ).also { event -> event.source = InputDevice.SOURCE_KEYBOARD }
            audioManager.dispatchMediaKeyEvent(up)
        }
    }

    fun wakeWithForegroundFallback(context: Context, packageName: String) {
        val appContext = context.applicationContext
        Log.i(TAG, "Waking default audio app in background: $packageName")
        wakeInBackground(appContext, packageName) { success ->
            if (success) {
                Log.i(TAG, "Background wake succeeded for $packageName")
            } else {
                Log.i(TAG, "Background wake failed for $packageName; not opening the player")
            }
        }
    }

    /**
     * Last-resort startup path: no active session was found after waking the default app,
     * so open a user-configured playlist/station link (or app deep link) directly.
     */
    fun launchFallbackResumeLink(context: Context, resumeLink: String, preferredPackage: String?) {
        val appContext = context.applicationContext
        val uri = runCatching { Uri.parse(resumeLink) }.getOrNull()
        if (uri == null) {
            Log.w(TAG, "Invalid fallback resume link: $resumeLink")
            return
        }
        Log.i(TAG, "No resumable session found on boot — launching fallback resume link")

        val targeted = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            if (!preferredPackage.isNullOrBlank()) {
                setPackage(preferredPackage)
            }
        }
        val canResolveTargeted = runCatching {
            appContext.packageManager.resolveActivity(targeted, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull() != null
        val intent = if (canResolveTargeted) {
            targeted
        } else {
            Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
        }

        runCatching {
            appContext.startActivity(intent)
            Log.i(TAG, "Launched fallback resume link: $resumeLink")
        }.onFailure { error ->
            Log.w(TAG, "Failed to launch fallback resume link", error)
            return
        }

        scope.launch {
            delay(REFOCUS_DELAY_MS)
            refocusOwnApp(appContext)
        }
    }

    private fun refocusOwnApp(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or
                Intent.FLAG_ACTIVITY_NEW_TASK,
        )
        runCatching {
            context.startActivity(launchIntent)
            Log.i(TAG, "Refocused Mix Auto after foreground audio launch")
        }.onFailure { error ->
            Log.w(TAG, "Failed to refocus Mix Auto", error)
        }
    }
}
