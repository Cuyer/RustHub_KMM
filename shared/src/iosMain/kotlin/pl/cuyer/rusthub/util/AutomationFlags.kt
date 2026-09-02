package pl.cuyer.rusthub.util

import platform.Foundation.NSUserDefaults

/**
 * iOS twin of the Android `AutomationFlags`: "this process is hosting a
 * screenshot or UI-automation run".
 *
 * The flags are `NSUserDefaults` booleans under the app's own domain, so a
 * driver sets them from outside the process before launch:
 *
 * ```
 * xcrun simctl spawn <udid> defaults write pl.cuyer.rusthub.ios rusthub_skip_consent -bool YES
 * ```
 *
 * (a launch argument `-rusthub_skip_consent YES` lands in the same place,
 * through the argument domain). The keys are the Android ones, so one driver
 * vocabulary covers both platforms.
 *
 * What honours them: the App Tracking Transparency prompt and ad requests
 * ([AdsConsentManager]), and everything behind the shared `isAutomatedRun()`
 * (update and review prompts, the demo raids the raid scheduler seeds for an
 * empty list). Read fresh on every call, never cached, for the reason the
 * Android file gives: the call sites run at very different points in the
 * process lifetime. A shipped build with no defaults set reads `false`
 * everywhere, which is the safe answer.
 */
object AutomationFlags {
    private const val KEY_SKIP_CONSENT = "rusthub_skip_consent"
    private const val KEY_ENABLE_ADS = "rusthub_automation_ads"

    fun isAutomatedRun(): Boolean = readFlag(KEY_SKIP_CONSENT)

    /** Implies [isAutomatedRun]; on its own the ads flag does nothing. */
    fun isAdsEnabledForAutomation(): Boolean =
        isAutomatedRun() && readFlag(KEY_ENABLE_ADS)

    private fun readFlag(key: String): Boolean =
        runCatching { NSUserDefaults.standardUserDefaults.boolForKey(key) }.getOrDefault(false)
}
