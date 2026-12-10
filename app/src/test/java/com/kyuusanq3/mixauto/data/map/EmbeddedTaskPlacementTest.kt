package com.kyuusanq3.mixauto.data.map

import android.view.Display
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddedTaskPlacementTest {

    @Test
    fun taskOnTheVirtualDisplayIsKept() {
        val tasks = listOf(EmbeddedRunningTask(taskId = 4, displayId = 7))
        assertTrue(EmbeddedTaskPlacement.hasTaskOn(tasks, 7))
        assertTrue(EmbeddedTaskPlacement.tasksOutside(tasks, 7).isEmpty())
    }

    @Test
    fun taskOnTheMainDisplayIsOutside() {
        val tasks = listOf(
            EmbeddedRunningTask(taskId = 4, displayId = 7),
            EmbeddedRunningTask(taskId = 9, displayId = Display.DEFAULT_DISPLAY),
        )
        val outside = EmbeddedTaskPlacement.tasksOutside(tasks, 7)
        assertEquals(listOf(9), outside.map { it.taskId })
    }

    @Test
    fun unknownDisplayIdIsNotRemovedWhileThePaneExists() {
        val tasks = listOf(EmbeddedRunningTask(taskId = 3, displayId = Display.INVALID_DISPLAY))
        assertFalse(EmbeddedTaskPlacement.hasTaskOn(tasks, 7))
        assertTrue(EmbeddedTaskPlacement.tasksOutside(tasks, 7).isEmpty())
    }

    @Test
    fun everyTaskIsOutsideAfterTheVirtualDisplayIsGone() {
        val tasks = listOf(
            EmbeddedRunningTask(taskId = 3, displayId = Display.INVALID_DISPLAY),
            EmbeddedRunningTask(taskId = 9, displayId = Display.DEFAULT_DISPLAY),
        )
        val outside = EmbeddedTaskPlacement.tasksOutside(tasks, Display.INVALID_DISPLAY)
        assertEquals(listOf(3, 9), outside.map { it.taskId })
    }
}
