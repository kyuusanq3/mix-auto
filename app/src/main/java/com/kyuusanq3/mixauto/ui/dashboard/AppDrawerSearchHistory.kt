package com.kyuusanq3.mixauto.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.DarkSurface
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan

internal const val MAX_APP_DRAWER_SEARCH_HISTORY = 3

internal fun recordAppDrawerSearchQuery(history: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return history
    val filtered = history.filterNot { existing ->
        existing.equals(trimmed, ignoreCase = true)
    }
    return (listOf(trimmed) + filtered).take(MAX_APP_DRAWER_SEARCH_HISTORY)
}

/** Recent queries for the search-field dropdown. Blank text shows the saved list. Typed text keeps contains-matches and drops an exact match. */
internal fun appDrawerSearchSuggestions(history: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    val matched = if (trimmed.isEmpty()) {
        history
    } else {
        history.filter { entry ->
            entry.contains(trimmed, ignoreCase = true) &&
                !entry.equals(trimmed, ignoreCase = true)
        }
    }
    return matched.take(MAX_APP_DRAWER_SEARCH_HISTORY)
}

@Composable
internal fun AppDrawerSearchHistoryDropdown(
    expanded: Boolean,
    queries: List<String>,
    menuWidth: Dp,
    anchorHeightPx: Int,
    onSelect: (String) -> Unit,
) {
    val visible = queries.take(MAX_APP_DRAWER_SEARCH_HISTORY)
    if (!expanded || visible.isEmpty() || menuWidth <= 0.dp) return
    val gapPx = with(LocalDensity.current) { CarDimensions.PaneGap.roundToPx() }
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, anchorHeightPx + gapPx),
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier.width(menuWidth),
            color = DarkSurface,
            shape = RoundedCornerShape(CarDimensions.CardCornerRadius),
            shadowElevation = CarDimensions.CardElevation,
        ) {
            Column {
                visible.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = CarDimensions.MinTapTarget)
                            .clickable { onSelect(entry) }
                            .padding(horizontal = CarDimensions.PaneGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(CarDimensions.PanelCompactHeaderIconSize),
                        )
                        CarBodyText(
                            text = entry,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = CarDimensions.PaneGap),
                        )
                    }
                }
            }
        }
    }
}
