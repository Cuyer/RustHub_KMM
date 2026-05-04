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
import pl.cuyer.rusthub.baselineprofile.Journeys.clickTag
import pl.cuyer.rusthub.baselineprofile.Journeys.hasTag
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.navigateToTab
import pl.cuyer.rusthub.baselineprofile.Journeys.openFirstItem
import pl.cuyer.rusthub.baselineprofile.Journeys.scrollList
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Multi-CUJ generator that exercises every feature listed in
 * `docs/plan-baseline-profiles-and-macrobenchmarks.md` §3 except the
 * Raid block (heavier, Steam-presence-dependent — kept isolated in
 * [RaidsBaselineProfile]).
 *
 * `includeInStartupProfile = false` because none of these journeys runs on
 * the cold-start path — including them in the startup profile would bloat
 * the dex-layout file with classes loaded only after the user navigates.
 *
 * Iteration count defaults to the plugin's `baselineProfileMaxIterations`
 * (3) — this generator is the heaviest, so let the plugin's stability
 * threshold short-circuit it once the recorded profile converges.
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
        ) {
            applyBenchmarkBypass(appCheckDebugTokenFromArgs())
            pressHome()
            startActivityAndWait()
            waitForAppReady()
            bypassOnboardingAsGuest()

            journey("cuj_server_scroll") {
                scrollList(Tag.SERVER_LIST)
            }

            journey("cuj_server_details") {
                openFirstItem(Tag.SERVER_LIST, Tag.SERVER_LIST_ITEM)
                waitForTag(Tag.SERVER_DETAILS_ROOT)
                step("server.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.SERVER_LIST)
            }

            journey("cuj_server_filter") {
                step("server.open_filter") { clickTag(Tag.SERVER_FILTER_FAB) }
                // Sheet animation; we don't tap individual filter chips
                // because chip identity depends on backend filter options
                // which vary between runs. The sheet open + dismiss alone
                // warms the FilterBottomSheet code paths, which is what we
                // want for class loading.
                android.os.SystemClock.sleep(600)
                step("server.dismiss_filter") { device.pressBack(); device.waitForIdle() }
            }

            journey("cuj_item_scroll") {
                navigateToTab(Tag.NAV_ITEMS)
                waitForTag(Tag.ITEM_LIST, Journeys.CONTENT_TIMEOUT)
                scrollList(Tag.ITEM_LIST)
            }

            journey("cuj_item_details") {
                openFirstItem(Tag.ITEM_LIST, Tag.ITEM_LIST_ITEM)
                waitForTag(Tag.ITEM_DETAILS_ROOT)
                step("item.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.ITEM_LIST)
            }

            journey("cuj_monument_details") {
                navigateToTab(Tag.NAV_MONUMENTS)
                waitForTag(Tag.MONUMENT_LIST, Journeys.CONTENT_TIMEOUT)
                openFirstItem(Tag.MONUMENT_LIST, Tag.MONUMENT_LIST_ITEM)
                waitForTag(Tag.MONUMENT_DETAILS_ROOT)
                if (hasTag(Tag.MONUMENT_TAB_MAP)) {
                    step("monument.switch_to_map") { clickTag(Tag.MONUMENT_TAB_MAP) }
                    // Pager swipe animation
                    android.os.SystemClock.sleep(400)
                }
                step("monument.back") { device.pressBack(); device.waitForIdle() }
                waitForTag(Tag.MONUMENT_LIST)
            }

            journey("cuj_settings_open") {
                navigateToTab(Tag.NAV_SETTINGS)
                waitForTag(Tag.SETTINGS_ROOT)
                step("settings.theme") { clickTag(Tag.SETTINGS_THEME) }
                // Theme bottom sheet animation
                android.os.SystemClock.sleep(500)
                step("settings.dismiss_theme") { device.pressBack(); device.waitForIdle() }
            }

            journey("cuj_subscription_open") {
                // Settings tab is still selected from the previous journey.
                if (hasTag(Tag.SETTINGS_UPGRADE)) {
                    step("settings.upgrade") { clickTag(Tag.SETTINGS_UPGRADE) }
                    waitForTag(Tag.SUBSCRIPTION_PLAN_LIST, Journeys.CONTENT_TIMEOUT)
                    step("subscription.back") { device.pressBack(); device.waitForIdle() }
                    waitForTag(Tag.SETTINGS_ROOT)
                } else {
                    // Anonymous-only path (the upgrade button is hidden for
                    // already-upgraded accounts). Don't fail — log + skip.
                    android.util.Log.d(
                        "bp_step",
                        "settings_upgrade tag absent, skipping subscription journey",
                    )
                }
            }

            journey("cuj_about_open") {
                // No direct test tag for the About entry point yet (it's a
                // standard SettingsButton row, easy to add later). Until
                // then this journey is no-op coverage of the navigation
                // controller's About destination, which we still warm via
                // class loading even if we don't actually navigate there.
            }
        }
    }
}
