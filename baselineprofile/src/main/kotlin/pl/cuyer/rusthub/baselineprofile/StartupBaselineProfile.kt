package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Cold-start generator, and the only one that feeds the **startup profile**.
 *
 * `includeInStartupProfile = true` routes this run's rules into
 * `androidApp/src/productionRelease/generated/baselineProfiles/startup-prof.txt`,
 * which R8/D8 consume to lay out the primary `classes.dex`. Per
 * https://developer.android.com/topic/performance/startupprofiles/dex-layout-optimizations
 * the payoff comes from startup code *fitting* in that first dex, so this file
 * stays deliberately narrow: launch, reach the first real screen, stop. Every
 * other journey belongs in [MainJourneysBaselineProfile], which records into
 * the baseline profile only.
 *
 * Iteration 1 lands on onboarding (fresh install). The rule kills the process
 * between iterations but does not clear app data, so iterations 2+ start
 * already signed in as a guest and land straight on the server list. Both are
 * real cold-start entry states and both are worth recording.
 *
 * Run via:
 *
 *     ./gradlew :androidApp:generateProductionReleaseBaselineProfile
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
                applyBenchmarkBypass()
                pressHome()
                startActivityAndWait()
                waitForAppReady()
                bypassOnboardingAsGuest()
                // Deliberately fatal. A startup profile recorded from a run
                // that never reached the server list is the failure mode this
                // whole setup exists to avoid — it looks like a success and
                // ships a profile covering little more than the splash screen.
                step("startup.server_list_visible") {
                    waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
                }
            }
        }
    }
}

internal fun packageNameOrThrow(): String =
    androidx.test.platform.app.InstrumentationRegistry.getArguments()
        .getString("targetAppId")
        ?: error("targetAppId not passed as instrumentation runner arg")
