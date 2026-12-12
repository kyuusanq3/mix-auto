package com.kyuusanq3.mixauto.data.map

import kotlin.math.roundToInt

/**
 * How a shortcut app is presented inside the map pane.
 * A missing saved value is [DYNAMIC].
 */
enum class EmbedPaneOrientation {
    DYNAMIC,
    PHONE_LANDSCAPE,
    TABLET_LANDSCAPE,
    ;

    fun storageValue(): String = when (this) {
        DYNAMIC -> "dynamic"
        PHONE_LANDSCAPE -> "phone_landscape"
        TABLET_LANDSCAPE -> "tablet_landscape"
    }
}

/**
 * Saved embed window: a size class plus an optional density override.
 * [densityDpi] null means the head unit's own density.
 * Dynamic with no override is stored by omitting the package key.
 */
data class EmbedWindowSpec(
    val orientation: EmbedPaneOrientation,
    val densityDpi: Int?,
) {
    fun storageValue(): String? {
        val dpi = densityDpi?.let { EmbedPaneLayout.clampDpi(it) }
        if (orientation == EmbedPaneOrientation.DYNAMIC && dpi == null) return null
        val mode = orientation.storageValue()
        return if (dpi == null) mode else "$mode:$dpi"
    }

    companion object {
        val DYNAMIC = EmbedWindowSpec(EmbedPaneOrientation.DYNAMIC, null)

        fun fromStorage(raw: String?): EmbedWindowSpec {
            if (raw.isNullOrBlank()) return DYNAMIC
            val parts = raw.trim().lowercase().split(':', limit = 2)
            val orientation = when (parts[0]) {
                "phone_landscape", "portrait", "phone" -> EmbedPaneOrientation.PHONE_LANDSCAPE
                "tablet_landscape", "landscape", "wide" -> EmbedPaneOrientation.TABLET_LANDSCAPE
                "dynamic" -> EmbedPaneOrientation.DYNAMIC
                else -> return DYNAMIC
            }
            val dpi = parts.getOrNull(1)?.toIntOrNull()?.let { EmbedPaneLayout.clampDpi(it) }
            if (orientation == EmbedPaneOrientation.DYNAMIC && dpi == null) return DYNAMIC
            return EmbedWindowSpec(orientation, dpi)
        }
    }
}

/** Pixel buffer and density reported to the embedded app. */
data class EmbedBuffer(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
)

/**
 * On-screen size of the embed surface, and the virtual-display buffer behind it.
 * Phone landscape is 800×360 dp and is fitted inside the pane.
 * Tablet landscape stays 1280×800 dp. A pane wider than 16:10 scales that
 * picture to the full pane. The app still lays out at 1280×800.
 */
object EmbedPaneLayout {
    const val PHONE_WIDTH_DP = 800
    const val PHONE_HEIGHT_DP = 360
    const val TABLET_WIDTH_DP = 1280
    const val TABLET_HEIGHT_DP = 800
    const val MIN_DPI = 120
    const val MAX_DPI = 640
    const val MAX_BUFFER_LONG_SIDE = 1920

    fun clampDpi(dpi: Int): Int = dpi.coerceIn(MIN_DPI, MAX_DPI)

    fun contentSize(
        paneWidthPx: Int,
        paneHeightPx: Int,
        orientation: EmbedPaneOrientation,
    ): Pair<Int, Int> {
        if (paneWidthPx <= 0 || paneHeightPx <= 0) return 0 to 0
        return when (orientation) {
            EmbedPaneOrientation.DYNAMIC -> paneWidthPx to paneHeightPx
            EmbedPaneOrientation.PHONE_LANDSCAPE ->
                fitAspect(paneWidthPx, paneHeightPx, PHONE_WIDTH_DP, PHONE_HEIGHT_DP)
            EmbedPaneOrientation.TABLET_LANDSCAPE ->
                tabletContentSize(paneWidthPx, paneHeightPx)
        }
    }

