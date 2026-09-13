package pl.cuyer.rusthub.util

actual class RemoteConfig actual constructor() {
    actual suspend fun fetchAndActivate(): Boolean = false

    actual fun getBoolean(key: String): Boolean = when (key) {
        RemoteConfigKeys.VK_AUTH_ENABLED -> false
        // The classic Mobile Ads SDK plus the AdMob-Firebase link already
        // report iOS ad revenue; logging `ad_impression` here too would double it.
        RemoteConfigKeys.ADS_REVENUE_EVENTS_ENABLED -> false
        else -> true
    }
    actual fun getLong(key: String): Long = 0L
    actual fun getString(key: String): String = ""
}
