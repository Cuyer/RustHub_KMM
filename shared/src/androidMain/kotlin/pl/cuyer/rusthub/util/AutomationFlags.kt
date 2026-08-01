package pl.cuyer.rusthub.util

import android.content.Context
import android.provider.Settings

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

    /**
     * True when the benchmark/profile bypass flag is set. Never throws — a
     * failure to read the setting means "not automated", which is the safe
     * answer for a shipped build.
     */
    fun isAutomatedRun(context: Context): Boolean = runCatching {
        Settings.System.getString(
            context.contentResolver,
            SETTINGS_KEY_SKIP_CONSENT,
        ) == "1"
    }.getOrElse { false }
}
