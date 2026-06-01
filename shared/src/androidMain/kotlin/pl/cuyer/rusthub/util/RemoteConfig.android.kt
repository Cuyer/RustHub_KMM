package pl.cuyer.rusthub.util

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_AD_REMOTE_POLICY_JSON
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual class RemoteConfig actual constructor() {
    private val config = AndroidEnvironmentConfigHolder.getConfigOrNull()
    private val vkAuthEnabledInEnvironment = config?.vkAuthEnabled == true

    private val remoteConfig = FirebaseRemoteConfig.getInstance().apply {
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(3600)
            .build()
        setConfigSettingsAsync(settings)
        setDefaultsAsync(
            mapOf(
                RemoteConfigKeys.GOOGLE_AUTH_ENABLED to true,
                RemoteConfigKeys.VK_AUTH_ENABLED to false,
                RemoteConfigKeys.FEATURE_SUBSCRIPTION_ENABLED to true,
                RemoteConfigKeys.FEATURE_ADS_ENABLED to true,
                RemoteConfigKeys.ADS_SERVER_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_ITEM_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_MONUMENT_LIST_ENABLED to true,
                RemoteConfigKeys.ADS_SERVER_DETAILS_ENABLED to true,
                RemoteConfigKeys.ADS_ITEM_DETAILS_ENABLED to true,
                RemoteConfigKeys.ADS_MONUMENT_DETAILS_ENABLED to true,
                RemoteConfigKeys.ADS_POLICY_JSON to DEFAULT_AD_REMOTE_POLICY_JSON,
            )
        )
        fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d("RemoteConfig", "fetchAndActivate succeeded on init")
            } else {
                Log.w("RemoteConfig", "fetchAndActivate failed on init", task.exception)
            }
        }
    }

    actual suspend fun fetchAndActivate(): Boolean {
        return runCatching { remoteConfig.fetchAndActivate().await() }.getOrDefault(false)
    }

    actual fun getBoolean(key: String): Boolean {
        val remoteValue = remoteConfig.getBoolean(key)
        return when (key) {
            RemoteConfigKeys.VK_AUTH_ENABLED -> vkAuthEnabledInEnvironment && remoteValue
            else -> remoteValue
        }
    }
    actual fun getLong(key: String): Long = remoteConfig.getLong(key)
    actual fun getString(key: String): String = remoteConfig.getString(key)
}
