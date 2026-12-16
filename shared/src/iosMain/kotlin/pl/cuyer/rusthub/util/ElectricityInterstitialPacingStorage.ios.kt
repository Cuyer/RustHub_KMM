package pl.cuyer.rusthub.util

import platform.Foundation.NSUserDefaults

private const val KEY_COMPLETED_SESSIONS = "electricity_interstitial_completed_sessions"
private const val KEY_RECENT_SHOWS = "electricity_interstitial_recent_shows"

actual class ElectricityInterstitialPacingStorage {

    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults

    actual suspend fun getCompletedSessions(): Long =
        defaults.objectForKey(KEY_COMPLETED_SESSIONS)?.let {
            (it as? Long) ?: (it as? Number)?.toLong()
        } ?: 0L

    actual suspend fun addCompletedSession(): Long {
        val total = getCompletedSessions() + 1L
        defaults.setObject(total, KEY_COMPLETED_SESSIONS)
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
