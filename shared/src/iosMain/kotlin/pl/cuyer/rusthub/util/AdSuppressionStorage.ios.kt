package pl.cuyer.rusthub.util

import platform.Foundation.NSUserDefaults

private const val KEY_EXPIRES_AT = "ad_suppression_expires_at"

actual class AdSuppressionStorage {

    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults

    actual suspend fun getExpiresAt(): Long =
        defaults.objectForKey(KEY_EXPIRES_AT)?.let {
            (it as? Long) ?: (it as? Number)?.toLong()
        } ?: 0L

    actual suspend fun setExpiresAt(epochMillis: Long) {
        if (epochMillis == 0L) {
            defaults.removeObjectForKey(KEY_EXPIRES_AT)
        } else {
            defaults.setObject(epochMillis, KEY_EXPIRES_AT)
        }
    }
}
