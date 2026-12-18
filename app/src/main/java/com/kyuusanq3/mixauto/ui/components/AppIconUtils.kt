package com.kyuusanq3.mixauto.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.kyuusanq3.mixauto.StartupTrace
import com.kyuusanq3.mixauto.data.apps.AppLaunchStatsStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val APP_ICON_TARGET_SIZE_PX = 128
private const val APP_ICON_CACHE_SIZE_BYTES = 24 * 1024 * 1024

private val hasLoggedFirstIconCache = AtomicBoolean(false)

private val appIconCache = object : LruCache<String, ImageBitmap>(APP_ICON_CACHE_SIZE_BYTES) {
    override fun sizeOf(key: String, value: ImageBitmap): Int {
        return value.width * value.height * 4
    }
}

@Composable
fun rememberAppIcon(packageName: String): ImageBitmap? {
    if (packageName.isBlank()) return null
    val context = LocalContext.current
    // Keyed on packageName so a recycled drawer slot drops the previous app's bitmap.
    var icon by remember(packageName) { mutableStateOf(appIconCache.get(packageName)) }
    LaunchedEffect(packageName) {
        val cached = appIconCache.get(packageName)
        if (cached != null) {
            icon = cached
            return@LaunchedEffect
        }
        icon = null
        icon = loadAppIcon(context.applicationContext, packageName)
    }
    return icon
}

fun canLaunchApp(context: Context, packageName: String): Boolean {
    if (packageName.isBlank()) return false
    return context.packageManager.getLaunchIntentForPackage(packageName) != null
}

fun launchAppByPackage(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(launchIntent)
    AppLaunchStatsStore(context).record(packageName)
}

suspend fun preloadAppIcons(context: Context, packageNames: Collection<String>) {
    if (packageNames.isEmpty()) return
    val appContext = context.applicationContext
    packageNames.forEach { packageName ->
        if (packageName.isBlank() || appIconCache.get(packageName) != null) return@forEach
        loadAppIcon(appContext, packageName)
    }
}

fun invalidateAppIcon(packageName: String) {
    if (packageName.isBlank()) return
    appIconCache.remove(packageName)
}

private suspend fun loadAppIcon(
    context: Context,
    packageName: String,
): ImageBitmap? = withContext(Dispatchers.IO) {
    val cached = appIconCache.get(packageName)
    if (cached != null) return@withContext cached
    runCatching {
        context.packageManager.getApplicationIcon(packageName)
            .toScaledImageBitmap(APP_ICON_TARGET_SIZE_PX)
            .also { bitmap ->
                appIconCache.put(packageName, bitmap)
                if (hasLoggedFirstIconCache.compareAndSet(false, true)) {
                    StartupTrace.mark("app drawer first icon cached")
                }
            }
    }.getOrNull()
}

private fun Drawable.toScaledImageBitmap(targetSizePx: Int): ImageBitmap {
    if (this is BitmapDrawable && bitmap != null) {
        val sourceBitmap = bitmap
        if (sourceBitmap.width <= targetSizePx && sourceBitmap.height <= targetSizePx) {
            return sourceBitmap.asImageBitmap()
        }
        val scaledWidth: Int
        val scaledHeight: Int
        if (sourceBitmap.width >= sourceBitmap.height) {
            scaledWidth = targetSizePx
            scaledHeight = (sourceBitmap.height * targetSizePx / sourceBitmap.width).coerceAtLeast(1)
        } else {
            scaledHeight = targetSizePx
            scaledWidth = (sourceBitmap.width * targetSizePx / sourceBitmap.height).coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(
            sourceBitmap,
            scaledWidth,
            scaledHeight,
            true,
        ).asImageBitmap()
    }

    val width = intrinsicWidth.coerceAtLeast(1)
    val height = intrinsicHeight.coerceAtLeast(1)
    val scaledWidth: Int
    val scaledHeight: Int
    if (width >= height) {
        scaledWidth = targetSizePx
        scaledHeight = (height * targetSizePx / width).coerceAtLeast(1)
    } else {
        scaledHeight = targetSizePx
        scaledWidth = (width * targetSizePx / height).coerceAtLeast(1)
    }
    val bitmap = Bitmap.createBitmap(scaledWidth, scaledHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
}
