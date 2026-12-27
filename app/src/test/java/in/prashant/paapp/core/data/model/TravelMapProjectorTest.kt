package `in`.prashant.paapp.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TravelMapProjectorTest {

    @Test
    fun projectEmptySegments_returnsLocalAreaWithNoPaths() {
        val result = TravelMapProjector.project(emptyList())
        assertTrue(result.segments.isEmpty())
        assertEquals("Local area", result.scaleLabel)
        assertEquals(0.0, result.spanKm, 0.001)
    }

    @Test
    fun projectMultiModeSegments_zoomsTightlyToTravelledBoundingBox() {
        val segments = listOf(
            TravelSegment(
                id = "walk_1",
                mode = TravelActivityMode.WALK,
                points = listOf(
                    GeoPoint(28.6139, 77.2090),
                    GeoPoint(28.6155, 77.2110),
                ),
                distanceKm = 0.27,
            ),
            TravelSegment(
                id = "run_1",
                mode = TravelActivityMode.RUN,
                points = listOf(
                    GeoPoint(28.6155, 77.2110),
                    GeoPoint(28.6190, 77.2150),
                ),
                distanceKm = 0.55,
            ),
            TravelSegment(
                id = "ride_1",
                mode = TravelActivityMode.RIDE,
                points = listOf(
                    GeoPoint(28.6190, 77.2150),
                    GeoPoint(28.6225, 77.2185),
                ),
                distanceKm = 0.52,
            ),
        )

        val projected = TravelMapProjector.project(segments)

        assertEquals(3, projected.segments.size)
        assertEquals(TravelActivityMode.WALK, projected.segments[0].mode)
        assertEquals(TravelActivityMode.RUN, projected.segments[1].mode)
        assertEquals(TravelActivityMode.RIDE, projected.segments[2].mode)

        // All projected points fit tightly inside padded viewport bounds
        val allPoints = projected.segments.flatMap { it.points }
        assertTrue(allPoints.all { it.xFraction in 0.06f..0.94f && it.yFraction in 0.06f..0.94f })
        assertTrue(projected.spanKm > 0.5 && projected.spanKm < 3.0)
        assertTrue(projected.scaleLabel.endsWith("m") || projected.scaleLabel.endsWith("km"))
    }
}
