package com.kyuusanq3.mixauto.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.data.map.EmbedPaneOrientation
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarHeadlineText
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan
import com.kyuusanq3.mixauto.ui.theme.OledBlack

@Composable
fun EmbedOrientationDialog(
    packageName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
) {
    val launcherViewModel: LauncherViewModel = viewModel()
    var selected by remember(packageName) {
        mutableStateOf(launcherViewModel.embedOrientation(packageName))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledBlack,
        title = {
            CarHeadlineText(
                text = "How should this app open?",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                CarBodyText(
                    text = "This is the window shape in the map pane.",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                )
                EmbedOrientationChoice.entries.forEach { choice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = CarDimensions.MinTapTarget)
                            .clickable { selected = choice.orientation }
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == choice.orientation,
                            onClick = { selected = choice.orientation },
                            colors = RadioButtonDefaults.colors(selectedColor = ElectricCyan),
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            CarLabelText(
                                text = choice.title,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            CarBodyText(
                                text = choice.description,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    launcherViewModel.pinShortcutWithOrientation(packageName, selected)
                    onDismiss()
                },
                modifier = Modifier.height(CarDimensions.MinTapTarget),
            ) {
                CarLabelText(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(CarDimensions.MinTapTarget),
            ) {
                CarLabelText(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

private enum class EmbedOrientationChoice(
    val orientation: EmbedPaneOrientation,
    val title: String,
    val description: String,
) {
    MATCH(
        EmbedPaneOrientation.DYNAMIC,
        "Match the pane",
        "Fills the map area. A wide pane uses the app's landscape screen. A tall pane uses its portrait screen.",
    ),
    PHONE(
        EmbedPaneOrientation.PORTRAIT,
        "Phone",
        "A tall window in the center, with space on the sides. YouTube Music then shows its normal screen, with Home and Library, instead of the full-screen player.",
    ),
    WIDE(
        EmbedPaneOrientation.LANDSCAPE,
        "Wide",
        "A wide window. Maps and video stay on their landscape screen even when the pane is tall.",
    ),
}
