package com.kyuusanq3.mixauto.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbeddedTouchMappingTest {

    @Test
    fun scalesViewLocalPointIntoTheVirtualDisplay() {
        val mapped = EmbeddedTouchMapping.scaleLocalToDisplay(
            localX = 300f,
            localY = 150f,
            paneWidthPx = 900,
            paneHeightPx = 450,
            displayWidthPx = 600,
            displayHeightPx = 300,
        )
        assertEquals(200f, mapped!!.first, 0.01f)
        assertEquals(100f, mapped.second, 0.01f)
    }

    @Test
    fun clampsAnEdgeTapInsideTheDisplay() {
        val mapped = EmbeddedTouchMapping.scaleLocalToDisplay(
            localX = 900f,
            localY = 450f,
            paneWidthPx = 900,
            paneHeightPx = 450,
            displayWidthPx = 600,
            displayHeightPx = 300,
        )
        assertEquals(599f, mapped!!.first, 0.01f)
        assertEquals(299f, mapped.second, 0.01f)
    }

    @Test
    fun dropsObscuredFlagsThatCancelButtonClicks() {
        val obscured = 0x1
        val partiallyObscured = 0x2
        val kept = 0x10
        assertEquals(
            kept,
            EmbeddedTouchMapping.clearObscuredFlags(obscured or partiallyObscured or kept),
        )
    }

    @Test
    fun unknownPaneSizeDoesNotMap() {
        assertNull(
            EmbeddedTouchMapping.scaleLocalToDisplay(
                localX = 1f,
                localY = 1f,
                paneWidthPx = 0,
                paneHeightPx = 10,
                displayWidthPx = 10,
                displayHeightPx = 10,
            ),
        )
    }
}
