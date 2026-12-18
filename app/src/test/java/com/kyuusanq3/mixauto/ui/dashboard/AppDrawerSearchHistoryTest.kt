package com.kyuusanq3.mixauto.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AppDrawerSearchHistoryTest {

    @Test
    fun blankQueryLeavesHistory() {
        val history = listOf("maps")
        assertSame(history, recordAppDrawerSearchQuery(history, "  "))
    }

    @Test
    fun newQueryIsTrimmedAndPrepended() {
        assertEquals(
            listOf("radio", "maps"),
            recordAppDrawerSearchQuery(listOf("maps"), " radio "),
        )
    }

    @Test
    fun duplicateMovesToFrontIgnoringCase() {
        assertEquals(
            listOf("YouTube", "maps", "radio"),
            recordAppDrawerSearchQuery(listOf("maps", "youtube", "radio"), "YouTube"),
        )
    }

    @Test
    fun fourthQueryDropsTheOldest() {
        assertEquals(
            listOf("d", "a", "b"),
            recordAppDrawerSearchQuery(listOf("a", "b", "c"), "d"),
        )
    }

    @Test
    fun blankQueryShowsSavedSuggestions() {
        assertEquals(
            listOf("YouTube", "Maps"),
            appDrawerSearchSuggestions(listOf("YouTube", "Maps"), "  "),
        )
    }

    @Test
    fun typedQueryKeepsContainsMatchesAndDropsExactMatch() {
        assertEquals(
            listOf("YouTube Music"),
            appDrawerSearchSuggestions(listOf("YouTube", "YouTube Music", "Maps"), "youtube"),
        )
    }
}
