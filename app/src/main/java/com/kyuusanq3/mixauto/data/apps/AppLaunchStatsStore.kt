package com.kyuusanq3.mixauto.data.apps

import android.content.Context
import org.json.JSONObject

/**
 * Open counts for apps launched from Mix Auto.
 * Same SharedPreferences file as [com.kyuusanq3.mixauto.ui.settings.LauncherPreferences].
 */
class AppLaunchStatsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun snapshot(): Map<String, AppLaunchStat> {
        return decodeAppLaunchStats(prefs.getString(KEY_APP_LAUNCH_STATS, null))
    }

    fun record(key: String, nowMs: Long = System.currentTimeMillis()) {
        if (key.isBlank()) return
        synchronized(lock) {
            val current = decodeAppLaunchStats(prefs.getString(KEY_APP_LAUNCH_STATS, null))
            val previous = current[key]
            val updated = current + (
                key to AppLaunchStat(
                    openCount = (previous?.openCount ?: 0) + 1,
                    lastOpenedAtMs = nowMs,
                )
            )
            prefs.edit().putString(KEY_APP_LAUNCH_STATS, encodeAppLaunchStats(updated)).apply()
        }
    }

    private companion object {
        private const val PREFS_NAME = "launcher_prefs"
        private const val KEY_APP_LAUNCH_STATS = "app_launch_stats"
        private val lock = Any()
    }
}

internal fun encodeAppLaunchStats(stats: Map<String, AppLaunchStat>): String {
    val root = JSONObject()
    for ((key, stat) in stats) {
        val row = JSONObject()
        row.put("c", stat.openCount)
        row.put("t", stat.lastOpenedAtMs)
        root.put(key, row)
    }
    return root.toString()
}

internal fun decodeAppLaunchStats(raw: String?): Map<String, AppLaunchStat> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val root = JSONObject(raw)
        val out = LinkedHashMap<String, AppLaunchStat>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val row = root.optJSONObject(key) ?: continue
            val count = row.optInt("c", 0)
            if (count <= 0) continue
            out[key] = AppLaunchStat(
                openCount = count,
                lastOpenedAtMs = row.optLong("t", 0L),
            )
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}
