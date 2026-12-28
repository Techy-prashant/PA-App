package `in`.prashant.paapp.core.location

import `in`.prashant.paapp.core.data.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalityCachePolicyTest {

    @Test
    fun shouldRefresh_triggersOnMissingCacheDistanceOrAge() {
        val home = GeoPoint(28.9845, 79.4141)
        val nearby = GeoPoint(28.9850, 79.4145)
        val far = GeoPoint(29.0100, 79.4500)
        val now = 1_000_000L

        assertTrue(LocalityCachePolicy.shouldRefresh(null, 0L, home, now))
        assertFalse(LocalityCachePolicy.shouldRefresh(home, now, nearby, now + 60_000L))
        assertTrue(LocalityCachePolicy.shouldRefresh(home, now, far, now + 60_000L))
        assertTrue(
            LocalityCachePolicy.shouldRefresh(
                home,
                now,
                nearby,
                now + LocalityCachePolicy.MAX_CACHE_AGE_MILLIS,
            ),
        )
    }

    @Test
    fun pickConciseName_usesOrderedFallbackHierarchy() {
        assertEquals("Rudrapur", LocalityCachePolicy.pickConciseName("Rudrapur", "Udham Singh Nagar", "Uttarakhand", "India"))
        assertEquals("Haldwani", LocalityCachePolicy.pickConciseName(" ", "Haldwani", "Uttarakhand", "India"))
        assertEquals("Uttarakhand", LocalityCachePolicy.pickConciseName(null, null, "Uttarakhand", "India"))
        assertEquals("India", LocalityCachePolicy.pickConciseName("", "", null, "India"))
        assertNull(LocalityCachePolicy.pickConciseName(null, "", "  ", null))
    }
}
