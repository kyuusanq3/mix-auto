package com.kyuusanq3.mixauto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyuusanq3.mixauto.domain.map.CarMapEngine
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import kotlinx.coroutines.delay

@Composable
fun CarMapViewContainer(
    engine: CarMapEngine,
    onToggleSearch: () -> Unit,
    isDestinationPanelOpen: Boolean,
    onToggleMapSettings: () -> Unit,
    isMapSettingsPanelOpen: Boolean,
    nightModeEnabled: Boolean = false,
    nightModeAuto: Boolean = false,
    reduceTopInset: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, engine) {
        var pausedByLifecycle = false
        var stoppedByLifecycle = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> engine.onStart()
                Lifecycle.Event.ON_RESUME -> engine.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    pausedByLifecycle = true
                    engine.onPause()
                }
                Lifecycle.Event.ON_STOP -> {
                    stoppedByLifecycle = true
                    engine.onStop()
                }
                // Teardown is owned by [MapHostViewModel.onCleared] so the engine survives rotation.
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Layout switches detach the MapView while the activity is still up.
            // Pause before that detach. Skip when the activity already stopped.
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (!pausedByLifecycle) {
                    engine.onPause()
                }
                if (!stoppedByLifecycle) {
                    engine.onStop()
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .padding(
                start = CarDimensions.PaneGap,
                end = CarDimensions.PaneGap,
                bottom = CarDimensions.PaneGap,
                top = if (reduceTopInset) {
                    CarDimensions.StatusStripAdjacentGap
                } else {
                    CarDimensions.PaneGap
                },
            )
            .clip(MaterialTheme.shapes.medium)
            .onSizeChanged { engine.onMapHostLayoutChanged() },
    ) {
        AndroidView(
            factory = { context ->
                engine.createMapView(context).also {
                    // createMapView resumes a brand-new MapView. Re-entry after the pane
                    // embed called onStop needs an explicit start, and the extra call is a
                    // no-op when the view is already started.
                    engine.onStart()
                    engine.onResume()
                }
            },
            onRelease = {
                // Stop GL before Compose detaches the MapView. Detach-without-onStop leaves
                // the render thread drawing into a dead surface and aborts the process.
                engine.onPause()
                engine.onStop()
            },
            modifier = Modifier.fillMaxSize(),
        )

        var isNightActive by remember { mutableStateOf(isNightModeActive(nightModeEnabled, nightModeAuto)) }
        LaunchedEffect(nightModeEnabled, nightModeAuto) {
            while (true) {
                isNightActive = isNightModeActive(nightModeEnabled, nightModeAuto)
                if (!nightModeAuto) break
                val delayMs = 60_000L - (System.currentTimeMillis() % 60_000L)
                delay(delayMs.coerceAtLeast(1_000L))
            }
        }
        if (isNightActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = NIGHT_MODE_DIM_ALPHA)),
            )
        }

        val hudGap = CarDimensions.PaneGap
        val searchSize = CarDimensions.PrimaryTapTarget
        val navHudWidth = ((maxWidth - searchSize) / 2 - hudGap * 2).coerceAtLeast(0.dp)
        NavHudOverlay(
            engine = engine,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = hudGap, top = hudGap)
                .width(navHudWidth),
        )

        DestinationSearchFab(
            isOpen = isDestinationPanelOpen,
            onClick = onToggleSearch,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = CarDimensions.PaneGap),
        )

        MapToolbarOverlay(
            engine = engine,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(CarDimensions.PaneGap),
        )

        MapSettingsFab(
            isOpen = isMapSettingsPanelOpen,
            onClick = onToggleMapSettings,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = CarDimensions.PaneGap,
                    bottom = MapLibreAttributionReserveDp,
                ),
        )

        LighterTrafficAlternateOverlay(
            engine = engine,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = SpeedCircleBottomInset + SpeedCircleSize + CarDimensions.PaneGap),
        )

        RouteOverviewProgressOverlay(
            engine = engine,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        SpeedCircleOverlay(
            engine = engine,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = SpeedCircleBottomInset),
        )

        OfflineMapLabelOverlay(
            engine = engine,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(CarDimensions.PaneGap),
        )
    }
}
