package pl.cuyer.rusthub.util

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.tasks.await

actual class RemoteConfig actual constructor() {

    private val remoteConfig = FirebaseRemoteConfig.getInstance().apply {
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(3600)
            .build()
        setConfigSettingsAsync(settings)
        setDefaultsAsync(IN_APP_DEFAULTS)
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

    actual fun getBoolean(key: String): Boolean = remoteConfig.getBoolean(key)
    actual fun getLong(key: String): Long = remoteConfig.getLong(key)
    actual fun getString(key: String): String = remoteConfig.getString(key)

    private companion object {
        /** Each [RemoteConfigKeys] parameter's value while the console has none. None today. */
        val IN_APP_DEFAULTS: Map<String, Any> = emptyMap()
    }
}
