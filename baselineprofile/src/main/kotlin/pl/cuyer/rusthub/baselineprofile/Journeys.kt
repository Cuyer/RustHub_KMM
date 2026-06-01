package pl.cuyer.rusthub.baselineprofile

import android.os.SystemClock
import android.util.Log
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/**
 * Shared constants + helpers for the `:baselineprofile` generators and the
 * macrobenchmarks. Two design rules:
 *
 *  1. Keep this file the only place that talks to UIAutomator. Each
 *     generator / benchmark should read like an English description of the
 *     CUJ — calls like `bypassOnboardingAsGuest()` or
 *     `scrollList(Tag.SERVER_LIST)`, no DSL noise.
 *
 *  2. Wrap every interaction in [step]. A failure in any individual step is
 *     reported with a structured `bp_step_fail` log line (and a UI hierarchy
 *     dump alongside the perfetto trace) — the journey then bubbles the
 *     exception up to JUnit so the iteration is marked failed instead of
 *     silently passing with garbage numbers.
 *
 * Tag constants mirror `androidApp/.../testing/TestTags.kt` because this
 * module is `com.android.test` and cannot depend on the app's runtime
 * classes. Keep both lists in sync — any divergence will manifest as
 * "step waitForTag(...) timed out" failures during profile collection.
 */
internal object Journeys {

    /** Logical timeouts (ms). */
    // Increase logical timeouts to give UIAutomator more headroom on CI/emulator
    const val UI_TIMEOUT = 15_000L
    /** Network-dependent content (server list etc.) takes longer to land. */
    const val CONTENT_TIMEOUT = 30_000L

    /** Test tags. Mirror of `pl.cuyer.rusthub.android.testing.TestTags`. */
    internal object Tag {
        // Onboarding
        const val ONBOARDING_ROOT = "onboarding_root"
        const val ONBOARDING_EMAIL_FIELD = "onboarding_email_field"
        const val ONBOARDING_CONTINUE_EMAIL = "onboarding_continue_email"
        const val ONBOARDING_OTHER_OPTIONS = "onboarding_other_options"
        const val ONBOARDING_CONTINUE_GUEST = "onboarding_continue_guest"

        // Bottom nav
        const val NAV_SERVERS = "nav_servers"
        const val NAV_ITEMS = "nav_items"
        const val NAV_MONUMENTS = "nav_monuments"
        const val NAV_RAIDS = "nav_raids"
        const val NAV_SETTINGS = "nav_settings"

        // Server
        const val SERVER_LIST = "server_list"
        const val SERVER_LIST_ITEM = "server_list_item"
        const val SERVER_DETAILS_ROOT = "server_details_root"
        const val SERVER_FILTER_FAB = "server_filter_fab"

        // Item
        const val ITEM_LIST = "item_list"
        const val ITEM_LIST_ITEM = "item_list_item"
        const val ITEM_DETAILS_ROOT = "item_details_root"

        // Monument
        const val MONUMENT_LIST = "monument_list"
        const val MONUMENT_LIST_ITEM = "monument_list_item"
        const val MONUMENT_DETAILS_ROOT = "monument_details_root"
        const val MONUMENT_TAB_MAP = "monument_tab_map"

        // Raid
        const val RAID_LIST = "raid_list"
        const val RAID_FAB = "raid_fab"

        // Settings / Subscription / About
        const val SETTINGS_ROOT = "settings_root"
        const val SETTINGS_THEME = "settings_theme"
        const val SETTINGS_UPGRADE = "settings_upgrade"
        const val SUBSCRIPTION_PLAN_LIST = "subscription_plan_list"
        const val ABOUT_ROOT = "about_root"
    }

    // ── Logging tags ─────────────────────────────────────────────────────
    private const val TAG_JOURNEY = "bp_journey"
    private const val TAG_STEP = "bp_step"
    private const val TAG_FAIL = "bp_step_fail"

    // ── High-level envelope ──────────────────────────────────────────────
    /**
     * Wraps a journey. Logs entry/exit lines on `bp_journey`, propagates
     * exceptions, and dumps the UI hierarchy on failure for post-mortem.
     */
    inline fun MacrobenchmarkScope.journey(name: String, block: () -> Unit) {
        Log.d(TAG_JOURNEY, "CUJ_START $name")
        val t0 = SystemClock.uptimeMillis()
        try {
            block()
            Log.d(TAG_JOURNEY, "CUJ_END $name OK in ${SystemClock.uptimeMillis() - t0}ms")
        } catch (t: Throwable) {
            val dt = SystemClock.uptimeMillis() - t0
            Log.e(TAG_JOURNEY, "CUJ_END $name FAIL after ${dt}ms: ${t.message}", t)
            throw t
        }
    }

