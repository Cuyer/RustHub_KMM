package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import pl.cuyer.rusthub.domain.model.NotificationDeepLink

/**
 * Swift half of the iOS deep-link path: `iOSApp.onOpenURL` hands every URL the
 * system delivers to [handle], and `RustHubRoot` passes [pending] to
 * `NavigationRoot` as its `deepLinks` flow.
 *
 * This is the piece iOS never had. Android has carried a `rusthub://open`
 * intent-filter and `MainActivity.consumeDeepLink` since the deep links were
 * built; on iOS the scheme was not registered, no URL ever reached the app, and
 * `RustHubRoot` called `NavigationRoot` without a `deepLinks` argument - so it
 * defaulted to a fresh `MutableStateFlow(null)` that nothing could ever write
 * to. Three gaps, all silent, and any one of them on its own is enough to make
 * a link do nothing at all.
 *
 * A `MutableStateFlow` rather than a channel, matching `MainActivity`: a link
 * that arrives during a cold start - which is the normal case, since tapping
 * the link is what launches the app - is held until `NavigationRoot` first
 * collects. The consumer nulls it back out, so it is delivered exactly once.
 */
object IosDeepLinkBridge {

    /** Passed to `NavigationRoot(deepLinks = ...)`; consumed there. */
    val pending = MutableStateFlow<NotificationDeepLink?>(null)

    /**
     * @return true when the URL was ours. False means the caller should keep
     * offering it to whatever else handles URLs - today the Google sign-in
     * callback, which shares this entry point.
     *
     * Ours-but-unrecognised still returns true and queues nothing: the app has
     * already been brought to the foreground by the time this runs, so a link
     * that only means "open the app" needs no destination, and claiming it
     * keeps our scheme away from a handler that has no business seeing it.
     */
    fun handle(urlString: String): Boolean {
        val components = NSURLComponents.componentsWithString(urlString) ?: return false
        if (!components.scheme.equals(NotificationDeepLink.SCHEME, ignoreCase = true)) return false
        if (!components.host.equals(NotificationDeepLink.HOST, ignoreCase = true)) return true

        val queryItems = components.queryItems.orEmpty().filterIsInstance<NSURLQueryItem>()
        // `path` is percent-decoded (`percentEncodedPath` is the raw one), which
        // is what fromPathSegments documents itself as taking.
        val segments = components.path?.split('/')?.filter { it.isNotBlank() }.orEmpty()

        NotificationDeepLink.fromPathSegments(
            segments = segments,
            name = queryItems
                .firstOrNull { it.name == NotificationDeepLink.QUERY_NAME }
                ?.value,
        )?.let { pending.value = it }

        return true
    }
}
