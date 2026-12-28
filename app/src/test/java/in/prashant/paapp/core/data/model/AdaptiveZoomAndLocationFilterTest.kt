package `in`.prashant.paapp.core.data.model

import `in`.prashant.paapp.core.design.MapTileSourceConfig
import `in`.prashant.paapp.core.design.PAAppMapStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveZoomAndLocationFilterTest {

    @Test
    fun haversineDistance_matchesKnownKm() {
        val a = GeoPoint(28.6139, 77.2090)
        val b = GeoPoint(28.6229, 77.2090) // ~1.00 km due north
        val dist = AdaptiveMapZoomCalculator.distanceKm(a, b)
        assertEquals(0.0, AdaptiveMapZoomCalculator.distanceKm(a, a), 1e-6)
        assertTrue("Expected ~1.0 km, got $dist", dist in 0.95..1.05)
    }

    @Test
    fun adaptiveZoom_matchesTuningCheckpoints() {
        assertEquals(17.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(0.0), 0.01)
        assertEquals(16.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(0.5), 0.01)
        assertEquals(15.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(1.0), 0.01)
        assertEquals(14.0, AdaptiveMapZoomCalculator.zoomForDistanceKm(3.0), 0.01)
        assertEquals(13.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(5.0), 0.01)
        assertEquals(12.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(10.0), 0.01)
        assertEquals(11.5, AdaptiveMapZoomCalculator.zoomForDistanceKm(20.0), 0.01)
    }

    @Test
    fun adaptiveZoom_respectsMinMaxBoundsAndMonotonicDecrease() {
        val distances = listOf(0.0, 0.1, 0.25, 0.5, 0.75, 1.0, 2.0, 3.0, 5.0, 10.0, 20.0, 50.0, 200.0, 1500.0)
        var prevZoom = Double.POSITIVE_INFINITY
        for (d in distances) {
            val z = AdaptiveMapZoomCalculator.zoomForDistanceKm(d)
            assertTrue("Zoom $z out of bounds at ${d}km", z in AdaptiveMapZoomCalculator.MIN_ZOOM..AdaptiveMapZoomCalculator.MAX_ZOOM)
            assertTrue("Zoom increased unexpectedly from $prevZoom to $z at ${d}km", z <= prevZoom)
            prevZoom = z
        }
        assertEquals(AdaptiveMapZoomCalculator.MIN_ZOOM, AdaptiveMapZoomCalculator.zoomForDistanceKm(10_000.0), 0.001)
        assertEquals(AdaptiveMapZoomCalculator.MAX_ZOOM, AdaptiveMapZoomCalculator.zoomForDistanceKm(-2.0), 0.001)
    }

    @Test
    fun adaptiveZoom_capsApproximatePrecision() {
        val exactZoom = AdaptiveMapZoomCalculator.zoomForDistanceKm(0.0, LocationPrecision.PRECISE)
        val approxZoom = AdaptiveMapZoomCalculator.zoomForDistanceKm(0.0, LocationPrecision.APPROXIMATE)
        assertEquals(17.5, exactZoom, 0.01)
        assertEquals(AdaptiveMapZoomCalculator.APPROXIMATE_MAX_ZOOM, approxZoom, 0.01)
    }

    @Test
    fun cameraTarget_alwaysCentersOnCurrentLocationNeverReferenceOrMidpoint() {
        val reference = GeoPoint(28.6139, 77.2090)
        val currentPoint = GeoPoint(28.7041, 77.1025)
        val fix = LocationFix(
            point = currentPoint,
            accuracyMeters = 12f,
            timestampMillis = 1_000_000L,
            precision = LocationPrecision.PRECISE,
        )

        val target = AdaptiveMapZoomCalculator.cameraTargetFor(reference = reference, current = fix)
        assertEquals(currentPoint, target.center)
        assertTrue(target.zoom < 14.0 && target.zoom >= AdaptiveMapZoomCalculator.MIN_ZOOM)
    }

    @Test
    fun locationFilter_rejectsPoorAccuracyOutliersAndStaleFixes() {
        val now = 1_000_000L
        val baseline = LocationFix(
            point = GeoPoint(28.6139, 77.2090),
            accuracyMeters = 10f,
            timestampMillis = now - 5_000L,
            precision = LocationPrecision.PRECISE,
        )

        // Poor precise accuracy (> 150m)
        val poor = baseline.copy(
            point = GeoPoint(28.6150, 77.2100),
            accuracyMeters = 280f,
            timestampMillis = now,
        )
        assertEquals(
            FilterDisposition.REJECT_POOR_ACCURACY,
            LocationFixFilter.evaluate(baseline, poor, null, now).disposition,
        )

        // Stale fix (> 120s old)
        val stale = baseline.copy(timestampMillis = now - 200_000L)
        assertEquals(
            FilterDisposition.REJECT_STALE,
            LocationFixFilter.evaluate(baseline, stale, null, now).disposition,
        )

        // Implausible 25km jump in 2 seconds -> single outlier rejected, recorded as pending
        val spike = LocationFix(
            point = GeoPoint(28.8400, 77.2090),
            accuracyMeters = 14f,
            timestampMillis = now - 3_000L,
            precision = LocationPrecision.PRECISE,
        )
        val firstSpikeEval = LocationFixFilter.evaluate(baseline, spike, null, now)
        assertEquals(FilterDisposition.REJECT_OUTLIER, firstSpikeEval.disposition)
        assertEquals(spike, firstSpikeEval.nextPendingOutlier)

        // Confirmed second fix at new area -> accepted cleanly
        val confirmSpike = spike.copy(timestampMillis = now)
        val secondEval = LocationFixFilter.evaluate(baseline, confirmSpike, firstSpikeEval.nextPendingOutlier, now)
        assertEquals(FilterDisposition.ACCEPT, secondEval.disposition)
        assertNull(secondEval.nextPendingOutlier)

        // Tiny stationary jitter (< 6m) without significant accuracy improvement -> ignored
        val microJitter = baseline.copy(
            point = GeoPoint(28.61391, 77.20901),
            accuracyMeters = 10f,
            timestampMillis = now,
        )
        assertEquals(
            FilterDisposition.IGNORE_JITTER,
            LocationFixFilter.evaluate(baseline, microJitter, null, now).disposition,
        )
    }

    @Test
    fun customMapStyle_usesWarmCreamAndDarkPalettesWithoutPoiClutter() {
        val defaultConfig = MapTileSourceConfig()
        assertFalse(defaultConfig.attributionText.contains("OpenFreeMap"))
        assertTrue(defaultConfig.attributionText.contains("OpenStreetMap contributors"))

        val cfg = MapTileSourceConfig(tileJsonUrl = "https://example.org/planet")
        val light = PAAppMapStyle.buildStyleJson(dark = false, sourceConfig = cfg)
        val dark = PAAppMapStyle.buildStyleJson(dark = true, sourceConfig = cfg)

        assertTrue(light.contains("#F8F5EC"))
        assertTrue(dark.contains("#122826"))
        assertTrue(light.contains("https://example.org/planet"))
        assertFalse(light.contains("\"poi\""))
        assertFalse(light.contains("\"transportation_name\""))
        assertFalse(dark.contains("\"poi\""))
    }
}
