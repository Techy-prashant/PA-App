package `in`.prashant.paapp.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.PersonalisationDefaults
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.math.roundToInt

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val preferredName: String = "",
    val avatar: ProfileAvatar = ProfileAvatar.SUNNY_PIP,
    val ageInput: String = "",
    val heightInput: String = "",
    val weightInput: String = "",
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val dailyStepGoal: Int = UserProfile.DEFAULT_STEP_GOAL,
    val wakeUpTime: LocalTime = UserProfile.DEFAULT_WAKE_TIME,
    val sleepTime: LocalTime = UserProfile.DEFAULT_SLEEP_TIME,
    val workStartTime: LocalTime = UserProfile.DEFAULT_WORK_START,
    val workEndTime: LocalTime = UserProfile.DEFAULT_WORK_END,
    val activeWeekDays: Set<DayOfWeek> = UserProfile.DEFAULT_ACTIVE_DAYS,
    val breakFrequencyMinutes: Int = UserProfile.DEFAULT_BREAK_MINUTES,
    val personalGoals: Set<PersonalGoal> = emptySet(),
    val activityPreferences: Set<ActivityPreference> = emptySet(),
    val routeTrackingEnabled: Boolean = false,
    val activityTrackingEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val exactAlarmsEnabled: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false,
)

