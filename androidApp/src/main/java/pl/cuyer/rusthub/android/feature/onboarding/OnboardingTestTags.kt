package pl.cuyer.rusthub.android.feature.onboarding

/**
 * Compose `testTag` values consumed by the macrobenchmark CUJ runner via
 * `By.res(...)`. They double as semantics resource ids when the root tree
 * sets `testTagsAsResourceId = true` (configured in [MainActivity.setContent]).
 *
 * Treat these as a stable contract — renaming a value here without updating
 * `:baselineprofile/.../BaselineProfileGenerator.kt` will silently break
 * profile generation.
 */
internal object OnboardingTestTags {
    const val CONTINUE_WITH_EMAIL = "onboarding_continue_email"
    const val OTHER_OPTIONS = "onboarding_other_options"
    const val CONTINUE_AS_GUEST = "onboarding_continue_as_guest"
}
