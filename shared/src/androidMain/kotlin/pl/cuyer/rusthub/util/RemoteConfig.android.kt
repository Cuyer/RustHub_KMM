package pl.cuyer.rusthub.util

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.tasks.await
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
                RemoteConfigKeys.ADS_BANNER_ENABLED to true,
                // On by default on both platforms (owner, 2026-12-15); the console decides.
                RemoteConfigKeys.ADS_FARMING_RESULT_ENABLED to true,
                RemoteConfigKeys.ADS_FARMING_MIN_INTERVAL_MINUTES to
                    InterstitialPacingPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
                RemoteConfigKeys.ADS_FARMING_MAX_PER_DAY to
                    InterstitialPacingPolicy.DEFAULT_MAX_PER_DAY,
                RemoteConfigKeys.ADS_FARMING_FREE_SOLVES to
                    InterstitialPacingPolicy.DEFAULT_FREE_SESSIONS,
                // The planner's interstitial, on by default like Farming's (owner, 2026-12-15).
                RemoteConfigKeys.ADS_ELECTRICITY_ENABLED to true,
                RemoteConfigKeys.ADS_ELECTRICITY_MIN_INTERVAL_MINUTES to
                    InterstitialPacingPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
                RemoteConfigKeys.ADS_ELECTRICITY_MAX_PER_DAY to
                    InterstitialPacingPolicy.DEFAULT_MAX_PER_DAY,
                RemoteConfigKeys.ADS_ELECTRICITY_FREE_SESSIONS to
                    InterstitialPacingPolicy.DEFAULT_FREE_SESSIONS,
                RemoteConfigKeys.ADS_REVENUE_EVENTS_ENABLED to true,
                RemoteConfigKeys.CONSOLE_SERVERS_ENABLED to true,
                // On in every build since the planner's release (owner, 2026-12-16); the
                // console can still turn it off.
                RemoteConfigKeys.ELECTRICITY_PLANNER_ENABLED to true,
                // Off until the owner has built the reference industrial circuits in game.
                RemoteConfigKeys.ELECTRICITY_INDUSTRIAL_ENABLED to false,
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