    /**
     * Buffer for a surface of [viewWidthPx] x [viewHeightPx].
     * Dynamic keeps a two-thirds buffer and the same scale on density, so the app
     * sees the pane's dp at [requestedDpi] (or the head unit density).
     * Phone and tablet are sized in dp. Pixels are `dp * dpi / 160`.
     * A long side past [MAX_BUFFER_LONG_SIDE] shrinks pixels and density together.
     */
    fun buffer(
        viewWidthPx: Int,
        viewHeightPx: Int,
        orientation: EmbedPaneOrientation,
        deviceDensityDpi: Int,
        requestedDpi: Int?,
    ): EmbedBuffer? {
        if (viewWidthPx <= 0 || viewHeightPx <= 0) return null
        val dpi = if (requestedDpi != null) {
            clampDpi(requestedDpi)
        } else {
            deviceDensityDpi.coerceAtLeast(1)
        }
        val raw = when (orientation) {
            EmbedPaneOrientation.DYNAMIC -> dynamicBuffer(viewWidthPx, viewHeightPx, dpi)
            EmbedPaneOrientation.PHONE_LANDSCAPE ->
                presetBuffer(PHONE_WIDTH_DP, PHONE_HEIGHT_DP, dpi)
            EmbedPaneOrientation.TABLET_LANDSCAPE ->
                presetBuffer(TABLET_WIDTH_DP, TABLET_HEIGHT_DP, dpi)
        }
        return capLongSide(raw)
    }

    private fun dynamicBuffer(viewWidthPx: Int, viewHeightPx: Int, dpi: Int): EmbedBuffer {
        val scale = embedRenderScale(viewWidthPx, viewHeightPx)
        return EmbedBuffer(
            widthPx = scaleAxis(viewWidthPx, scale),
            heightPx = scaleAxis(viewHeightPx, scale),
            densityDpi = scaleAxis(dpi, scale),
        )
    }

    private fun presetBuffer(widthDp: Int, heightDp: Int, dpi: Int): EmbedBuffer {
        return EmbedBuffer(
            widthPx = pxForDp(widthDp, dpi),
            heightPx = pxForDp(heightDp, dpi),
            densityDpi = dpi.coerceAtLeast(1),
        )
    }

    private fun capLongSide(buffer: EmbedBuffer): EmbedBuffer {
        val longSide = maxOf(buffer.widthPx, buffer.heightPx)
        if (longSide <= MAX_BUFFER_LONG_SIDE) return buffer
        val scale = MAX_BUFFER_LONG_SIDE.toFloat() / longSide.toFloat()
        return EmbedBuffer(
            widthPx = scaleAxis(buffer.widthPx, scale),
            heightPx = scaleAxis(buffer.heightPx, scale),
            densityDpi = scaleAxis(buffer.densityDpi, scale),
        )
    }

    private fun pxForDp(dp: Int, dpi: Int): Int {
        return (dp.toLong() * dpi / BASELINE_DPI).toInt().coerceAtLeast(1)
    }

    /**
     * A pane wider than 16:10 would letterbox the 1280×800 picture on the sides.
     * Use the full pane there so the same buffer is scaled to the pane width.
     * A 16:10 pane, and any taller pane, keeps the fitted size.
     */
    private fun tabletContentSize(paneWidthPx: Int, paneHeightPx: Int): Pair<Int, Int> {
        val fitted = fitAspect(paneWidthPx, paneHeightPx, TABLET_WIDTH_DP, TABLET_HEIGHT_DP)
        return if (fitted.first < paneWidthPx) {
            paneWidthPx to paneHeightPx
        } else {
            fitted
        }
    }

    private fun fitAspect(
        paneWidthPx: Int,
        paneHeightPx: Int,
        aspectWidth: Int,
        aspectHeight: Int,
    ): Pair<Int, Int> {
        val widthAtFullHeight = paneHeightPx.toLong() * aspectWidth / aspectHeight
        return if (widthAtFullHeight <= paneWidthPx) {
            widthAtFullHeight.toInt().coerceAtLeast(1) to paneHeightPx
        } else {
            val heightAtFullWidth = paneWidthPx.toLong() * aspectHeight / aspectWidth
            paneWidthPx to heightAtFullWidth.toInt().coerceAtLeast(1)
        }
    }

    private fun embedRenderScale(widthPx: Int, heightPx: Int): Float {
        if (widthPx <= 0 || heightPx <= 0) return EMBED_RENDER_SCALE
        val minDim = minOf(widthPx, heightPx)
        if (minDim * EMBED_RENDER_SCALE >= MIN_EMBED_DIM_PX) return EMBED_RENDER_SCALE
        return (MIN_EMBED_DIM_PX.toFloat() / minDim.toFloat()).coerceAtMost(1f)
    }

    private fun scaleAxis(px: Int, scale: Float): Int {
        return (px * scale).roundToInt().coerceAtLeast(1)
    }

    private const val BASELINE_DPI = 160
    private const val EMBED_RENDER_SCALE = 2f / 3f
    private const val MIN_EMBED_DIM_PX = 480
}
