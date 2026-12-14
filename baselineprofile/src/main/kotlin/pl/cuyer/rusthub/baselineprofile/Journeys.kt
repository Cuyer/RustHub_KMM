package pl.cuyer.rusthub.baselineprofile

import android.os.SystemClock
import android.util.Log
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForFirstItem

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
        const val ONBOARDING_CONTINUE_GUEST = "onboarding_continue_guest"

        // Bottom nav
        const val NAV_SERVERS = "nav_servers"
        const val NAV_ITEMS = "nav_items"
        const val NAV_MONUMENTS = "nav_monuments"
        const val NAV_RAIDS = "nav_raids"
        const val NAV_FARMING = "nav_farming"
        const val NAV_SETTINGS = "nav_settings"

        // Base: Farming's slot while ELECTRICITY_PLANNER_ENABLED is on
        const val NAV_BASE = "nav_base"
        const val BASE_SEGMENT_FARMING = "base_segment_farming"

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

        // Farming
        const val FARMING_ROOT = "farming_root"
        const val FARMING_CLONE_LIST = "farming_clone_list"

        // Ads
        const val BANNER_AD = "banner_ad"

        // Settings / Subscription / About
        const val SETTINGS_GEAR = "settings_gear"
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
     * Prepares the device for an automated run. Two independent gates have to
     * be opened, and both are read by the app in `Application.onCreate` /
     * `MainActivity.onCreate`, so this must run *before* the app is launched —
     * i.e. in `setupBlock` for macrobenchmarks, or immediately before the
     * first `startActivityAndWait()` in a generator block.
     *
     * 1. `rusthub_skip_consent=1` — suppresses the UMP consent form and the
     *    in-app update prompt, both of which can drop a dialog on top of the
     *    journey. Also switches the app to the debug App Check provider, since
     *    `benchmarkRelease` is indistinguishable from `release` via
     *    `BuildConfig.DEBUG`.
     *
     * 2. `rusthub_appcheck_debug_token=<uuid>` — the fixed debug secret the
     *    provider from (1) should use. Passed down from the
     *    `RUSTHUB_APPCHECK_DEBUG_TOKEN` Gradle property / env var as the
     *    `appCheckDebugToken` instrumentation argument.
     *
     * Without (2) the debug provider generates a fresh UUID on every install,
     * the exchange with Firebase fails ("Failed to exchange debug token"), no
     * App Check token is minted, and `AppCheckPlugin` refuses every outgoing
     * request — including the guest sign-in that gates the whole app. The
     * journey then never gets past onboarding and the recorded profile is
     * worthless. A stale value is worse than none, so when the argument is
     * absent the setting is deleted rather than left in place.
     *
     * `POST_NOTIFICATIONS` is pre-granted for the same reason the two gates
     * exist: the runtime-permission dialog is a system window, so if any
     * journey ever reaches a screen that asks for it (server details and the
     * raid screens do), UIAutomator would be staring at a dialog it has no
     * reason to expect. Granting up front is cheaper than teaching every
     * journey to dismiss it.
     */
    fun MacrobenchmarkScope.applyBenchmarkBypass(enableAds: Boolean = false) {
        device.executeShellCommand("settings put system rusthub_skip_consent 1")
        device.executeShellCommand(
            "pm grant $packageName android.permission.POST_NOTIFICATIONS",
        )

        // Suppressing the consent *form* and suppressing *ads* are separate
        // decisions. With ads off, `canRequestAds` never turns true, the GMA
        // SDK never initialises, and the profile ends up missing the entire ad
        // stack that production users load on every session. With ads on, the
        // consent flow runs for real — the form still cannot appear, because
        // the app forces an unregulated geography under the skip flag — and
        // every unit is swapped to Google's demo units app-side, so no request
        // ever reaches a production ad unit.
        if (enableAds) {
            device.executeShellCommand("settings put system rusthub_automation_ads 1")
        } else {
            device.executeShellCommand("settings delete system rusthub_automation_ads")
        }

        val token = InstrumentationRegistry.getArguments()
            .getString(ARG_APPCHECK_DEBUG_TOKEN)
            ?.takeIf { it.isNotBlank() }
        if (token != null) {
            device.executeShellCommand(
                "settings put system rusthub_appcheck_debug_token $token",
            )
            Log.d(TAG_STEP, "Seeded App Check debug token for this run")
        } else {
            device.executeShellCommand(
                "settings delete system rusthub_appcheck_debug_token",
            )
            Log.w(
                TAG_STEP,
                "No $ARG_APPCHECK_DEBUG_TOKEN instrumentation arg. Backend calls " +
                    "will be refused by App Check and journeys that need data " +
                    "will fail. See docs/baseline-profiles-runbook.md §3.",
            )
        }
    }

    /** Instrumentation argument carrying the fixed App Check debug secret. */
    private const val ARG_APPCHECK_DEBUG_TOKEN = "appCheckDebugToken"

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
     * Bring the app to the signed-in shell, tapping "Continue as guest" when
     * onboarding is on screen and falling through when it isn't (iterations
     * after the first start already authenticated — the rule kills the process
     * but does not clear app data).
     *
     * Either way this ends by requiring the server list, and that requirement
     * is fatal on purpose: guest sign-in is a backend call, so a failure here
     * is almost always App Check refusing to mint a token rather than a UI
     * problem. Letting it slide is how you end up with a profile that only
     * covers the splash screen. Check Logcat for
     * `Failed to exchange debug token` if this step times out.
     */
    fun MacrobenchmarkScope.bypassOnboardingAsGuest() {
        if (hasTag(Tag.ONBOARDING_ROOT)) {
            step("onboarding.continue_guest") { clickTag(Tag.ONBOARDING_CONTINUE_GUEST) }
        } else {
            Log.d(TAG_STEP, "Onboarding not visible, already authenticated")
        }
        step("onboarding.wait_server_list") { waitForTag(Tag.SERVER_LIST, CONTENT_TIMEOUT) }
    }

    /**
     * Switch bottom-nav tab by stable test tag. Independent of locale.
     */
    fun MacrobenchmarkScope.navigateToTab(tag: String) {
        step("nav.$tag") { clickTag(tag) }
    }

    /**
     * Walk back until a top-level screen (one that still shows the bottom nav)
     * is on screen.
     *
     * Recovery hook for journeys that abort mid-navigation. Without it a single
     * failed leg strands the app on a detail screen, the next leg reaches for a
     * bottom-nav tab that isn't there, and one flake turns into a cascade of
     * them — which is exactly what a run looked like before this existed.
     *
     * Best-effort by design: it is called from a `catch`, so throwing here
     * would replace a useful diagnostic with a useless one.
     */
    fun MacrobenchmarkScope.returnToTopLevel(maxBackPresses: Int = 4) {
        repeat(maxBackPresses) {
            if (hasTag(Tag.NAV_SERVERS)) return
            runCatching {
                device.pressBack()
                device.waitForIdle()
                SystemClock.sleep(400)
            }
        }
        if (!hasTag(Tag.NAV_SERVERS)) {
            Log.w(TAG_STEP, "returnToTopLevel: bottom nav still not visible")
        }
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
     * Wait until [listTag] has at least one child tagged [itemTag], and return
     * that child.
     *
     * The list *container* paints as soon as the screen composes — while it is
     * still showing a loading or empty state — so waiting only on the container
     * and then asking for a child is a race that a fresh install loses every
     * time: Room is empty, the first page is still in flight, and the child
     * isn't there yet. Content gets its own budget.
     *
     * Still errors out when the budget expires, because "the backend returned
     * nothing" is a real finding that should fail rather than record an empty
     * journey.
     */
    private fun MacrobenchmarkScope.waitForFirstItem(
        listTag: String,
        itemTag: String,
        timeout: Long = CONTENT_TIMEOUT,
    ): UiObject2 {
        var list = waitForTag(listTag, timeout)
        val deadline = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < deadline) {
            runCatching { list.findObject(By.res(itemTag)) }
                .getOrNull()
                ?.let { return it }
            SystemClock.sleep(250)
            // Re-acquire the container every pass. A paging list swaps its node
            // out when the first page lands, and holding the pre-data node would
            // make every later lookup return nothing no matter what is on screen.
            runCatching { device.wait(Until.findObject(By.res(listTag)), 500) }
                .getOrNull()
                ?.let { list = it }
        }
        error("List '$listTag' contains no items tagged '$itemTag' after ${timeout}ms")
    }

    /**
     * Tap the first descendant of [listTag] tagged with [itemTag], waiting for
     * content to land first. See [waitForFirstItem].
     */
    fun MacrobenchmarkScope.openFirstItem(
        listTag: String,
        itemTag: String,
    ) {
        var first = waitForFirstItem(listTag, itemTag)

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
                first = waitForFirstItem(listTag, itemTag, timeout = UI_TIMEOUT)
            }
        }
        error("Failed to open first item '$itemTag' in list '$listTag' after $maxAttempts attempts")
    }
}
