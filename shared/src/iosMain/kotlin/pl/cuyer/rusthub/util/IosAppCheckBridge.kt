package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.util.IosAppCheckBridge.configure
import pl.cuyer.rusthub.util.IosAppCheckBridge.fetchToken


/**
 * Bridge between the Swift FirebaseAppCheck SDK and the shared
 * [AppCheckTokenProvider]. Mirrors the [CrashReporter] pattern: Swift
 * configures a callback at app launch and the shared module invokes it.
 *
 * The Swift side is expected to call:
 * ```
 * IosAppCheckBridge.shared.configure { forceRefresh, completion in
 *     AppCheck.appCheck().token(forcingRefresh: forceRefresh) { token, error in
 *         completion(token?.token, error?.localizedDescription)
 *     }
 * }
 * ```
 *
 * If [configure] is never called, [fetchToken] returns `null` (matching the
 * pre-bridge stub behaviour).
 */
object IosAppCheckBridge {
    private var fetcher: ((Boolean, (String?, String?) -> Unit) -> Unit)? = null

    fun configure(fetcher: (Boolean, (String?, String?) -> Unit) -> Unit) {
        this.fetcher = fetcher
    }

    internal fun fetchToken(
        forceRefresh: Boolean,
        completion: (String?, String?) -> Unit,
    ) {
        val current = fetcher
        if (current == null) {
            completion(null, "AppCheck bridge not configured")
            return
        }
        current(forceRefresh, completion)
    }

    internal val isConfigured: Boolean get() = fetcher != null
}
