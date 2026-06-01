package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.ads.DEFAULT_AD_REMOTE_POLICY_JSON

actual class RemoteConfig actual constructor() {
    actual suspend fun fetchAndActivate(): Boolean = false

    actual fun getBoolean(key: String): Boolean = when (key) {
        RemoteConfigKeys.VK_AUTH_ENABLED -> false
        else -> true
    }
    actual fun getLong(key: String): Long = 0L
    actual fun getString(key: String): String = when (key) {
        RemoteConfigKeys.ADS_POLICY_JSON -> DEFAULT_AD_REMOTE_POLICY_JSON
        else -> ""
    }
}
