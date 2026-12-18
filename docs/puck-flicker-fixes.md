# Puck flicker — fixes already in the tree

Read this before changing padding, `applyStyle`, `setCameraMode`, `forceLocationUpdate`, or the location-layer renderer. Flicker was still reported on 2026-11-19 after the padding and camera guards. The 2026-12-18 fix is the indicator layer, below.

Do not re-apply these. Do not retune `blendDurationForSpeed`, `EXTRAPOLATION_MAX_MS`, `EXTRAPOLATION_MAX_M`, or puck offset fractions as a flicker fix. A new change needs a new hypothesis and a log (`MixAutoPuck`, caller string) that names a writer these guards do not already cover.

## Padding dedup (do not repeat)

**Driving padding dedup ignores map size** (2026-10, v0.1.4).

`DrivingViewportPaddingController.drivingPaddingNeedsUpdate()` used to compare raw `map.width` / `map.height`. A 1px Compose layout jitter (status strip, divider, system bars) looked like a padding change and re-pushed `paddingWhileTracking()` with the same 4dp-quantized offset. MapLibre restarts the `TRACKING_GPS` follow camera on that call, which looks like puck flicker while driving.

Live behavior: dedup on the quantized padding key only (`lastEngagedTrackingPadding` / `lastAppliedTrackingPadding`). No `lastPaddingMapWidth` / `lastPaddingMapHeight`. A real resize still changes the key.

Owner: `DrivingViewportPaddingController.kt`.

## Earlier flicker fixes (also do not repeat)

1. **Resume must not rebuild the puck** (2026-10, v0.1.4). `LocationTrackingController.activateLocationTracking()` skips `applyStyle` and engine recreate when `alreadyActivated`. Resume only sets `isLocationComponentEnabled = true`. `schedulePuckPaddingRestore()` re-applies padding and does not call `forceLocationUpdateForImmediateRender`.

2. **Do not re-enter `TRACKING_GPS` when already there** (2026-08). `NavigationCameraController.engageTrackingGpsWithPuckPadding()` returns after reapplying padding when `cameraMode == TRACKING_GPS`. Calling `setCameraMode(TRACKING_GPS)` again restarts the transition and the puck blinks.

3. **One GPS subscription** (2026-07). `BearingEnrichedLocationEngine.onRawFix` feeds HUD and nav. Do not add a second `requestLocationUpdates` on `rawLocationEngine`. While `shouldSmoothPuckMotion()`, skip `forceLocationUpdateForImmediateRender` (slider path uses `allowDuringSmoothing=true` plus `currentDisplayLocation()`). Suppress bearing-only puck emits while stopped (`SmoothingLocationEngine`).

4. **Layout padding only when the key changes** (2026-07). `handleMapLayoutChange` must not reapply padding on every layout tick. `activateFreeDriveTrackingMode` is a mode change, not a per-fix camera restart.

## Related centering fixes (not flicker, do not reuse them as a flicker patch)

These fixed the puck jumping to screen center. Re-applying them does not stop flicker, and doing the work twice (`applyStyle` or `setCameraMode` after the guard) brings flicker back.

- `ensurePuckAboveOverlays()` re-pushes `paddingWhileTracking` immediately after `applyStyle()`, because `applyStyle()` drops that offset.
- `MapLibreEngineImpl.startFreeDrive()` calls `refreshTrafficOverlay()` before `freeDriveSessionCoordinator.startFreeDrive()`, so the traffic `applyStyle()` is not in the middle of `engageTrackingGpsWithPuckPadding()`.
- `activateLocationTracking()` invalidates the padding cache before the first apply so a pause/resume native reset does not stick. Repeat activation reuses `locationEngine`.
- Do not call `paddingWhileTracking` while a `TRACKING_GPS` transition is in flight (`pendingPuckTrackingTransition`).
- `schedulePuckPaddingRestore()` runs from `MapViewHostCoordinator.onResume()` after `MapView.onResume()`, not from `MainActivity.onResume()` before the native camera is restored.

## Current fix (2026-12-18) — free-drive symbol rebuild

Do not revert `useSpecializedLocationLayer(true)` to "fix" z-order. Do not retune smoothing or padding for this flicker.

The default location component is a symbol layer. `SymbolLocationLayerRenderer.refreshSource()` runs `setGeoJson` on every puck lat/lng frame and every bearing frame. Free-drive follow-zoom makes it worse: `LocationComponent.onCameraMove` calls `updateAccuracyRadius` whenever zoom changes, and that also refreshes the same GeoJSON source even though `RenderMode.GPS` hides the accuracy layer. Rebuilding the symbol source drops the icon for a frame. That matches flicker while driving, with traffic on and the speed zoom animating, after the padding / `setCameraMode` guards above.

`LocationTrackingController.activateLocationTracking()` now activates with `useSpecializedLocationLayer(true)`. The indicator layer updates `location` / `bearing` properties instead of a GeoJSON source. The only runtime layer id is `FOREGROUND_LAYER`, which is already in `PUCK_LAYER_IDS`, so traffic and route layers still insert below the puck. `accuracyAlpha(0)` and `accuracyAnimationEnabled(false)` keep the accuracy disc off — the indicator draws that disc on the puck layer, and symbol GPS mode had hidden it.

`ensurePuckAboveOverlays()` → `applyStyle()` on traffic or route restack is still a one-shot image reset. It was not the steady free-drive flicker. Confirm with `MixAutoPuck` before changing that path. Do not retune `blendDurationForSpeed` or extrapolation constants for flicker.
