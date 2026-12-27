package `in`.prashant.paapp.core.data.profile

import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.UserProfile
import java.time.LocalTime

/**
 * Applies deterministic, transparent defaults based on the user's selected goals
 * without pretending to perform AI inference.
 */
object PersonalisationDefaults {

    fun applyGoalDefaults(
        profile: UserProfile,
        stepGoalManuallySet: Boolean,
        breakFrequencyManuallySet: Boolean,
    ): UserProfile {
        var updated = profile

        if (!stepGoalManuallySet) {
            updated = updated.copy(
                dailyStepGoal = if (PersonalGoal.MORE_MOVEMENT in profile.personalGoals) {
                    8_000
                } else {
                    UserProfile.DEFAULT_STEP_GOAL
                },
            )
        }

        if (!breakFrequencyManuallySet) {
            updated = updated.copy(
                breakFrequencyMinutes = if (PersonalGoal.BALANCED_SCHEDULE in profile.personalGoals) {
                    45
                } else {
                    UserProfile.DEFAULT_BREAK_MINUTES
                },
            )
        }

        if (PersonalGoal.MORE_MOVEMENT in profile.personalGoals && updated.activityPreferences.isEmpty()) {
            updated = updated.copy(activityPreferences = setOf(ActivityPreference.WALKING))
        }

        return updated
    }

    fun buildRoutineHint(
        profile: UserProfile,
        currentTime: LocalTime,
    ): String {
        if (!profile.onboardingCompleted && !profile.hasPersonalDetails) {
            return "Set up your daily rhythm anytime in Profile."
        }
        return when {
            currentTime.isBefore(profile.workStartTime) ->
                "Morning pace · Focus window starts at ${formatShortTime(profile.workStartTime)}"
            currentTime.isBefore(profile.workEndTime) ->
                "Focus hours · ${profile.breakFrequencyMinutes}m break rhythm"
            currentTime.isBefore(profile.sleepTime) ->
                "Evening wind-down · Rest target ${formatShortTime(profile.sleepTime)}"
            else ->
                "Quiet hours · Wake target ${formatShortTime(profile.wakeUpTime)}"
        }
    }

    fun buildPersonalGreeting(
        profile: UserProfile,
        currentTime: LocalTime,
    ): String {
        val periodGreeting = when (currentTime.hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Still up"
        }
        val name = profile.preferredName.trim()
        return if (name.isNotEmpty()) "$periodGreeting, $name" else periodGreeting
    }

    private fun formatShortTime(time: LocalTime): String =
        "%02d:%02d".format(time.hour, time.minute)
}
