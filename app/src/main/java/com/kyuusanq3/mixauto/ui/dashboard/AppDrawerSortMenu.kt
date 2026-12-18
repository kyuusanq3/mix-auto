package com.kyuusanq3.mixauto.ui.dashboard

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.kyuusanq3.mixauto.data.apps.AppDrawerSortMode
import com.kyuusanq3.mixauto.ui.components.PanelHeaderIconButton
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan

@Composable
internal fun AppDrawerSortButton(
    mode: AppDrawerSortMode,
    onSelect: (AppDrawerSortMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        PanelHeaderIconButton(
            onClick = { expanded = true },
            contentDescription = mode.contentDescription,
            icon = appDrawerSortIcon(mode),
            large = true,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            AppDrawerSortMode.entries.forEach { choice ->
                val selected = choice == mode
                val color = if (selected) {
                    ElectricCyan
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                DropdownMenuItem(
                    text = { CarLabelText(choice.menuLabel) },
                    leadingIcon = {
                        Icon(
                            imageVector = appDrawerSortIcon(choice),
                            contentDescription = null,
                            tint = if (selected) ElectricCyan else MaterialTheme.colorScheme.primary,
                        )
                    },
                    colors = MenuDefaults.itemColors(textColor = color),
                    onClick = {
                        expanded = false
                        onSelect(choice)
                    },
                )
            }
        }
    }
}

private fun appDrawerSortIcon(mode: AppDrawerSortMode): ImageVector {
    return when (mode) {
        AppDrawerSortMode.RECENTLY_USED -> Icons.Filled.History
        AppDrawerSortMode.TOP_USED -> Icons.AutoMirrored.Filled.TrendingUp
        AppDrawerSortMode.ALPHABETICAL -> Icons.Filled.SortByAlpha
    }
}