    /**
     * Wraps a single step inside a journey. Use for every UIAutomator
     * interaction (`waitForTag`, `clickTag`, `scrollList`, …).
     */
    inline fun MacrobenchmarkScope.step(name: String, block: () -> Unit) {
        val t0 = SystemClock.uptimeMillis()
        Log.d(TAG_STEP, "BEGIN $name")
        try {
            block()
            Log.d(TAG_STEP, "END $name in ${SystemClock.uptimeMillis() - t0}ms")
        } catch (t: Throwable) {
            val dt = SystemClock.uptimeMillis() - t0
            Log.e(TAG_FAIL, "FAIL $name after ${dt}ms: ${t.message}", t)
            // UI hierarchy dump goes next to the perfetto trace so they show
            // up together in the macrobenchmark output dir. Best-effort —
            // don't let a dump failure mask the original error.
            runCatching {
                val safe = name.replace(Regex("[^A-Za-z0-9_.-]"), "_")
                val dir = "/sdcard/Android/media/$packageName/bp_failures"
                device.executeShellCommand("mkdir -p $dir")
                device.dumpWindowHierarchy(java.io.File("$dir/$safe-$dt.xml"))
            }
            throw t
        }
    }

    // ── Automation prelude ───────────────────────────────────────────────
    /**
     * Sets `rusthub_skip_consent` in `Settings.System` so the app suppresses
     * the UMP consent form and in-app update prompt during benchmark/profile
     * runs.
     *
     * App Check is bypassed via the `X-AppCheck-Bypass` header (the token is
     * baked into the app APK at compile time via `SharedBuildConfig`), so no
     * runtime token seeding is needed here.
     *
     * Call this in `setupBlock` (for macrobenchmarks) or just before the
     * first `startActivityAndWait()` in a generator block.
     */
    fun MacrobenchmarkScope.applyBenchmarkBypass() {
        device.executeShellCommand(
            "settings put system rusthub_skip_consent 1",
        )
    }

    // ── Wait / click / scroll helpers ────────────────────────────────────
    fun MacrobenchmarkScope.waitForTag(
        tag: String,
        timeout: Long = UI_TIMEOUT,
    ): UiObject2 {
        val obj = device.wait(Until.findObject(By.res(tag)), timeout)
            ?: error("Timed out waiting for tag '$tag' after ${timeout}ms")
        return obj
    }

    fun MacrobenchmarkScope.hasTag(tag: String): Boolean =
        device.hasObject(By.res(tag))

    fun MacrobenchmarkScope.clickTag(tag: String, timeout: Long = UI_TIMEOUT) {
        val obj = waitForTag(tag, timeout)
        obj.click()
        device.waitForIdle()
    }

