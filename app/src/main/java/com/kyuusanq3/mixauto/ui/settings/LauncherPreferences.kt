package com.kyuusanq3.mixauto.ui.settings

import android.content.Context
import com.kyuusanq3.mixauto.data.apps.AppDrawerSortMode
import com.kyuusanq3.mixauto.domain.map.SearchResultPlace
import com.kyuusanq3.mixauto.ui.dashboard.DockShortcutIconSize
import com.kyuusanq3.mixauto.ui.dashboard.MAX_APP_DRAWER_SEARCH_HISTORY
import org.json.JSONArray
import org.json.JSONObject

class LauncherPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isLeftHandDrive: Boolean
        get() = prefs.getBoolean(KEY_LEFT_HAND_DRIVE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LEFT_HAND_DRIVE, value).apply()
        }

    var isShortcutsHorizontal: Boolean
        get() = prefs.getBoolean(KEY_SHORTCUTS_HORIZONTAL, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHORTCUTS_HORIZONTAL, value).apply()
        }

    var mapMediaRatio: Float
        get() = prefs.getFloat(KEY_MAP_MEDIA_RATIO, DEFAULT_MAP_MEDIA_RATIO)
        set(value) {
            prefs.edit().putFloat(KEY_MAP_MEDIA_RATIO, value).apply()
        }

    var limitSearchDistance: Boolean
        get() = prefs.getBoolean(KEY_LIMIT_SEARCH_DISTANCE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LIMIT_SEARCH_DISTANCE, value).apply()
        }

    var useVectorTiles: Boolean
        get() = prefs.getBoolean(KEY_VECTOR_TILES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_VECTOR_TILES, value).apply()
        }

    var show3dBuildings: Boolean
        get() = prefs.getBoolean(KEY_3D_BUILDINGS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_3D_BUILDINGS, value).apply()
        }

    var isLauncherMode: Boolean
        get() = prefs.getBoolean(KEY_LAUNCHER_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LAUNCHER_MODE, value).apply()
        }

    var appDrawerColumnCount: Int
        get() {
            val raw = if (prefs.contains(KEY_APP_DRAWER_COLUMN_COUNT)) {
                prefs.getInt(KEY_APP_DRAWER_COLUMN_COUNT, DEFAULT_APP_DRAWER_COLUMNS)
            } else {
                prefs.getInt(KEY_APP_DRAWER_ROW_COUNT, DEFAULT_APP_DRAWER_COLUMNS)
            }
            return raw.coerceIn(MIN_APP_DRAWER_COLUMNS, MAX_APP_DRAWER_COLUMNS)
        }
        set(value) {
            prefs.edit()
                .putInt(
                    KEY_APP_DRAWER_COLUMN_COUNT,
                    value.coerceIn(MIN_APP_DRAWER_COLUMNS, MAX_APP_DRAWER_COLUMNS),
                )
                .apply()
        }

    var appDrawerRowCount: Int
        get() = prefs.getInt(KEY_APP_DRAWER_PAGE_ROW_COUNT, DEFAULT_APP_DRAWER_ROWS)
            .coerceIn(MIN_APP_DRAWER_ROWS, MAX_APP_DRAWER_ROWS)
        set(value) {
            prefs.edit()
                .putInt(
                    KEY_APP_DRAWER_PAGE_ROW_COUNT,
                    value.coerceIn(MIN_APP_DRAWER_ROWS, MAX_APP_DRAWER_ROWS),
                )
                .apply()
        }

    var appDrawerPagingMode: AppDrawerPagingMode
        get() = AppDrawerPagingMode.fromStored(prefs.getString(KEY_APP_DRAWER_PAGING_MODE, null))
        set(value) {
            prefs.edit().putString(KEY_APP_DRAWER_PAGING_MODE, value.name).apply()
        }

    var appDrawerLabelSp: Int
        get() = prefs.getInt(KEY_APP_DRAWER_LABEL_SP, DEFAULT_APP_DRAWER_LABEL_SP)
            .coerceIn(MIN_APP_DRAWER_LABEL_SP, MAX_APP_DRAWER_LABEL_SP)
        set(value) {
            prefs.edit()
                .putInt(
                    KEY_APP_DRAWER_LABEL_SP,
                    value.coerceIn(MIN_APP_DRAWER_LABEL_SP, MAX_APP_DRAWER_LABEL_SP),
                )
                .apply()
        }

    var appDrawerSortMode: AppDrawerSortMode
        get() = AppDrawerSortMode.fromStored(prefs.getString(KEY_APP_DRAWER_SORT_MODE, null))
        set(value) {
            prefs.edit().putString(KEY_APP_DRAWER_SORT_MODE, value.name).apply()
        }

    var appDrawerSearchHistory: List<String>
        get() {
            val json = prefs.getString(KEY_APP_DRAWER_SEARCH_HISTORY, null) ?: return emptyList()
            return parseStringListJson(json)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(MAX_APP_DRAWER_SEARCH_HISTORY)
        }
        set(value) {
            val array = JSONArray()
            value.take(MAX_APP_DRAWER_SEARCH_HISTORY).forEach { query ->
                val trimmed = query.trim()
                if (trimmed.isNotEmpty()) array.put(trimmed)
            }
            prefs.edit().putString(KEY_APP_DRAWER_SEARCH_HISTORY, array.toString()).apply()
        }

    var dockShortcutIconSize: DockShortcutIconSize
        get() {
            if (prefs.contains(KEY_SHORTCUT_ICON_SIZE)) {
                return DockShortcutIconSize.fromOrdinal(
                    prefs.getInt(KEY_SHORTCUT_ICON_SIZE, DockShortcutIconSize.LARGE.ordinal),
                )
            }
            val legacyLarge = prefs.getBoolean(KEY_LARGE_SHORTCUT_ICONS, true)
            return if (legacyLarge) DockShortcutIconSize.LARGE else DockShortcutIconSize.SMALL
        }
        set(value) {
            prefs.edit().putInt(KEY_SHORTCUT_ICON_SIZE, value.ordinal).apply()
        }

    var drivingZoom: Float
        get() = prefs.getFloat(KEY_DRIVING_ZOOM, DEFAULT_DRIVING_ZOOM)
        set(value) {
            prefs.edit().putFloat(KEY_DRIVING_ZOOM, value).apply()
        }

    var drivingTilt: Float
        get() = prefs.getFloat(KEY_DRIVING_TILT, DEFAULT_DRIVING_TILT)
            .coerceIn(MIN_DRIVING_TILT, MAX_DRIVING_TILT)
        set(value) {
            prefs.edit()
                .putFloat(
                    KEY_DRIVING_TILT,
                    value.coerceIn(MIN_DRIVING_TILT, MAX_DRIVING_TILT),
                )
                .apply()
        }

    var puckHorizontalOffset: Float
        get() = prefs.getFloat(KEY_PUCK_H_OFFSET, DEFAULT_PUCK_H_OFFSET)
        set(value) {
            prefs.edit().putFloat(KEY_PUCK_H_OFFSET, value).apply()
        }

    var puckVerticalOffset: Float
        get() = prefs.getFloat(KEY_PUCK_V_OFFSET, DEFAULT_PUCK_V_OFFSET)
        set(value) {
            prefs.edit().putFloat(KEY_PUCK_V_OFFSET, value).apply()
        }

    var puckScale: Float
        get() = prefs.getFloat(KEY_PUCK_SCALE, DEFAULT_PUCK_SCALE)
        set(value) {
            prefs.edit().putFloat(KEY_PUCK_SCALE, value).apply()
        }

    var showTraffic: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TRAFFIC, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_TRAFFIC, value).apply()
        }

    var nightModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_MODE_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NIGHT_MODE_ENABLED, value).apply()
        }

    var nightModeAuto: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_MODE_AUTO, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NIGHT_MODE_AUTO, value).apply()
        }

    var navigationVoiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_NAVIGATION_VOICE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_NAVIGATION_VOICE_ENABLED, value).apply()
        }

    var navigationVoiceVolume: Float
        get() = prefs.getFloat(KEY_NAVIGATION_VOICE_VOLUME, DEFAULT_NAVIGATION_VOICE_VOLUME)
            .coerceIn(MIN_NAVIGATION_VOICE_VOLUME, MAX_NAVIGATION_VOICE_VOLUME)
        set(value) {
            prefs.edit()
                .putFloat(
                    KEY_NAVIGATION_VOICE_VOLUME,
                    value.coerceIn(MIN_NAVIGATION_VOICE_VOLUME, MAX_NAVIGATION_VOICE_VOLUME),
                )
                .apply()
        }

    var navigationVoiceBoost: Boolean
        get() = prefs.getBoolean(KEY_NAVIGATION_VOICE_BOOST, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NAVIGATION_VOICE_BOOST, value).apply()
        }

    var tomTomApiKey: String
        get() = prefs.getString(KEY_TOMTOM_API_KEY, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_TOMTOM_API_KEY, value).apply()
        }

    var recentDestinations: List<SearchResultPlace>
        get() {
            val json = prefs.getString(KEY_RECENT_DESTINATIONS, null) ?: return emptyList()
            return parsePlacesJson(json)
        }
        set(value) {
            val array = JSONArray()
            value.take(MAX_RECENT_DESTINATIONS).forEach { place ->
                array.put(placeToJson(place))
            }
            prefs.edit().putString(KEY_RECENT_DESTINATIONS, array.toString()).apply()
        }

    var savedPlaces: List<SearchResultPlace>
        get() {
            val json = prefs.getString(KEY_SAVED_PLACES, null) ?: return emptyList()
            return parsePlacesJson(json)
        }
        set(value) {
            val array = JSONArray()
            value.take(MAX_SAVED_PLACES).forEach { place ->
                array.put(placeToJson(place))
            }
            prefs.edit().putString(KEY_SAVED_PLACES, array.toString()).apply()
        }

    var onboardingVersion: Int
        get() = prefs.getInt(KEY_ONBOARDING_VERSION, 0)
        set(value) {
            prefs.edit().putInt(KEY_ONBOARDING_VERSION, value).apply()
        }

    var defaultAudioPackage: String
        get() = prefs.getString(KEY_DEFAULT_AUDIO_PACKAGE, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_AUDIO_PACKAGE, value).apply()
        }

    /** Playlist/station URL or app deep link opened when nothing resumes on startup. */
    var audioFallbackResumeLink: String
        get() = prefs.getString(KEY_AUDIO_FALLBACK_RESUME_LINK, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_AUDIO_FALLBACK_RESUME_LINK, value).apply()
        }

    /** Off by default — gestures (double-tap, swipe) already cover play/pause/skip/like. */
    var showAlbumArtControls: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ALBUM_ART_CONTROLS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_ALBUM_ART_CONTROLS, value).apply()
        }

    /** Master switch for boot-wake + fallback-link behavior; does not affect resuming an already-detected session. */
    var resumeAudioOnStartup: Boolean
        get() = prefs.getBoolean(KEY_RESUME_AUDIO_ON_STARTUP, true)
        set(value) {
            prefs.edit().putBoolean(KEY_RESUME_AUDIO_ON_STARTUP, value).apply()
        }

    var dockPinnedPackages: List<String>
        get() {
            val json = prefs.getString(KEY_DOCK_PINNED_PACKAGES, null) ?: return emptyList()
            return parsePackageListJson(json)
        }
        set(value) {
            val array = JSONArray()
            value.take(MAX_DOCK_PINNED_APPS).forEach { pkg ->
                array.put(pkg)
            }
            prefs.edit().putString(KEY_DOCK_PINNED_PACKAGES, array.toString()).apply()
        }

    /**
     * Shortcut package last shown in the map pane. Empty uses the built-in map.
     * Restored on the next process start so a reboot puts that app back in the pane.
     */
    var embeddedPanePackage: String
        get() = prefs.getString(KEY_EMBEDDED_PANE_PACKAGE, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_EMBEDDED_PANE_PACKAGE, value).apply()
        }

    /**
     * When true, Max Auto opens pinned shortcuts and album-art taps in the map pane.
     * Default on so existing head-unit installs keep the current embed behavior.
     */
    var embeddedAppsEnabled: Boolean
        get() = prefs.getBoolean(KEY_EMBEDDED_APPS_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_EMBEDDED_APPS_ENABLED, value).apply()
        }

    /**
     * When true, the embed pane shows the on-screen keyboard. Only used while
     * [embeddedAppsEnabled] is on. Default on to match the current embed keyboard.
     */
    var embeddedKeyboardEnabled: Boolean
        get() = prefs.getBoolean(KEY_EMBEDDED_KEYBOARD_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_EMBEDDED_KEYBOARD_ENABLED, value).apply()
        }

    /**
     * Package to embed window (`dynamic`, `phone_landscape`, `tablet_landscape`).
     * An optional `:dpi` suffix overrides density (`tablet_landscape:240`).
     * Saved `portrait` is phone landscape and saved `landscape` is tablet landscape.
     * Dynamic with no density override omits the package.
     */
    var embedPaneOrientations: Map<String, String>
        get() {
            val json = prefs.getString(KEY_EMBED_PANE_ORIENTATIONS, null) ?: return emptyMap()
            return parseEmbedOrientations(json)
        }
        set(value) {
            val obj = JSONObject()
            value.forEach { (packageName, mode) ->
                if (packageName.isNotBlank() && mode.isNotBlank()) {
                    obj.put(packageName, mode)
                }
            }
            prefs.edit().putString(KEY_EMBED_PANE_ORIENTATIONS, obj.toString()).apply()
        }

    var albumArtMode: String
        get() = prefs.getString(KEY_ALBUM_ART_MODE, DEFAULT_ALBUM_ART_MODE) ?: DEFAULT_ALBUM_ART_MODE
        set(value) {
            prefs.edit().putString(KEY_ALBUM_ART_MODE, value).apply()
        }

    /** Bottom player meter. Missing key uses the zigzag progress line. */
    var audioMeterStyle: String
        get() = prefs.getString(KEY_AUDIO_METER_STYLE, DEFAULT_AUDIO_METER_STYLE) ?: DEFAULT_AUDIO_METER_STYLE
        set(value) {
            prefs.edit().putString(KEY_AUDIO_METER_STYLE, value).apply()
        }

    var showStatusStrip: Boolean
        get() = prefs.getBoolean(KEY_SHOW_STATUS_STRIP, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_STATUS_STRIP, value).apply()
        }

    var showSystemStatusBar: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SYSTEM_STATUS_BAR, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_SYSTEM_STATUS_BAR, value).apply()
        }

    var musicPaneEnabled: Boolean
        get() = prefs.getBoolean(KEY_MUSIC_PANE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MUSIC_PANE_ENABLED, value).apply()
        }

    var rememberEncounteredPlaces: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_ENCOUNTERED_PLACES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_REMEMBER_ENCOUNTERED_PLACES, value).apply()
        }

    /** When false, POI + offline map pack downloads require Wi‑Fi or Ethernet. */
    var allowMapDownloadOnMobileData: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_MAP_DOWNLOAD_MOBILE_DATA, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ALLOW_MAP_DOWNLOAD_MOBILE_DATA, value).apply()
        }

    var offlineDetailUpgradeBannerDismissed: Boolean
        get() = prefs.getBoolean(KEY_OFFLINE_DETAIL_UPGRADE_BANNER_DISMISSED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_OFFLINE_DETAIL_UPGRADE_BANNER_DISMISSED, value).apply()
        }

    var reminderChecklistEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_CHECKLIST_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDER_CHECKLIST_ENABLED, value).apply()
        }

    var reminderChecklistItems: List<String>
        get() {
            val json = prefs.getString(KEY_REMINDER_CHECKLIST_ITEMS, null) ?: return emptyList()
            return parseStringListJson(json)
        }
        set(value) {
            val array = JSONArray()
            value.take(MAX_REMINDER_CHECKLIST_ITEMS).forEach { item ->
                array.put(item)
            }
            prefs.edit().putString(KEY_REMINDER_CHECKLIST_ITEMS, array.toString()).apply()
        }

    /** When true, the boot popup only shows once per calendar day instead of every boot. */
    var reminderChecklistOncePerDay: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_CHECKLIST_ONCE_PER_DAY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDER_CHECKLIST_ONCE_PER_DAY, value).apply()
        }

    /** When true, the popup shows a single Confirm button instead of requiring each item tapped. */
    var reminderChecklistConfirmButtonMode: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_CHECKLIST_CONFIRM_BUTTON_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDER_CHECKLIST_CONFIRM_BUTTON_MODE, value).apply()
        }

    /** When true, popup checklist rows render as large cards (bigger tap target, text, icon). */
    var reminderChecklistLargeCardStyle: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_CHECKLIST_LARGE_CARD_STYLE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDER_CHECKLIST_LARGE_CARD_STYLE, value).apply()
        }

    /** Epoch day (`System.currentTimeMillis() / DAY_IN_MILLIS`) the boot popup last fully showed/dismissed. */
    var reminderChecklistLastShownEpochDay: Long
        get() = prefs.getLong(KEY_REMINDER_CHECKLIST_LAST_SHOWN_DAY, -1L)
        set(value) {
            prefs.edit().putLong(KEY_REMINDER_CHECKLIST_LAST_SHOWN_DAY, value).apply()
        }

    /**
     * Shows a Mix Auto glance card (time, weather, traffic, now-playing) as a system overlay
     * whenever Mix Auto leaves the foreground while it is the default launcher. Requires
     * SYSTEM_ALERT_WINDOW; the overlay is only started when the user grants that permission.
     */
    var floatingWindowEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_WINDOW_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_FLOATING_WINDOW_ENABLED, value).apply()
        }

    /** Maximum overlay width as a percent of the screen, stored in 10% steps from 20 to 80. */
    var floatingWindowWidthPercent: Int
        get() = quantizeFloatingWindowWidthPercent(
            prefs.getInt(KEY_FLOATING_WINDOW_WIDTH_PERCENT, DEFAULT_FLOATING_WINDOW_WIDTH_PERCENT),
        )
        set(value) {
            prefs.edit()
                .putInt(KEY_FLOATING_WINDOW_WIDTH_PERCENT, quantizeFloatingWindowWidthPercent(value))
                .apply()
        }

    /** Horizontal overlay position, 0 (left) to 100 (right), stored in 10% steps. */
    var floatingWindowHorizontalPercent: Int
        get() = quantizeFloatingWindowPercent(
            prefs.getInt(KEY_FLOATING_WINDOW_H_PERCENT, DEFAULT_FLOATING_WINDOW_H_PERCENT),
        )
        set(value) {
            prefs.edit()
                .putInt(KEY_FLOATING_WINDOW_H_PERCENT, quantizeFloatingWindowPercent(value))
                .apply()
        }

    /** Vertical overlay position, 0 (top) to 100 (bottom), stored in 10% steps. */
    var floatingWindowVerticalPercent: Int
        get() = quantizeFloatingWindowPercent(
            prefs.getInt(KEY_FLOATING_WINDOW_V_PERCENT, DEFAULT_FLOATING_WINDOW_V_PERCENT),
        )
        set(value) {
            prefs.edit()
                .putInt(KEY_FLOATING_WINDOW_V_PERCENT, quantizeFloatingWindowPercent(value))
                .apply()
        }

    companion object {
        private const val PREFS_NAME = "launcher_prefs"
        private const val KEY_LEFT_HAND_DRIVE = "lhd"
        private const val KEY_SHORTCUTS_HORIZONTAL = "shortcuts_horizontal"
        private const val KEY_MAP_MEDIA_RATIO = "map_media_ratio"
        private const val KEY_LIMIT_SEARCH_DISTANCE = "limit_search_distance"
        private const val KEY_VECTOR_TILES = "vector_tiles"
        private const val KEY_3D_BUILDINGS = "show_3d_buildings"
        private const val KEY_LAUNCHER_MODE = "launcher_mode"
        private const val KEY_LARGE_SHORTCUT_ICONS = "large_shortcut_icons"
        private const val KEY_SHORTCUT_ICON_SIZE = "shortcut_icon_size"
        private const val KEY_APP_DRAWER_COLUMN_COUNT = "app_drawer_column_count"
        private const val KEY_APP_DRAWER_ROW_COUNT = "app_drawer_row_count"
        private const val KEY_APP_DRAWER_PAGE_ROW_COUNT = "app_drawer_page_row_count"
        private const val KEY_APP_DRAWER_PAGING_MODE = "app_drawer_paging_mode"
        private const val KEY_APP_DRAWER_LABEL_SP = "app_drawer_label_sp"
        private const val KEY_APP_DRAWER_SORT_MODE = "app_drawer_sort_mode"
        private const val KEY_APP_DRAWER_SEARCH_HISTORY = "app_drawer_search_history"
        private const val KEY_DRIVING_ZOOM = "driving_zoom"
        private const val KEY_DRIVING_TILT = "driving_tilt"
        private const val KEY_PUCK_H_OFFSET = "puck_h_offset"
        private const val KEY_PUCK_V_OFFSET = "puck_v_offset"
        private const val KEY_PUCK_SCALE = "puck_scale"
        private const val KEY_SHOW_TRAFFIC = "show_traffic"
        private const val KEY_NIGHT_MODE_ENABLED = "night_mode_enabled"
        private const val KEY_NIGHT_MODE_AUTO = "night_mode_auto"
        private const val KEY_NAVIGATION_VOICE_ENABLED = "navigation_voice_enabled"
        private const val KEY_NAVIGATION_VOICE_VOLUME = "navigation_voice_volume"
        private const val KEY_NAVIGATION_VOICE_BOOST = "navigation_voice_boost"
        private const val KEY_TOMTOM_API_KEY = "tomtom_api_key"
        private const val KEY_RECENT_DESTINATIONS = "recent_destinations"
        private const val KEY_SAVED_PLACES = "saved_places"
        private const val KEY_ONBOARDING_VERSION = "onboarding_version"
        private const val KEY_DEFAULT_AUDIO_PACKAGE = "default_audio_package"
        private const val KEY_AUDIO_FALLBACK_RESUME_LINK = "audio_fallback_resume_link"
        private const val KEY_SHOW_ALBUM_ART_CONTROLS = "show_album_art_controls"
        private const val KEY_RESUME_AUDIO_ON_STARTUP = "resume_audio_on_startup"
        private const val KEY_DOCK_PINNED_PACKAGES = "dock_pinned_packages"
        private const val KEY_EMBEDDED_PANE_PACKAGE = "embedded_pane_package"
        private const val KEY_EMBEDDED_APPS_ENABLED = "embedded_apps_enabled"
        private const val KEY_EMBEDDED_KEYBOARD_ENABLED = "embedded_keyboard_enabled"
        private const val KEY_EMBED_PANE_ORIENTATIONS = "embed_pane_orientations"
        private const val KEY_ALBUM_ART_MODE = "album_art_mode"
        private const val KEY_AUDIO_METER_STYLE = "audio_meter_style"
        private const val KEY_SHOW_STATUS_STRIP = "show_status_strip"
        private const val KEY_SHOW_SYSTEM_STATUS_BAR = "show_system_status_bar"
        private const val KEY_MUSIC_PANE_ENABLED = "music_pane_enabled"
        private const val KEY_REMEMBER_ENCOUNTERED_PLACES = "remember_encountered_places"
        private const val KEY_ALLOW_MAP_DOWNLOAD_MOBILE_DATA = "allow_map_download_mobile_data"
        private const val KEY_OFFLINE_DETAIL_UPGRADE_BANNER_DISMISSED = "offline_detail_upgrade_banner_dismissed"
        private const val KEY_REMINDER_CHECKLIST_ENABLED = "reminder_checklist_enabled"
        private const val KEY_REMINDER_CHECKLIST_ITEMS = "reminder_checklist_items"
        private const val KEY_REMINDER_CHECKLIST_ONCE_PER_DAY = "reminder_checklist_once_per_day"
        private const val KEY_REMINDER_CHECKLIST_CONFIRM_BUTTON_MODE = "reminder_checklist_confirm_button_mode"
        private const val KEY_REMINDER_CHECKLIST_LARGE_CARD_STYLE = "reminder_checklist_large_card_style"
        private const val KEY_REMINDER_CHECKLIST_LAST_SHOWN_DAY = "reminder_checklist_last_shown_day"
        private const val KEY_FLOATING_WINDOW_ENABLED = "floating_window_enabled"
        private const val KEY_FLOATING_WINDOW_WIDTH_PERCENT = "floating_window_width_percent"
        private const val KEY_FLOATING_WINDOW_H_PERCENT = "floating_window_h_percent"
        private const val KEY_FLOATING_WINDOW_V_PERCENT = "floating_window_v_percent"
        const val DEFAULT_FLOATING_WINDOW_WIDTH_PERCENT = 30
        const val MIN_FLOATING_WINDOW_WIDTH_PERCENT = 20
        const val MAX_FLOATING_WINDOW_WIDTH_PERCENT = 80
        const val DEFAULT_FLOATING_WINDOW_H_PERCENT = 100
        const val DEFAULT_FLOATING_WINDOW_V_PERCENT = 0
        const val MAX_REMINDER_CHECKLIST_ITEMS = 20
        const val DEFAULT_ALBUM_ART_MODE = "PLAIN"
        const val DEFAULT_AUDIO_METER_STYLE = "PROGRESS_LINE"
        const val MAX_RECENT_DESTINATIONS = 10
        const val MAX_SAVED_PLACES = 50
        const val MAX_DOCK_PINNED_APPS = 5
        const val MIN_APP_DRAWER_COLUMNS = 2
        const val MAX_APP_DRAWER_COLUMNS = 8
        const val DEFAULT_APP_DRAWER_COLUMNS = 4
        const val MIN_APP_DRAWER_ROWS = 2
        const val MAX_APP_DRAWER_ROWS = 6
        const val DEFAULT_APP_DRAWER_ROWS = 4
        const val MIN_APP_DRAWER_LABEL_SP = 0
        const val MAX_APP_DRAWER_LABEL_SP = 24
        const val DEFAULT_APP_DRAWER_LABEL_SP = 12
        const val DEFAULT_MAP_MEDIA_RATIO = 0.6f
        const val DEFAULT_DRIVING_ZOOM = 17.5f
        const val DEFAULT_DRIVING_TILT = 40f
        const val MIN_DRIVING_TILT = 20f
        const val MAX_DRIVING_TILT = 60f
        const val DEFAULT_PUCK_H_OFFSET = 0.3f
        const val DEFAULT_PUCK_V_OFFSET = 0.4f
        const val DEFAULT_PUCK_SCALE = 1.0f
        const val MIN_NAVIGATION_VOICE_VOLUME = 0.5f
        const val MAX_NAVIGATION_VOICE_VOLUME = 1.0f
        const val DEFAULT_NAVIGATION_VOICE_VOLUME = 1.0f

        fun quantizeFloatingWindowPercent(raw: Int): Int =
            ((raw.coerceIn(0, 100) + 5) / 10) * 10

        fun quantizeFloatingWindowWidthPercent(raw: Int): Int {
            val clamped = raw.coerceIn(
                MIN_FLOATING_WINDOW_WIDTH_PERCENT,
                MAX_FLOATING_WINDOW_WIDTH_PERCENT,
            )
            return ((clamped + 5) / 10) * 10
        }

        private fun placeToJson(place: SearchResultPlace): JSONObject =
            JSONObject().apply {
                put("name", place.name)
                put("subTitle", place.subTitle)
                put("latitude", place.latitude)
                put("longitude", place.longitude)
                put("distanceInMeters", place.distanceInMeters.toDouble())
                put("category", place.category)
                put("isDroppedPin", place.isDroppedPin)
            }

        private fun parseEmbedOrientations(json: String): Map<String, String> {
            return try {
                val obj = JSONObject(json)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val packageName = keys.next().trim()
                        val mode = obj.optString(packageName, "").trim()
                        if (packageName.isNotEmpty() && mode.isNotEmpty()) {
                            put(packageName, mode)
                        }
                    }
                }
            } catch (_: Exception) {
                emptyMap()
            }
        }

        private fun parsePackageListJson(json: String): List<String> {
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val pkg = array.optString(i, "").trim()
                        if (pkg.isNotEmpty()) add(pkg)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun parseStringListJson(json: String): List<String> {
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optString(i, "")
                        if (item.isNotBlank()) add(item)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun parsePlacesJson(json: String): List<SearchResultPlace> {
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            SearchResultPlace(
                                name = obj.getString("name"),
                                subTitle = obj.optString("subTitle", ""),
                                latitude = obj.getDouble("latitude"),
                                longitude = obj.getDouble("longitude"),
                                distanceInMeters = obj.optDouble("distanceInMeters", 0.0).toFloat(),
                                category = obj.optString("category", ""),
                                isDroppedPin = obj.optBoolean("isDroppedPin", false),
                            ),
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
