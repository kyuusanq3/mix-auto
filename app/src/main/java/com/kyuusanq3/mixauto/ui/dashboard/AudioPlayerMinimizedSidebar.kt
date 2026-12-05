package com.kyuusanq3.mixauto.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.data.map.TrafficFlowLevel
import com.kyuusanq3.mixauto.domain.map.CarMapEngine
import com.kyuusanq3.mixauto.domain.media.MediaPlaybackState
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.status.StatusBarViewModel
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.DeepCharcoal
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan
import com.kyuusanq3.mixauto.ui.theme.OnDark
import com.kyuusanq3.mixauto.ui.theme.TrafficFlowFree
import com.kyuusanq3.mixauto.ui.theme.TrafficFlowHeavy
import com.kyuusanq3.mixauto.ui.theme.TrafficFlowLight
import com.kyuusanq3.mixauto.ui.theme.TrafficFlowModerate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val TRAFFIC_REFRESH_MS = 3 * 60 * 1000L

/** Phase 3 sidebar for the minimized audio player: chevron + time + weather + traffic + visualizer + album art. */
@Composable
internal fun AudioPlayerMinimizedSidebar(
    onToggleMinimized: () -> Unit,
    chevronAlignment: Alignment = Alignment.TopCenter,
    mapEngine: CarMapEngine,
    showTraffic: Boolean,
    tomTomApiKey: String,
    mediaState: MediaPlaybackState,
    albumArtMode: AlbumArtMode,
    isPortrait: Boolean,
    isLeftHandDrive: Boolean,
    isShortcutsHorizontal: Boolean,
    modifier: Modifier = Modifier,
) {
    val statusBarViewModel: StatusBarViewModel = viewModel()
    val audioMeterStyle = viewModel<LauncherViewModel>().audioMeterStyle
    val mapUiState by mapEngine.uiState.collectAsStateWithLifecycle()
    val weatherState = statusBarViewModel.weatherState
    val trafficState = statusBarViewModel.trafficState
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            val delayMs = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(delayMs.coerceAtLeast(1_000L))
        }
    }

    val lat = mapUiState.currentLat
    val lng = mapUiState.currentLng
    val trafficBucketLat = lat?.let { kotlin.math.round(it * 50.0) / 50.0 }
    val trafficBucketLng = lng?.let { kotlin.math.round(it * 50.0) / 50.0 }

    LaunchedEffect(lat, lng) {
        if (lat != null && lng != null) {
            statusBarViewModel.refreshWeather(lat, lng)
        } else {
            statusBarViewModel.clearWeather()
        }
    }

    LaunchedEffect(trafficBucketLat, trafficBucketLng, showTraffic, tomTomApiKey) {
        if (trafficBucketLat != null && trafficBucketLng != null && showTraffic && tomTomApiKey.isNotBlank()) {
            while (true) {
                statusBarViewModel.refreshTraffic(trafficBucketLat, trafficBucketLng, tomTomApiKey)
                delay(TRAFFIC_REFRESH_MS)
            }
        } else {
            statusBarViewModel.clearTraffic()
        }
    }

    val locale = Locale.getDefault()
    val hourText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("hh", locale)) }
    val minuteText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("mm", locale)) }
    val amPmText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("a", locale)) }
    val monthText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("MMM", locale)) }
    val dayText = remember(now, locale) { now.format(DateTimeFormatter.ofPattern("d", locale)) }

    val trafficLevel = overallTrafficLevel(
        showTraffic = showTraffic,
        tomTomApiKey = tomTomApiKey,
        hasGps = lat != null && lng != null,
        isLoading = trafficState.isLoading,
        fetchSucceeded = trafficState.fetchSucceeded,
        headlines = trafficState.headlines.map { it.level },
    )
    val trafficTint = trafficIconColor(trafficLevel)

    val timeStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = OnDark,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = OnDark.copy(alpha = 0.72f),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val weatherIconStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val weatherTempStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 18.sp,
        lineHeight = 22.sp,
        color = ElectricCyan,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    val mediaOnRight = isLeftHandDrive || !isShortcutsHorizontal
    val expandGestures = Modifier.minimizedAudioExpandGestures(
        isPortrait = isPortrait,
        mediaOnRight = mediaOnRight,
        onExpand = onToggleMinimized,
    )

    if (isPortrait) {
        PortraitMinimizedBar(
            expandGestures = expandGestures,
            hourText = hourText,
            minuteText = minuteText,
            amPmText = amPmText,
            monthText = monthText,
            dayText = dayText,
            weatherState = weatherState,
            weatherTempStyle = weatherTempStyle,
            labelStyle = labelStyle,
            timeStyle = timeStyle,
            trafficTint = trafficTint,
            mediaState = mediaState,
            audioMeterStyle = audioMeterStyle,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepCharcoal)
            .then(expandGestures)
            .padding(CarDimensions.PaneGap),
        verticalArrangement = Arrangement.spacedBy(SECTION_GAP, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = hourText, style = timeStyle, maxLines = 1, textAlign = TextAlign.Center)
            Text(text = minuteText, style = timeStyle, maxLines = 1, textAlign = TextAlign.Center)
            Text(text = amPmText, style = labelStyle, maxLines = 1, textAlign = TextAlign.Center)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = dayText, style = labelStyle, maxLines = 1, textAlign = TextAlign.Center)
            Text(text = monthText, style = labelStyle, maxLines = 1, textAlign = TextAlign.Center)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(ITEM_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                weatherState.isLoading -> {
                    Text(text = "...", style = weatherIconStyle, maxLines = 1, textAlign = TextAlign.Center)
                }
                weatherState.snapshot != null -> {
                    Text(text = weatherState.snapshot!!.symbol, style = weatherIconStyle, maxLines = 1, textAlign = TextAlign.Center)
                }
                else -> {
                    Text(text = "--", style = weatherIconStyle, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
            when {
                weatherState.isLoading -> {
                    Text(text = "...", style = weatherTempStyle, maxLines = 1, textAlign = TextAlign.Center)
                }
                weatherState.snapshot != null -> {
                    val snap = weatherState.snapshot!!
                    Text(
                        text = snap.temperatureC.toString() + "\u00B0C",
                        style = weatherTempStyle,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
                else -> {
                    Text(text = "--", style = weatherTempStyle, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }

        Icon(
            imageVector = Icons.Filled.DirectionsCar,
            contentDescription = "Traffic",
            tint = trafficTint,
            modifier = Modifier.size(32.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP, Alignment.Bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MinimizedPlaybackMeter(
                mediaState = mediaState,
                audioMeterStyle = audioMeterStyle,
                wideBars = true,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val albumArtSide = maxWidth
                AlbumArtModeContent(
                    mode = AlbumArtMode.PLAIN,
                    albumArt = mediaState.albumArt,
                    isPlaying = mediaState.isPlaying,
                    playbackPositionMs = mediaState.playbackPositionMs,
                    modifier = Modifier.size(albumArtSide),
                )
            }
        }
    }
}

/** Compact horizontal bar for the minimized audio player in portrait: drag-down collapses to this strip. */
@Composable
private fun PortraitMinimizedBar(
    expandGestures: Modifier,
    hourText: String,
    minuteText: String,
    amPmText: String,
    monthText: String,
    dayText: String,
    weatherState: com.kyuusanq3.mixauto.ui.status.WeatherUiState,
    weatherTempStyle: androidx.compose.ui.text.TextStyle,
    labelStyle: androidx.compose.ui.text.TextStyle,
    timeStyle: androidx.compose.ui.text.TextStyle,
    trafficTint: Color,
    mediaState: MediaPlaybackState,
    audioMeterStyle: AudioMeterStyle,
    modifier: Modifier = Modifier,
) {
    val barTimeStyle = timeStyle.copy(fontSize = 20.sp, lineHeight = 24.sp)
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(DeepCharcoal)
            .then(expandGestures)
            .padding(horizontal = CarDimensions.PaneGap, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$hourText:$minuteText $amPmText",
            style = barTimeStyle,
            maxLines = 1,
        )
        Text(
            text = "$monthText $dayText",
            style = labelStyle,
            maxLines = 1,
        )
        when {
            weatherState.isLoading -> Text(text = "...", style = weatherTempStyle, maxLines = 1)
            weatherState.snapshot != null -> {
                val snap = weatherState.snapshot!!
                Text(
                    text = snap.symbol + " " + snap.temperatureC.toString() + "\u00B0C",
                    style = weatherTempStyle,
                    maxLines = 1,
                )
            }
            else -> Text(text = "--", style = weatherTempStyle, maxLines = 1)
        }
        Icon(
            imageVector = Icons.Filled.DirectionsCar,
            contentDescription = "Traffic",
            tint = trafficTint,
            modifier = Modifier.size(22.dp),
        )
        if (audioMeterStyle == AudioMeterStyle.PROGRESS_LINE) {
            MinimizedPlaybackMeter(
                mediaState = mediaState,
                audioMeterStyle = audioMeterStyle,
                wideBars = false,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
            MinimizedPlaybackMeter(
                mediaState = mediaState,
                audioMeterStyle = audioMeterStyle,
                wideBars = false,
                modifier = Modifier.width(48.dp).height(24.dp),
            )
        }
    }
}

@Composable
private fun MinimizedPlaybackMeter(
    mediaState: MediaPlaybackState,
    audioMeterStyle: AudioMeterStyle,
    wideBars: Boolean,
    modifier: Modifier = Modifier,
) {
    if (LocalEmbeddedPaneActive.current) return
    when (audioMeterStyle) {
        AudioMeterStyle.PROGRESS_LINE -> PlaybackProgressLine(
            isPlaying = mediaState.isPlaying,
            playbackPositionMs = mediaState.playbackPositionMs,
            durationMs = mediaState.durationMs,
            strokeWidth = 2.dp,
            modifier = modifier,
        )
        AudioMeterStyle.BARS -> DockMiniVisualizer(
            isPlaying = mediaState.isPlaying,
            playbackPositionMs = mediaState.playbackPositionMs,
            barCount = 5,
            wide = wideBars,
            modifier = modifier,
        )
    }
}

private val SECTION_GAP = 16.dp
private val ITEM_GAP = 2.dp
private val MINIMIZED_EXPAND_SWIPE_THRESHOLD = 40.dp

private fun Modifier.minimizedAudioExpandGestures(
    isPortrait: Boolean,
    mediaOnRight: Boolean,
    onExpand: () -> Unit,
): Modifier = composed {
    val onExpandState = rememberUpdatedState(onExpand)
    val swipeThresholdPx = with(LocalDensity.current) { MINIMIZED_EXPAND_SWIPE_THRESHOLD.toPx() }
    pointerInput(isPortrait, mediaOnRight, swipeThresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown()
            var drag = Offset.Zero
            var isDrag = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                drag += change.positionChange()
                if (drag.getDistance() > swipeThresholdPx) {
                    isDrag = true
                    change.consume()
                }
                if (!change.pressed) break
            }
            val shouldExpand = if (isDrag) {
                isExpandTowardMap(drag, isPortrait, mediaOnRight)
            } else {
                true
            }
            if (shouldExpand) {
                onExpandState.value()
            }
        }
    }
}

private fun isExpandTowardMap(drag: Offset, isPortrait: Boolean, mediaOnRight: Boolean): Boolean {
    val absX = abs(drag.x)
    val absY = abs(drag.y)
    return when {
        isPortrait -> absY > absX && drag.y < 0f
        mediaOnRight -> absX > absY && drag.x < 0f
        else -> absX > absY && drag.x > 0f
    }
}

private fun overallTrafficLevel(
    showTraffic: Boolean,
    tomTomApiKey: String,
    hasGps: Boolean,
    isLoading: Boolean,
    fetchSucceeded: Boolean,
    headlines: List<TrafficFlowLevel>,
): TrafficFlowLevel? {
    if (!showTraffic || tomTomApiKey.isBlank() || !hasGps) return null
    if (isLoading && headlines.isEmpty()) return null
    if (headlines.isEmpty()) {
        return if (fetchSucceeded) TrafficFlowLevel.CLEAR else null
    }
    return headlines.maxBy { levelRank(it) }
}

private fun levelRank(level: TrafficFlowLevel): Int = when (level) {
    TrafficFlowLevel.HEAVY -> 3
    TrafficFlowLevel.MODERATE -> 2
    TrafficFlowLevel.LIGHT -> 1
    TrafficFlowLevel.CLEAR -> 0
}

private fun trafficIconColor(level: TrafficFlowLevel?): Color = when (level) {
    TrafficFlowLevel.CLEAR -> TrafficFlowFree
    TrafficFlowLevel.LIGHT -> TrafficFlowLight
    TrafficFlowLevel.MODERATE -> TrafficFlowModerate
    TrafficFlowLevel.HEAVY -> TrafficFlowHeavy
    null -> OnDark.copy(alpha = 0.45f)
}