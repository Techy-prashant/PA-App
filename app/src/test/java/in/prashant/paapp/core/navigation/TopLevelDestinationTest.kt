package `in`.prashant.paapp.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TopLevelDestinationTest {

    @Test
    fun bottomNavigation_containsExactlyThreeApprovedDestinations() {
        val destinations = TopLevelDestination.entries
        assertEquals(3, destinations.size)
        assertEquals(listOf("Home", "Planner", "Activity"), destinations.map { it.label })
        assertEquals(3, destinations.map { it.route }.distinct().size)
        assertFalse(destinations.any { it.label.equals("Settings", ignoreCase = true) })
        assertFalse(destinations.any { it.label.equals("Folders", ignoreCase = true) })
    }
}
