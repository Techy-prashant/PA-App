package `in`.prashant.paapp.core.data.profile

import `in`.prashant.paapp.core.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PersonalisationDefaultsTest {

    @Test
    fun buildPersonalGreeting_providesAtLeast30UniqueTimeAwarePrompts() {
        assertTrue(PersonalisationDefaults.allGreetingPromptsCount in 30..50)

        val profileWithName = UserProfile(preferredName = "Prashant")
        val timeBands = listOf(
            LocalTime.of(1, 15),   // Late night
            LocalTime.of(6, 30),   // Early morning
            LocalTime.of(10, 0),   // Morning
            LocalTime.of(14, 20),  // Afternoon
            LocalTime.of(18, 45),  // Evening
            LocalTime.of(22, 15),  // Wind-down night
        )

        val collectedAll = mutableSetOf<String>()
        for (time in timeBands) {
            val bandSet = (0 until 8).map { salt ->
                PersonalisationDefaults.buildPersonalGreeting(profileWithName, time, salt)
            }.toSet()
            assertEquals(8, bandSet.size)
            assertTrue(bandSet.all { it.contains("Prashant") })
            collectedAll.addAll(bandSet)
        }
        assertEquals(48, collectedAll.size)
    }

    @Test
    fun lateNightBand_includesConversationalNightQuestions() {
        val noName = UserProfile()
        val lateNight = (0 until 8).map { salt ->
            PersonalisationDefaults.buildPersonalGreeting(noName, LocalTime.of(1, 5), salt)
        }
        assertTrue("Still up?" in lateNight)
        assertTrue("Don't wanna sleep?" in lateNight)
        assertTrue("Hustlin' tonight?" in lateNight)
    }

    @Test
    fun dailyEpochSeed_rotatesGreetingsAcrossConsecutiveDays() {
        val profile = UserProfile(preferredName = "Prashant")
        val startDate = LocalDate.of(2026, 12, 28)
        val distinctDays = (0L until 8L).map { offset ->
            val date = startDate.plusDays(offset)
            PersonalisationDefaults.buildPersonalGreeting(
                profile = profile,
                currentTime = LocalTime.of(1, 20),
                sessionSalt = date.toEpochDay().toInt(),
            )
        }.toSet()
        assertEquals(8, distinctDays.size)
    }
}
