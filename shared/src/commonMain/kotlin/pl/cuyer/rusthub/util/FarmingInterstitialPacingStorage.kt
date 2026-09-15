package pl.cuyer.rusthub.util

/**
 * What the farming result interstitial's pacing remembers across launches: how many
 * calculations this install has completed, and when its recent interstitials were shown.
 * [FarmingInterstitialController] reads and writes it; the rules are [FarmingInterstitialPolicy].
 * Implementations must be safe to call from any coroutine context.
 *
 * Android: backed by DataStore Preferences.
 * iOS: backed by [platform.Foundation.NSUserDefaults].
 */
expect class FarmingInterstitialPacingStorage {

    /** Completed calculations on this install; 0 before the first. */
    suspend fun getCompletedSolves(): Long

    /** Counts one more completed calculation and returns the new total. */
    suspend fun addCompletedSolve(): Long

    /** Epoch millis of recent shows, oldest first; empty when there are none. */
    suspend fun getRecentShows(): List<Long>

    /** Replaces the show history. */
    suspend fun setRecentShows(epochMillis: List<Long>)
}
