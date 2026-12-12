package com.kyuusanq3.mixauto.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.data.map.EmbedPaneLayout
import com.kyuusanq3.mixauto.data.map.EmbedPaneOrientation
import com.kyuusanq3.mixauto.data.map.EmbedWindowSpec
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
    val deviceDpi = LocalContext.current.resources.displayMetrics.densityDpi
    val saved = remember(packageName) { launcherViewModel.embedWindow(packageName) }
    var selected by remember(packageName) { mutableStateOf(saved.orientation) }
    var dpiText by remember(packageName) {
        mutableStateOf(saved.densityDpi?.toString().orEmpty())
    }
    DisposableEffect(Unit) {
        launcherViewModel.hostImeOverlayOpen = true
        onDispose { launcherViewModel.hostImeOverlayOpen = false }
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
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                CarBodyText(
                    text = "This is the screen the app sees in the map pane.",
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
                CarBodyText(
                    text = "Density",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 12.dp),
                )
                OutlinedTextField(
                    value = dpiText,
                    onValueChange = { next ->
                        dpiText = next.filter { it.isDigit() }.take(4)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CarDimensions.PrimaryTapTarget + CarDimensions.PaneGap),
                    placeholder = {
                        CarBodyText(
                            text = deviceDpi.toString(),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = OledBlack,
                        unfocusedContainerColor = OledBlack,
                        focusedTextColor = ElectricCyan,
                        unfocusedTextColor = ElectricCyan,
                    ),
                )
                CarBodyText(
                    text = "A lower number makes apps treat this window as a bigger screen. " +
                        "Leave it blank to use this unit. Phone and tablet keep their layout; " +
                        "the number only changes how sharp the picture is.",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 6,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val dpi = dpiText.trim().toIntOrNull()?.let { EmbedPaneLayout.clampDpi(it) }
                    launcherViewModel.pinShortcutWithOrientation(
                        packageName,
                        EmbedWindowSpec(selected, dpi),
                    )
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
        "Dynamic",
        "Fills the map area. The app sees this pane's size.",
    ),
    PHONE(
        EmbedPaneOrientation.PHONE_LANDSCAPE,
        "Phone landscape",
        "A wide phone screen. Music and video use the phone's landscape player.",
    ),
    TABLET(
        EmbedPaneOrientation.TABLET_LANDSCAPE,
        "Tablet landscape",
        "A wide tablet screen. YouTube Music shows the playlist next to the player.",
    ),
}
