package com.kyuusanq3.mixauto.ui.dashboard

import android.util.Log
import com.kyuusanq3.mixauto.StartupTrace
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyuusanq3.mixauto.BuildConfig
import com.kyuusanq3.mixauto.data.apps.AppLaunchStatsStore
import com.kyuusanq3.mixauto.data.apps.LaunchableAppEntry
import com.kyuusanq3.mixauto.ui.components.AppContextDropdownMenu
import com.kyuusanq3.mixauto.ui.components.EmbedOrientationDialog
import com.kyuusanq3.mixauto.ui.components.PanelHeaderIconButton
import com.kyuusanq3.mixauto.ui.components.PanelHeaderRow
import com.kyuusanq3.mixauto.ui.components.rememberAppIcon
import com.kyuusanq3.mixauto.ui.firstparty.FIRST_PARTY_APPS
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppEntry
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppId
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan
import com.kyuusanq3.mixauto.ui.theme.OledBlack

private const val TAG = "AppDrawerOverlay"

@Composable
fun AppDrawerOverlay(
    launchableApps: List<LaunchableAppEntry>,
    isLoading: Boolean,
    dockPinnedPackages: List<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onOpenFirstPartyApp: (FirstPartyAppId) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launcherViewModel: LauncherViewModel = viewModel()
    var queryField by remember { mutableStateOf(TextFieldValue("")) }
    val query = queryField.text
    var searchFocused by remember { mutableStateOf(false) }
    val queryToRecord by rememberUpdatedState(query)
    var searchAnchorWidth by remember { mutableStateOf(0.dp) }
    var searchAnchorHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val dockPinnedPackagesSet = remember(dockPinnedPackages) { dockPinnedPackages.toSet() }

    LaunchedEffect(launchableApps.size) {
        StartupTrace.mark("app drawer shown apps=" + launchableApps.size)
    }

    val filteredApps = remember(launchableApps, query) {
        if (query.length < 1) {
            launchableApps
        } else {
            launchableApps.filter { app ->
                app.label.contains(query, ignoreCase = true)
            }
        }
    }

    val filteredFirstPartyApps = remember(query) {
        val visibleFirstPartyApps = FIRST_PARTY_APPS.filter { app ->
            app.id != FirstPartyAppId.EMBEDDED_APPS || BuildConfig.HEADUNIT_SYSTEM
        }
        if (query.length < 1) {
            visibleFirstPartyApps
        } else {
            visibleFirstPartyApps.filter { app ->
                app.label.contains(query, ignoreCase = true)
            }
        }
    }
    val sortMode = launcherViewModel.appDrawerSortMode
    val launchStats = launcherViewModel.appLaunchStats
    val orderedCells = remember(filteredApps, filteredFirstPartyApps, sortMode, launchStats) {
        buildDrawerGridCells(
            mixAutoApps = filteredFirstPartyApps,
            apps = filteredApps,
            mode = sortMode,
            stats = launchStats,
        )
    }

    Surface(
        modifier = modifier,
        color = OledBlack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = CarDimensions.PaneGap * 2,
                    vertical = CarDimensions.PaneGap / 2,
                ),
        ) {
            PanelHeaderRow(
                title = "Apps",
                onClose = onDismiss,
                closeContentDescription = "Close app drawer",
                largeActions = true,
                afterTitle = {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = CarDimensions.PaneGap)
                            .onSizeChanged { size ->
                                searchAnchorHeightPx = size.height
                                searchAnchorWidth = with(density) { size.width.toDp() }
                            },
                    ) {
                        OutlinedTextField(
                            value = queryField,
                            onValueChange = { queryField = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { state ->
                                    if (searchFocused && !state.isFocused) {
                                        launcherViewModel.recordAppDrawerSearch(queryToRecord)
                                    }
                                    searchFocused = state.isFocused
                                },
                            placeholder = { CarLabelText("Search apps") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingIcon = if (query.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = {
                                            launcherViewModel.recordAppDrawerSearch(query)
                                            queryField = TextFieldValue("")
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Clear search",
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                cursorColor = ElectricCyan,
                                focusedIndicatorColor = ElectricCyan,
                                unfocusedIndicatorColor = MaterialTheme.colorScheme.outline,
                            ),
                        )
                        AppDrawerSearchHistoryDropdown(
                            expanded = searchFocused,
                            queries = appDrawerSearchSuggestions(
                                launcherViewModel.appDrawerSearchHistory,
                                query,
                            ),
                            menuWidth = searchAnchorWidth,
                            anchorHeightPx = searchAnchorHeightPx,
                            onSelect = { selected ->
                                queryField = TextFieldValue(
                                    text = selected,
                                    selection = TextRange(selected.length),
                                )
                                launcherViewModel.recordAppDrawerSearch(selected)
                            },
                        )
                    }
                },
            ) {
                AppDrawerSortButton(
                    mode = sortMode,
                    onSelect = launcherViewModel::updateAppDrawerSortMode,
                )
                PanelHeaderIconButton(
                    onClick = onOpenLauncherSettings,
                    contentDescription = "Launcher settings",
                    icon = Icons.Filled.Settings,
                    large = true,
                )
            }

            when {
                isLoading && filteredApps.isEmpty() && filteredFirstPartyApps.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(CarDimensions.PaneGap),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
                filteredApps.isEmpty() && filteredFirstPartyApps.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(CarDimensions.PaneGap),
                        contentAlignment = Alignment.Center,
                    ) {
                        CarBodyText("No apps found")
                    }
                }
                else -> {
                    val showAppGrid = filteredApps.isNotEmpty() || filteredFirstPartyApps.isNotEmpty()
                    if (!showAppGrid) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(CarDimensions.PaneGap),
                            contentAlignment = Alignment.Center,
                        ) {
                            CarBodyText("No apps found")
                        }
                    } else {
                        AppDrawerAppGrid(
                            cells = orderedCells,
                            columnCount = launcherViewModel.appDrawerColumnCount,
                            rowCount = launcherViewModel.appDrawerRowCount,
                            pagingMode = launcherViewModel.appDrawerPagingMode,
                            dockPinnedPackages = dockPinnedPackagesSet,
                            maxDockPinnedApps = maxDockPinnedApps,
                            onToggleDockPin = onToggleDockPin,
                            onLaunch = { app ->
                                launcherViewModel.recordAppDrawerSearch(query)
                                launchApp(context, app)
                            },
                            onLaunchMixAuto = { app ->
                                launcherViewModel.recordAppDrawerSearch(query)
                                onOpenFirstPartyApp(app.id)
                            },
                            labelSizeSp = launcherViewModel.appDrawerLabelSp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MixAutoDrawerItem(
    app: FirstPartyAppEntry,
    labelSizeSp: Int,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppDrawerSquareCard(
        modifier = modifier,
        onClick = onLaunch,
    ) {
        AppDrawerSquareFace(
            label = app.label,
            labelSizeSp = labelSizeSp,
            icon = { iconSize ->
                Icon(
                    imageVector = app.icon,
                    contentDescription = app.label,
                    modifier = Modifier.size(iconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
        )
    }
}

@Composable
internal fun AppDrawerItem(
    app: LaunchableAppEntry,
    isPinnedToDock: Boolean,
    canAddToDock: Boolean,
    onToggleDockPin: () -> Unit,
    onLaunch: () -> Unit,
    labelSizeSp: Int,
    modifier: Modifier = Modifier,
) {
    val icon = rememberAppIcon(app.packageName)
    var showMenu by remember { mutableStateOf(false) }
    var showEmbedForm by remember { mutableStateOf(false) }
    var embedConfirmLabel by remember { mutableStateOf("Add shortcut") }
    val currentToggleDockPin by rememberUpdatedState(onToggleDockPin)
    val pinnedState by rememberUpdatedState(isPinnedToDock)

    AppDrawerSquareCard(
        modifier = modifier,
        onClick = onLaunch,
        onLongClick = { showMenu = true },
        overlay = {
            if (showMenu) {
                AppContextDropdownMenu(
                    expanded = true,
                    onDismissRequest = { showMenu = false },
                    packageName = app.packageName,
                    isPinnedToDock = isPinnedToDock,
                    canAddToDock = canAddToDock,
                    onToggleDockPin = currentToggleDockPin,
                    onRequestEmbedForm = {
                        embedConfirmLabel = if (pinnedState) "Save" else "Add shortcut"
                        showEmbedForm = true
                    },
                )
            }
        },
    ) {
        AppDrawerSquareFace(
            label = app.label,
            labelSizeSp = labelSizeSp,
            icon = { iconSize ->
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(iconSize),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Android,
                        contentDescription = app.label,
                        modifier = Modifier.size(iconSize),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
    }
    if (showEmbedForm) {
        EmbedOrientationDialog(
            packageName = app.packageName,
            confirmLabel = embedConfirmLabel,
            onDismiss = { showEmbedForm = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppDrawerSquareCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    overlay: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        val tapModifier = if (onLongClick != null) {
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
        } else {
            Modifier.clickable(onClick = onClick)
        }
        Card(
            modifier = Modifier
                .fillMaxSize()
                .then(tapModifier),
        ) {
            content()
        }
        overlay?.invoke()
    }
}

@Composable
private fun AppDrawerSquareFace(
    label: String,
    labelSizeSp: Int,
    icon: @Composable (iconSize: Dp) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(CarDimensions.PaneGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            icon(minOf(maxWidth, maxHeight))
        }
        if (labelSizeSp > 0) {
            CarLabelText(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = labelSizeSp.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun launchApp(context: android.content.Context, app: LaunchableAppEntry) {
    try {
        val launchIntent = android.content.Intent(app.launchIntent)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    } catch (exception: Exception) {
        Log.w(TAG, "Failed to launch ${app.label}", exception)
        return
    }
    AppLaunchStatsStore(context).record(app.packageName)
}
