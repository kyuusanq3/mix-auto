package com.kyuusanq3.mixauto.ui.dashboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyuusanq3.mixauto.data.apps.LaunchableAppEntry
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppEntry
import com.kyuusanq3.mixauto.ui.settings.AppDrawerPagingMode
import com.kyuusanq3.mixauto.ui.settings.LauncherPreferences
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarLabelText

internal val AppDrawerCellHeight = CarDimensions.AppIconSize + CarDimensions.PaneGap * 2

/** Fraction of the page a slow swipe must cross. Pager default is 0.5 (half the pane). */
private const val SWIPE_PAGE_POSITIONAL_THRESHOLD = 0.15f

private fun drawerCellHeight(available: Dp, rows: Int, gap: Dp): Dp {
    val safeRows = rows.coerceAtLeast(1)
    return ((available - gap * (safeRows - 1)) / safeRows)
        .coerceAtLeast(AppDrawerCellHeight)
}

private fun drawerCellWidth(available: Dp, columns: Int, gap: Dp): Dp {
    val safeColumns = columns.coerceAtLeast(1)
    return ((available - gap * (safeColumns - 1)) / safeColumns)
        .coerceAtLeast(AppDrawerCellHeight)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppDrawerAppGrid(
    cells: List<DrawerGridCell>,
    columnCount: Int,
    rowCount: Int,
    pagingMode: AppDrawerPagingMode,
    dockPinnedPackages: Set<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onLaunch: (LaunchableAppEntry) -> Unit,
    onLaunchMixAuto: (FirstPartyAppEntry) -> Unit = {},
    labelSizeSp: Int = LauncherPreferences.DEFAULT_APP_DRAWER_LABEL_SP,
    modifier: Modifier = Modifier,
) {
    val columns = columnCount.coerceIn(
        LauncherPreferences.MIN_APP_DRAWER_COLUMNS,
        LauncherPreferences.MAX_APP_DRAWER_COLUMNS,
    )
    val preferredRows = rowCount.coerceIn(
        LauncherPreferences.MIN_APP_DRAWER_ROWS,
        LauncherPreferences.MAX_APP_DRAWER_ROWS,
    )
    Column(modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val gap = CarDimensions.PaneGap
            val reserveIndicator = pagingMode.isSwipePaged
            val indicatorHeight = if (reserveIndicator) CarDimensions.PaneGap * 3 else 0.dp
            val gridHeight = (maxHeight - indicatorHeight).coerceAtLeast(AppDrawerCellHeight)
            val fittedFull = rowsThatFit(gridHeight, gap, AppDrawerCellHeight).coerceAtLeast(1)
            val fullRows = preferredRows.coerceAtMost(fittedFull).coerceAtLeast(1)
            val cellHeight = drawerCellHeight(gridHeight, fullRows, gap)
            val cellWidth = drawerCellWidth(maxWidth, columns, gap)
            val pageSlots = columns * fullRows
            val pages = remember(cells, pageSlots) {
                drawerCellPages(cells, pageSlots)
            }
            val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
            val swipeFlingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapPositionalThreshold = SWIPE_PAGE_POSITIONAL_THRESHOLD,
            )
            LaunchedEffect(pages.size) {
                val lastPage = (pages.size - 1).coerceAtLeast(0)
                if (pagerState.currentPage > lastPage) {
                    pagerState.scrollToPage(lastPage)
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if (reserveIndicator) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(indicatorHeight),
                    ) {
                        if (pages.size > 1) {
                            CarLabelText(
                                text = "Page ${pagerState.currentPage + 1} of ${pages.size}",
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (pagingMode) {
                        AppDrawerPagingMode.SCROLL_VERTICAL -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                items(
                                    items = cells,
                                    key = { it.slotKey() },
                                ) { cell ->
                                    when (cell) {
                                        is DrawerGridCell.MixAuto -> MixAutoDrawerItem(
                                            app = cell.app,
                                            labelSizeSp = labelSizeSp,
                                            onLaunch = { onLaunchMixAuto(cell.app) },
                                            modifier = Modifier.height(cellHeight),
                                        )
                                        is DrawerGridCell.Installed -> DrawerGridItem(
                                            app = cell.app,
                                            cellHeight = cellHeight,
                                            labelSizeSp = labelSizeSp,
                                            dockPinnedPackages = dockPinnedPackages,
                                            maxDockPinnedApps = maxDockPinnedApps,
                                            onToggleDockPin = onToggleDockPin,
                                            onLaunch = onLaunch,
                                        )
                                    }
                                }
                            }
                        }
                        AppDrawerPagingMode.SCROLL_HORIZONTAL -> {
                            val scrollCells = remember(cells, fullRows) {
                                columnMajorItems(items = cells, rows = fullRows)
                            }
                            LazyHorizontalGrid(
                                rows = GridCells.Fixed(fullRows),
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                items(
                                    items = scrollCells,
                                    key = { it.slotKey() },
                                ) { cell ->
                                    val itemModifier = Modifier
                                        .width(cellWidth)
                                        .fillMaxHeight()
                                    when (cell) {
                                        is DrawerGridCell.MixAuto -> MixAutoDrawerItem(
                                            app = cell.app,
                                            labelSizeSp = labelSizeSp,
                                            onLaunch = { onLaunchMixAuto(cell.app) },
                                            modifier = itemModifier,
                                        )
                                        is DrawerGridCell.Installed -> DrawerGridItem(
                                            app = cell.app,
                                            cellHeight = null,
                                            labelSizeSp = labelSizeSp,
                                            dockPinnedPackages = dockPinnedPackages,
                                            maxDockPinnedApps = maxDockPinnedApps,
                                            onToggleDockPin = onToggleDockPin,
                                            onLaunch = onLaunch,
                                            modifier = itemModifier,
                                        )
                                    }
                                }
                            }
                        }
                        AppDrawerPagingMode.SWIPE_HORIZONTAL -> {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                pageSpacing = gap,
                                flingBehavior = swipeFlingBehavior,
                            ) { page ->
                                SwipeDrawerPage(
                                    cells = pages.getOrElse(page) { emptyList() },
                                    columnCount = columns,
                                    pageRowSlots = fullRows,
                                    labelSizeSp = labelSizeSp,
                                    dockPinnedPackages = dockPinnedPackages,
                                    maxDockPinnedApps = maxDockPinnedApps,
                                    onToggleDockPin = onToggleDockPin,
                                    onLaunch = onLaunch,
                                    onLaunchMixAuto = onLaunchMixAuto,
                                )
                            }
                        }
                        AppDrawerPagingMode.SWIPE_VERTICAL -> {
                            VerticalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                pageSpacing = gap,
                                flingBehavior = swipeFlingBehavior,
                            ) { page ->
                                SwipeDrawerPage(
                                    cells = pages.getOrElse(page) { emptyList() },
                                    columnCount = columns,
                                    pageRowSlots = fullRows,
                                    labelSizeSp = labelSizeSp,
                                    dockPinnedPackages = dockPinnedPackages,
                                    maxDockPinnedApps = maxDockPinnedApps,
                                    onToggleDockPin = onToggleDockPin,
                                    onLaunch = onLaunch,
                                    onLaunchMixAuto = onLaunchMixAuto,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeDrawerPage(
    cells: List<DrawerGridCell>,
    columnCount: Int,
    pageRowSlots: Int,
    labelSizeSp: Int,
    dockPinnedPackages: Set<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onLaunch: (LaunchableAppEntry) -> Unit,
    onLaunchMixAuto: (FirstPartyAppEntry) -> Unit,
) {
    key(cells.joinToString(separator = ",") { it.slotKey() }) {
        AppDrawerPage(
            cells = cells,
            columnCount = columnCount,
            pageRowSlots = pageRowSlots,
            labelSizeSp = labelSizeSp,
            dockPinnedPackages = dockPinnedPackages,
            maxDockPinnedApps = maxDockPinnedApps,
            onToggleDockPin = onToggleDockPin,
            onLaunch = onLaunch,
            onLaunchMixAuto = onLaunchMixAuto,
        )
    }
}

@Composable
private fun AppDrawerPage(
    cells: List<DrawerGridCell>,
    columnCount: Int,
    pageRowSlots: Int,
    labelSizeSp: Int,
    dockPinnedPackages: Set<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onLaunch: (LaunchableAppEntry) -> Unit,
    onLaunchMixAuto: (FirstPartyAppEntry) -> Unit,
) {
    val rows = remember(cells, columnCount) { cells.chunked(columnCount) }
    val slots = pageRowSlots.coerceAtLeast(1)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(CarDimensions.PaneGap),
    ) {
        repeat(slots) { index ->
            val rowCells = rows.getOrNull(index)
            if (rowCells != null) {
                DrawerMixedRow(
                    rowCells = rowCells,
                    columnCount = columnCount,
                    labelSizeSp = labelSizeSp,
                    dockPinnedPackages = dockPinnedPackages,
                    maxDockPinnedApps = maxDockPinnedApps,
                    onToggleDockPin = onToggleDockPin,
                    onLaunch = onLaunch,
                    onLaunchMixAuto = onLaunchMixAuto,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DrawerMixedRow(
    rowCells: List<DrawerGridCell>,
    columnCount: Int,
    labelSizeSp: Int,
    dockPinnedPackages: Set<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onLaunch: (LaunchableAppEntry) -> Unit,
    onLaunchMixAuto: (FirstPartyAppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CarDimensions.PaneGap),
    ) {
        rowCells.forEach { cell ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                key(cell.slotKey()) {
                    when (cell) {
                        is DrawerGridCell.MixAuto -> MixAutoDrawerItem(
                            app = cell.app,
                            labelSizeSp = labelSizeSp,
                            onLaunch = { onLaunchMixAuto(cell.app) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        is DrawerGridCell.Installed -> DrawerGridItem(
                            app = cell.app,
                            cellHeight = null,
                            labelSizeSp = labelSizeSp,
                            dockPinnedPackages = dockPinnedPackages,
                            maxDockPinnedApps = maxDockPinnedApps,
                            onToggleDockPin = onToggleDockPin,
                            onLaunch = onLaunch,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        repeat(columnCount - rowCells.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

private fun <T> columnMajorItems(items: List<T>, rows: Int): List<T> {
    if (rows <= 1 || items.isEmpty()) return items
    val columns = (items.size + rows - 1) / rows
    val ordered = ArrayList<T>(items.size)
    for (column in 0 until columns) {
        for (row in 0 until rows) {
            val index = row * columns + column
            if (index < items.size) {
                ordered.add(items[index])
            }
        }
    }
    return ordered
}

private fun rowsThatFit(height: Dp, gap: Dp, cellHeight: Dp): Int {
    if (height < cellHeight) return 0
    return ((height + gap) / (cellHeight + gap)).toInt()
}

private fun drawerCellPages(
    cells: List<DrawerGridCell>,
    pageSlots: Int,
): List<List<DrawerGridCell>> {
    if (cells.isEmpty()) return listOf(emptyList())
    return cells.chunked(pageSlots.coerceAtLeast(1))
}

@Composable
private fun DrawerGridItem(
    app: LaunchableAppEntry,
    cellHeight: Dp?,
    labelSizeSp: Int,
    dockPinnedPackages: Set<String>,
    maxDockPinnedApps: Int,
    onToggleDockPin: (String) -> Unit,
    onLaunch: (LaunchableAppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizeModifier = if (cellHeight != null) {
        modifier.height(cellHeight)
    } else {
        modifier.fillMaxHeight()
    }
    val isPinnedToDock = app.packageName in dockPinnedPackages
    AppDrawerItem(
        app = app,
        isPinnedToDock = isPinnedToDock,
        canAddToDock = isPinnedToDock || dockPinnedPackages.size < maxDockPinnedApps,
        onToggleDockPin = { onToggleDockPin(app.packageName) },
        onLaunch = { onLaunch(app) },
        labelSizeSp = labelSizeSp,
        modifier = sizeModifier,
    )
}
