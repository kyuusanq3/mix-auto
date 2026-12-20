package com.kyuusanq3.mixauto.ui.firstparty

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kyuusanq3.mixauto.ui.components.PanelHeaderRow
import com.kyuusanq3.mixauto.ui.components.SettingsSwitchRow
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.OledBlack

/**
 * Max Auto settings for opening shortcut apps in the map pane, plus the embed keyboard.
 */
@Composable
fun EmbeddedAppsScreen(
    embeddedAppsEnabled: Boolean,
    embeddedKeyboardEnabled: Boolean,
    onSetEmbeddedAppsEnabled: (Boolean) -> Unit,
    onSetEmbeddedKeyboardEnabled: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = OledBlack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = CarDimensions.PaneGap * 2, vertical = CarDimensions.PaneGap / 2),
        ) {
            PanelHeaderRow(
                title = "Embedded Apps",
                onClose = onDismiss,
                closeContentDescription = "Close Embedded Apps",
                largeActions = true,
            )

            SettingsSwitchRow(
                label = "Open apps in the embedded pane",
                checked = embeddedAppsEnabled,
                onCheckedChange = onSetEmbeddedAppsEnabled,
            )
            CarLabelText(
                text = if (embeddedAppsEnabled) {
                    "Pinned shortcuts and album art open in the map pane. Tap the same app again to return to the map."
                } else {
                    "Pinned shortcuts and album art open full screen, the same way Mix Auto launches apps."
                },
                modifier = Modifier.padding(bottom = CarDimensions.PaneGap),
            )

            if (embeddedAppsEnabled) {
                SettingsSwitchRow(
                    label = "Embedded keyboard",
                    checked = embeddedKeyboardEnabled,
                    onCheckedChange = onSetEmbeddedKeyboardEnabled,
                )
                CarLabelText(
                    text = "Shows a keyboard under the embedded app so you can type without leaving the pane.",
                )
            }
        }
    }
}
