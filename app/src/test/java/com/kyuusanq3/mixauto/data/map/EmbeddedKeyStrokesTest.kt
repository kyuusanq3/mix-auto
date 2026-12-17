package com.kyuusanq3.mixauto.data.map

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbeddedKeyStrokesTest {

    @Test
    fun mapsALowerLetter() {
        val stroke = EmbeddedKeyStrokes.forCharacter('a')
        assertEquals(KeyEvent.KEYCODE_A, stroke!!.keyCode)
        assertEquals(0, stroke.metaState)
    }

    @Test
    fun mapsAShiftedUpperLetter() {
        val stroke = EmbeddedKeyStrokes.forCharacter('Q')
        assertEquals(KeyEvent.KEYCODE_Q, stroke!!.keyCode)
        assertEquals(KeyEvent.META_SHIFT_ON, stroke.metaState)
    }

    @Test
    fun mapsADigit() {
        val stroke = EmbeddedKeyStrokes.forCharacter('7')
        assertEquals(KeyEvent.KEYCODE_7, stroke!!.keyCode)
        assertEquals(0, stroke.metaState)
    }

    @Test
    fun mapsSpace() {
        val stroke = EmbeddedKeyStrokes.forCharacter(' ')
        assertEquals(KeyEvent.KEYCODE_SPACE, stroke!!.keyCode)
        assertEquals(0, stroke.metaState)
    }

    @Test
    fun mapsBackspace() {
        val stroke = EmbeddedKeyStrokes.backspace()
        assertEquals(KeyEvent.KEYCODE_DEL, stroke.keyCode)
        assertEquals(0, stroke.metaState)
    }

    @Test
    fun mapsEnter() {
        val stroke = EmbeddedKeyStrokes.enter()
        assertEquals(KeyEvent.KEYCODE_ENTER, stroke.keyCode)
        assertEquals(0, stroke.metaState)
    }

    @Test
    fun mapsKeyboardPunctuation() {
        assertEquals(KeyEvent.KEYCODE_PERIOD, EmbeddedKeyStrokes.forCharacter('.')!!.keyCode)
        assertEquals(KeyEvent.KEYCODE_COMMA, EmbeddedKeyStrokes.forCharacter(',')!!.keyCode)
        assertEquals(KeyEvent.KEYCODE_MINUS, EmbeddedKeyStrokes.forCharacter('-')!!.keyCode)
        assertEquals(KeyEvent.KEYCODE_APOSTROPHE, EmbeddedKeyStrokes.forCharacter('\'')!!.keyCode)
        assertEquals(KeyEvent.KEYCODE_SLASH, EmbeddedKeyStrokes.forCharacter('/')!!.keyCode)
    }

    @Test
    fun dropsAnUnknownCharacter() {
        assertNull(EmbeddedKeyStrokes.forCharacter('@'))
    }
}
