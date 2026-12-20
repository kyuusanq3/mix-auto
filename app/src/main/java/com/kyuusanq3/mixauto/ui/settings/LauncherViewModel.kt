package com.kyuusanq3.mixauto.ui.settings

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kyuusanq3.mixauto.BuildConfig
import com.kyuusanq3.mixauto.data.apps.AppDrawerSortMode
import com.kyuusanq3.mixauto.data.apps.AppLaunchStat
import com.kyuusanq3.mixauto.data.apps.AppLaunchStatsStore
import com.kyuusanq3.mixauto.data.apps.LaunchableAppEntry
import com.kyuusanq3.mixauto.data.map.EmbedWindowSpec
import com.kyuusanq3.mixauto.data.apps.LaunchableAppsRepository
import com.kyuusanq3.mixauto.data.apps.mixAutoLaunchKey
import com.kyuusanq3.mixauto.domain.map.SearchResultPlace
import com.kyuusanq3.mixauto.ui.components.canLaunchApp
import com.kyuusanq3.mixauto.ui.components.invalidateAppIcon
import com.kyuusanq3.mixauto.ui.dashboard.ActivePanel
import com.kyuusanq3.mixauto.ui.dashboard.recordAppDrawerSearchQuery
import com.kyuusanq3.mixauto.ui.dashboard.AlbumArtMode
import com.kyuusanq3.mixauto.ui.dashboard.AudioMeterStyle
import com.kyuusanq3.mixauto.ui.dashboard.DockShortcutIconSize
import com.kyuusanq3.mixauto.ui.firstparty.FirstPartyAppId
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = LauncherPreferences(application)
    private val launchableAppsRepository = LaunchableAppsRepository(application)
    private val appLaunchStatsStore = AppLaunchStatsStore(application)
    private val mapPrefs = LauncherMapPrefs(preferences, viewModelScope)
    private val audioPrefs = LauncherAudioPrefs(application, preferences)
    private val reminderPrefs = LauncherReminderPrefs(preferences)

    val defaultAudioPackage: String get() = audioPrefs.defaultAudioPackage
    val audioFallbackResumeLink: String get() = audioPrefs.audioFallbackResumeLink
    val showAlbumArtControls: Boolean get() = audioPrefs.showAlbumArtControls
    val resumeAudioOnStartup: Boolean get() = audioPrefs.resumeAudioOnStartup
    val albumArtMode: AlbumArtMode get() = audioPrefs.albumArtMode
    val audioMeterStyle: AudioMeterStyle get() = audioPrefs.audioMeterStyle

    val limitSearchDistance: Boolean get() = mapPrefs.limitSearchDistance
    val useVectorTiles: Boolean get() = mapPrefs.useVectorTiles
    val show3dBuildings: Boolean get() = mapPrefs.show3dBuildings
    val drivingZoom: Float get() = mapPrefs.drivingZoom
    val drivingTilt: Float get() = mapPrefs.drivingTilt
    val puckHorizontalOffset: Float get() = mapPrefs.puckHorizontalOffset
    val puckVerticalOffset: Float get() = mapPrefs.puckVerticalOffset
    val puckScale: Float get() = mapPrefs.puckScale
    val showTraffic: Boolean get() = mapPrefs.showTraffic
    val nightModeEnabled: Boolean get() = mapPrefs.nightModeEnabled
    val nightModeAuto: Boolean get() = mapPrefs.nightModeAuto
    val navigationVoiceEnabled: Boolean get() = mapPrefs.navigationVoiceEnabled
    val navigationVoiceVolume: Float get() = mapPrefs.navigationVoiceVolume
    val navigationVoiceBoost: Boolean get() = mapPrefs.navigationVoiceBoost
    val tomTomApiKey: String get() = mapPrefs.tomTomApiKey
    val rememberEncounteredPlaces: Boolean get() = mapPrefs.rememberEncounteredPlaces
    val allowMapDownloadOnMobileData: Boolean get() = mapPrefs.allowMapDownloadOnMobileData
    val offlineDetailUpgradeBannerDismissed: Boolean
        get() = mapPrefs.offlineDetailUpgradeBannerDismissed
    val tomTomKeyCheckState: TomTomKeyCheckState get() = mapPrefs.tomTomKeyCheckState

    val reminderChecklistEnabled: Boolean get() = reminderPrefs.reminderChecklistEnabled
    val reminderChecklistItems: List<String> get() = reminderPrefs.reminderChecklistItems
    val reminderChecklistOncePerDay: Boolean get() = reminderPrefs.reminderChecklistOncePerDay
    val reminderChecklistConfirmButtonMode: Boolean get() = reminderPrefs.reminderChecklistConfirmButtonMode
    val reminderChecklistLargeCardStyle: Boolean get() = reminderPrefs.reminderChecklistLargeCardStyle

    fun setReminderChecklistEnabled(enabled: Boolean) = reminderPrefs.setEnabled(enabled)

    fun setReminderChecklistOncePerDay(oncePerDay: Boolean) = reminderPrefs.setOncePerDay(oncePerDay)

    fun setReminderChecklistConfirmButtonMode(confirmButtonMode: Boolean) =
        reminderPrefs.setConfirmButtonMode(confirmButtonMode)

    fun setReminderChecklistLargeCardStyle(largeCardStyle: Boolean) =
        reminderPrefs.setLargeCardStyle(largeCardStyle)

    fun addReminderChecklistItem(text: String) = reminderPrefs.addItem(text)

    fun updateReminderChecklistItem(index: Int, text: String) =
        reminderPrefs.updateItem(index, text)

    fun removeReminderChecklistItem(index: Int) = reminderPrefs.removeItem(index)

    var dockPinnedPackages by mutableStateOf(loadValidatedDockPinnedPackages())
        private set

    var embedPaneOrientations by mutableStateOf(preferences.embedPaneOrientations)
        private set

    fun embedWindow(packageName: String): EmbedWindowSpec {
        return EmbedWindowSpec.fromStorage(embedPaneOrientations[packageName])
    }

    fun pinShortcutWithOrientation(packageName: String, spec: EmbedWindowSpec) {
        if (packageName.isBlank() || packageName == BuildConfig.APPLICATION_ID) return
        if (packageName !in dockPinnedPackages) {
            if (dockPinnedPackages.size >= LauncherPreferences.MAX_DOCK_PINNED_APPS) return
            dockPinnedPackages = dockPinnedPackages + packageName
            preferences.dockPinnedPackages = dockPinnedPackages
        }
        writeEmbedWindow(packageName, spec)
    }

    var embeddedAppsEnabled by mutableStateOf(preferences.embeddedAppsEnabled)
        private set

    var embeddedKeyboardEnabled by mutableStateOf(preferences.embeddedKeyboardEnabled)
        private set

    fun updateEmbeddedAppsEnabled(enabled: Boolean) {
        embeddedAppsEnabled = enabled
        preferences.embeddedAppsEnabled = enabled
        if (!enabled) {
            updateEmbeddedPanePackage(null)
        }
    }

    fun updateEmbeddedKeyboardEnabled(enabled: Boolean) {
        embeddedKeyboardEnabled = enabled
        preferences.embeddedKeyboardEnabled = enabled
    }

    /**
     * Package painted in the map pane. Saved so the next boot can show it again.
     * Null means the built-in map. Shortcut taps and the album-art tap both set this.
     * A second tap on the same package clears it. A pinned match lights that shortcut.
     */
    var embeddedPanePackage by mutableStateOf(restoreEmbeddedPanePackage())
        private set

    fun toggleShortcutPaneApp(packageName: String) {
        if (packageName.isBlank() || packageName !in dockPinnedPackages) {
            updateEmbeddedPanePackage(null)
            return
        }
        toggleEmbeddedPanePackage(packageName)
    }

    /** Album-art open. The package does not have to be on the shortcut bar. */
    fun toggleEmbeddedPanePackage(packageName: String) {
        if (packageName.isBlank()) return
        val next = if (embeddedPanePackage == packageName) null else packageName
        updateEmbeddedPanePackage(next)
    }

    private fun restoreEmbeddedPanePackage(): String? {
        if (!preferences.embeddedAppsEnabled) return null
        val saved = preferences.embeddedPanePackage.trim()
        if (saved.isBlank()) return null
        return saved
    }

    private fun updateEmbeddedPanePackage(packageName: String?) {
        embeddedPanePackage = packageName
        preferences.embeddedPanePackage = packageName.orEmpty()
    }

    var isLeftHandDrive by mutableStateOf(preferences.isLeftHandDrive)
        private set

    var isShortcutsHorizontal by mutableStateOf(preferences.isShortcutsHorizontal)
        private set

    var mapMediaRatio by mutableStateOf(preferences.mapMediaRatio)
        private set

    var isLauncherMode by mutableStateOf(preferences.isLauncherMode)
        private set

    var dockShortcutIconSize by mutableStateOf(preferences.dockShortcutIconSize)
        private set

    var appDrawerColumnCount by mutableStateOf(preferences.appDrawerColumnCount)
        private set

    var appDrawerRowCount by mutableStateOf(preferences.appDrawerRowCount)
        private set

    var appDrawerPagingMode by mutableStateOf(preferences.appDrawerPagingMode)
        private set

    var appDrawerLabelSp by mutableStateOf(preferences.appDrawerLabelSp)
        private set

    var appDrawerSortMode by mutableStateOf(preferences.appDrawerSortMode)
        private set

    var appDrawerSearchHistory by mutableStateOf(preferences.appDrawerSearchHistory)
        private set

    var appLaunchStats by mutableStateOf<Map<String, AppLaunchStat>>(appLaunchStatsStore.snapshot())
        private set

    var recentDestinations by mutableStateOf(preferences.recentDestinations)
        private set

    var savedPlaces by mutableStateOf(preferences.savedPlaces)
        private set

    var showStatusStrip by mutableStateOf(preferences.showStatusStrip)
        private set

    var showSystemStatusBar by mutableStateOf(preferences.showSystemStatusBar)
        private set

    var musicPaneEnabled by mutableStateOf(preferences.musicPaneEnabled)
        private set

    var floatingWindowEnabled by mutableStateOf(preferences.floatingWindowEnabled)
        private set

    var floatingWindowWidthPercent by mutableStateOf(preferences.floatingWindowWidthPercent)
        private set

    var floatingWindowHorizontalPercent by mutableStateOf(preferences.floatingWindowHorizontalPercent)
        private set

    var floatingWindowVerticalPercent by mutableStateOf(preferences.floatingWindowVerticalPercent)
        private set

    fun updateFloatingWindowEnabled(enabled: Boolean) {
        floatingWindowEnabled = enabled
        preferences.floatingWindowEnabled = enabled
    }

    fun updateFloatingWindowWidthPercent(percent: Int) {
        val stepped = LauncherPreferences.quantizeFloatingWindowWidthPercent(percent)
        floatingWindowWidthPercent = stepped
        preferences.floatingWindowWidthPercent = stepped
    }

    fun updateFloatingWindowHorizontalPercent(percent: Int) {
        val stepped = LauncherPreferences.quantizeFloatingWindowPercent(percent)
        floatingWindowHorizontalPercent = stepped
        preferences.floatingWindowHorizontalPercent = stepped
    }

    fun updateFloatingWindowVerticalPercent(percent: Int) {
        val stepped = LauncherPreferences.quantizeFloatingWindowPercent(percent)
        floatingWindowVerticalPercent = stepped
        preferences.floatingWindowVerticalPercent = stepped
    }

    var isAudioPlayerMinimized by mutableStateOf(false)
        internal set

    var isDestinationSearchOpen by mutableStateOf(false)
        internal set

    var activePanel by mutableStateOf(
        if (preferences.musicPaneEnabled) ActivePanel.MEDIA else ActivePanel.HIDDEN,
    )
        internal set

    var poiReturnToSearch by mutableStateOf(false)
        internal set

    var openFirstPartyApp by mutableStateOf<FirstPartyAppId?>(null)
        private set

    fun openFirstPartyApp(id: FirstPartyAppId) {
        appLaunchStatsStore.record(mixAutoLaunchKey(id.name))
        appLaunchStats = appLaunchStatsStore.snapshot()
        openFirstPartyApp = id
    }

    fun closeFirstPartyApp() {
        openFirstPartyApp = null
        setActivePanel(ActivePanel.APP_DRAWER)
    }

    var hostImeOverlayOpen by mutableStateOf(false)
        internal set

    fun hostNeedsKeyboard(): Boolean =
        activePanel.needsHostKeyboard() || openFirstPartyApp != null || hostImeOverlayOpen

    var reminderPopupVisible by mutableStateOf(
        preferences.reminderChecklistEnabled &&
            preferences.reminderChecklistItems.isNotEmpty() &&
            reminderPrefs.shouldShowPopupNow(),
    )
        private set

    var reminderCheckedIndices by mutableStateOf<Set<Int>>(emptySet())
        private set

    fun toggleReminderChecked(index: Int) {
        reminderCheckedIndices = if (index in reminderCheckedIndices) {
            reminderCheckedIndices - index
        } else {
            reminderCheckedIndices + index
        }
    }

    fun dismissReminderPopup() {
        reminderPopupVisible = false
        reminderCheckedIndices = emptySet()
        reminderPrefs.markShownToday()
    }

    fun setActivePanel(panel: ActivePanel) {
        activePanel = panel
    }

    fun setPoiReturnToSearch(value: Boolean) {
        poiReturnToSearch = value
    }

    fun clearPoiReturnToSearch() {
        poiReturnToSearch = false
    }

    var destinationSearchState by mutableStateOf(DestinationSearchUiState())
        private set

    fun updateDestinationSearch(
        transform: (DestinationSearchUiState) -> DestinationSearchUiState,
    ) {
        destinationSearchState = transform(destinationSearchState)
    }

    fun clearDestinationSearchState() {
        destinationSearchState = DestinationSearchUiState()
    }

    var addPlaceLinkState by mutableStateOf(AddPlaceLinkUiState())
        private set

    fun updateAddPlaceLink(
        transform: (AddPlaceLinkUiState) -> AddPlaceLinkUiState,
    ) {
        addPlaceLinkState = transform(addPlaceLinkState)
    }

    fun clearAddPlaceLinkState() {
        addPlaceLinkState = AddPlaceLinkUiState()
    }

    var launchableApps by mutableStateOf<List<LaunchableAppEntry>>(emptyList())
        private set

    var isAppDrawerLoading by mutableStateOf(false)
        private set

    private val _voiceSearchTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val voiceSearchTrigger = _voiceSearchTrigger.asSharedFlow()

    private var startVoiceOnSearchOpen = false

    /** True only while the destination search recognizer has the mic open. */
    var isVoiceSearchListening by mutableStateOf(false)
        internal set

    fun triggerVoiceSearch() {
        _voiceSearchTrigger.tryEmit(Unit)
    }

    fun setStartVoiceOnSearchOpen() {
        startVoiceOnSearchOpen = true
    }

    fun consumeStartVoiceOnSearchOpen(): Boolean {
        if (!startVoiceOnSearchOpen) return false
        startVoiceOnSearchOpen = false
        return true
    }

    private var launchableAppsRefreshGeneration = 0
    private var packageWatcherRegistered = false

    private val packageChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.data?.schemeSpecificPart?.let(::invalidateAppIcon)
            ensureLaunchableAppsLoaded()
        }
    }

    fun updateAppDrawerSortMode(mode: AppDrawerSortMode) {
        appDrawerSortMode = mode
        preferences.appDrawerSortMode = mode
    }

    fun recordAppDrawerSearch(query: String) {
        val updated = recordAppDrawerSearchQuery(appDrawerSearchHistory, query)
        if (updated == appDrawerSearchHistory) return
        appDrawerSearchHistory = updated
        preferences.appDrawerSearchHistory = updated
    }

    fun ensureLaunchableAppsLoaded() {
        appLaunchStats = appLaunchStatsStore.snapshot()
        val generation = ++launchableAppsRefreshGeneration
        viewModelScope.launch {
            val showLoading = launchableApps.isEmpty()
            if (showLoading) {
                isAppDrawerLoading = true
            }
            val apps = launchableAppsRepository.getLaunchableApps()
            if (generation != launchableAppsRefreshGeneration) return@launch
            if (!launchableApps.hasSameDrawerEntriesAs(apps)) {
                launchableApps = apps
            }
            isAppDrawerLoading = false
        }
    }

    fun updateAppDrawerColumnCount(count: Int) {
        val clamped = count.coerceIn(
            LauncherPreferences.MIN_APP_DRAWER_COLUMNS,
            LauncherPreferences.MAX_APP_DRAWER_COLUMNS,
        )
        appDrawerColumnCount = clamped
        preferences.appDrawerColumnCount = clamped
    }

    fun updateAppDrawerRowCount(count: Int) {
        val clamped = count.coerceIn(
            LauncherPreferences.MIN_APP_DRAWER_ROWS,
            LauncherPreferences.MAX_APP_DRAWER_ROWS,
        )
        appDrawerRowCount = clamped
        preferences.appDrawerRowCount = clamped
    }

    fun updateAppDrawerPagingMode(mode: AppDrawerPagingMode) {
        appDrawerPagingMode = mode
        preferences.appDrawerPagingMode = mode
    }

    fun updateAppDrawerLabelSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(
            LauncherPreferences.MIN_APP_DRAWER_LABEL_SP,
            LauncherPreferences.MAX_APP_DRAWER_LABEL_SP,
        )
        appDrawerLabelSp = clamped
        preferences.appDrawerLabelSp = clamped
    }

    init {
        registerPackageWatcher()
        ensureLaunchableAppsLoaded()
    }

    override fun onCleared() {
        if (packageWatcherRegistered) {
            runCatching { getApplication<Application>().unregisterReceiver(packageChangedReceiver) }
            packageWatcherRegistered = false
        }
        super.onCleared()
    }

    private fun registerPackageWatcher() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val app = getApplication<Application>()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(packageChangedReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                app.registerReceiver(packageChangedReceiver, filter)
            }
            packageWatcherRegistered = true
        }.onFailure { error ->
            Log.w(TAG, "Package install watcher was not registered", error)
        }
    }

    private fun List<LaunchableAppEntry>.hasSameDrawerEntriesAs(
        other: List<LaunchableAppEntry>,
    ): Boolean {
        if (size != other.size) return false
        return indices.all { index ->
            val current = this[index]
            val next = other[index]
            current.packageName == next.packageName &&
                current.label == next.label &&
                current.launchIntent.component == next.launchIntent.component
        }
    }

    fun toggleLeftHandDrive() {
        isLeftHandDrive = !isLeftHandDrive
        preferences.isLeftHandDrive = isLeftHandDrive
    }

    fun toggleShortcutsHorizontal() {
        isShortcutsHorizontal = !isShortcutsHorizontal
        preferences.isShortcutsHorizontal = isShortcutsHorizontal
    }

    fun updateMapMediaRatio(value: Float) {
        if (value > 0.8f) {
            isAudioPlayerMinimized = true
            return
        }
        mapMediaRatio = value
        preferences.mapMediaRatio = value
    }

    fun updateMusicPaneEnabled(enabled: Boolean) {
        musicPaneEnabled = enabled
        preferences.musicPaneEnabled = enabled
    }

    fun toggleAudioPlayerMinimized() {
        isAudioPlayerMinimized = !isAudioPlayerMinimized
        if (!isAudioPlayerMinimized) {
            updateMapMediaRatio(0.8f)
        }
    }

    fun setAudioPlayerMinimized(value: Boolean) {
        isAudioPlayerMinimized = value
    }

    fun toggleLimitSearchDistance() = mapPrefs.toggleLimitSearchDistance()

    fun toggleVectorTiles() = mapPrefs.toggleVectorTiles()

    fun toggleShow3dBuildings() = mapPrefs.toggleShow3dBuildings()

    fun toggleLauncherMode() {
        isLauncherMode = !isLauncherMode
        preferences.isLauncherMode = isLauncherMode
    }

    fun updateDockShortcutIconSize(size: DockShortcutIconSize) {
        dockShortcutIconSize = size
        preferences.dockShortcutIconSize = size
    }

    fun updateDrivingZoom(value: Float) = mapPrefs.updateDrivingZoom(value)

    fun updateDrivingTilt(value: Float) = mapPrefs.updateDrivingTilt(value)

    fun updatePuckHorizontalOffset(value: Float) = mapPrefs.updatePuckHorizontalOffset(value)

    fun updatePuckVerticalOffset(value: Float) = mapPrefs.updatePuckVerticalOffset(value)

    fun updatePuckScale(value: Float) = mapPrefs.updatePuckScale(value)

    fun updateAlbumArtMode(mode: AlbumArtMode) = audioPrefs.updateAlbumArtMode(mode)

    fun updateAudioMeterStyle(style: AudioMeterStyle) = audioPrefs.updateAudioMeterStyle(style)

    fun toggleTraffic() = mapPrefs.toggleTraffic()

    fun toggleNightMode() = mapPrefs.toggleNightMode()

    fun toggleNightModeAuto() = mapPrefs.toggleNightModeAuto()

    fun toggleNavigationVoice() = mapPrefs.toggleNavigationVoice()

    fun updateNavigationVoiceVolume(value: Float) = mapPrefs.updateNavigationVoiceVolume(value)

    fun updateNavigationVoiceBoost(enabled: Boolean) = mapPrefs.updateNavigationVoiceBoost(enabled)

    fun updateRememberEncounteredPlaces(enabled: Boolean) =
        mapPrefs.updateRememberEncounteredPlaces(enabled)

    fun toggleAllowMapDownloadOnMobileData() = mapPrefs.toggleAllowMapDownloadOnMobileData()

    fun dismissOfflineDetailUpgradeBanner() = mapPrefs.dismissOfflineDetailUpgradeBanner()

    fun toggleShowStatusStrip() {
        showStatusStrip = !showStatusStrip
        preferences.showStatusStrip = showStatusStrip
    }

    fun toggleShowSystemStatusBar() {
        showSystemStatusBar = !showSystemStatusBar
        preferences.showSystemStatusBar = showSystemStatusBar
    }

    fun updateTomTomApiKey(key: String) = mapPrefs.updateTomTomApiKey(key)

    fun updateDefaultAudioPackage(packageName: String) =
        audioPrefs.updateDefaultAudioPackage(packageName)

    fun updateAudioFallbackResumeLink(link: String) =
        audioPrefs.updateAudioFallbackResumeLink(link)

    fun updateShowAlbumArtControls(enabled: Boolean) =
        audioPrefs.updateShowAlbumArtControls(enabled)

    fun updateResumeAudioOnStartup(enabled: Boolean) =
        audioPrefs.updateResumeAudioOnStartup(enabled)

    fun isDockPinned(packageName: String): Boolean {
        return dockPinnedPackages.contains(packageName)
    }

    fun toggleDockPinnedPackage(packageName: String) {
        if (packageName.isBlank() || packageName == BuildConfig.APPLICATION_ID) return
        dockPinnedPackages = if (packageName in dockPinnedPackages) {
            dockPinnedPackages.filterNot { it == packageName }
        } else if (dockPinnedPackages.size < LauncherPreferences.MAX_DOCK_PINNED_APPS) {
            dockPinnedPackages + packageName
        } else {
            return
        }
        preferences.dockPinnedPackages = dockPinnedPackages
        // Unpinning the app that is in the pane returns to the built-in map.
        // An album-art app that was never pinned stays put when some other shortcut changes.
        if (packageName !in dockPinnedPackages) {
            clearEmbedOrientation(packageName)
            if (embeddedPanePackage == packageName) {
                updateEmbeddedPanePackage(null)
            }
        }
    }

    private fun writeEmbedWindow(packageName: String, spec: EmbedWindowSpec) {
        val next = embedPaneOrientations.toMutableMap()
        val stored = spec.storageValue()
        if (stored == null) {
            next.remove(packageName)
        } else {
            next[packageName] = stored
        }
        embedPaneOrientations = next
        preferences.embedPaneOrientations = next
    }

    private fun clearEmbedOrientation(packageName: String) {
        if (packageName !in embedPaneOrientations) return
        val next = embedPaneOrientations.toMutableMap()
        next.remove(packageName)
        embedPaneOrientations = next
        preferences.embedPaneOrientations = next
    }

    fun addRecentDestination(place: SearchResultPlace) {
        val filtered = recentDestinations.filterNot { existing ->
            isWithinDedupThreshold(existing, place)
        }
        val updated = listOf(place) + filtered
        recentDestinations = updated.take(LauncherPreferences.MAX_RECENT_DESTINATIONS)
        preferences.recentDestinations = recentDestinations
    }

    fun toggleSavedPlace(place: SearchResultPlace) {
        val existing = savedPlaces.find { isWithinDedupThreshold(it, place) }
        savedPlaces = if (existing != null) {
            savedPlaces.filterNot { isWithinDedupThreshold(it, place) }
        } else {
            (listOf(place) + savedPlaces).take(LauncherPreferences.MAX_SAVED_PLACES)
        }
        preferences.savedPlaces = savedPlaces
    }

    fun updateSavedPlace(place: SearchResultPlace) {
        val index = savedPlaces.indexOfFirst { isWithinDedupThreshold(it, place) }
        if (index < 0) return
        savedPlaces = savedPlaces.toMutableList().also { it[index] = place }
        preferences.savedPlaces = savedPlaces
    }

    fun isPlaceSaved(place: SearchResultPlace): Boolean {
        return savedPlaces.any { isWithinDedupThreshold(it, place) }
    }

    fun checkTomTomApiKey() = mapPrefs.checkTomTomApiKey()

    private fun loadValidatedDockPinnedPackages(): List<String> {
        val app = getApplication<Application>()
        val validated = preferences.dockPinnedPackages
            .distinct()
            .filter { pkg ->
                pkg != BuildConfig.APPLICATION_ID && canLaunchApp(app, pkg)
            }
            .take(LauncherPreferences.MAX_DOCK_PINNED_APPS)
        if (validated != preferences.dockPinnedPackages) {
            preferences.dockPinnedPackages = validated
        }
        return validated
    }

    private fun isWithinDedupThreshold(a: SearchResultPlace, b: SearchResultPlace): Boolean {
        val distanceResults = FloatArray(1)
        Location.distanceBetween(
            a.latitude,
            a.longitude,
            b.latitude,
            b.longitude,
            distanceResults,
        )
        return distanceResults[0] < DEDUP_THRESHOLD_M
    }

    companion object {
        private const val TAG = "LauncherViewModel"
        private const val DEDUP_THRESHOLD_M = 50f
    }
}

