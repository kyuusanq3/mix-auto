package com.kyuusanq3.mixauto.data.apps

enum class AppDrawerSortMode(
    val menuLabel: String,
    val contentDescription: String,
) {
    RECENTLY_USED("Recently used", "Sort apps, recently used"),
    TOP_USED("Top used", "Sort apps, top used"),
    ALPHABETICAL("A \u2192 Z", "Sort apps, A to Z"),
    ;

    companion object {
        fun fromStored(raw: String?): AppDrawerSortMode {
            return entries.firstOrNull { it.name == raw } ?: ALPHABETICAL
        }
    }
}

data class AppLaunchStat(
    val openCount: Int,
    val lastOpenedAtMs: Long,
)

data class DrawerSortEntry(
    val key: String,
    val label: String,
)

fun mixAutoLaunchKey(idName: String): String = "mix:" + idName

fun orderDrawerEntries(
    mixAuto: List<DrawerSortEntry>,
    installed: List<DrawerSortEntry>,
    mode: AppDrawerSortMode,
    stats: Map<String, AppLaunchStat>,
): List<DrawerSortEntry> {
    if (mode == AppDrawerSortMode.ALPHABETICAL) {
        return mixAuto + installed.sortedWith(LABEL_ORDER)
    }
    val opened = ArrayList<DrawerSortEntry>()
    val neverOpened = ArrayList<DrawerSortEntry>()
    for (entry in mixAuto + installed) {
        val stat = stats[entry.key]
        if (stat == null || stat.openCount <= 0) {
            neverOpened.add(entry)
        } else {
            opened.add(entry)
        }
    }
    opened.sortWith(openedOrder(mode, stats))
    neverOpened.sortWith(LABEL_ORDER)
    return opened + neverOpened
}

private fun openedOrder(
    mode: AppDrawerSortMode,
    stats: Map<String, AppLaunchStat>,
): Comparator<DrawerSortEntry> {
    return when (mode) {
        AppDrawerSortMode.RECENTLY_USED ->
            compareByDescending<DrawerSortEntry> { entry ->
                stats.getValue(entry.key).lastOpenedAtMs
            }.thenBy { entry -> entry.label.lowercase() }
        AppDrawerSortMode.TOP_USED ->
            compareByDescending<DrawerSortEntry> { entry ->
                stats.getValue(entry.key).openCount
            }.thenByDescending { entry ->
                stats.getValue(entry.key).lastOpenedAtMs
            }.thenBy { entry -> entry.label.lowercase() }
        AppDrawerSortMode.ALPHABETICAL -> LABEL_ORDER
    }
}

private val LABEL_ORDER: Comparator<DrawerSortEntry> =
    compareBy { entry -> entry.label.lowercase() }
