package com.kyuusanq3.mixauto.ui.dashboard

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.BuildConfig
import com.kyuusanq3.mixauto.domain.media.MediaPlaybackState
import com.kyuusanq3.mixauto.ui.components.AudioPlayerListContent
import com.kyuusanq3.mixauto.ui.components.PanelHeaderIconButton
import com.kyuusanq3.mixauto.ui.components.canLaunchApp
import com.kyuusanq3.mixauto.ui.components.launchAppByPackage
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.theme.CarBodyText
import com.kyuusanq3.mixauto.ui.theme.CarDimensions
import com.kyuusanq3.mixauto.ui.theme.CarHeadlineText
import com.kyuusanq3.mixauto.ui.theme.CarLabelText
import com.kyuusanq3.mixauto.ui.theme.DarkSurface
import com.kyuusanq3.mixauto.ui.theme.ElectricCyan

private val ImmersiveSwipeThreshold = 40.dp
private val ImmersiveVisualizerHeight = 112.dp
private const val IMMERSIVE_VISUALIZER_BAR_COUNT = 24

/**
 * Immersive now-playing layout: opaque album-art background, title/artist at top,
 * meter at the bottom (zigzag progress line by default, or spectrum bars).
 * Long-press opens Audio Settings (not art-mode picker).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImmersiveMediaPlayerContent(
    mediaState: MediaPlaybackState,
    defaultAudioPackage: String,
    onSetDefaultAudioPackage: (String) -> Unit,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleLike: () -> Unit,
    reduceTopInset: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launcherViewModel: LauncherViewModel = viewModel()
    val onOpenAudioSettings = { launcherViewModel.setActivePanel(ActivePanel.AUDIO_SETTINGS) }
    val needsDefaultSetup = defaultAudioPackage.isBlank() &&
        !mediaState.hasActiveSession &&
        !mediaState.needsNotificationAccess
    val swipeThresholdPx = with(LocalDensity.current) { ImmersiveSwipeThreshold.toPx() }
    val onPlayPauseState = rememberUpdatedState(onPlayPause)
    val onSkipPreviousState = rememberUpdatedState(onSkipPrevious)
    val onSkipNextState = rememberUpdatedState(onSkipNext)
    val onToggleLikeState = rememberUpdatedState(onToggleLike)
    val supportsLikeState = rememberUpdatedState(mediaState.supportsLike)
    val hasActiveSessionState = rememberUpdatedState(mediaState.hasActiveSession)
    val sourcePackageState = rememberUpdatedState(mediaState.sourcePackage)
    val onOpenAudioSettingsState = rememberUpdatedState(onOpenAudioSettings)
    val playbackPackage = playbackPackageForPane(mediaState, defaultAudioPackage)
    val playerPaneActive = BuildConfig.HEADUNIT_SYSTEM &&
        playbackPackage.isNotBlank() &&
        launcherViewModel.embeddedPanePackage == playbackPackage
    val fallbackResumeLink = launcherViewModel.audioFallbackResumeLink.takeIf { it.isNotBlank() }
    val showIdleLinkFallback = !mediaState.hasActiveSession && fallbackResumeLink != null
    val showIdleDefaultPlayerFallback = !mediaState.hasActiveSession &&
        fallbackResumeLink == null &&
        defaultAudioPackage.isNotBlank()
    val showAutoplayPending = mediaState.isAutoplayPending && !mediaState.hasActiveSession

    ElevatedCard(
        modifier = modifier.padding(
            start = CarDimensions.PaneGap,
            end = CarDimensions.PaneGap,
            bottom = CarDimensions.PaneGap,
            top = if (reduceTopInset) {
                CarDimensions.StatusStripAdjacentGap
            } else {
                CarDimensions.PaneGap
            },
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = CarDimensions.CardElevation),
        colors = CardDefaults.elevatedCardColors(
            containerColor = DarkSurface,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (needsDefaultSetup) {
                AudioPlayerListContent(
                    defaultAudioPackage = defaultAudioPackage,
                    headerTitle = null,
                    headerMessage = "Choose the default audio source",
                    showCloseButton = false,
                    showLongPressHint = false,
                    onDismiss = {},
                    onAppClick = { app ->
                        onSetDefaultAudioPackage(app.packageName)
                        launchAppByPackage(context, app.packageName)
                    },
                    onRequestSetDefault = {},
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (mediaState.needsNotificationAccess) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(CarDimensions.PaneGap),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CarBodyText(
                        text = "Enable notification access to show now playing from YouTube Music and other apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                    )
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        },
                        modifier = Modifier
                            .padding(top = CarDimensions.PaneGap)
                            .height(CarDimensions.MinTapTarget),
                    ) {
                        CarLabelText(
                            text = "Open Access Settings",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            } else {
                val gestureModifier = Modifier.pointerInput(
                    mediaState.hasActiveSession,
                    mediaState.supportsLike,
                    swipeThresholdPx,
                ) {
                    detectPlaybackArtGestures(
                        swipeThresholdPx = swipeThresholdPx,
                        hasActiveSession = { hasActiveSessionState.value },
                        supportsLike = { supportsLikeState.value },
                        onOpenApp = {
                            openAlbumArtApp(
                                context = context,
                                packageName = sourcePackageState.value,
                                launcherViewModel = launcherViewModel,
                            )
                        },
                        onPlayPause = { onPlayPauseState.value() },
                        onSkipPrevious = { onSkipPreviousState.value() },
                        onSkipNext = { onSkipNextState.value() },
                        onToggleLike = { onToggleLikeState.value() },
                        onLongPress = { onOpenAudioSettingsState.value() },
                    )
                }
                val artInteractionModifier = when {
                    showIdleLinkFallback -> Modifier.combinedClickable(
                        onClick = {
                            launchManualFallbackLink(
                                context = context,
                                resumeLink = fallbackResumeLink.orEmpty(),
                                preferredPackage = defaultAudioPackage.takeIf { it.isNotBlank() },
                            )
                        },
                        onLongClick = onOpenAudioSettings,
                    )
                    showIdleDefaultPlayerFallback -> Modifier.combinedClickable(
                        onClick = {
                            openAlbumArtApp(
                                context = context,
                                packageName = defaultAudioPackage,
                                launcherViewModel = launcherViewModel,
                            )
                        },
                        onLongClick = onOpenAudioSettings,
                    )
                    else -> gestureModifier
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(artInteractionModifier),
                ) {
                    if (mediaState.albumArt != null) {
                        Image(
                            bitmap = mediaState.albumArt.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.55f),
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.55f),
                                    ),
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CarDimensions.PaneGap),
                    ) {
                        if (!showIdleLinkFallback && !showAutoplayPending) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = CarDimensions.PanelHeaderTapTarget),
                            ) {
                                when {
                                    mediaState.hasActiveSession -> {
                                        CarHeadlineText(
                                            text = mediaState.displayTitle,
                                            style = MaterialTheme.typography.headlineMedium,
                                        )
                                        if (mediaState.displayArtist.isNotBlank()) {
                                            CarBodyText(
                                                text = mediaState.displayArtist,
                                                modifier = Modifier.padding(top = 4.dp),
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    showIdleDefaultPlayerFallback -> {
                                        CarBodyText(
                                            text = "Start music on the player manually",
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 2,
                                        )
                                    }
                                    else -> {
                                        CarHeadlineText(
                                            text = mediaState.displayTitle,
                                            style = MaterialTheme.typography.headlineMedium,
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (showAutoplayPending) {
                                AutoplayPendingArt(modifier = Modifier.fillMaxWidth())
                            } else if (showIdleLinkFallback) {
                                IdleManualLinkArt(modifier = Modifier.fillMaxWidth())
                            }
                        }

                        val meterModifier = Modifier
                            .fillMaxWidth()
                            .height(ImmersiveVisualizerHeight)
                        when (launcherViewModel.audioMeterStyle) {
                            AudioMeterStyle.BARS -> AnimatedSpectrumVisualizer(
                                barCount = IMMERSIVE_VISUALIZER_BAR_COUNT,
                                isPlaying = mediaState.isPlaying,
                                playbackPositionMs = mediaState.playbackPositionMs,
                                maxHeightFraction = 0.92f,
                                barAlpha = 1f,
                                barLayout = VisualizerBarLayout.THIN,
                                modifier = meterModifier,
                            )
                            AudioMeterStyle.PROGRESS_LINE -> PlaybackProgressLine(
                                isPlaying = mediaState.isPlaying,
                                playbackPositionMs = mediaState.playbackPositionMs,
                                durationMs = mediaState.durationMs,
                                modifier = meterModifier,
                            )
                        }

                        if (launcherViewModel.showAlbumArtControls) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = CarDimensions.PaneGap / 2)
                                    .height(CarDimensions.MinTapTarget),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SourceAppButton(
                                    sourcePackage = mediaState.sourcePackage,
                                    defaultAudioPackage = defaultAudioPackage,
                                    hasActiveSession = mediaState.hasActiveSession,
                                    onOpenPicker = onOpenAudioSettings,
                                    modifier = Modifier.weight(1f),
                                )
                                MediaControlButton(
                                    onClick = onSkipPrevious,
                                    contentDescription = "Previous",
                                    icon = Icons.Filled.SkipPrevious,
                                    enabled = mediaState.hasActiveSession,
                                    modifier = Modifier.weight(1f),
                                )
                                MediaControlButton(
                                    onClick = onPlayPause,
                                    contentDescription = if (mediaState.isPlaying) "Pause" else "Play",
                                    icon = if (mediaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    emphasized = true,
                                    enabled = mediaState.hasActiveSession,
                                    modifier = Modifier.weight(1f),
                                )
                                MediaControlButton(
                                    onClick = onSkipNext,
                                    contentDescription = "Next",
                                    icon = Icons.Filled.SkipNext,
                                    enabled = mediaState.hasActiveSession,
                                    modifier = Modifier.weight(1f),
                                )
                                MediaControlButton(
                                    onClick = onToggleLike,
                                    contentDescription = if (mediaState.isLiked == true) "Unlike" else "Like",
                                    icon = if (mediaState.isLiked == true) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Outlined.FavoriteBorder
                                    },
                                    enabled = mediaState.hasActiveSession && mediaState.supportsLike,
                                    active = mediaState.isLiked == true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            if (!needsDefaultSetup) {
                PanelHeaderIconButton(
                    onClick = onOpenAudioSettings,
                    contentDescription = "Audio settings",
                    icon = Icons.Filled.MoreVert,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            if (playerPaneActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(PlayerPaneBorderWidth, ElectricCyan, PlayerPaneBorderShape),
                )
            }
        }
    }
}

private fun playbackPackageForPane(
    mediaState: MediaPlaybackState,
    defaultAudioPackage: String,
): String {
    val source = mediaState.sourcePackage.trim()
    if (mediaState.hasActiveSession && source.isNotBlank()) return source
    return defaultAudioPackage.trim()
}

private fun openAlbumArtApp(
    context: Context,
    packageName: String,
    launcherViewModel: LauncherViewModel,
) {
    if (packageName.isBlank()) return
    if (!BuildConfig.HEADUNIT_SYSTEM) {
        launchAppByPackage(context, packageName)
        return
    }
    val alreadyShowing = launcherViewModel.embeddedPanePackage == packageName
    if (alreadyShowing || canLaunchApp(context, packageName)) {
        launcherViewModel.toggleEmbeddedPanePackage(packageName)
    }
}

private val PlayerPaneBorderWidth = 4.dp
private val PlayerPaneBorderShape = RoundedCornerShape(12.dp)