class OnboardingViewModel(
    private val userProfileRepository: UserProfileRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private var stepGoalManuallySet = savedStateHandle.get<Boolean>(KEY_STEP_MANUAL) ?: false
    private var breakManuallySet = savedStateHandle.get<Boolean>(KEY_BREAK_MANUAL) ?: false

    private val _uiState = MutableStateFlow(restoreInitialState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun resetForReplay(existing: UserProfile? = null) {
        val seed = existing ?: UserProfile()
        stepGoalManuallySet = false
        breakManuallySet = false
        savedStateHandle[KEY_STEP] = OnboardingStep.WELCOME.name
        savedStateHandle[KEY_NAME] = seed.preferredName
        savedStateHandle[KEY_AVATAR] = seed.avatar.name
        savedStateHandle[KEY_STEP_MANUAL] = false
        savedStateHandle[KEY_BREAK_MANUAL] = false
        _uiState.value = OnboardingUiState(
            step = OnboardingStep.WELCOME,
            preferredName = seed.preferredName,
            avatar = seed.avatar,
            measurementSystem = seed.measurementSystem,
            dailyStepGoal = seed.dailyStepGoal,
            wakeUpTime = seed.wakeUpTime,
            sleepTime = seed.sleepTime,
            workStartTime = seed.workStartTime,
            workEndTime = seed.workEndTime,
            activeWeekDays = seed.activeWeekDays,
            breakFrequencyMinutes = seed.breakFrequencyMinutes,
            personalGoals = seed.personalGoals,
            activityPreferences = seed.activityPreferences,
        )
    }

    fun onNameChanged(name: String) {
        savedStateHandle[KEY_NAME] = name
        _uiState.update { it.copy(preferredName = name, validationError = null) }
    }

    fun onAvatarSelected(avatar: ProfileAvatar) {
        savedStateHandle[KEY_AVATAR] = avatar.name
        _uiState.update { it.copy(avatar = avatar) }
    }

    fun onAgeChanged(value: String) {
        val filtered = value.filter { it.isDigit() }.take(3)
        savedStateHandle[KEY_AGE] = filtered
        _uiState.update { it.copy(ageInput = filtered, validationError = null) }
    }

    fun onHeightChanged(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }.take(6)
        savedStateHandle[KEY_HEIGHT] = filtered
        _uiState.update { it.copy(heightInput = filtered, validationError = null) }
    }

    fun onWeightChanged(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }.take(6)
        savedStateHandle[KEY_WEIGHT] = filtered
        _uiState.update { it.copy(weightInput = filtered, validationError = null) }
    }

    fun onMeasurementSystemSelected(system: MeasurementSystem) {
        savedStateHandle[KEY_UNITS] = system.name
        _uiState.update { it.copy(measurementSystem = system, validationError = null) }
    }

    fun onDailyStepGoalSelected(steps: Int) {
        stepGoalManuallySet = true
        savedStateHandle[KEY_STEP_MANUAL] = true
        savedStateHandle[KEY_STEP_GOAL] = steps
        _uiState.update { it.copy(dailyStepGoal = steps) }
    }

    fun onWakeUpTimeSelected(time: LocalTime) {
        savedStateHandle[KEY_WAKE_SEC] = time.toSecondOfDay()
        _uiState.update { it.copy(wakeUpTime = time) }
    }

    fun onSleepTimeSelected(time: LocalTime) {
        savedStateHandle[KEY_SLEEP_SEC] = time.toSecondOfDay()
        _uiState.update { it.copy(sleepTime = time) }
    }

    fun onWorkStartTimeSelected(time: LocalTime) {
        savedStateHandle[KEY_WORK_START_SEC] = time.toSecondOfDay()
        _uiState.update { it.copy(workStartTime = time) }
    }

    fun onWorkEndTimeSelected(time: LocalTime) {
        savedStateHandle[KEY_WORK_END_SEC] = time.toSecondOfDay()
        _uiState.update { it.copy(workEndTime = time) }
    }

    fun toggleActiveDay(day: DayOfWeek) {
        val current = _uiState.value.activeWeekDays
        val updated = if (day in current && current.size > 1) {
            current - day
        } else {
            current + day
        }
        savedStateHandle[KEY_ACTIVE_DAYS] = updated.map { it.name }.toTypedArray()
        _uiState.update { it.copy(activeWeekDays = updated) }
    }

    fun onBreakFrequencySelected(minutes: Int) {
        breakManuallySet = true
        savedStateHandle[KEY_BREAK_MANUAL] = true
        savedStateHandle[KEY_BREAK_MIN] = minutes
        _uiState.update { it.copy(breakFrequencyMinutes = minutes) }
    }

    fun toggleGoal(goal: PersonalGoal) {
        val current = _uiState.value
        val updatedGoals = if (goal in current.personalGoals) {
            current.personalGoals - goal
        } else {
            current.personalGoals + goal
        }
        savedStateHandle[KEY_GOALS] = updatedGoals.map { it.name }.toTypedArray()

        val applied = PersonalisationDefaults.applyGoalDefaults(
            profile = current.toUserProfile(onboardingCompleted = false).copy(personalGoals = updatedGoals),
            stepGoalManuallySet = stepGoalManuallySet,
            breakFrequencyManuallySet = breakManuallySet,
        )
        savedStateHandle[KEY_STEP_GOAL] = applied.dailyStepGoal
        savedStateHandle[KEY_BREAK_MIN] = applied.breakFrequencyMinutes
        savedStateHandle[KEY_ACTIVITIES] = applied.activityPreferences.map { it.name }.toTypedArray()

        _uiState.update {
            it.copy(
                personalGoals = updatedGoals,
                dailyStepGoal = applied.dailyStepGoal,
                breakFrequencyMinutes = applied.breakFrequencyMinutes,
                activityPreferences = applied.activityPreferences,
            )
        }
    }

    fun toggleActivityPreference(pref: ActivityPreference) {
        val current = _uiState.value.activityPreferences
        val updated = if (pref in current) current - pref else current + pref
        savedStateHandle[KEY_ACTIVITIES] = updated.map { it.name }.toTypedArray()
        _uiState.update { it.copy(activityPreferences = updated) }
    }

    fun setNotificationsGranted(granted: Boolean) {
        _uiState.update { it.copy(notificationsEnabled = granted) }
    }

    fun setActivityTrackingGranted(granted: Boolean) {
        _uiState.update { it.copy(activityTrackingEnabled = granted) }
    }

    fun setRouteTrackingEnabled(enabled: Boolean) {
        _uiState.update { it.copy(routeTrackingEnabled = enabled) }
    }

    fun setExactAlarmsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(exactAlarmsEnabled = enabled) }
    }

    fun previousStep() {
        val current = _uiState.value.step
        val prev = when (current) {
            OnboardingStep.WELCOME -> OnboardingStep.WELCOME
            OnboardingStep.PROFILE -> OnboardingStep.WELCOME
            OnboardingStep.ROUTINE -> OnboardingStep.PROFILE
            OnboardingStep.GOALS -> OnboardingStep.ROUTINE
            OnboardingStep.PERMISSIONS -> OnboardingStep.GOALS
            OnboardingStep.COMPLETE -> OnboardingStep.PERMISSIONS
        }
        saveStep(prev)
        _uiState.update { it.copy(step = prev, validationError = null) }
    }

    fun nextStep(onCompletedSaved: () -> Unit) {
        val current = _uiState.value
        if (current.step == OnboardingStep.PROFILE && !validateOptionalProfileFields(current)) {
            return
        }
        when (current.step) {
            OnboardingStep.WELCOME -> moveToStep(OnboardingStep.PROFILE)
            OnboardingStep.PROFILE -> moveToStep(OnboardingStep.ROUTINE)
            OnboardingStep.ROUTINE -> moveToStep(OnboardingStep.GOALS)
            OnboardingStep.GOALS -> moveToStep(OnboardingStep.PERMISSIONS)
            OnboardingStep.PERMISSIONS -> completeOnboarding(onCompletedSaved)
            OnboardingStep.COMPLETE -> Unit
        }
    }

    fun skipCurrentStep(onCompletedSaved: () -> Unit) {
        val current = _uiState.value
        when (current.step) {
            OnboardingStep.PROFILE -> {
                savedStateHandle[KEY_AGE] = ""
                savedStateHandle[KEY_HEIGHT] = ""
                savedStateHandle[KEY_WEIGHT] = ""
                _uiState.update {
                    it.copy(
                        ageInput = "",
                        heightInput = "",
                        weightInput = "",
                        validationError = null,
                    )
                }
                moveToStep(OnboardingStep.ROUTINE)
            }
            OnboardingStep.ROUTINE -> moveToStep(OnboardingStep.GOALS)
            OnboardingStep.GOALS -> moveToStep(OnboardingStep.PERMISSIONS)
            OnboardingStep.PERMISSIONS -> completeOnboarding(onCompletedSaved)
            OnboardingStep.WELCOME, OnboardingStep.COMPLETE -> Unit
        }
    }

    private fun validateOptionalProfileFields(state: OnboardingUiState): Boolean {
        if (state.ageInput.isNotBlank()) {
            val age = state.ageInput.toIntOrNull()
            if (age == null || age !in 5..120) {
                _uiState.update { it.copy(validationError = "Enter an age between 5 and 120, or leave blank.") }
                return false
            }
        }
        if (state.heightInput.isNotBlank()) {
            val height = state.heightInput.toFloatOrNull()
            val valid = height != null && if (state.measurementSystem == MeasurementSystem.METRIC) {
                height in 50f..260f
            } else {
                height in 20f..102f
            }
            if (!valid) {
                val hint = if (state.measurementSystem == MeasurementSystem.METRIC) "50–260 cm" else "20–102 in"
                _uiState.update { it.copy(validationError = "Enter a valid height ($hint), or leave blank.") }
                return false
            }
        }
        if (state.weightInput.isNotBlank()) {
            val weight = state.weightInput.toFloatOrNull()
            val valid = weight != null && if (state.measurementSystem == MeasurementSystem.METRIC) {
                weight in 15f..350f
            } else {
                weight in 33f..770f
            }
            if (!valid) {
                val hint = if (state.measurementSystem == MeasurementSystem.METRIC) "15–350 kg" else "33–770 lb"
                _uiState.update { it.copy(validationError = "Enter a valid weight ($hint), or leave blank.") }
                return false
            }
        }
        return true
    }

    private fun completeOnboarding(onCompletedSaved: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return
        _uiState.update { it.copy(isSaving = true, validationError = null) }

        viewModelScope.launch {
            runCatching {
                userProfileRepository.saveProfile(current.toUserProfile(onboardingCompleted = true))
            }.onSuccess {
                onCompletedSaved()
                saveStep(OnboardingStep.COMPLETE)
                _uiState.update { it.copy(isSaving = false, step = OnboardingStep.COMPLETE) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        validationError = throwable.message ?: "Unable to save profile.",
                    )
                }
            }
        }
    }

    private fun moveToStep(next: OnboardingStep) {
        saveStep(next)
        _uiState.update { it.copy(step = next, validationError = null) }
    }

    private fun saveStep(step: OnboardingStep) {
        savedStateHandle[KEY_STEP] = step.name
    }

    private fun OnboardingUiState.toUserProfile(onboardingCompleted: Boolean): UserProfile {
        val parsedAge = ageInput.toIntOrNull()
        val parsedHeightCm = heightInput.toFloatOrNull()?.let { value ->
            if (measurementSystem == MeasurementSystem.METRIC) value else (value * 2.54f * 10f).roundToInt() / 10f
        }
        val parsedWeightKg = weightInput.toFloatOrNull()?.let { value ->
            if (measurementSystem == MeasurementSystem.METRIC) value else (value * 0.453592f * 10f).roundToInt() / 10f
        }
        return UserProfile(
            preferredName = preferredName.trim(),
            avatar = avatar,
            age = parsedAge,
            heightCm = parsedHeightCm,
            weightKg = parsedWeightKg,
            measurementSystem = measurementSystem,
            dailyStepGoal = dailyStepGoal,
            wakeUpTime = wakeUpTime,
            sleepTime = sleepTime,
            workStartTime = workStartTime,
            workEndTime = workEndTime,
            activeWeekDays = activeWeekDays,
            breakFrequencyMinutes = breakFrequencyMinutes,
            personalGoals = personalGoals,
            activityPreferences = activityPreferences,
            routeTrackingEnabled = routeTrackingEnabled,
            activityTrackingEnabled = activityTrackingEnabled,
            notificationsEnabled = notificationsEnabled,
            exactAlarmsEnabled = exactAlarmsEnabled,
            onboardingCompleted = onboardingCompleted,
        )
    }

    private fun restoreInitialState(): OnboardingUiState {
        val step = savedStateHandle.get<String>(KEY_STEP)?.let { raw ->
            OnboardingStep.entries.find { it.name == raw }
        } ?: OnboardingStep.WELCOME
        val avatar = savedStateHandle.get<String>(KEY_AVATAR)?.let { raw ->
            ProfileAvatar.entries.find { it.name == raw }
        } ?: ProfileAvatar.SUNNY_PIP
        val units = savedStateHandle.get<String>(KEY_UNITS)?.let { raw ->
            MeasurementSystem.entries.find { it.name == raw }
        } ?: MeasurementSystem.METRIC
        val activeDays = savedStateHandle.get<Array<String>>(KEY_ACTIVE_DAYS)?.mapNotNull { raw ->
            DayOfWeek.entries.find { it.name == raw }
        }?.toSet()?.takeIf { it.isNotEmpty() } ?: UserProfile.DEFAULT_ACTIVE_DAYS
        val goals = savedStateHandle.get<Array<String>>(KEY_GOALS)?.mapNotNull { raw ->
            PersonalGoal.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()
        val activities = savedStateHandle.get<Array<String>>(KEY_ACTIVITIES)?.mapNotNull { raw ->
            ActivityPreference.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()

        return OnboardingUiState(
            step = step,
            preferredName = savedStateHandle.get<String>(KEY_NAME).orEmpty(),
            avatar = avatar,
            ageInput = savedStateHandle.get<String>(KEY_AGE).orEmpty(),
            heightInput = savedStateHandle.get<String>(KEY_HEIGHT).orEmpty(),
            weightInput = savedStateHandle.get<String>(KEY_WEIGHT).orEmpty(),
            measurementSystem = units,
            dailyStepGoal = savedStateHandle.get<Int>(KEY_STEP_GOAL) ?: UserProfile.DEFAULT_STEP_GOAL,
            wakeUpTime = savedStateHandle.get<Int>(KEY_WAKE_SEC)?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WAKE_TIME,
            sleepTime = savedStateHandle.get<Int>(KEY_SLEEP_SEC)?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_SLEEP_TIME,
            workStartTime = savedStateHandle.get<Int>(KEY_WORK_START_SEC)?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WORK_START,
            workEndTime = savedStateHandle.get<Int>(KEY_WORK_END_SEC)?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WORK_END,
            activeWeekDays = activeDays,
            breakFrequencyMinutes = savedStateHandle.get<Int>(KEY_BREAK_MIN) ?: UserProfile.DEFAULT_BREAK_MINUTES,
            personalGoals = goals,
            activityPreferences = activities,
        )
    }

    companion object {
        private const val KEY_STEP = "onboarding_step"
        private const val KEY_NAME = "onboarding_name"
        private const val KEY_AVATAR = "onboarding_avatar"
        private const val KEY_AGE = "onboarding_age"
        private const val KEY_HEIGHT = "onboarding_height"
        private const val KEY_WEIGHT = "onboarding_weight"
        private const val KEY_UNITS = "onboarding_units"
        private const val KEY_STEP_GOAL = "onboarding_step_goal"
        private const val KEY_STEP_MANUAL = "onboarding_step_manual"
        private const val KEY_WAKE_SEC = "onboarding_wake_sec"
        private const val KEY_SLEEP_SEC = "onboarding_sleep_sec"
        private const val KEY_WORK_START_SEC = "onboarding_work_start_sec"
        private const val KEY_WORK_END_SEC = "onboarding_work_end_sec"
        private const val KEY_ACTIVE_DAYS = "onboarding_active_days"
        private const val KEY_BREAK_MIN = "onboarding_break_min"
        private const val KEY_BREAK_MANUAL = "onboarding_break_manual"
        private const val KEY_GOALS = "onboarding_goals"
        private const val KEY_ACTIVITIES = "onboarding_activities"

        fun provideFactory(
            userProfileRepository: UserProfileRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                OnboardingViewModel(
                    userProfileRepository = userProfileRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
