package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.appCheckDebugTokenFromArgs
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.navigateToTab
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Raids profile is split out of [MainJourneysBaselineProfile] because it
 * pulls in the Steam-presence + WorkManager + AlarmScheduler subsystems,
 * which take noticeably longer to settle than any other tab. Running it as
 * its own generator keeps the main run under a comfortable wall-clock
 * budget and isolates Raid-related class loading into a dedicated profile
 * fragment that is easy to spot if it regresses.
 *
 * We deliberately do NOT exercise the Raid form / save flow — that would
 * require a deterministic Steam user lookup, and we run baseline-profile
 * generation against the live `api.rusthub.me` backend.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class RaidsBaselineProfile {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            strictStability = true,
            stableIterations = 1,
            packageName = packageNameOrThrow(),
            includeInStartupProfile = false,
        ) {
            applyBenchmarkBypass(appCheckDebugTokenFromArgs())
            pressHome()
            startActivityAndWait()
            waitForAppReady()
            bypassOnboardingAsGuest()

            journey("cuj_raid_open") {
                navigateToTab(Tag.NAV_RAIDS)
                waitForTag(Tag.RAID_LIST, Journeys.CONTENT_TIMEOUT)
            }
        }
    }
}
