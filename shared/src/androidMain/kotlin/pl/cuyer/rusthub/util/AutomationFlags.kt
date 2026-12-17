package pl.cuyer.rusthub.util

import android.content.Context
import android.provider.Settings
import pl.cuyer.rusthub.util.AutomationFlags.isAutomatedRun

/**
 * Single source of truth for "this process is hosting a macrobenchmark or
 * baseline-profile run".
 *
 * The flag is written by the test bench before the app is launched:
 *
 * ```
 * adb shell settings put system rusthub_skip_consent 1
 * ```
 *
 * `Settings.System` is used rather than a build-time switch because the
 * `benchmarkRelease` build type the `androidx.baselineprofile` plugin generates
 * is indistinguishable from a real `release` via `BuildConfig.DEBUG`, and
 * because the value has to be readable from `Application.onCreate` — before any
 * of the app's own storage is up.
 *
 * Everything that can put a window in front of an automated journey checks
 * this: the UMP consent form, the in-app update prompt, and the rating dialog.
 * So does App Check provider selection, since generation APKs are debug-signed
 * and can never pass Play Integrity. So does Firebase Analytics collection
 * (`RustHubApplication.applyAnalyticsCollectionPolicy`), which also reads the
 * Test Lab and analytics opt-in settings below: no automated install may land
 * in the production GA4 stream. So does Crashlytics collection
 * (`RustHubApplication.applyCrashlyticsCollectionPolicy`), with the Test Lab
 * setting too: no automated crash may count against the crash-free rates.
 *
 * The value is read fresh rather than cached: call sites run at very different
 * points in the process lifetime, and a stale `false` from an early read is the
 * kind of bug that only shows up as an unexplained UI timeout.
 */
object AutomationFlags {

    private const val SETTINGS_KEY_SKIP_CONSENT = "rusthub_skip_consent"
    private const val SETTINGS_KEY_ENABLE_ADS = "rusthub_automation_ads"
    private const val SETTINGS_KEY_ANALYTICS_DEBUG = "rusthub_analytics_debug"
    private const val SETTINGS_KEY_SCREEN = "rusthub_screen"

    // Written by Firebase Test Lab itself, as the string "true".
    private const val SETTINGS_KEY_TEST_LAB = "firebase.test.lab"

    /**
     * True when the benchmark/profile bypass flag is set. Never throws — a
     * failure to read the setting means "not automated", which is the safe
     * answer for a shipped build.
     */
    fun isAutomatedRun(context: Context): Boolean =
        readFlag(context, SETTINGS_KEY_SKIP_CONSENT)

    /**
     * True when an automated run wants the ad stack to actually load.
     *
     * Suppressing the UMP *form* and suppressing *ads* are different things,
     * and conflating them cost the baseline profile every ad class it should
     * have had: with consent never gathered, `canRequestAds` stayed false, the
     * GMA SDK was never initialised, and roughly 6.5k ad-SDK rules simply were
     * not there to record — while production users pay to JIT them.
     *
     * When this is set, the consent flow still runs, but
     * [AdsConsentManager] forces `DEBUG_GEOGRAPHY_OTHER`, so the SDK reports
     * consent as not required and `loadAndShowConsentFormIfRequired` resolves
     * without ever putting a form on screen. Ads then load normally — against
     * Google's demo ad units, never the production ones; the swap lives in
     * `RustHubAndroidApplication.withDemoAdUnits`.
     *
     * Implies [isAutomatedRun]: on its own this flag does nothing, so a stray
     * value cannot switch a real user onto demo ad units.
     */
    fun isAdsEnabledForAutomation(context: Context): Boolean =
        isAutomatedRun(context) && readFlag(context, SETTINGS_KEY_ENABLE_ADS)

    /**
     * True on a Firebase Test Lab device, which is where Google Play's pre-launch
     * reports run. Test Lab sets `Settings.System` `firebase.test.lab` to `"true"`
     * (https://firebase.google.com/docs/test-lab/android/android-studio), and the
     * Play Console points at that variable for recognising pre-launch devices
     * (https://support.google.com/googleplay/android-developer/answer/9842757).
     *
     * Deliberately not part of [isAutomatedRun]: those devices install the
     * Play-signed release, and folding them in would hide the consent form the
     * report is meant to exercise and move them to the debug App Check provider,
     * which has no registered token there. What they must not do is count as
     * users, count their crashes, or spend our ad units, so Analytics and
     * Crashlytics collection read this, and so does `RustHubAndroidApplication`,
     * which points them at Google's demo ad units.
     */
    fun isTestLabDevice(context: Context): Boolean =
        readFlag(context, SETTINGS_KEY_TEST_LAB, onValue = "true")

    /**
     * True when a developer has asked a build that ships with Analytics collection
     * off (`debug`, `nonMinifiedRelease`, `benchmarkRelease`) to collect anyway,
     * to verify events on a device:
     *
     * ```
     * adb shell settings put system rusthub_analytics_debug 1
     * adb shell setprop debug.firebase.analytics.app pl.cuyer.rusthub.android
     * ```
     *
     * then relaunch the app. The second line is Analytics debug mode: events reach
     * DebugView within seconds and carry the debug marker that GA4's Developer
     * traffic data filter excludes from reports, once that filter is Active.
     * Without debug mode the events count as ordinary production traffic. Undo
     * both with `settings delete system rusthub_analytics_debug` and
     * `setprop debug.firebase.analytics.app .none.`, then relaunch.
     *
     * Never outranks [isAutomatedRun] or [isTestLabDevice]: either keeps
     * collection off with this set. Release builds collect anyway, so it changes
     * nothing there.
     */
    fun isAnalyticsDebugOptIn(context: Context): Boolean =
        readFlag(context, SETTINGS_KEY_ANALYTICS_DEBUG)

    /**
     * The screen a store-screenshot run opens on, written by
     * `store/screenshots/shoot.py` before each frame:
     *
     * ```
     * adb shell settings put system rusthub_screen item/1234
     * ```
     *
     * `AutomationScreen` (shared UI) reads the vocabulary. Null unless a debug build
     * runs under [isAutomatedRun]: the benchmark builds set that flag too, and a stray
     * value must never move them or a real user.
     */
    fun screen(context: Context): String? {
        if (!BuildType.isDebug || !isAutomatedRun(context)) return null
        return runCatching {
            Settings.System.getString(context.contentResolver, SETTINGS_KEY_SCREEN)
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun readFlag(context: Context, key: String, onValue: String = "1"): Boolean =
        runCatching {
            Settings.System.getString(context.contentResolver, key) == onValue
        }.getOrElse { false }
}
