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
 * and can never pass Play Integrity.
 *
 * The value is read fresh rather than cached: call sites run at very different
 * points in the process lifetime, and a stale `false` from an early read is the
 * kind of bug that only shows up as an unexplained UI timeout.
 */
object AutomationFlags {

    private const val SETTINGS_KEY_SKIP_CONSENT = "rusthub_skip_consent"
    private const val SETTINGS_KEY_ENABLE_ADS = "rusthub_automation_ads"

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

    private fun readFlag(context: Context, key: String): Boolean = runCatching {
        Settings.System.getString(context.contentResolver, key) == "1"
    }.getOrElse { false }
}
