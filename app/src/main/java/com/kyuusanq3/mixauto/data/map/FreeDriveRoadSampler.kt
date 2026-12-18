package com.kyuusanq3.mixauto.data.map

import android.location.Location
import android.os.SystemClock
import com.kyuusanq3.mixauto.data.location.NominatimReverseGeocodeClient
import com.kyuusanq3.mixauto.domain.map.MapUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * When to reverse-geocode the free-drive puck. Distance and bearing are computed by the caller.
 */
internal object FreeDriveRoadSample {
    const val SAMPLE_DISTANCE_M = 150f
    const val TURN_DISTANCE_M = 40f
    const val TURN_BEARING_DEG = 45f
    const val MIN_INTERVAL_MS = 5_000L

    fun shouldSampleFreeDriveRoad(
        hasPreviousSample: Boolean,
        distanceFromLastSampleM: Float,
        bearingDeltaDeg: Float,
        elapsedSinceLastAttemptMs: Long,
        isNavigating: Boolean,
        isCameraDetached: Boolean,
        isInTopDownView: Boolean,
        requestInFlight: Boolean,
    ): Boolean {
        if (requestInFlight || isNavigating || isCameraDetached || isInTopDownView) return false
        if (elapsedSinceLastAttemptMs < MIN_INTERVAL_MS) return false
        if (!hasPreviousSample) return true
        if (distanceFromLastSampleM >= SAMPLE_DISTANCE_M) return true
        return bearingDeltaDeg >= TURN_BEARING_DEG && distanceFromLastSampleM >= TURN_DISTANCE_M
    }

    fun bearingDeltaDeg(previous: Float, current: Float): Float {
        val delta = abs(current - previous) % 360f
        return if (delta > 180f) 360f - delta else delta
    }

    fun isDisplayableFreeDriveRoad(name: String?): Boolean {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return trimmed !in PLACEHOLDER_ROAD_NAMES
    }

    fun shouldPublishFreeDriveRoad(current: String?, next: String?): Boolean {
        val road = next?.trim().orEmpty()
        if (!isDisplayableFreeDriveRoad(road)) return false
        return road != current?.trim()
    }
}

private val PLACEHOLDER_ROAD_NAMES = setOf(
    "Free Drive",
    "Scanning Road...",
    "Locating...",
    "Loading map...",
    "Map ready",
    "Acquiring location...",
    "Calculating route...",
    "Re-routing...",
    "Route not found",
    "Routing failed",
    "Arrived at destination",
    "On route",
    "Zoom map to your area",
    "Zoom map to your area, then retry",
    "Zoom map to your area (no GPS fix)",
)

/**
 * Slow Nominatim road-name sample for the free-drive top-left card.
 * The GPS tick calls [maybeSample]; this class owns the anchor and the in-flight job.
 */
internal class FreeDriveRoadSampler(
    private val engineScope: CoroutineScope,
    private val uiState: () -> MapUiState,
    private val updateUiState: ((MapUiState) -> MapUiState) -> Unit,
    private val fetchRoadName: (Double, Double) -> String? = NominatimReverseGeocodeClient::fetchRoadName,
) {
    private var job: Job? = null
    private var hasAttempted = false
    private var lastAttemptMs = 0L
    private var anchorLat: Double? = null
    private var anchorLng: Double? = null
    private var anchorBearing: Float? = null

    fun cancel(): Unit {
        job?.cancel()
        job = null
    }

    fun reset(): Unit {
        cancel()
        hasAttempted = false
        lastAttemptMs = 0L
        anchorLat = null
        anchorLng = null
        anchorBearing = null
    }

    fun maybeSample(location: Location): Unit {
        val state = uiState()
        val now = SystemClock.elapsedRealtime()
        val fromLat = anchorLat
        val fromLng = anchorLng
        val distance = if (fromLat != null && fromLng != null) {
            distanceMeters(fromLat, fromLng, location.latitude, location.longitude)
        } else {
            0f
        }
        val hasPrevious = fromLat != null && fromLng != null
        val bearingDelta = if (hasPrevious && location.hasBearing()) {
            val fromBearing = anchorBearing
            if (fromBearing == null) 0f else FreeDriveRoadSample.bearingDeltaDeg(fromBearing, location.bearing)
        } else {
            0f
        }
        val elapsed = if (hasAttempted) now - lastAttemptMs else Long.MAX_VALUE
        if (!FreeDriveRoadSample.shouldSampleFreeDriveRoad(
                hasPreviousSample = hasPrevious,
                distanceFromLastSampleM = distance,
                bearingDeltaDeg = bearingDelta,
                elapsedSinceLastAttemptMs = elapsed,
                isNavigating = state.isNavigating,
                isCameraDetached = state.isCameraDetached,
                isInTopDownView = state.isInTopDownView,
                requestInFlight = job?.isActive == true,
            )
        ) {
            return
        }

        hasAttempted = true
        lastAttemptMs = now
        val lat = location.latitude
        val lng = location.longitude
        val sampledBearing = if (location.hasBearing()) location.bearing else null
        job = engineScope.launch {
            val road = withContext(Dispatchers.IO) { fetchRoadName(lat, lng) }
            if (!isActive) return@launch
            val hadAnchor = anchorLat != null
            if (FreeDriveRoadSample.isDisplayableFreeDriveRoad(road) || hadAnchor) {
                anchorLat = lat
                anchorLng = lng
                if (sampledBearing != null) anchorBearing = sampledBearing
            }
            val published = road?.trim().orEmpty()
            if (!FreeDriveRoadSample.shouldPublishFreeDriveRoad(uiState().freeDriveRoadName, published)) {
                return@launch
            }
            updateUiState { current ->
                if (!FreeDriveRoadSample.shouldPublishFreeDriveRoad(current.freeDriveRoadName, published)) {
                    current
                } else {
                    current.copy(freeDriveRoadName = published)
                }
            }
        }
    }

    private fun distanceMeters(fromLat: Double, fromLng: Double, toLat: Double, toLng: Double): Float {
        val results = FloatArray(1)
        Location.distanceBetween(fromLat, fromLng, toLat, toLng, results)
        return results[0]
    }
}