    /**
     * Wait until the splash screen has gone and the first reachable Compose
     * surface has materialised. Returns once we see either the onboarding
     * root (logged-out path) or the server list (already logged in).
     */
    fun MacrobenchmarkScope.waitForAppReady(timeout: Long = CONTENT_TIMEOUT) {
        val deadline = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < deadline) {
            if (hasTag(Tag.ONBOARDING_ROOT) || hasTag(Tag.SERVER_LIST)) return
            SystemClock.sleep(150)
        }
        error("App did not become ready within ${timeout}ms (no onboarding or server list visible)")
    }

    /**
     * Bypass onboarding by tapping "Other options" → "Continue as guest".
     * No-op when onboarding is not on screen (e.g. user already logged in
     * after a profile-warming cycle).
     */
    fun MacrobenchmarkScope.bypassOnboardingAsGuest() {
        if (!hasTag(Tag.ONBOARDING_ROOT)) {
            Log.d(TAG_STEP, "Onboarding not visible, skipping guest bypass")
            return
        }
        step("onboarding.other_options") { clickTag(Tag.ONBOARDING_OTHER_OPTIONS) }
        // The expand animation runs ~160ms, give it a beat before we click.
        SystemClock.sleep(400)
        step("onboarding.continue_guest") { clickTag(Tag.ONBOARDING_CONTINUE_GUEST) }
        step("onboarding.wait_server_list") { waitForTag(Tag.SERVER_LIST, CONTENT_TIMEOUT) }
    }

    /**
     * Switch bottom-nav tab by stable test tag. Independent of locale.
     */
    fun MacrobenchmarkScope.navigateToTab(tag: String) {
        step("nav.$tag") { clickTag(tag) }
    }

    /**
     * Fling [list] [count] times forwards then [count] times back. Records
     * every fling as a `bp_step` line so we can see whether the list was
     * empty (fling no-ops) at this iteration.
     */
    fun MacrobenchmarkScope.scrollList(
        listTag: String,
        count: Int = 5,
    ) {
        val list = waitForTag(listTag, CONTENT_TIMEOUT)
        list.setGestureMargin(device.displayWidth / 5)
        repeat(count) { i ->
            step("scroll.$listTag.down.$i") {
                // Small pause to allow layout/animation to settle before the
                // gesture. Slightly longer pause reduces race windows on busy emus.
                SystemClock.sleep(250)

                // Try a few times to perform a fling — some emulator/device
                // configurations intermittently time out. If flings fail after
                // several attempts, fall back to a slower, high-step swipe that
                // is less likely to hit UiAutomation timeouts.
                var flingAttempt = 0
                val maxFlingAttempts = 3
                var didScroll = false
                while (flingAttempt < maxFlingAttempts && !didScroll) {
                    flingAttempt++
                    try {
                        list.fling(Direction.DOWN)
                        // Give the device a moment to settle after the gesture.
                        device.waitForIdle()
                        SystemClock.sleep(300)
                        device.waitForIdle()
                        SystemClock.sleep(300)
                        didScroll = true
                    } catch (t: Throwable) {
                        Log.w(TAG_STEP, "fling down attempt $flingAttempt failed for $listTag: ${t.message}")
                        // Small backoff before retrying
                        SystemClock.sleep(200)
                        SystemClock.sleep(200)
                    }
                }
                if (!didScroll) {
                    Log.w(TAG_STEP, "all fling attempts failed for $listTag. Falling back to slower swipe.")
                    val startX = device.displayWidth / 2
                    val startY = device.displayHeight * 3 / 4
                    val endY = device.displayHeight / 4
                    // Use many steps = slower swipe which is more robust on slow hosts
                    device.swipe(startX, startY, startX, endY, 60)
                    device.waitForIdle()
                    SystemClock.sleep(300)
                    device.swipe(startX, startY, startX, endY, 60)
                    device.waitForIdle()
                    SystemClock.sleep(300)
                }
            }
        }
        repeat(count) { i ->
            step("scroll.$listTag.up.$i") {
                SystemClock.sleep(250)
                var flingAttemptUp = 0
                val maxFlingAttemptsUp = 3
                var didScrollUp = false
                while (flingAttemptUp < maxFlingAttemptsUp && !didScrollUp) {
                    flingAttemptUp++
                    try {
                        list.fling(Direction.UP)
                        device.waitForIdle()
                        SystemClock.sleep(300)
                        device.waitForIdle()
                        SystemClock.sleep(300)
                        didScrollUp = true
                    } catch (t: Throwable) {
                        Log.w(TAG_STEP, "fling up attempt $flingAttemptUp failed for $listTag: ${t.message}")
                        SystemClock.sleep(200)
                        SystemClock.sleep(200)
                    }
                }
                if (!didScrollUp) {
                    Log.w(TAG_STEP, "all fling-up attempts failed for $listTag. Falling back to slower swipe.")
                    val startX = device.displayWidth / 2
                    val startY = device.displayHeight / 4
                    val endY = device.displayHeight * 3 / 4
                    device.swipe(startX, startY, startX, endY, 60)
                    device.waitForIdle()
                    SystemClock.sleep(300)
                    device.swipe(startX, startY, startX, endY, 60)
                    device.waitForIdle()
                    SystemClock.sleep(300)
                }
            }
        }
    }

    /**
     * Tap the first descendant of [listTag] tagged with [itemTag].
     * Errors out if the list is empty — that's a real signal the journey is
     * running against an empty backend response, which would otherwise
     * silently pass.
     */
    fun MacrobenchmarkScope.openFirstItem(
        listTag: String,
        itemTag: String,
    ) {
        val list = waitForTag(listTag, CONTENT_TIMEOUT)
        var first = list.findObject(By.res(itemTag))
            ?: error("List '$listTag' contains no items tagged '$itemTag'")

        // Clicking a UiObject2 can throw StaleObjectException if the
        // underlying view changed between discovery and click. Retry a few
        // times: re-acquire the list and the first item, then click.
        var attempt = 0
        val maxAttempts = 3
        while (attempt < maxAttempts) {
            attempt++
            try {
                step("open_first.$itemTag.attempt.$attempt") {
                    first.click()
                    device.waitForIdle()
                }
                return
            } catch (t: Throwable) {
                Log.w(TAG_STEP, "click on $itemTag failed (attempt $attempt): ${t.message}. Retrying.")
                // Dump UI hierarchy to aid CI debugging for this failure.
                runCatching {
                    val safe = "open_first_${itemTag}_attempt_$attempt".replace(Regex("[^A-Za-z0-9_.-]"), "_")
                    val dir = "/sdcard/Android/media/$packageName/bp_failures"
                    device.executeShellCommand("mkdir -p $dir")
                    device.dumpWindowHierarchy(java.io.File("$dir/$safe.xml"))
                }
                SystemClock.sleep(150)
                // Re-acquire the list and first item for the next attempt.
                val refreshedList = device.wait(Until.findObject(By.res(listTag)), 500)
                first = refreshedList?.findObject(By.res(itemTag))
                    ?: error("List '$listTag' contains no items tagged '$itemTag' on retry $attempt")
            }
        }
        error("Failed to open first item '$itemTag' in list '$listTag' after $maxAttempts attempts")
    }
}
