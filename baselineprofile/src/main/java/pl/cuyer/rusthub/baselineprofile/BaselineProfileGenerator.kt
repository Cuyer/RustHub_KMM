package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the production flavor's `baseline-prof.txt` (and the subset
 * tagged `includeInStartupProfile = true` ends up in `startup-prof.txt`).
 *
 * Driven by `./gradlew :androidApp:generateProductionBenchmarkBaselineProfile`.
 * Generated files land in `androidApp/src/production/generated/baselineProfiles/`
 * and are committed to git.
 *
 * Key prerequisites for this CUJ to be deterministic:
 *  - The benchmark build type sets `BuildConfig.SKIP_UMP_FOR_BENCHMARK = true`,
 *    so `AdsSessionCoordinator.gatherConsent` short-circuits and the UMP form
 *    never blocks the onboarding screen.
 *  - The benchmark build type sets `BuildConfig.APP_CHECK_DEBUG_TOKEN` from the
 *    developer's gradle property / env var, so App Check uses the same UUID
 *    on every install (no Firebase Console paste-after-reinstall churn).
 *  - The Compose root sets `testTagsAsResourceId = true` so `By.res(...)`
 *    can resolve the testTags declared in `OnboardingTestTags`.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /**
     * Cold-start journey: boot the process, splash → onboarding render → tap
     * the visible primary CTA → idle. Anything reached here is included in
     * the startup profile.
     */
    @Test
    fun coldStartToOnboarding() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
        maxIterations = 15,
        stableIterations = 3,
    ) {
        pressHome()
        startActivityAndWait()

        // Wait for the onboarding screen primary CTA to be hittable. This is
        // the first frame the user can actually interact with, so it is the
        // appropriate "first frame" target for the cold-start CUJ.
        val continueEmail = device.wait(
            Until.findObject(By.res("onboarding_continue_email")),
            CTA_TIMEOUT_MS,
        )

        // Belt-and-suspenders: if the SDK-level UMP skip ever regresses,
        // dismiss the form so the run still completes. Cheap no-op when the
        // skip works as intended.
        device.findObject(By.text("Consent"))?.click()
        device.findObject(By.textContains("Manage options"))?.click()

        // Tap the email CTA — this composes the credentials screen but we
        // immediately back out so we don't spend iterations on auth code.
        continueEmail?.click()
        device.wait(Until.gone(By.res("onboarding_continue_email")), CTA_TIMEOUT_MS)
        device.pressBack()
    }

    /**
     * Post-startup journey: continue as guest, land on the Server list, do
     * one fling. Captures the paths a user actually traverses immediately
     * after onboarding. Tagged `includeInStartupProfile = false` so it lands
     * only in `baseline-prof.txt` (not `startup-prof.txt`).
     */
    @Test
    fun guestToServerList() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = false,
        maxIterations = 12,
        stableIterations = 3,
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.findObject(By.res("onboarding_continue_email")), CTA_TIMEOUT_MS)

        device.findObject(By.res("onboarding_other_options"))?.click()
        device.wait(Until.findObject(By.res("onboarding_continue_as_guest")), CTA_TIMEOUT_MS)?.click()

        val list = device.wait(Until.findObject(By.res("server_list")), CTA_TIMEOUT_MS)
        list?.fling(androidx.test.uiautomator.Direction.DOWN)
        list?.fling(androidx.test.uiautomator.Direction.UP)
    }

    private companion object {
        // androidApp's `production` flavor has no applicationIdSuffix, so the
        // package matches the namespace declared in androidApp/build.gradle.kts.
        const val TARGET_PACKAGE = "pl.cuyer.rusthub.android"
        const val CTA_TIMEOUT_MS = 10_000L
    }
}
