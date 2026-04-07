package pl.cuyer.rusthub.util

actual class RemoteConfig actual constructor() {
    actual fun getBoolean(key: String): Boolean = true
    actual fun getLong(key: String): Long = when (key) {
        RemoteConfigKeys.ADS_INLINE_INSERT_AFTER -> 5L
        else -> 0L
    }
}
