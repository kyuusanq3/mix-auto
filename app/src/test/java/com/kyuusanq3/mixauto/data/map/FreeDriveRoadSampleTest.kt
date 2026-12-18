package com.kyuusanq3.mixauto.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeDriveRoadSampleTest {

    @Test
    fun firstFollowFixSamplesImmediately() {
        assertTrue(sample(hasPreviousSample = false, elapsedSinceLastAttemptMs = Long.MAX_VALUE))
    }

    @Test
    fun distanceAt150MetersSamplesAfterInterval() {
        assertFalse(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = 149f,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS,
            ),
        )
        assertTrue(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = FreeDriveRoadSample.SAMPLE_DISTANCE_M,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS,
            ),
        )
    }

    @Test
    fun turnSamplesBefore150Meters() {
        assertFalse(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = 39f,
                bearingDeltaDeg = 90f,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS,
            ),
        )
        assertFalse(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = FreeDriveRoadSample.TURN_DISTANCE_M,
                bearingDeltaDeg = 44f,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS,
            ),
        )
        assertTrue(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = FreeDriveRoadSample.TURN_DISTANCE_M,
                bearingDeltaDeg = FreeDriveRoadSample.TURN_BEARING_DEG,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS,
            ),
        )
    }

    @Test
    fun fiveSecondFloorBlocksADueSample() {
        assertFalse(
            sample(
                hasPreviousSample = true,
                distanceFromLastSampleM = 500f,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS - 1,
            ),
        )
        assertFalse(
            sample(
                hasPreviousSample = false,
                elapsedSinceLastAttemptMs = FreeDriveRoadSample.MIN_INTERVAL_MS - 1,
            ),
        )
    }

    @Test
    fun skipsWhileNavigatingDetachedTopDownOrInFlight() {
        assertFalse(sample(isNavigating = true))
        assertFalse(sample(isCameraDetached = true))
        assertFalse(sample(isInTopDownView = true))
        assertFalse(sample(requestInFlight = true))
    }

    @Test
    fun bearingDeltaWrapsAcrossNorth() {
        assertEquals(20f, FreeDriveRoadSample.bearingDeltaDeg(350f, 10f), 0.01f)
        assertEquals(20f, FreeDriveRoadSample.bearingDeltaDeg(10f, 350f), 0.01f)
    }

    @Test
    fun placeholdersAreNotARoadLabel() {
        assertFalse(FreeDriveRoadSample.isDisplayableFreeDriveRoad(null))
        assertFalse(FreeDriveRoadSample.isDisplayableFreeDriveRoad("  "))
        assertFalse(FreeDriveRoadSample.isDisplayableFreeDriveRoad("Free Drive"))
        assertFalse(FreeDriveRoadSample.isDisplayableFreeDriveRoad("Scanning Road..."))
        assertTrue(FreeDriveRoadSample.isDisplayableFreeDriveRoad("Lacson Street"))
    }

    @Test
    fun publishesOnlyWhenTheRoadChanges() {
        assertFalse(FreeDriveRoadSample.shouldPublishFreeDriveRoad("Lacson Street", "Lacson Street"))
        assertFalse(FreeDriveRoadSample.shouldPublishFreeDriveRoad("Lacson Street", "Free Drive"))
        assertFalse(FreeDriveRoadSample.shouldPublishFreeDriveRoad("Lacson Street", null))
        assertTrue(FreeDriveRoadSample.shouldPublishFreeDriveRoad("Lacson Street", "Galo Street"))
        assertTrue(FreeDriveRoadSample.shouldPublishFreeDriveRoad(null, "Lacson Street"))
    }

    private fun sample(
        hasPreviousSample: Boolean = false,
        distanceFromLastSampleM: Float = 0f,
        bearingDeltaDeg: Float = 0f,
        elapsedSinceLastAttemptMs: Long = Long.MAX_VALUE,
        isNavigating: Boolean = false,
        isCameraDetached: Boolean = false,
        isInTopDownView: Boolean = false,
        requestInFlight: Boolean = false,
    ): Boolean = FreeDriveRoadSample.shouldSampleFreeDriveRoad(
        hasPreviousSample = hasPreviousSample,
        distanceFromLastSampleM = distanceFromLastSampleM,
        bearingDeltaDeg = bearingDeltaDeg,
        elapsedSinceLastAttemptMs = elapsedSinceLastAttemptMs,
        isNavigating = isNavigating,
        isCameraDetached = isCameraDetached,
        isInTopDownView = isInTopDownView,
        requestInFlight = requestInFlight,
    )
}
