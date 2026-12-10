package com.kyuusanq3.mixauto.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedPaneLayoutTest {

    @Test
    fun dynamicUsesThePane() {
        assertEquals(800 to 600, EmbedPaneLayout.contentSize(800, 600, EmbedPaneOrientation.DYNAMIC))
    }

    @Test
    fun phoneFitsATallWindowInAWidePane() {
        val size = EmbedPaneLayout.contentSize(1600, 900, EmbedPaneOrientation.PORTRAIT)
        assertEquals(506 to 900, size)
        assertTrue(size.second > size.first)
    }

    @Test
    fun wideFitsALandscapeWindowInATallPane() {
        val size = EmbedPaneLayout.contentSize(900, 1600, EmbedPaneOrientation.LANDSCAPE)
        assertEquals(900 to 506, size)
        assertTrue(size.first > size.second)
    }

    @Test
    fun widePaneThatIsAlready16by9StaysFull() {
        assertEquals(1600 to 900, EmbedPaneLayout.contentSize(1600, 900, EmbedPaneOrientation.LANDSCAPE))
    }

    @Test
    fun tallPaneThatIsAlready9by16StaysFull() {
        assertEquals(900 to 1600, EmbedPaneLayout.contentSize(900, 1600, EmbedPaneOrientation.PORTRAIT))
    }

    @Test
    fun unknownPaneDoesNotMap() {
        assertEquals(0 to 0, EmbedPaneLayout.contentSize(0, 900, EmbedPaneOrientation.PORTRAIT))
    }

    @Test
    fun missingStorageIsDynamic() {
        assertEquals(EmbedPaneOrientation.DYNAMIC, EmbedPaneOrientation.fromStorage(null))
        assertEquals(EmbedPaneOrientation.DYNAMIC, EmbedPaneOrientation.fromStorage("nope"))
        assertEquals(EmbedPaneOrientation.PORTRAIT, EmbedPaneOrientation.fromStorage("Portrait"))
        assertEquals(EmbedPaneOrientation.LANDSCAPE, EmbedPaneOrientation.fromStorage("landscape"))
    }
}
