package com.kyuusanq3.mixauto.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedPaneLayoutTest {

    @Test
    fun dynamicUsesThePane() {
        assertEquals(800 to 600, EmbedPaneLayout.contentSize(800, 600, EmbedPaneOrientation.DYNAMIC))
    }

    @Test
    fun phoneLandscapeFitsAWidePhoneInATallPane() {
        val size = EmbedPaneLayout.contentSize(900, 1600, EmbedPaneOrientation.PHONE_LANDSCAPE)
        assertEquals(900 to 405, size)
        assertTrue(size.first > size.second)
    }

    @Test
    fun tabletLandscapeFitsAWideTabletInATallPane() {
        val size = EmbedPaneLayout.contentSize(900, 1600, EmbedPaneOrientation.TABLET_LANDSCAPE)
        assertEquals(900 to 562, size)
        assertTrue(size.first > size.second)
    }

    @Test
    fun tabletLandscapeFillsAPaneWiderThan16By10() {
        val size = EmbedPaneLayout.contentSize(1600, 900, EmbedPaneOrientation.TABLET_LANDSCAPE)
        assertEquals(1600 to 900, size)
    }

    @Test
    fun widePaneLetterboxesThePhoneWindow() {
        val size = EmbedPaneLayout.contentSize(1600, 900, EmbedPaneOrientation.PHONE_LANDSCAPE)
        assertEquals(1600 to 720, size)
    }

    @Test
    fun unknownPaneDoesNotMap() {
        assertEquals(0 to 0, EmbedPaneLayout.contentSize(0, 900, EmbedPaneOrientation.PHONE_LANDSCAPE))
        assertNull(
            EmbedPaneLayout.buffer(
                viewWidthPx = 0,
                viewHeightPx = 900,
                orientation = EmbedPaneOrientation.PHONE_LANDSCAPE,
                deviceDensityDpi = 160,
                requestedDpi = null,
            ),
        )
    }

    @Test
    fun phoneBufferIs800By360DpAtTheRequestedDensity() {
        val buffer = EmbedPaneLayout.buffer(
            viewWidthPx = 1600,
            viewHeightPx = 720,
            orientation = EmbedPaneOrientation.PHONE_LANDSCAPE,
            deviceDensityDpi = 240,
            requestedDpi = 160,
        )!!
        assertEquals(800, buffer.widthPx)
        assertEquals(360, buffer.heightPx)
        assertEquals(160, buffer.densityDpi)
        assertEquals(EmbedPaneLayout.PHONE_WIDTH_DP, dp(buffer.widthPx, buffer.densityDpi))
        assertEquals(EmbedPaneLayout.PHONE_HEIGHT_DP, dp(buffer.heightPx, buffer.densityDpi))
    }

    @Test
    fun tabletBufferIs960By600DpOnA16By10Surface() {
        val buffer = EmbedPaneLayout.buffer(
            viewWidthPx = 900,
            viewHeightPx = 562,
            orientation = EmbedPaneOrientation.TABLET_LANDSCAPE,
            deviceDensityDpi = 160,
            requestedDpi = 320,
        )!!
        assertEquals(1920, buffer.widthPx)
        assertEquals(1200, buffer.heightPx)
        assertEquals(320, buffer.densityDpi)
        assertEquals(EmbedPaneLayout.TABLET_WIDTH_DP, dp(buffer.widthPx, buffer.densityDpi))
        assertEquals(EmbedPaneLayout.TABLET_HEIGHT_DP, dp(buffer.heightPx, buffer.densityDpi))
        assertTrue(maxOf(buffer.widthPx, buffer.heightPx) <= EmbedPaneLayout.MAX_BUFFER_LONG_SIDE)
    }

    @Test
    fun tabletBufferGrowsWiderThan960DpWhenTheSurfaceDoes() {
        val buffer = EmbedPaneLayout.buffer(
            viewWidthPx = 1600,
            viewHeightPx = 900,
            orientation = EmbedPaneOrientation.TABLET_LANDSCAPE,
            deviceDensityDpi = 240,
            requestedDpi = 160,
        )!!
        assertEquals(1066, buffer.widthPx)
        assertEquals(600, buffer.heightPx)
        assertEquals(160, buffer.densityDpi)
        assertEquals(1066, dp(buffer.widthPx, buffer.densityDpi))
        assertEquals(EmbedPaneLayout.TABLET_HEIGHT_DP, dp(buffer.heightPx, buffer.densityDpi))
        assertTrue(dp(buffer.widthPx, buffer.densityDpi) > EmbedPaneLayout.TABLET_WIDTH_DP)
        assertTrue(maxOf(buffer.widthPx, buffer.heightPx) <= EmbedPaneLayout.MAX_BUFFER_LONG_SIDE)
    }

    @Test
    fun dynamicBufferScalesPixelsAndDensityTogether() {
        val buffer = EmbedPaneLayout.buffer(
            viewWidthPx = 900,
            viewHeightPx = 600,
            orientation = EmbedPaneOrientation.DYNAMIC,
            deviceDensityDpi = 160,
            requestedDpi = null,
        )!!
        assertEquals(720, buffer.widthPx)
        assertEquals(480, buffer.heightPx)
        assertEquals(128, buffer.densityDpi)
        assertEquals(900, dp(buffer.widthPx, buffer.densityDpi))
    }

    @Test
    fun dynamicLowerDensityMakesTheSamePaneALargerScreen() {
        val buffer = EmbedPaneLayout.buffer(
            viewWidthPx = 900,
            viewHeightPx = 600,
            orientation = EmbedPaneOrientation.DYNAMIC,
            deviceDensityDpi = 160,
            requestedDpi = 120,
        )!!
        assertEquals(720, buffer.widthPx)
        assertEquals(480, buffer.heightPx)
        assertEquals(96, buffer.densityDpi)
        assertEquals(1200, dp(buffer.widthPx, buffer.densityDpi))
    }

    @Test
    fun savedPortraitAndLandscapeBecomeTheNewSizeClasses() {
        assertEquals(EmbedWindowSpec.DYNAMIC, EmbedWindowSpec.fromStorage(null))
        assertEquals(EmbedWindowSpec.DYNAMIC, EmbedWindowSpec.fromStorage("nope"))
        assertEquals(
            EmbedWindowSpec(EmbedPaneOrientation.PHONE_LANDSCAPE, null),
            EmbedWindowSpec.fromStorage("Portrait"),
        )
        assertEquals(
            EmbedWindowSpec(EmbedPaneOrientation.TABLET_LANDSCAPE, null),
            EmbedWindowSpec.fromStorage("landscape"),
        )
        assertEquals(
            EmbedWindowSpec(EmbedPaneOrientation.PHONE_LANDSCAPE, 240),
            EmbedWindowSpec.fromStorage("phone_landscape:240"),
        )
        assertEquals(
            EmbedWindowSpec(EmbedPaneOrientation.DYNAMIC, 180),
            EmbedWindowSpec.fromStorage("dynamic:180"),
        )
        assertEquals(
            EmbedWindowSpec(EmbedPaneOrientation.TABLET_LANDSCAPE, EmbedPaneLayout.MIN_DPI),
            EmbedWindowSpec.fromStorage("tablet_landscape:10"),
        )
    }

    @Test
    fun storageOmitsDynamicWithoutADensityAndClampsTheRest() {
        assertNull(EmbedWindowSpec.DYNAMIC.storageValue())
        assertEquals("dynamic:180", EmbedWindowSpec(EmbedPaneOrientation.DYNAMIC, 180).storageValue())
        assertEquals(
            "phone_landscape",
            EmbedWindowSpec(EmbedPaneOrientation.PHONE_LANDSCAPE, null).storageValue(),
        )
        assertEquals(
            "tablet_landscape:240",
            EmbedWindowSpec(EmbedPaneOrientation.TABLET_LANDSCAPE, 240).storageValue(),
        )
        assertEquals(
            "phone_landscape:${EmbedPaneLayout.MIN_DPI}",
            EmbedWindowSpec(EmbedPaneOrientation.PHONE_LANDSCAPE, 50).storageValue(),
        )
        assertEquals(
            "tablet_landscape:${EmbedPaneLayout.MAX_DPI}",
            EmbedWindowSpec(EmbedPaneOrientation.TABLET_LANDSCAPE, 900).storageValue(),
        )
    }

    private fun dp(px: Int, dpi: Int): Int = px * 160 / dpi
}
