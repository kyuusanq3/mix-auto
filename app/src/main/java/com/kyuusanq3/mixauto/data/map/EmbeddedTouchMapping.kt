package com.kyuusanq3.mixauto.data.map

import android.view.InputDevice
import android.view.MotionEvent

/**
 * Maps a pane touch into the virtual display's own pixel space.
 *
 * [MotionEvent.transform] only updates the local transform. Injection forwards the raw
 * sample coordinates, which are still the finger's position on the host screen. A pan
 * still moves the map because the delta is intact, but the absolute point is shifted by
 * the pane's screen origin and the buffer scale, so Search, Home, a result row, and
 * Start never receive the hit.
 *
 * Obscured-window flags are cleared too. Clickable controls drop those events; the map
 * surface does not, so the same gesture can pan the map and never click.
 */
internal object EmbeddedTouchMapping {
    fun scaleLocalToDisplay(
        localX: Float,
        localY: Float,
        paneWidthPx: Int,
        paneHeightPx: Int,
        displayWidthPx: Int,
        displayHeightPx: Int,
    ): Pair<Float, Float>? {
        if (paneWidthPx <= 0 || paneHeightPx <= 0) return null
        if (displayWidthPx <= 0 || displayHeightPx <= 0) return null
        val scaleX = displayWidthPx.toFloat() / paneWidthPx.toFloat()
        val scaleY = displayHeightPx.toFloat() / paneHeightPx.toFloat()
        val maxX = (displayWidthPx - 1).coerceAtLeast(0).toFloat()
        val maxY = (displayHeightPx - 1).coerceAtLeast(0).toFloat()
        return (localX * scaleX).coerceIn(0f, maxX) to (localY * scaleY).coerceIn(0f, maxY)
    }

    fun clearObscuredFlags(flags: Int): Int {
        // FLAG_WINDOW_IS_OBSCURED = 0x1 (API 9),
        // FLAG_WINDOW_IS_PARTIALLY_OBSCURED = 0x2 (API 29). Literals so minSdk 24
        // does not look the newer field up at runtime.
        return flags and OBSCURED_FLAG.inv() and PARTIALLY_OBSCURED_FLAG.inv()
    }

    /**
     * A new event whose samples are view-local and scaled to the virtual-display buffer.
     * Does not mutate or retain [event]. Caller recycles the result.
     */
    fun copyDisplayEvent(
        event: MotionEvent,
        paneWidthPx: Int,
        paneHeightPx: Int,
        displayWidthPx: Int,
        displayHeightPx: Int,
    ): MotionEvent? {
        val pointerCount = event.pointerCount
        if (pointerCount <= 0) return null
        if (scaleLocalToDisplay(
                localX = 0f,
                localY = 0f,
                paneWidthPx = paneWidthPx,
                paneHeightPx = paneHeightPx,
                displayWidthPx = displayWidthPx,
                displayHeightPx = displayHeightPx,
            ) == null
        ) {
            return null
        }
        val props = Array(pointerCount) { MotionEvent.PointerProperties() }
        for (index in 0 until pointerCount) {
            event.getPointerProperties(index, props[index])
        }
        val useHistory = event.historySize > 0 && isMoveAction(event.actionMasked)
        val firstPos = if (useHistory) 0 else HISTORY_CURRENT
        val firstTime = if (useHistory) event.getHistoricalEventTime(0) else event.eventTime
        val copy = MotionEvent.obtain(
            event.downTime,
            firstTime,
            event.action,
            pointerCount,
            props,
            fillCoords(
                event,
                pointerCount,
                firstPos,
                paneWidthPx,
                paneHeightPx,
                displayWidthPx,
                displayHeightPx,
            ),
            event.metaState,
            event.buttonState,
            event.xPrecision,
            event.yPrecision,
            event.deviceId,
            event.edgeFlags,
            InputDevice.SOURCE_TOUCHSCREEN,
            clearObscuredFlags(event.flags),
        )
        if (!useHistory) return copy
        for (historyPos in 1 until event.historySize) {
            copy.addBatch(
                event.getHistoricalEventTime(historyPos),
                fillCoords(
                    event,
                    pointerCount,
                    historyPos,
                    paneWidthPx,
                    paneHeightPx,
                    displayWidthPx,
                    displayHeightPx,
                ),
                event.metaState,
            )
        }
        copy.addBatch(
            event.eventTime,
            fillCoords(
                event,
                pointerCount,
                HISTORY_CURRENT,
                paneWidthPx,
                paneHeightPx,
                displayWidthPx,
                displayHeightPx,
            ),
            event.metaState,
        )
        return copy
    }

    private fun isMoveAction(actionMasked: Int): Boolean {
        return actionMasked == MotionEvent.ACTION_MOVE ||
            actionMasked == MotionEvent.ACTION_HOVER_MOVE
    }

    private fun fillCoords(
        event: MotionEvent,
        pointerCount: Int,
        historyPos: Int,
        paneWidthPx: Int,
        paneHeightPx: Int,
        displayWidthPx: Int,
        displayHeightPx: Int,
    ): Array<MotionEvent.PointerCoords> {
        return Array(pointerCount) { index ->
            val coords = MotionEvent.PointerCoords()
            val localX: Float
            val localY: Float
            if (historyPos == HISTORY_CURRENT) {
                event.getPointerCoords(index, coords)
                localX = event.getX(index)
                localY = event.getY(index)
            } else {
                event.getHistoricalPointerCoords(index, historyPos, coords)
                localX = event.getHistoricalX(index, historyPos)
                localY = event.getHistoricalY(index, historyPos)
            }
            val mapped = scaleLocalToDisplay(
                localX,
                localY,
                paneWidthPx,
                paneHeightPx,
                displayWidthPx,
                displayHeightPx,
            )
            if (mapped != null) {
                coords.x = mapped.first
                coords.y = mapped.second
            }
            coords
        }
    }

    private const val HISTORY_CURRENT = -1
    private const val OBSCURED_FLAG = 0x1
    private const val PARTIALLY_OBSCURED_FLAG = 0x2
}
