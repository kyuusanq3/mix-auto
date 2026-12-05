package com.kyuusanq3.mixauto.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.kyuusanq3.mixauto.ui.components.preloadAppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LaunchableAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    suspend fun getLaunchableApps(): List<LaunchableAppEntry> = mutex.withLock {
        withContext(Dispatchers.Default) {
            loadLaunchableApps(appContext.packageManager, appContext.packageName).also { apps ->
                preloadAppIcons(
                    context = appContext,
                    packageNames = apps.asSequence()
                        .take(APP_DRAWER_ICON_PREWARM_COUNT)
                        .map { it.packageName }
                        .toList(),
                )
            }
        }
    }

    private fun loadLaunchableApps(
        packageManager: PackageManager,
        ownPackage: String,
    ): List<LaunchableAppEntry> {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolveInfos = packageManager.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)

        return resolveInfos
            .mapNotNull { resolveInfo ->
                val packageName = resolveInfo.activityInfo.packageName
                if (packageName == ownPackage) return@mapNotNull null
                val activityName = resolveInfo.activityInfo.name
                val launchIntent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(ComponentName(packageName, activityName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                LaunchableAppEntry(
                    packageName = packageName,
                    label = resolveInfo.loadLabel(packageManager).toString(),
                    launchIntent = launchIntent,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

private const val APP_DRAWER_ICON_PREWARM_COUNT = 24
