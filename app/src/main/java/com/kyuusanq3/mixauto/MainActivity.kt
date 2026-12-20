package com.kyuusanq3.mixauto

import android.Manifest
import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyuusanq3.mixauto.data.media.MediaSessionRepository
import com.kyuusanq3.mixauto.data.navigation.NavTtsPhrases
import com.kyuusanq3.mixauto.data.map.DebugLogcatCapture
import com.kyuusanq3.mixauto.data.map.EmbeddedMapHost
import com.kyuusanq3.mixauto.data.map.MixAutoPuckLog
import com.kyuusanq3.mixauto.domain.map.CarMapEngine
import com.kyuusanq3.mixauto.service.FloatingWindowService
import com.kyuusanq3.mixauto.ui.dashboard.ActivePanel
import com.kyuusanq3.mixauto.ui.dashboard.DashboardScreen
import com.kyuusanq3.mixauto.ui.dashboard.dismissToBasePanel
import com.kyuusanq3.mixauto.ui.firstparty.AndroidAutoScreen
import com.kyuusanq3.mixauto.ui.firstparty.EmbeddedAppsScreen
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppId
import com.kyuusanq3.mixauto.ui.firstparty.FloatingWindowScreen
import com.kyuusanq3.mixauto.ui.firstparty.ReminderChecklistPopup
import com.kyuusanq3.mixauto.ui.firstparty.ReminderChecklistScreen
import com.kyuusanq3.mixauto.ui.map.MapHostViewModel
import com.kyuusanq3.mixauto.ui.media.MediaPlayerViewModel
import com.kyuusanq3.mixauto.ui.onboarding.CURRENT_ONBOARDING_VERSION
import com.kyuusanq3.mixauto.ui.onboarding.OnboardingStep
import com.kyuusanq3.mixauto.ui.onboarding.OnboardingWizard
import com.kyuusanq3.mixauto.ui.onboarding.pendingOnboardingSteps
import com.kyuusanq3.mixauto.ui.settings.AppUpdateViewModel
import com.kyuusanq3.mixauto.ui.settings.DeveloperSettings
import com.kyuusanq3.mixauto.ui.settings.LauncherPreferences
import com.kyuusanq3.mixauto.ui.settings.LauncherViewModel
import com.kyuusanq3.mixauto.ui.settings.MapDataViewModel
import com.kyuusanq3.mixauto.ui.settings.MapDataViewModelFactory
import com.kyuusanq3.mixauto.ui.theme.MixAutoTheme
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var mapHostViewModel: MapHostViewModel
    private lateinit var launcherViewModel: LauncherViewModel
    private lateinit var launcherPreferences: LauncherPreferences
    private lateinit var appUpdateViewModel: AppUpdateViewModel

    private var showOnboarding by mutableStateOf(false)
    private var pendingOnboardingSteps = emptyList<OnboardingStep>()
    private var bootAudioJob: Job? = null
    private var bringToFrontToken: Any? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.any { it } && ::mapHostViewModel.isInitialized) {
            mapHostViewModel.mapEngine.retryLocationActivation()
        }
    }

    private val homeRoleRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { /* Role dialog result; alias stays enabled until user changes setting */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MixAutoPuckLog.install(applicationContext)
        StartupTrace.mark("MainActivity.onCreate savedState=" + (savedInstanceState != null))
        markFirstDraw()
        launcherPreferences = LauncherPreferences(this)
        applyLauncherMode(launcherPreferences.isLauncherMode)
        mapHostViewModel = StartupTrace.measure("MapHostViewModel") {
            ViewModelProvider(this)[MapHostViewModel::class.java]
        }
        val mapEngine: CarMapEngine = mapHostViewModel.mapEngine
        val navigationVoiceController = mapHostViewModel.navigationVoiceController
        mapHostViewModel.handleSharedIntent(intent)

        MediaSessionRepository.getInstance(this)
        launcherViewModel = StartupTrace.measure("LauncherViewModel") {
            ViewModelProvider(this)[LauncherViewModel::class.java]
        }
        appUpdateViewModel = ViewModelProvider(this)[AppUpdateViewModel::class.java]
        pendingOnboardingSteps = pendingOnboardingSteps(launcherPreferences.onboardingVersion)
        val shouldShowOnboarding = launcherPreferences.onboardingVersion < CURRENT_ONBOARDING_VERSION &&
            pendingOnboardingSteps.isNotEmpty()
        showOnboarding = shouldShowOnboarding
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applySystemBarVisibility(launcherPreferences.showSystemStatusBar)
        setContent {
            MixAutoTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    val mediaViewModel: MediaPlayerViewModel = viewModel()
                    val mapDataViewModel: MapDataViewModel = viewModel(
                        factory = MapDataViewModelFactory(
                            application = application,
                            localPlacesRepository = mapHostViewModel.localPlacesRepository,
                            offlineMapRepository = mapHostViewModel.offlineMapRepository,
                        ),
                    )
                    val mediaState by mediaViewModel.mediaState.collectAsStateWithLifecycle()
                    val pendingSharedPlace by mapHostViewModel.pendingSharedPlace.collectAsStateWithLifecycle()
                    val shareError by mapHostViewModel.shareError.collectAsStateWithLifecycle()
                    val snackbarHostState = remember { SnackbarHostState() }

                    LaunchedEffect(shareError) {
                        shareError?.let { message ->
                            snackbarHostState.showSnackbar(message)
                            mapHostViewModel.consumeShareError()
                        }
                    }

                    // Keyed, not SideEffect: the dashboard recomposes every animation frame, and
                    // re-asserting system bar visibility on the window that often churns insets
                    // and can disturb overlay windows such as the system assistant.
                    LaunchedEffect(launcherViewModel.showSystemStatusBar) {
                        applySystemBarVisibility(launcherViewModel.showSystemStatusBar)
                    }

                    SideEffect {
                        navigationVoiceController.boostEnabled = launcherViewModel.navigationVoiceBoost
                    }

                    BackHandler(enabled = isDismissibleOverlayPanel(launcherViewModel.activePanel)) {
                        launcherViewModel.setActivePanel(dismissToBasePanel(launcherViewModel.musicPaneEnabled))
                    }

                    DashboardScreen(
                    mapEngine = mapEngine,
                    mapDataViewModel = mapDataViewModel,
                    mediaState = mediaState,
                    defaultAudioPackage = launcherViewModel.defaultAudioPackage,
                    onSetDefaultAudioPackage = launcherViewModel::updateDefaultAudioPackage,
                    onMediaPlayPause = mediaViewModel::playPause,
                    onMediaSkipPrevious = mediaViewModel::skipToPrevious,
                    onMediaSkipNext = mediaViewModel::skipToNext,
                    onMediaToggleLike = mediaViewModel::toggleLike,
                    albumArtMode = launcherViewModel.albumArtMode,
                    onAlbumArtModeChange = launcherViewModel::updateAlbumArtMode,
                    isLeftHandDrive = launcherViewModel.isLeftHandDrive,
                    isShortcutsHorizontal = launcherViewModel.isShortcutsHorizontal,
                    mapMediaRatio = launcherViewModel.mapMediaRatio,
                    limitSearchDistance = launcherViewModel.limitSearchDistance,
                    recentDestinations = launcherViewModel.recentDestinations,
                    savedPlaces = launcherViewModel.savedPlaces,
                    onDestinationSelected = launcherViewModel::addRecentDestination,
                    onToggleSavedPlace = launcherViewModel::toggleSavedPlace,
                    onUpdateSavedPlace = launcherViewModel::updateSavedPlace,
                    useVectorTiles = launcherViewModel.useVectorTiles,
                    show3dBuildings = launcherViewModel.show3dBuildings,
                    showTraffic = launcherViewModel.showTraffic,
                    nightModeEnabled = launcherViewModel.nightModeEnabled,
                    nightModeAuto = launcherViewModel.nightModeAuto,
                    navigationVoiceEnabled = launcherViewModel.navigationVoiceEnabled,
                    navigationVoiceVolume = launcherViewModel.navigationVoiceVolume,
                    tomTomApiKey = launcherViewModel.tomTomApiKey,
                    isLauncherMode = launcherViewModel.isLauncherMode,
                    shortcutIconSize = launcherViewModel.dockShortcutIconSize,
                    dockPinnedPackages = launcherViewModel.dockPinnedPackages,
                    onToggleDockPin = launcherViewModel::toggleDockPinnedPackage,
                    launchableApps = launcherViewModel.launchableApps,
                    isAppDrawerLoading = launcherViewModel.isAppDrawerLoading,
                    onEnsureLaunchableAppsLoaded = launcherViewModel::ensureLaunchableAppsLoaded,
                    drivingZoom = launcherViewModel.drivingZoom,
                    drivingTilt = launcherViewModel.drivingTilt,
                    puckHorizontalOffset = launcherViewModel.puckHorizontalOffset,
                    puckVerticalOffset = launcherViewModel.puckVerticalOffset,
                    puckScale = launcherViewModel.puckScale,
                    onToggleLhd = launcherViewModel::toggleLeftHandDrive,
                    onToggleShortcutsHorizontal = launcherViewModel::toggleShortcutsHorizontal,
                    onMapMediaRatioChange = launcherViewModel::updateMapMediaRatio,
                    onToggleLimitSearchDistance = launcherViewModel::toggleLimitSearchDistance,
                    onToggleVectorTiles = {
                        launcherViewModel.toggleVectorTiles()
                        mapEngine.setMapStyle(launcherViewModel.useVectorTiles)
                    },
                    onToggleShow3dBuildings = {
                        launcherViewModel.toggleShow3dBuildings()
                        mapEngine.setShow3dBuildings(launcherViewModel.show3dBuildings)
                    },
                    onToggleTraffic = {
                        launcherViewModel.toggleTraffic()
                        mapEngine.setTrafficEnabled(
                            launcherViewModel.showTraffic,
                            launcherViewModel.tomTomApiKey,
                        )
                    },
                    onToggleNightMode = launcherViewModel::toggleNightMode,
                    onToggleNightModeAuto = launcherViewModel::toggleNightModeAuto,
                    onToggleNavigationVoice = {
                        launcherViewModel.toggleNavigationVoice()
                        mapEngine.setNavigationVoiceEnabled(launcherViewModel.navigationVoiceEnabled)
                    },
                    onNavigationVoiceVolumeChange = { value ->
                        launcherViewModel.updateNavigationVoiceVolume(value)
                        navigationVoiceController.volume = launcherViewModel.navigationVoiceVolume
                    },
                    onTestNavigationVoice = {
                        navigationVoiceController.speakPreview(
                            NavTtsPhrases.buildAheadCue("turn right", "Main Street", "turn"),
                        )
                    },
                    onTomTomApiKeyChange = { key ->
                        launcherViewModel.updateTomTomApiKey(key)
                        mapEngine.setTrafficEnabled(
                            launcherViewModel.showTraffic,
                            launcherViewModel.tomTomApiKey,
                        )
                    },
                    onToggleLauncherMode = {
                        launcherViewModel.toggleLauncherMode()
                        applyLauncherMode(launcherViewModel.isLauncherMode)
                        if (launcherViewModel.isLauncherMode) {
                            promptSetAsDefaultHome()
                        }
                    },
                    onShortcutIconSizeChange = launcherViewModel::updateDockShortcutIconSize,
                    onDrivingZoomChange = { value ->
                        launcherViewModel.updateDrivingZoom(value)
                        mapEngine.setDrivingZoom(value.toDouble())
                    },
                    onDrivingTiltChange = { value ->
                        launcherViewModel.updateDrivingTilt(value)
                        mapEngine.setDrivingTilt(value.toDouble())
                    },
                    onPuckHorizontalOffsetChange = { value ->
                        launcherViewModel.updatePuckHorizontalOffset(value)
                        mapEngine.setViewportPadding(
                            launcherViewModel.puckHorizontalOffset,
                            launcherViewModel.puckVerticalOffset,
                        )
                    },
                    onPuckVerticalOffsetChange = { value ->
                        launcherViewModel.updatePuckVerticalOffset(value)
                        mapEngine.setViewportPadding(
                            launcherViewModel.puckHorizontalOffset,
                            launcherViewModel.puckVerticalOffset,
                        )
                    },
                    onPuckScaleChange = { value ->
                        launcherViewModel.updatePuckScale(value)
                        mapEngine.setPuckScale(value)
                    },
                    showStatusStrip = launcherViewModel.showStatusStrip,
                    showSystemStatusBar = launcherViewModel.showSystemStatusBar,
                    onToggleShowStatusStrip = launcherViewModel::toggleShowStatusStrip,
                    onToggleShowSystemStatusBar = launcherViewModel::toggleShowSystemStatusBar,
                    onInstallApk = ::launchApkInstall,
                    pendingSharedPlace = pendingSharedPlace,
                    onConsumeSharedPlace = mapHostViewModel::consumeSharedPlace,
                )

                    if (showOnboarding) {
                        OnboardingWizard(
                            pendingSteps = pendingOnboardingSteps,
                            onComplete = {
                                launcherPreferences.onboardingVersion = CURRENT_ONBOARDING_VERSION
                                showOnboarding = false
                                requestLocationPermissionIfNeeded()
                                refreshMediaSessionsAndBootAudio()
                                if (DeveloperSettings.AUTO_APP_UPDATE) {
                                    appUpdateViewModel.checkForUpdate(autoPrompt = true)
                                }
                            },
                        )
                    }

                    if (!showOnboarding && launcherViewModel.reminderPopupVisible) {
                        ReminderChecklistPopup(
                            items = launcherViewModel.reminderChecklistItems,
                            checkedIndices = launcherViewModel.reminderCheckedIndices,
                            confirmButtonMode = launcherViewModel.reminderChecklistConfirmButtonMode,
                            largeCardStyle = launcherViewModel.reminderChecklistLargeCardStyle,
                            onToggleChecked = launcherViewModel::toggleReminderChecked,
                            onAllChecked = launcherViewModel::dismissReminderPopup,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    launcherViewModel.openFirstPartyApp?.let { appId ->
                        when (appId) {
                            FirstPartyAppId.REMINDER_CHECKLIST -> {
                                ReminderChecklistScreen(
                                    enabled = launcherViewModel.reminderChecklistEnabled,
                                    items = launcherViewModel.reminderChecklistItems,
                                    oncePerDay = launcherViewModel.reminderChecklistOncePerDay,
                                    confirmButtonMode = launcherViewModel.reminderChecklistConfirmButtonMode,
                                    largeCardStyle = launcherViewModel.reminderChecklistLargeCardStyle,
                                    onToggleEnabled = launcherViewModel::setReminderChecklistEnabled,
                                    onToggleOncePerDay = launcherViewModel::setReminderChecklistOncePerDay,
                                    onToggleConfirmButtonMode = launcherViewModel::setReminderChecklistConfirmButtonMode,
                                    onToggleLargeCardStyle = launcherViewModel::setReminderChecklistLargeCardStyle,
                                    onUpdateItem = launcherViewModel::updateReminderChecklistItem,
                                    onAddItem = launcherViewModel::addReminderChecklistItem,
                                    onRemoveItem = launcherViewModel::removeReminderChecklistItem,
                                    onDismiss = launcherViewModel::closeFirstPartyApp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            FirstPartyAppId.ANDROID_AUTO -> {
                                AndroidAutoScreen(
                                    onDismiss = launcherViewModel::closeFirstPartyApp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            FirstPartyAppId.FLOATING_WINDOW -> {
                                FloatingWindowScreen(
                                    enabled = launcherViewModel.floatingWindowEnabled,
                                    isLauncherMode = launcherViewModel.isLauncherMode,
                                    widthPercent = launcherViewModel.floatingWindowWidthPercent,
                                    horizontalPercent = launcherViewModel.floatingWindowHorizontalPercent,
                                    verticalPercent = launcherViewModel.floatingWindowVerticalPercent,
                                    onSetEnabled = launcherViewModel::updateFloatingWindowEnabled,
                                    onWidthPercentChange = launcherViewModel::updateFloatingWindowWidthPercent,
                                    onHorizontalPercentChange = launcherViewModel::updateFloatingWindowHorizontalPercent,
                                    onVerticalPercentChange = launcherViewModel::updateFloatingWindowVerticalPercent,
                                    onDismiss = launcherViewModel::closeFirstPartyApp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            FirstPartyAppId.EMBEDDED_APPS -> {
                                EmbeddedAppsScreen(
                                    embeddedAppsEnabled = launcherViewModel.embeddedAppsEnabled,
                                    embeddedKeyboardEnabled = launcherViewModel.embeddedKeyboardEnabled,
                                    onSetEmbeddedAppsEnabled = launcherViewModel::updateEmbeddedAppsEnabled,
                                    onSetEmbeddedKeyboardEnabled = launcherViewModel::updateEmbeddedKeyboardEnabled,
                                    onDismiss = launcherViewModel::closeFirstPartyApp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                    )
                }
            }
        }
        StartupTrace.mark("setContent done")
        if (!shouldShowOnboarding && savedInstanceState == null &&
            DeveloperSettings.AUTO_APP_UPDATE
        ) {
            appUpdateViewModel.checkForUpdate(autoPrompt = true)
        }
        if (!shouldShowOnboarding) {
            requestLocationPermissionIfNeeded()
        }
        BootForegroundReceiver.registerScreenOn(this)
        if (savedInstanceState == null) {
            scheduleBringToFront()
        }
    }

    private fun markFirstDraw() {
        val decorView = window.decorView
        decorView.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            private var marked = false
            override fun onDraw() {
                if (marked) return
                marked = true
                StartupTrace.mark("first draw")
                // Listeners cannot be removed from inside onDraw.
                decorView.post { decorView.viewTreeObserver.removeOnDrawListener(this) }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Log.d("MixAutoShare", "MainActivity.onNewIntent: action=${intent.action} type=${intent.type}")
        setIntent(intent)
        val isHome = intent.action == Intent.ACTION_MAIN &&
            intent.categories?.contains(Intent.CATEGORY_HOME) == true
        if (isHome) {
            scheduleBringToFront()
        }
        if (isHome &&
            ::launcherViewModel.isInitialized &&
            isDismissibleOverlayPanel(launcherViewModel.activePanel)
        ) {
            launcherViewModel.setActivePanel(dismissToBasePanel(launcherViewModel.musicPaneEnabled))
        }
        if (::mapHostViewModel.isInitialized) {
            mapHostViewModel.handleSharedIntent(intent)
        }
    }

    private fun isDismissibleOverlayPanel(panel: ActivePanel): Boolean =
        panel == ActivePanel.APP_DRAWER || panel == ActivePanel.SETTINGS

    /**
     * Home role does not resume this task ahead of whatever the unit restored.
     * Try immediately, then once more after the unit's own boot app has had time to start.
     * A newer call replaces the token so an older delayed pass does not run late.
     */
    private fun scheduleBringToFront() {
        if (!::launcherPreferences.isInitialized) return
        if (!BootForegroundReceiver.isDefaultHome(this)) return
        val token = Any()
        bringToFrontToken = token
        for (delayMs in BRING_TO_FRONT_DELAYS_MS) {
            window.decorView.postDelayed({
                if (bringToFrontToken !== token || isFinishing) return@postDelayed
                bringSelfToFront()
                EmbeddedMapHost.reclaimEscaped()
            }, delayMs)
        }
    }

    private fun bringSelfToFront() {
        try {
            val am = getSystemService(ActivityManager::class.java) ?: return
            am.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_NO_USER_ACTION)
            Log.i(TAG, "moveTaskToFront")
        } catch (t: Throwable) {
            Log.w(TAG, "moveTaskToFront failed", t)
        }
    }

    override fun onPause() {
        MixAutoPuckLog.event("lifecycle", "pause " + DebugLogcatCapture.hostState(this))
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        MixAutoPuckLog.event("lifecycle", "resume " + DebugLogcatCapture.hostState(this))
        if (::launcherPreferences.isInitialized) {
            applySystemBarVisibility(launcherPreferences.showSystemStatusBar)
        }
        // User came back to Mix Auto -- the glance card has done its job (if it was up).
        FloatingWindowService.stop(this)
        refreshMediaSessionsAndBootAudio()
        if (::launcherViewModel.isInitialized) {
            launcherViewModel.ensureLaunchableAppsLoaded()
        }
        if (::mapHostViewModel.isInitialized && hasLocationPermission()) {
            mapHostViewModel.mapEngine.retryLocationActivation()
        }
    }

    override fun onStop() {
        MixAutoPuckLog.event("lifecycle", "stop " + DebugLogcatCapture.hostState(this))
        if (shouldShowFloatingWindowOnLeave()) {
            FloatingWindowService.start(this)
        }
        super.onStop()
    }

    private fun shouldShowFloatingWindowOnLeave(): Boolean {
        if (isChangingConfigurations || isFinishing) return false
        if (!::launcherPreferences.isInitialized) return false
        if (!launcherPreferences.floatingWindowEnabled) return false
        if (!isDefaultHomeLauncher()) return false
        if (!FloatingWindowService.canShowOverlay(this)) return false
        val power = getSystemService(POWER_SERVICE) as? PowerManager
        if (power != null && !power.isInteractive) return false
        return true
    }

    private fun isDefaultHomeLauncher(): Boolean {
        if (!launcherPreferences.isLauncherMode) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java) ?: return true
            if (!roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) return true
            return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        }
        return true
    }

    private fun refreshMediaSessionsAndBootAudio() {
        val repository = MediaSessionRepository.getInstance(this)
        repository.refreshSessions()
        if (!::launcherViewModel.isInitialized) return
        if (bootAudioJob?.isActive == true) return
        // The Next key is cheap, but it still waits out style load and the first GPS snap
        // so boot work does not race the map. If the user has already left, the next
        // resume sends it instead.
        bootAudioJob = lifecycleScope.launch {
            StartupTrace.awaitMapSettled(BOOT_AUDIO_MAX_WAIT_MS)
            // User left while waiting: retry on the next onResume instead of pulling them back.
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
            StartupTrace.mark("boot audio wake")
            repository.ensureDefaultPlayerIfNeeded(
                launcherViewModel.defaultAudioPackage.takeIf { it.isNotBlank() },
                launcherViewModel.audioFallbackResumeLink.takeIf { it.isNotBlank() },
                launcherViewModel.resumeAudioOnStartup,
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!::launcherViewModel.isInitialized) {
            return super.onKeyDown(keyCode, event)
        }
        // The assist key belongs to the system assistant: only claim it while destination
        // dictation already has the mic, so a press there does not hand the mic away mid-phrase.
        // The search key still opens dictation whenever the search panel is up.
        val claimAssistKey = keyCode == KeyEvent.KEYCODE_VOICE_ASSIST &&
            launcherViewModel.isVoiceSearchListening
        val claimSearchKey = keyCode == KeyEvent.KEYCODE_SEARCH &&
            launcherViewModel.isDestinationSearchOpen
        if (claimAssistKey || claimSearchKey) {
            launcherViewModel.triggerVoiceSearch()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestLocationPermissionIfNeeded() {
        if (hasLocationPermission()) {
            mapHostViewModel.mapEngine.retryLocationActivation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun applySystemBarVisibility(show: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            if (show) {
                show(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            } else {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun applyLauncherMode(enabled: Boolean) {
        val alias = ComponentName(this, "com.kyuusanq3.mixauto.LauncherModeAlias")
        packageManager.setComponentEnabledSetting(
            alias,
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    private fun promptSetAsDefaultHome() {
        // Wait for PackageManager to register the enabled alias before prompting.
        window.decorView.postDelayed({
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(RoleManager::class.java)
                if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
                ) {
                    homeRoleRequestLauncher.launch(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME),
                    )
                    return@postDelayed
                }
            }
            openHomeAppSettings()
        }, LAUNCHER_ALIAS_REGISTER_DELAY_MS)
    }

    private fun openHomeAppSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            // No system UI for default home on this device; alias is still enabled.
        }
    }

    companion object {
        private const val TAG = "MixAutoHome"
        private const val LAUNCHER_ALIAS_REGISTER_DELAY_MS = 200L
        private const val BOOT_AUDIO_MAX_WAIT_MS = 10_000L
        private val BRING_TO_FRONT_DELAYS_MS = longArrayOf(0L, 3_000L)
    }

    private fun launchApkInstall(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = android.net.Uri.parse("package:$packageName")
                    },
                )
            } catch (_: ActivityNotFoundException) {
                // Fall through to install intent; system may still prompt.
            }
            return
        }
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            apkFile,
        )
        startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}
