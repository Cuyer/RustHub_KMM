package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * iOS Remote Config, backed by FirebaseRemoteConfig.
 *
 * `:shared` declares no CocoaPods dependencies, so Firebase is not reachable
 * from Kotlin here. The Swift host owns the SDK and injects closures at
 * startup (RemoteConfigBridge.swift), mirroring [AppAnalytics].
 *
 * Behaves like the Android actual: the in-app defaults are set and one
 * fetch-and-activate starts when Koin first resolves this singleton, and reads
 * are synchronous, returning the activated value or the default.
 *
 * Until [configure] is called every read returns the in-app default, so
 * nothing changes if the host forgets to wire it.
 */
actual class RemoteConfig actual constructor() {

    init {
        bridge?.let { host ->
            host.setDefaults(IN_APP_DEFAULTS.mapValues { (_, value) -> value.toString() })
            host.fetchAndActivate { activated, error ->
                if (error == null) {
                    Napier.d(tag = TAG, message = "fetchAndActivate on init: activated=$activated")
                } else {
                    Napier.w(tag = TAG, message = "fetchAndActivate failed on init: $error")
                }
            }
        }
    }

    actual suspend fun fetchAndActivate(): Boolean {
        val host = bridge ?: return false
        return suspendCancellableCoroutine { continuation ->
            host.fetchAndActivate { activated, _ ->
                if (continuation.isActive) continuation.resume(activated)
            }
        }
    }

    actual fun getBoolean(key: String): Boolean =
        bridge?.getBoolean?.invoke(key) ?: IN_APP_DEFAULTS[key] as? Boolean ?: false

    actual fun getLong(key: String): Long =
        bridge?.getLong?.invoke(key) ?: IN_APP_DEFAULTS[key] as? Long ?: 0L

    actual fun getString(key: String): String = bridge?.getString?.invoke(key) ?: ""

    companion object {
        private const val TAG = "RemoteConfig"

        /** Each [RemoteConfigKeys] parameter's value while the console has none. None today. */
        private val IN_APP_DEFAULTS: Map<String, Any> = emptyMap()

        private var bridge: RemoteConfigBridge? = null

        /**
         * Called once from `iOSApp.init`, after `FirebaseApp.configure()` and
         * before `doInitKoin`.
         *
         * @param setDefaults receives the in-app defaults as strings, the form
         *   Firebase keeps defaults in on both platforms.
         * @param fetchAndActivate fetches, activates, then reports whether that
         *   changed the active values, plus an error description on failure.
         * @param getBoolean reads the active value, or the default when the
         *   console has none; `getLong` and `getString` do the same.
         */
        fun configure(
            setDefaults: (Map<String, String>) -> Unit,
            fetchAndActivate: (completion: (Boolean, String?) -> Unit) -> Unit,
            getBoolean: (String) -> Boolean,
            getLong: (String) -> Long,
            getString: (String) -> String,
        ) {
            bridge = RemoteConfigBridge(
                setDefaults = setDefaults,
                fetchAndActivate = fetchAndActivate,
                getBoolean = getBoolean,
                getLong = getLong,
                getString = getString,
            )
        }
    }
}

private class RemoteConfigBridge(
    val setDefaults: (Map<String, String>) -> Unit,
    val fetchAndActivate: ((Boolean, String?) -> Unit) -> Unit,
    val getBoolean: (String) -> Boolean,
    val getLong: (String) -> Long,
    val getString: (String) -> String,
)
