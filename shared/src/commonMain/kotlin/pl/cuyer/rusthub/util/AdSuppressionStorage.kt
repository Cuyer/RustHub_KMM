package pl.cuyer.rusthub.util

/**
 * Platform-specific persistent store for the ad-suppression expiry timestamp.
 *
 * Persists a single `Long` value representing the epoch-millisecond instant at
 * which the current ad-free window expires (0 means no active suppression).
 * Implementations must be safe to call from any coroutine context.
 *
 * Android: backed by [android.content.SharedPreferences].
 * iOS: backed by [platform.Foundation.NSUserDefaults].
 */
expect class AdSuppressionStorage {

    /** Returns the persisted expiry epoch-millis, or 0 if no suppression is active. */
    suspend fun getExpiresAt(): Long

    /** Persists the expiry epoch-millis. Pass 0 to clear. */
    suspend fun setExpiresAt(epochMillis: Long)
}
