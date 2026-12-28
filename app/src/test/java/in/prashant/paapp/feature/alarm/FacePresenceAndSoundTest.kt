package `in`.prashant.paapp.feature.alarm

import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FacePresenceAndSoundTest {

    @Test
    fun facePresenceHold_fillsAndDecaysSmoothly() {
        var progress = 0f
        repeat(20) {
            progress = FacePresenceDismissLogic.nextProgress(progress, facePresent = true, deltaMillis = 60L)
        }
        assertEquals(1f, progress, 0.001f)

        val decayed = FacePresenceDismissLogic.nextProgress(0.5f, facePresent = false, deltaMillis = 300L)
        assertTrue(decayed < 0.5f && decayed > 0f)

        assertEquals(0f, FacePresenceDismissLogic.nextProgress(0.05f, facePresent = false, deltaMillis = 500L), 0.001f)
    }

    @Test
    fun builtInSoundLibrary_containsLoudIndianInspiredAndCalmTones() {
        val tones = RingtonePickerHelper.builtInTones
        assertEquals(8, tones.size)
        assertEquals(8, tones.map { it.id }.toSet().size)
        assertTrue(tones.count { it.isLoudAlarm } == 5)
        assertTrue(tones.all { it.uriString.startsWith(RingtonePickerHelper.BUILT_IN_SCHEME) })
    }
}
