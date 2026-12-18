package com.kyuusanq3.mixauto.data.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class AppDrawerSortTest {

    private val mixAuto = listOf(
        DrawerSortEntry(mixAutoLaunchKey("REMINDER_CHECKLIST"), "Reminder Checklist"),
        DrawerSortEntry(mixAutoLaunchKey("FLOATING_WINDOW"), "Floating Window"),
    )

    private val installed = listOf(
        DrawerSortEntry("com.zello", "Zello"),
        DrawerSortEntry("com.youtube", "YouTube"),
        DrawerSortEntry("com.maps", "Maps"),
    )

    @Test
    fun alphabeticalKeepsMixAutoFirstThenLabels() {
        val ordered = orderDrawerEntries(
            mixAuto = mixAuto,
            installed = installed,
            mode = AppDrawerSortMode.ALPHABETICAL,
            stats = emptyMap(),
        )
        assertEquals(
            listOf(
                "Reminder Checklist",
                "Floating Window",
                "Maps",
                "YouTube",
                "Zello",
            ),
            ordered.map { it.label },
        )
    }

    @Test
    fun recentlyUsedPutsNewestFirstAndNeverOpenedAtEnd() {
        val stats = mapOf(
            "com.youtube" to AppLaunchStat(openCount = 1, lastOpenedAtMs = 300L),
            "com.maps" to AppLaunchStat(openCount = 9, lastOpenedAtMs = 100L),
            mixAutoLaunchKey("FLOATING_WINDOW") to AppLaunchStat(openCount = 2, lastOpenedAtMs = 400L),
        )
        val ordered = orderDrawerEntries(
            mixAuto = mixAuto,
            installed = installed,
            mode = AppDrawerSortMode.RECENTLY_USED,
            stats = stats,
        )
        assertEquals(
            listOf(
                "Floating Window",
                "YouTube",
                "Maps",
                "Reminder Checklist",
                "Zello",
            ),
            ordered.map { it.label },
        )
    }

    @Test
    fun topUsedOrdersByCountThenRecencyThenLabel() {
        val stats = mapOf(
            "com.youtube" to AppLaunchStat(openCount = 5, lastOpenedAtMs = 300L),
            "com.maps" to AppLaunchStat(openCount = 5, lastOpenedAtMs = 100L),
            mixAutoLaunchKey("FLOATING_WINDOW") to AppLaunchStat(openCount = 1, lastOpenedAtMs = 400L),
        )
        val ordered = orderDrawerEntries(
            mixAuto = mixAuto,
            installed = installed,
            mode = AppDrawerSortMode.TOP_USED,
            stats = stats,
        )
        assertEquals(
            listOf(
                "YouTube",
                "Maps",
                "Floating Window",
                "Reminder Checklist",
                "Zello",
            ),
            ordered.map { it.label },
        )
    }

    @Test
    fun unusedRecentAndTopFallBackToAlphabeticalAcrossBothGroups() {
        val expected = listOf(
            "Floating Window",
            "Maps",
            "Reminder Checklist",
            "YouTube",
            "Zello",
        )
        assertEquals(
            expected,
            orderDrawerEntries(mixAuto, installed, AppDrawerSortMode.RECENTLY_USED, emptyMap()).map { it.label },
        )
        assertEquals(
            expected,
            orderDrawerEntries(mixAuto, installed, AppDrawerSortMode.TOP_USED, emptyMap()).map { it.label },
        )
    }

    @Test
    fun fromStoredFallsBackToAlphabetical() {
        assertEquals(AppDrawerSortMode.ALPHABETICAL, AppDrawerSortMode.fromStored(null))
        assertEquals(AppDrawerSortMode.ALPHABETICAL, AppDrawerSortMode.fromStored("NOPE"))
        assertEquals(AppDrawerSortMode.TOP_USED, AppDrawerSortMode.fromStored("TOP_USED"))
    }
}
