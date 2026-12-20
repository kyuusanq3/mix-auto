package com.kyuusanq3.mixauto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyuusanq3.mixauto.data.map.EmbeddedKeyStroke
import com.kyuusanq3.mixauto.data.map.EmbeddedKeyStrokes
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.DarkSurface
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan
import com.kyuusanq3.mixauto.ui.theme.OnAccent
import com.kyuusanq3.mixauto.ui.theme.OnDark

/**
 * Show button for the embed keyboard. Tap detection is not focusable, so it does not
 * take focus from a host text field such as the app drawer search.
 */
@Composable
internal fun EmbedKeyboardShowButton(
    enabled: Boolean,
    onShow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabledState = rememberUpdatedState(enabled)
    val onShowState = rememberUpdatedState(onShow)
    Box(
        modifier = modifier
            .size(CarDimensions.MinTapTarget)
            .focusProperties { canFocus = false }
            .background(DarkSurface, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures {
                    if (enabledState.value) onShowState.value()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Keyboard,
            contentDescription = "Keyboard",
            tint = ElectricCyan,
            modifier = Modifier.size(32.dp),
        )
    }
}

/**
 * Close button for the embed keyboard. Same non-focusable tap path as
 * [EmbedKeyboardShowButton], so it does not take focus from a host text field.
 */
@Composable
internal fun EmbedKeyboardCloseButton(
    enabled: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabledState = rememberUpdatedState(enabled)
    val onCloseState = rememberUpdatedState(onClose)
    Box(
        modifier = modifier
            .size(CarDimensions.MinTapTarget)
            .focusProperties { canFocus = false }
            .background(DarkSurface, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures {
                    if (enabledState.value) onCloseState.value()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Close keyboard",
            tint = ElectricCyan,
            modifier = Modifier.size(32.dp),
        )
    }
}

/**
 * Keyboard drawn under the embed surface. Keys inject [EmbeddedKeyStroke]s.
 * They are not focusable and do not call the input method, so the app drawer
 * keyboard keeps the host window while it is open.
 * [keysEnabled] is false while a host text field wants that keyboard. Taps are ignored
 * and the bar stays where it was, so the virtual display does not resize.
 */
@Composable
internal fun EmbeddedPaneKeyboard(
    keysEnabled: Boolean,
    onStroke: (EmbeddedKeyStroke) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var symbols by remember { mutableStateOf(false) }
    var shiftOn by remember { mutableStateOf(false) }
    val keysEnabledState = rememberUpdatedState(keysEnabled)
    val onStrokeState = rememberUpdatedState(onStroke)
    val onHideState = rememberUpdatedState(onHide)
    val rows = if (symbols) NUMBER_ROWS else LETTER_ROWS

    Column(
        modifier = modifier.height(KeyboardHeight),
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EmbedKeyboardCloseButton(
                enabled = keysEnabled,
                onClose = onHide,
            )
        }
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KeyGap),
            ) {
                row.forEach { cell ->
                    EmbedKey(
                        cell = cell,
                        active = shiftOn && cell.role == EmbedKeyRole.SHIFT,
                        onTap = {
                            if (keysEnabledState.value) {
                                dispatchEmbedKey(
                                cell = cell,
                                shiftOn = shiftOn,
                                onShiftChange = { shiftOn = it },
                                onSymbolsChange = { symbols = it },
                                symbols = symbols,
                                onStroke = onStrokeState.value,
                                onHide = onHideState.value,
                            )
                            }
                        },
                        modifier = Modifier.weight(cell.weight),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmbedKey(
    cell: EmbedKeyCell,
    active: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onTapState = rememberUpdatedState(onTap)
    val background = if (active) ElectricCyan else DarkSurface
    val labelColor = if (active) OnAccent else OnDark
    Box(
        modifier = modifier
            .height(KeyHeight)
            .focusProperties { canFocus = false }
            .background(background, RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectTapGestures { onTapState.value() }
            },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides labelColor) {
            CarLabelText(
                text = cell.label,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun dispatchEmbedKey(
    cell: EmbedKeyCell,
    shiftOn: Boolean,
    symbols: Boolean,
    onShiftChange: (Boolean) -> Unit,
    onSymbolsChange: (Boolean) -> Unit,
    onStroke: (EmbeddedKeyStroke) -> Unit,
    onHide: () -> Unit,
) {
    when (cell.role) {
        EmbedKeyRole.CHAR -> {
            val typed = if (shiftOn && cell.character in 'a'..'z') {
                cell.character.uppercaseChar()
            } else {
                cell.character
            }
            val stroke = EmbeddedKeyStrokes.forCharacter(typed) ?: return
            onStroke(stroke)
            if (shiftOn && cell.character in 'a'..'z') onShiftChange(false)
        }
        EmbedKeyRole.SHIFT -> onShiftChange(!shiftOn)
        EmbedKeyRole.BACKSPACE -> onStroke(EmbeddedKeyStrokes.backspace())
        EmbedKeyRole.ENTER -> onStroke(EmbeddedKeyStrokes.enter())
        EmbedKeyRole.SPACE -> {
            val stroke = EmbeddedKeyStrokes.forCharacter(' ') ?: return
            onStroke(stroke)
        }
        EmbedKeyRole.PAGE -> onSymbolsChange(!symbols)
        EmbedKeyRole.HIDE -> onHide()
    }
}

private enum class EmbedKeyRole {
    CHAR,
    SHIFT,
    BACKSPACE,
    ENTER,
    SPACE,
    PAGE,
    HIDE,
}

private data class EmbedKeyCell(
    val label: String,
    val role: EmbedKeyRole,
    val weight: Float = 1f,
    val character: Char = '\u0000',
)

private fun chars(text: String): List<EmbedKeyCell> {
    return text.map { ch ->
        EmbedKeyCell(label = ch.toString(), role = EmbedKeyRole.CHAR, character = ch)
    }
}

private val LETTER_ROWS = listOf(
    chars("qwertyuiop"),
    chars("asdfghjkl"),
    listOf(EmbedKeyCell("Shift", EmbedKeyRole.SHIFT, weight = 1.4f)) +
        chars("zxcvbnm") +
        listOf(EmbedKeyCell("Del", EmbedKeyRole.BACKSPACE, weight = 1.4f)),
    listOf(
        EmbedKeyCell("123", EmbedKeyRole.PAGE, weight = 1.3f),
        EmbedKeyCell("Space", EmbedKeyRole.SPACE, weight = 4f),
        EmbedKeyCell("Enter", EmbedKeyRole.ENTER, weight = 1.6f),
        EmbedKeyCell("Hide", EmbedKeyRole.HIDE, weight = 1.3f),
    ),
)

private val NUMBER_ROWS = listOf(
    chars("1234567890"),
    chars(".,-'/") + listOf(EmbedKeyCell("Del", EmbedKeyRole.BACKSPACE, weight = 1.4f)),
    listOf(EmbedKeyCell("Space", EmbedKeyRole.SPACE, weight = 1f)),
    listOf(
        EmbedKeyCell("ABC", EmbedKeyRole.PAGE, weight = 1.3f),
        EmbedKeyCell("Enter", EmbedKeyRole.ENTER, weight = 1.6f),
        EmbedKeyCell("Hide", EmbedKeyRole.HIDE, weight = 1.3f),
    ),
)

private val KeyHeight = 48.dp
private val KeyGap = 4.dp
private val KeyboardHeight =
    CarDimensions.MinTapTarget + KeyGap + KeyHeight * 4 + KeyGap * 3
