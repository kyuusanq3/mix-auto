package com.kyuusanq3.mixauto.domain.map

data class MapUiState(
    val currentSpeed: Int = 0,
    val streetName: String = "Scanning Road...",
    /** Nominatim road under the puck during free-drive follow. Null until the first sample. */
    val freeDriveRoadName: String? = null,
    val isNavigating: Boolean = false,
    val distanceToNextTurn: String? = null,
    val turnInstruction: String? = null,
    val isCameraDetached: Boolean = false,
    val isInTopDownView: Boolean = false,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val routeOverviewProgress: Float = 0f,
    val selectedPoi: SearchResultPlace? = null,
    val nearbyPois: List<SearchResultPlace> = emptyList(),
    /** TomTom alternate with lighter traffic is available during navigation. */
    val lighterTrafficAlternateActive: Boolean = false,
    /** Non-null when device is offline and cached map tiles cover current GPS. */
    val mapConnectivityLabel: String? = null,
)
