package pl.cuyer.rusthub.util

import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How long a loaded full-screen creative is kept. AdMob expires interstitial, rewarded and
 * rewarded interstitial ads an hour after they load; stopping five minutes short keeps a
 * creative from being presented in its last moments.
 */
internal const val FULL_SCREEN_AD_TTL_MS: Long = 55L * 60L * 1000L

/**
 * Whether a creative loaded at [loadedAtMs] is past [FULL_SCREEN_AD_TTL_MS] at [nowMs]. A load
 * time in the future means the clock was set back, and the creative's real age is unknown, so
 * it counts as expired: dropping a good creative costs one request, showing a dead one costs
 * the show.
 */
internal fun isFullScreenAdExpired(loadedAtMs: Long, nowMs: Long): Boolean {
    val ageMs = nowMs - loadedAtMs
    return ageMs < 0L || ageMs >= FULL_SCREEN_AD_TTL_MS
}

/**
 * Times the one creative a full-screen ad manager holds from the moment it loaded.
 *
 * The managers used to call an ad ready for as long as they held one. Past AdMob's hour that
 * ad fails to show, while `isReady` still said true and kept the manager from loading a fresh
 * one. Now the manager asks [isExpired] before it reuses or shows a creative, and [start] arms
 * a timer that calls [onExpired] at the deadline, so `isReady` stops claiming a dead creative in
 * between.
 *
 * The timer runs on a monotonic clock that stops while the device sleeps, so it can fire late
 * but never early: when it fires, the creative is past its deadline. The wall-clock
 * [isExpired] is the check that covers a device that slept through the deadline.
 */
internal class FullScreenAdExpiry(
    private val scope: CoroutineScope,
    private val onExpired: () -> Unit,
) {
    @Volatile
    private var loadedAtMs = 0L

    @Volatile
    private var timer: Job? = null

    /** A creative just loaded. */
    fun start() {
        loadedAtMs = nowMs()
        timer?.cancel()
        timer = scope.launch {
            delay(FULL_SCREEN_AD_TTL_MS)
            onExpired()
        }
    }

    /** The creative was claimed for a show or dropped. */
    fun stop() {
        timer?.cancel()
        timer = null
    }

    fun isExpired(): Boolean = isFullScreenAdExpired(loadedAtMs, nowMs())

    private fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
