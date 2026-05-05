package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.os.SystemClock
import android.util.Log
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.appCheckDebugTokenFromArgs
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.hasTag
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.targetAppId
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Cold-start generator. The single CUJ here is the path users hit on first
 * launch:
 *
 *     splash → onboarding → "Continue as guest" → server list visible
 *
 * Crucially this is the ONLY generator that sets
 * `includeInStartupProfile = true`, so the contents of this run also flow
 * into the *startup profile* file
 * (`androidApp/src/<variant>/generated/baselineProfiles/startup-prof.txt`).
 * The startup profile is what the build plugin uses to optimise dex layout
 * for cold start — keep it tight, stay on the critical path, no extra
 * navigation here. Other CUJs live in [MainJourneysBaselineProfile].
 *
 * Run via:
 *
 *     ./gradlew :androidApp:generateProductionReleaseBaselineProfile
 *
 * which invokes both this class and the others below.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupBaselineProfile {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = packageNameOrThrow(),
            includeInStartupProfile = true,
            maxIterations = 3,
        ) {
            journey("cuj_startup_guest") {
                applyBenchmarkBypass(appCheckDebugTokenFromArgs())
                pressHome()
                startActivityAndWait()
                waitForAppReady()
                bypassOnboardingAsGuest()
                // Best-effort wait for server list. If the API is unreachable
                // (no App Check token, network issue on GMD) the profile still
                // captures splash → onboarding → Koin init → nav frame, which
                // is the bulk of cold-start value.
                try {
                    waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
                } catch (t: Throwable) {
                    Log.w(
                        "bp_startup",
                        "Server list did not appear (non-fatal): ${t.message}",
                    )
                    // Give the app a moment to settle whatever it did load.
                    SystemClock.sleep(2_000)
                }
            }
        }
    }
}

internal fun packageNameOrThrow(): String =
    androidx.test.platform.app.InstrumentationRegistry.getArguments()
        .getString("targetAppId")
        ?: error("targetAppId not passed as instrumentation runner arg")