private fun ActivePanel.needsHostKeyboard(): Boolean = when (this) {
    ActivePanel.APP_DRAWER,
    ActivePanel.SETTINGS,
    ActivePanel.SEARCH,
    ActivePanel.ADD_PLACE,
    ActivePanel.POI_DETAIL,
    ActivePanel.MAP_DATA,
    ActivePanel.AUDIO_SETTINGS -> true
    ActivePanel.MEDIA,
    ActivePanel.HIDDEN -> false
}

/** Survives rotation while destination search is open; cleared when search panel dismisses. */
data class DestinationSearchUiState(
    val query: String = "",
    val results: List<SearchResultPlace> = emptyList(),
    val nearbyPois: List<SearchResultPlace> = emptyList(),
    val snapshotOriginLat: Double? = null,
    val snapshotOriginLng: Double? = null,
    val snapshotOriginReliable: Boolean = false,
    val hasSearched: Boolean = false,
    val savedFilterActive: Boolean = false,
    /** Debounce + local/cache phase before or while Photon runs. */
    val isSearching: Boolean = false,
    /** Photon geocoder still in flight. */
    val isLoadingRemote: Boolean = false,
)

/** Survives rotation while add-from-link panel is open; cleared when panel dismisses. */
data class AddPlaceLinkUiState(
    val linkText: String = "",
    val errorMessage: String? = null,
    val isResolving: Boolean = false,
)
