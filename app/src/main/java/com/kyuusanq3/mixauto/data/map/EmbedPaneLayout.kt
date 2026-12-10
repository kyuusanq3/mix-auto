package com.kyuusanq3.mixauto.data.map

/**
 * How a shortcut app is shaped inside the map pane.
 * A missing saved value is [DYNAMIC].
 */
enum class EmbedPaneOrientation {
    DYNAMIC,
    PORTRAIT,
    LANDSCAPE,
    ;

    fun storageValue(): String = when (this) {
        DYNAMIC -> "dynamic"
        PORTRAIT -> "portrait"
        LANDSCAPE -> "landscape"
    }

    companion object {
        fun fromStorage(raw: String?): EmbedPaneOrientation {
            return when (raw?.trim()?.lowercase()) {
                "portrait" -> PORTRAIT
                "landscape" -> LANDSCAPE
                else -> DYNAMIC
            }
        }
    }
}

/**
 * On-screen size of the embed surface before the buffer scale.
 * Phone is 9:16 and wide is 16:9, fitted inside the pane so the app is not stretched.
 */
object EmbedPaneLayout {
    fun contentSize(
        paneWidthPx: Int,
        paneHeightPx: Int,
        orientation: EmbedPaneOrientation,
    ): Pair<Int, Int> {
        if (paneWidthPx <= 0 || paneHeightPx <= 0) return 0 to 0
        return when (orientation) {
            EmbedPaneOrientation.DYNAMIC -> paneWidthPx to paneHeightPx
            EmbedPaneOrientation.PORTRAIT -> fitAspect(paneWidthPx, paneHeightPx, 9, 16)
            EmbedPaneOrientation.LANDSCAPE -> fitAspect(paneWidthPx, paneHeightPx, 16, 9)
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
}
