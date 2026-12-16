package pl.cuyer.rusthub.util

/**
 * What the electricity planner's interstitial pacing remembers across launches: how many
 * engaged editor sessions this install has had, and when its recent interstitials were shown.
 * [ElectricityInterstitialController] reads and writes it, and Farming's controller reads the
 * shows for its cooldown; the rules are [InterstitialPacingPolicy]. Implementations must be
 * safe to call from any coroutine context.
 *
 * Android: backed by DataStore Preferences.
 * iOS: backed by [platform.Foundation.NSUserDefaults].
 */
expect class ElectricityInterstitialPacingStorage {

    /** Engaged editor sessions on this install; 0 before the first. */
    suspend fun getCompletedSessions(): Long

    /** Counts one more engaged session and returns the new total. */
    suspend fun addCompletedSession(): Long

    /** Epoch millis of recent shows, oldest first; empty when there are none. */
    suspend fun getRecentShows(): List<Long>

    /** Replaces the show history. */
    suspend fun setRecentShows(epochMillis: List<Long>)
}
