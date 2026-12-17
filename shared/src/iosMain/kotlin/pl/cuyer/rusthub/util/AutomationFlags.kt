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
 *
 * Firebase Analytics honours `rusthub_skip_consent` too, but from Swift:
 * `AnalyticsBridge.applyCollectionPolicy` reads the defaults directly, as
 * `AdsBridge` does, right after `FirebaseApp.configure()`. The same function
 * reads the one key in this vocabulary that is not an automation flag,
 * `rusthub_analytics_debug`: it lets a Debug build, which otherwise keeps
 * collection off, send events while analytics is being verified. The automation
 * flag still wins over it.
 */
object AutomationFlags {
    private const val KEY_SKIP_CONSENT = "rusthub_skip_consent"
    private const val KEY_ENABLE_ADS = "rusthub_automation_ads"
    private const val KEY_SCREEN = "rusthub_screen"

    fun isAutomatedRun(): Boolean = readFlag(KEY_SKIP_CONSENT)

    /** Implies [isAutomatedRun]; on its own the ads flag does nothing. */
    fun isAdsEnabledForAutomation(): Boolean =
        isAutomatedRun() && readFlag(KEY_ENABLE_ADS)

    /**
     * The screen a store-screenshot run opens on (`defaults write pl.cuyer.rusthub.ios
     * rusthub_screen item/1234`, set by `store/screenshots/shoot.py`). Null unless a
     * debug build runs under [isAutomatedRun].
     */
    fun screen(): String? {
        if (!BuildType.isDebug || !isAutomatedRun()) return null
        return runCatching { NSUserDefaults.standardUserDefaults.stringForKey(KEY_SCREEN) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun readFlag(key: String): Boolean =
        runCatching { NSUserDefaults.standardUserDefaults.boolForKey(key) }.getOrDefault(false)
}
