package `in`.prashant.paapp.feature.onboarding

enum class OnboardingStep(
    val stepIndex: Int,
    val title: String,
    val canSkip: Boolean,
) {
    WELCOME(stepIndex = 0, title = "Welcome", canSkip = false),
    PROFILE(stepIndex = 1, title = "Personal profile", canSkip = true),
    ROUTINE(stepIndex = 2, title = "Your rhythm", canSkip = true),
    GOALS(stepIndex = 3, title = "Your goals", canSkip = true),
    PERMISSIONS(stepIndex = 4, title = "Permissions", canSkip = true),
    COMPLETE(stepIndex = 5, title = "Ready", canSkip = false),
}
