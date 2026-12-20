package com.kyuusanq3.mixauto.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.BuildConfig
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.theme.CarLabelText

private const val TAG = "AppContextMenu"

fun openAppInfo(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (exception: Exception) {
        Log.w(TAG, "Failed to open app info for $packageName", exception)
    }
}

@Composable
fun AppContextDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    packageName: String,
    isPinnedToDock: Boolean,
    canAddToDock: Boolean,
    onToggleDockPin: () -> Unit,
    onRequestEmbedForm: () -> Unit = {},
    offset: DpOffset = DpOffset.Zero,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcherViewModel: LauncherViewModel = viewModel()
    val embedUiEnabled = BuildConfig.HEADUNIT_SYSTEM && launcherViewModel.embeddedAppsEnabled

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
    ) {
        DropdownMenuItem(
            text = {
                CarLabelText(
                    if (isPinnedToDock) "Remove from shortcut bar" else "Add to shortcut bar",
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isPinnedToDock) Icons.Filled.Delete else Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            enabled = isPinnedToDock || canAddToDock,
            onClick = {
                onDismissRequest()
                if (!isPinnedToDock && embedUiEnabled) {
                    onRequestEmbedForm()
                } else {
                    onToggleDockPin()
                }
            },
        )
        if (isPinnedToDock && embedUiEnabled) {
            DropdownMenuItem(
                text = { CarLabelText("Embed window") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.StayCurrentPortrait,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                onClick = {
                    onDismissRequest()
                    onRequestEmbedForm()
                },
            )
        }
        DropdownMenuItem(
            text = { CarLabelText("App Info") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            onClick = {
                onDismissRequest()
                openAppInfo(context, packageName)
            },
        )
    }
}
