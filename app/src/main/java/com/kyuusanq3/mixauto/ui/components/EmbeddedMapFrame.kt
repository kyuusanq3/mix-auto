package com.kyuusanq3.mixauto.ui.components

import android.graphics.PixelFormat
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.data.map.EmbedPaneLayout
import com.kyuusanq3.mixauto.data.map.EmbeddedMapDisplay
import com.kyuusanq3.mixauto.data.map.EmbeddedMapHost
import com.kyuusanq3.mixauto.domain.map.CarMapEngine
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.OledBlack
import kotlinx.coroutines.delay

/**
 * Map-pane host that paints a shortcut-bar app via [EmbeddedMapDisplay] onto a [SurfaceView].
 * Replaces [CarMapViewContainer] while [targetPackage] is set for this session.
 *
 * Stops the MapLibre [engine] (pause + stop) while composed so its GL context is released.
 * The map pane's [AndroidView] resumes it when this frame leaves the composition.
 * Night-mode dim is drawn above the surface and must stay non-clickable so the embedded app
 * still gets touch events forwarded by the SurfaceView.
 *
 * The surface is not clipped. A parent compositing clip fights the [SurfaceView] hole-punch
 * that [EmbeddedMapDisplay] renders into, and on this head unit that path has taken the
 * process down shortly after the embedded app starts drawing.
 */
@Composable
fun EmbeddedMapFrame(
    engine: CarMapEngine,
    targetPackage: String,
    nightModeEnabled: Boolean = false,
    nightModeAuto: Boolean = false,
    reduceTopInset: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val launcherViewModel: LauncherViewModel = viewModel()
    val orientation = launcherViewModel.embedOrientation(targetPackage)
    var paneSize by remember { mutableStateOf(IntSize.Zero) }
    val contentSize = EmbedPaneLayout.contentSize(paneSize.width, paneSize.height, orientation)
    val display = remember { EmbeddedMapDisplay(context.applicationContext) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var surfaceReady by remember { mutableStateOf(false) }

    DisposableEffect(engine) {
        EmbeddedMapHost.register(display)
        // onStop releases the MapLibre EGL context. onPause alone leaves the GL thread
        // running under the embedded app and has crashed the process once tiles arrive.
        engine.onPause()
        engine.onStop()
        onDispose {
            display.release()
            EmbeddedMapHost.unregister(display)
        }
    }

    LaunchedEffect(targetPackage, surfaceReady) {
        if (!surfaceReady) return@LaunchedEffect
        // The first surface is often replaced when the buffer size is pinned.
        // Wait until that settles so Maps is not started against a surface that is
        // about to be destroyed.
        delay(LAUNCH_SETTLE_MS)
        statusMessage = if (display.launchPackage(targetPackage)) {
            null
        } else {
            "Could not open this app in the map pane."
        }
    }

    Box(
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
            .background(OledBlack)
            .onSizeChanged { paneSize = it },
        contentAlignment = Alignment.Center,
    ) {
        if (contentSize.first > 0 && contentSize.second > 0) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    val view = this
                    holder.setFormat(PixelFormat.OPAQUE)
                    setZOrderOnTop(false)
                    setZOrderMediaOverlay(false)
                    // The embedded app on the virtual display owns input focus for the
                    // gesture. If the host view also claims touch focus, the dispatcher
                    // flips window focus between displays mid-gesture and drops events —
                    // taps and drags in the pane start to feel finicky.
                    isFocusable = false
                    isFocusableInTouchMode = false
                    isClickable = false
                    holder.addCallback(object : SurfaceHolder.Callback {
                        // Pane size is the on-screen view. Buffer size is the producer surface,
                        // which we pin to ~2/3 so the embedded app shades fewer pixels.
                        fun sync(holder: SurfaceHolder, paneW: Int, paneH: Int, bufferW: Int, bufferH: Int) {
                            if (paneW <= 0 || paneH <= 0) return
                            val (scaledW, scaledH) = EmbeddedMapDisplay.scaledSize(paneW, paneH)
                            if (bufferW != scaledW || bufferH != scaledH) {
                                holder.setFixedSize(scaledW, scaledH)
                                return
                            }
                            if (!holder.surface.isValid) return
                            val metrics = ctx.resources.displayMetrics
                            val ok = display.attachSurface(
                                surface = holder.surface,
                                widthPx = paneW,
                                heightPx = paneH,
                                densityDpi = metrics.densityDpi,
                            )
                            surfaceReady = ok
                            if (!ok) {
                                statusMessage =
                                    "Embedded app unavailable (platform permissions or SELinux)."
                            }
                        }

                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val frame = holder.surfaceFrame
                            sync(holder, view.width, view.height, frame.width(), frame.height())
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            sync(holder, view.width, view.height, width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            // Keep the virtual display. Releasing here finishes the embedded
                            // task (DESTROY_CONTENT_ON_REMOVAL) on any surface blink.
                            surfaceReady = false
                            display.detachSurface()
                        }
                    })
                    setOnTouchListener { touched, event ->
                        // A batched MOVE turns a tap into a drag. Maps then cancels the
                        // click on Search, Home, a result row, and Start, while the map
                        // surface still pans.
                        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                            touched.requestUnbufferedDispatch(event)
                        }
                        display.injectMotionEvent(event)
                    }
                }
            },
            modifier = with(density) {
                Modifier.size(contentSize.first.toDp(), contentSize.second.toDp())
            },
            update = { view ->
                if (view.width <= 0 || view.height <= 0) return@AndroidView
                val (scaledW, scaledH) = EmbeddedMapDisplay.scaledSize(view.width, view.height)
                val frame = view.holder.surfaceFrame
                if (frame.width() != scaledW || frame.height() != scaledH) {
                    view.holder.setFixedSize(scaledW, scaledH)
                } else if (surfaceReady) {
                    display.resize(view.width, view.height)
                }
            },
        )
        }

        var isNightActive by remember {
            mutableStateOf(isNightModeActive(nightModeEnabled, nightModeAuto))
        }
        LaunchedEffect(nightModeEnabled, nightModeAuto) {
            while (true) {
                isNightActive = isNightModeActive(nightModeEnabled, nightModeAuto)
                if (!nightModeAuto) break
                val delayMs = 60_000L - (System.currentTimeMillis() % 60_000L)
                delay(delayMs.coerceAtLeast(1_000L))
            }
        }
        // Non-clickable dim — a clickable overlay would eat Maps touches.
        if (isNightActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = NIGHT_MODE_DIM_ALPHA)),
            )
        }

        statusMessage?.let { message ->
            CarBodyText(
                text = message,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(CarDimensions.PaneGap),
            )
        }
    }
}

private const val LAUNCH_SETTLE_MS = 300L
