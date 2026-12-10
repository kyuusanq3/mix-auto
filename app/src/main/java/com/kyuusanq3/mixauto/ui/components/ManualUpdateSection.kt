package com.kyuusanq3.mixauto.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyuusanq3.mixauto.BuildConfig
import com.kyuusanq3.mixauto.R
import com.kyuusanq3.mixauto.ui.settings.AppUpdateState
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan
import com.kyuusanq3.mixauto.ui.theme.OledBlack

private val APK_MIME_TYPES = arrayOf(
    "application/vnd.android.package-archive",
    "application/octet-stream",
)

@Composable
internal fun ManualUpdateSection(
    state: AppUpdateState,
    onPickApk: (Uri) -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickApk(uri)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CarBodyText(
            text = "App Update",
            style = MaterialTheme.typography.bodyLarge,
        )
        CarLabelText(
            text = "Installed v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelMedium,
        )
        when (state) {
            AppUpdateState.Importing -> StatusRow(text = "Checking APK...")
            AppUpdateState.Installing -> StatusRow(
                text = "Installing - " + stringResource(R.string.app_name) + " will restart",
            )
            is AppUpdateState.ManualReady -> {
                Button(
                    onClick = onInstall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CarDimensions.PrimaryTapTarget),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = OledBlack,
                    ),
                ) {
                    CarBodyText(text = "Install v${state.versionName}")
                }
                Button(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CarDimensions.MinTapTarget),
                ) {
                    CarBodyText(text = "Cancel")
                }
            }
            is AppUpdateState.Error -> {
                CarLabelText(
                    text = state.message,
                    style = MaterialTheme.typography.labelMedium,
                )
                PickApkButton(onClick = { picker.launch(APK_MIME_TYPES) })
            }
            else -> PickApkButton(onClick = { picker.launch(APK_MIME_TYPES) })
        }
    }
}

@Composable
private fun PickApkButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(CarDimensions.MinTapTarget),
    ) {
        CarBodyText(text = "Install update from file")
    }
}

@Composable
private fun StatusRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CarDimensions.MinTapTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CarDimensions.PaneGap),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(CarDimensions.MinTapTarget / 2),
            color = ElectricCyan,
        )
        CarBodyText(text = text)
    }
}
