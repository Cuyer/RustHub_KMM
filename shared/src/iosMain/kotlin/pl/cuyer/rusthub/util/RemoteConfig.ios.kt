package pl.cuyer.rusthub.util

actual class RemoteConfig actual constructor() {
    actual fun getBoolean(key: String): Boolean = true
    actual fun getLong(key: String): Long = when (key) {
        RemoteConfigKeys.ADS_INLINE_INSERT_AFTER -> 8L
        RemoteConfigKeys.ADS_INLINE_INTERVAL -> 12L
        RemoteConfigKeys.ADS_INLINE_MAX_COUNT -> 3L
        else -> 0L
    }
}
