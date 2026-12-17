package com.kyuusanq3.mixauto.data.map

import android.view.KeyEvent

/**
 * One key to inject into the embedded display.
 * [metaState] is a [KeyEvent] meta mask. Shifted letters use [KeyEvent.META_SHIFT_ON].
 */
internal data class EmbeddedKeyStroke(
    val keyCode: Int,
    val metaState: Int,
)

/**
 * Maps a typed character to a key code without [android.view.KeyCharacterMap],
 * so unit tests can run on the local JVM.
 * Letters, digits, space, and the embed keyboard's punctuation are recognized.
 * Anything else returns null.
 */
internal object EmbeddedKeyStrokes {
    fun forCharacter(c: Char): EmbeddedKeyStroke? {
        return when {
            c in 'a'..'z' -> EmbeddedKeyStroke(KeyEvent.KEYCODE_A + (c - 'a'), 0)
            c in 'A'..'Z' -> EmbeddedKeyStroke(
                KeyEvent.KEYCODE_A + (c - 'A'),
                KeyEvent.META_SHIFT_ON,
            )
            c in '0'..'9' -> EmbeddedKeyStroke(KeyEvent.KEYCODE_0 + (c - '0'), 0)
            c == ' ' -> EmbeddedKeyStroke(KeyEvent.KEYCODE_SPACE, 0)
            else -> PUNCTUATION[c]?.let { EmbeddedKeyStroke(it, 0) }
        }
    }

    fun backspace(): EmbeddedKeyStroke = EmbeddedKeyStroke(KeyEvent.KEYCODE_DEL, 0)

    fun enter(): EmbeddedKeyStroke = EmbeddedKeyStroke(KeyEvent.KEYCODE_ENTER, 0)

    private val PUNCTUATION = mapOf(
        '.' to KeyEvent.KEYCODE_PERIOD,
        ',' to KeyEvent.KEYCODE_COMMA,
        '-' to KeyEvent.KEYCODE_MINUS,
        '\'' to KeyEvent.KEYCODE_APOSTROPHE,
        '/' to KeyEvent.KEYCODE_SLASH,
    )
}
