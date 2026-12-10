package com.kyuusanq3.mixauto.data.map

import android.view.Display

internal data class EmbeddedRunningTask(
    val taskId: Int,
    val displayId: Int,
)

/**
 * Decides which tasks of an embedded package are on the virtual display and which
 * have escaped onto another display (usually the main one).
 */
internal object EmbeddedTaskPlacement {
    fun hasTaskOn(tasks: List<EmbeddedRunningTask>, displayId: Int): Boolean {
        if (displayId == Display.INVALID_DISPLAY) return false
        return tasks.any { it.displayId == displayId }
    }

    /**
     * Tasks that should be removed before a launch onto [keepDisplayId].
     * An unknown display id is left alone while the virtual display still exists,
     * so a failed lookup cannot kill the task that is actually in the pane.
     * After the display is gone ([keepDisplayId] invalid), every remaining task is outside.
     */
    fun tasksOutside(
        tasks: List<EmbeddedRunningTask>,
        keepDisplayId: Int,
    ): List<EmbeddedRunningTask> {
        if (keepDisplayId == Display.INVALID_DISPLAY) return tasks
        return tasks.filter { task ->
            task.displayId != Display.INVALID_DISPLAY && task.displayId != keepDisplayId
        }
    }
}
