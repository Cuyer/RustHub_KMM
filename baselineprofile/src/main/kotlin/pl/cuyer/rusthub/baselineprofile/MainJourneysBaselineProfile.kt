package pl.cuyer.rusthub.baselineprofile

import android.os.SystemClock
import android.util.Log
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.clickTag
import pl.cuyer.rusthub.baselineprofile.Journeys.hasTag
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.navigateToTab
import pl.cuyer.rusthub.baselineprofile.Journeys.openFirstItem
import pl.cuyer.rusthub.baselineprofile.Journeys.returnToTopLevel
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Multi-CUJ generator that navigates between screens to warm class loading.
 *
 * Design for stability on Gradle Managed Devices:
 *  - NO fling/scroll operations (UIAutomator fling is unreliable on GMD).
 *  - Each journey is wrapped in [safeJourney] — a failure in one journey
 *    logs the error but does NOT abort the generator. The profile still
 *    captures classes loaded up to the failure point + all subsequent
 *    journeys that succeed.
 *  - Extra idle waits between navigations to let the emulator catch up.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class MainJourneysBaselineProfile {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = packageNameOrThrow(),
            includeInStartupProfile = false,
            maxIterations = 3,
        ) {
            // Ads on for this generator only. The banner is on screen for
            // essentially the whole session in production, so its classes
            // belong in the baseline profile; they do not belong in the
            // startup profile, which is why StartupBaselineProfile leaves the
            // flag off.
            applyBenchmarkBypass(enableAds = true)
            pressHome()
            startActivityAndWait()
            waitForAppReady()
            bypassOnboardingAsGuest()

            // Runs first so the ad stack gets the longest possible head start;
            // the preloader fills in the background while later journeys drive
            // the UI, and a creative that lands mid-run is still recorded.
            safeJourney("cuj_banner_ad") {
                step("ads.wait_banner") {
                    waitForTag(Tag.BANNER_AD, Journeys.CONTENT_TIMEOUT)
                }
            }

            safeJourney("cuj_server_details") {
                waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
                openFirstItem(Tag.SERVER_LIST, Tag.SERVER_LIST_ITEM)
                waitForTag(Tag.SERVER_DETAILS_ROOT, Journeys.CONTENT_TIMEOUT)
                SystemClock.sleep(500)
                step("server.back") { device.pressBack(); device.waitForIdle() }
                // CONTENT_TIMEOUT, not the default: on the first iteration the
                // catalogs are still syncing into Room behind the list, so
                // re-entering it can take well past the 15 s UI budget.
                waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
            }

            safeJourney("cuj_server_filter") {
                step("server.open_filter") { clickTag(Tag.SERVER_FILTER_FAB) }
                SystemClock.sleep(800)
                step("server.dismiss_filter") { device.pressBack(); device.waitForIdle() }
                SystemClock.sleep(300)
            }

            safeJourney("cuj_item_details") {
                navigateToTab(Tag.NAV_ITEMS)
                waitForTag(Tag.ITEM_LIST, Journeys.CONTENT_TIMEOUT)
                openFirstItem(Tag.ITEM_LIST, Tag.ITEM_LIST_ITEM)
                waitForTag(Tag.ITEM_DETAILS_ROOT, Journeys.CONTENT_TIMEOUT)
                SystemClock.sleep(500)
                step("item.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.ITEM_LIST, Journeys.CONTENT_TIMEOUT)
            }

            safeJourney("cuj_monument_details") {
                navigateToTab(Tag.NAV_MONUMENTS)
                waitForTag(Tag.MONUMENT_LIST, Journeys.CONTENT_TIMEOUT)
                openFirstItem(Tag.MONUMENT_LIST, Tag.MONUMENT_LIST_ITEM)
                waitForTag(Tag.MONUMENT_DETAILS_ROOT, Journeys.CONTENT_TIMEOUT)
                SystemClock.sleep(500)
                if (hasTag(Tag.MONUMENT_TAB_MAP)) {
                    step("monument.switch_to_map") { clickTag(Tag.MONUMENT_TAB_MAP) }
                    SystemClock.sleep(500)
                }
                step("monument.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.MONUMENT_LIST, Journeys.CONTENT_TIMEOUT)
            }

            // Settings gave up its bottom-bar slot to Farming, so it is reached
            // from the top-bar gear now and this leg taps that instead of a bar
            // item. Kept rather than swapped for Farming because nothing else in
            // the generator warms SettingsScreen or the theme sheet.
            safeJourney("cuj_settings_open") {
                // Start from a known tab rather than from wherever the monument
                // leg happened to end. The gear lives in the top bar of the
                // top-level screens, so if the previous leg aborted on a detail
                // screen this journey used to fail on the gear tap — reporting a
                // settings problem that was really a monument one.
                navigateToTab(Tag.NAV_SERVERS)
                waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
                step("settings.open_from_top_bar") { clickTag(Tag.SETTINGS_GEAR) }
                waitForTag(Tag.SETTINGS_ROOT)
                step("settings.theme") { clickTag(Tag.SETTINGS_THEME) }
                SystemClock.sleep(600)
                step("settings.dismiss_theme") { device.pressBack(); device.waitForIdle() }
                // Settings hides the navigation bar, so this leg has to leave it
                // before the next one can reach for a tab. Waits on the nav bar
                // itself rather than on a particular list, so this leg doesn't
                // silently depend on which tab the previous one left behind.
                step("settings.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.NAV_SERVERS, Journeys.CONTENT_TIMEOUT)
            }

            safeJourney("cuj_farming_calculator") {
                // With the planner flag on, Farming is a segment of the Base tab.
                if (hasTag(Tag.NAV_BASE)) {
                    navigateToTab(Tag.NAV_BASE)
                    step("base.segment_farming") { clickTag(Tag.BASE_SEGMENT_FARMING) }
                } else {
                    navigateToTab(Tag.NAV_FARMING)
                }
                waitForTag(Tag.FARMING_ROOT)
                SystemClock.sleep(500)
            }
        }
    }

    /**
     * Like [journey] but catches any exception so that one flaky journey
     * doesn't kill the whole generator run. The profile still benefits from
     * all classes loaded before the failure + all subsequent journeys.
     *
     * On failure it also walks back to a top-level screen. A journey that dies
     * mid-navigation leaves the app on a detail screen with no bottom nav, so
     * without this the *next* journey fails too — on its tab tap rather than on
     * anything real, which buries the actual cause under a cascade.
     */
    private inline fun MacrobenchmarkScope.safeJourney(
        name: String,
        block: () -> Unit,
    ) {
        journey(name) {
            try {
                block()
            } catch (t: Throwable) {
                Log.w(
                    "bp_safe_journey",
                    "Journey '$name' failed (non-fatal for profile gen): " +
                        "${t::class.java.simpleName}: ${t.message}",
                )
                returnToTopLevel()
            }
        }
    }
}
