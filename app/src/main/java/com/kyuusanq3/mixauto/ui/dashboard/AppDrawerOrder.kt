package com.kyuusanq3.mixauto.ui.dashboard

import com.kyuusanq3.mixauto.data.apps.AppDrawerSortMode
import com.kyuusanq3.mixauto.data.apps.AppLaunchStat
import com.kyuusanq3.mixauto.data.apps.DrawerSortEntry
import com.kyuusanq3.mixauto.data.apps.LaunchableAppEntry
import com.kyuusanq3.mixauto.data.apps.mixAutoLaunchKey
import com.kyuusanq3.mixauto.data.apps.orderDrawerEntries
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppEntry

internal sealed class DrawerGridCell {
    abstract fun slotKey(): String

    data class MixAuto(val app: FirstPartyAppEntry) : DrawerGridCell() {
        override fun slotKey(): String = "mix_" + app.id.name
    }

    data class Installed(val app: LaunchableAppEntry) : DrawerGridCell() {
        override fun slotKey(): String = app.packageName
    }
}

internal fun buildDrawerGridCells(
    mixAutoApps: List<FirstPartyAppEntry>,
    apps: List<LaunchableAppEntry>,
    mode: AppDrawerSortMode,
    stats: Map<String, AppLaunchStat>,
): List<DrawerGridCell> {
    val mixEntries = mixAutoApps.map { app ->
        DrawerSortEntry(
            key = mixAutoLaunchKey(app.id.name),
            label = app.label,
        )
    }
    val installedEntries = apps.map { app ->
        DrawerSortEntry(
            key = app.packageName,
            label = app.label,
        )
    }
    val mixByKey = mixAutoApps.associateBy { app -> mixAutoLaunchKey(app.id.name) }
    val appsByKey = apps.associateBy { app -> app.packageName }
    return orderDrawerEntries(mixEntries, installedEntries, mode, stats).mapNotNull { entry ->
        val mixApp = mixByKey[entry.key]
        if (mixApp != null) {
            DrawerGridCell.MixAuto(mixApp)
        } else {
            val app = appsByKey[entry.key] ?: return@mapNotNull null
            DrawerGridCell.Installed(app)
        }
    }
}
