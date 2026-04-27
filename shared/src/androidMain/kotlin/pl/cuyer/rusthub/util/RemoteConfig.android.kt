package pl.cuyer.rusthub.util

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

actual class RemoteConfig actual constructor() {
    private val remoteConfig = FirebaseRemoteConfig.getInstance().apply {
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(3600)
            .build()
        setConfigSettingsAsync(settings)
        setDefaultsAsync(
            mapOf(
                RemoteConfigKeys.GOOGLE_AUTH_ENABLED to true,
                RemoteConfigKeys.FEATURE_SUBSCRIPTION_ENABLED to true,
                RemoteConfigKeys.FEATURE_ADS_ENABLED to true,
                RemoteConfigKeys.ADS_SERVER_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_ITEM_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_MONUMENT_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_ITEM_DETAILS_ENABLED to true,
                RemoteConfigKeys.ADS_MONUMENT_DETAILS_ENABLED to true,
                RemoteConfigKeys.ADS_INLINE_INSERT_AFTER to 8L,
                RemoteConfigKeys.ADS_INLINE_INTERVAL to 12L,
                RemoteConfigKeys.ADS_INLINE_MAX_COUNT to 3L,
            )
        )
        fetchAndActivate()
    }

    actual fun getBoolean(key: String): Boolean = remoteConfig.getBoolean(key)
    actual fun getLong(key: String): Long = remoteConfig.getLong(key)
}
