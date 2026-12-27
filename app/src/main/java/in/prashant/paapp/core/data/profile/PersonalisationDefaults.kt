package `in`.prashant.paapp.core.data.profile

import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.UserProfile
import java.time.LocalTime
import kotlin.math.abs

/**
 * Applies deterministic, transparent defaults based on the user's selected goals
 * and builds varied, time-aware conversational prompts across the day.
 */
object PersonalisationDefaults {

    private val lateNightPrompts = listOf(
        "Still up",
        "Don't wanna sleep",
        "Hustlin' tonight",
        "Burning midnight oil",
        "Night owl mode",
        "Quiet hours hustle",
        "One more before bed",
        "Midnight momentum",
    )

    private val earlyMorningPrompts = listOf(
        "Up with the sun",
        "Fresh canvas today",
        "Early bird today",
        "Coffee first",
        "Ready to roll",
        "Beat the morning rush",
        "Sunrise pace",
        "Clean morning slate",
    )

    private val morningPrompts = listOf(
        "In the groove",
        "Locking in today",
        "Morning momentum",
        "What's top priority",
        "Steady morning focus",
        "Knocking tasks off",
        "Hydrated & moving",
        "Own the morning",
    )

    private val afternoonPrompts = listOf(
        "Midday check-in",
        "Stretch break yet",
        "Keeping streak alive",
        "Post-lunch focus",
        "Halfway through today",
        "Walk break soon",
        "Making solid progress",
        "Powering through",
    )

    private val eveningPrompts = listOf(
        "Wrapping up strong",
        "Evening walk time",
        "How'd today go",
        "Clocking out soon",
        "Golden hour breather",
        "Almost done today",
        "Time for a reset",
        "Finishing last few",
    )

    private val windDownPrompts = listOf(
        "Winding down",
        "Ready to unplug",
        "Prep tomorrow tonight",
        "Calm evening mode",
        "Last task check",
        "Calling it a night",
        "Screens off soon",
        "Wrapping tonight up",
    )

    val allGreetingPromptsCount: Int =
        lateNightPrompts.size +
            earlyMorningPrompts.size +
            morningPrompts.size +
            afternoonPrompts.size +
            eveningPrompts.size +
            windDownPrompts.size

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
        sessionSalt: Int = 0,
    ): String {
        val pool = when (currentTime.hour) {
            in 0..4 -> lateNightPrompts
            in 5..7 -> earlyMorningPrompts
            in 8..11 -> morningPrompts
            in 12..16 -> afternoonPrompts
            in 17..20 -> eveningPrompts
            else -> windDownPrompts
        }
        val base = pool[abs(sessionSalt) % pool.size]
        val isQuestion = base in questionPrompts
        val name = profile.preferredName.trim()
        return if (name.isNotEmpty()) {
            if (isQuestion) "$base, $name?" else "$base, $name"
        } else {
            if (isQuestion) "$base?" else base
        }
    }

    private val questionPrompts: Set<String> = setOf(
        "Still up",
        "Don't wanna sleep",
        "Hustlin' tonight",
        "Burning midnight oil",
        "Night owl mode",
        "Quiet hours hustle",
        "One more before bed",
        "Up with the sun",
        "Coffee first",
        "Ready to roll",
        "Beat the morning rush",
        "In the groove",
        "Locking in today",
        "What's top priority",
        "Knocking tasks off",
        "Hydrated & moving",
        "Stretch break yet",
        "Keeping streak alive",
        "Post-lunch focus",
        "Walk break soon",
        "Powering through",
        "Wrapping up strong",
        "Evening walk time",
        "How'd today go",
        "Clocking out soon",
        "Golden hour breather",
        "Time for a reset",
        "Finishing last few",
        "Winding down",
        "Ready to unplug",
        "Prep tomorrow tonight",
        "Calling it a night",
        "Screens off soon",
        "Wrapping tonight up",
    )

    private fun formatShortTime(time: LocalTime): String =
        "%02d:%02d".format(time.hour, time.minute)
}
