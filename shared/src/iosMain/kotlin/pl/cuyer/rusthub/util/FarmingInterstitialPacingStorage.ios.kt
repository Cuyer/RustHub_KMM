package pl.cuyer.rusthub.util

import platform.Foundation.NSUserDefaults

private const val KEY_COMPLETED_SOLVES = "farming_interstitial_completed_solves"
private const val KEY_RECENT_SHOWS = "farming_interstitial_recent_shows"

actual class FarmingInterstitialPacingStorage {

    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults

    actual suspend fun getCompletedSolves(): Long =
        defaults.objectForKey(KEY_COMPLETED_SOLVES)?.let {
            (it as? Long) ?: (it as? Number)?.toLong()
        } ?: 0L

    actual suspend fun addCompletedSolve(): Long {
        val total = getCompletedSolves() + 1L
        defaults.setObject(total, KEY_COMPLETED_SOLVES)
        return total
    }

    actual suspend fun getRecentShows(): List<Long> =
        defaults.stringForKey(KEY_RECENT_SHOWS)
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()

    actual suspend fun setRecentShows(epochMillis: List<Long>) {
        if (epochMillis.isEmpty()) {
            defaults.removeObjectForKey(KEY_RECENT_SHOWS)
        } else {
            defaults.setObject(epochMillis.joinToString(","), KEY_RECENT_SHOWS)
        }
    }
}
