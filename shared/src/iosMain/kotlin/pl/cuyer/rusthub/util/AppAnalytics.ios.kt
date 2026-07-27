package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

/**
 * iOS analytics sink.
 *
 * `:shared` declares no CocoaPods dependencies, so Firebase is not reachable
 * from Kotlin here. The Swift host owns the SDK and injects a logging closure
 * at startup, mirroring [CrashReporter].
 *
 * Until [configure] is called every event is dropped silently — the same
 * behaviour as the previous no-op actual, so nothing regresses if the host
 * forgets to wire it.
 */
actual class AppAnalytics actual constructor() {

    actual fun log(event: AnalyticsEvent) {
        bridge?.logEvent?.invoke(event.name, event.params)
    }

    companion object {
        private var bridge: AnalyticsBridge? = null

        /**
         * Called once from `iOSApp.init`, after `FirebaseApp.configure()`.
         *
         * @param logEvent receives the event name and its parameters. Values
         *   are `String`, `Boolean`, `Int`, `Long` or `Double`; the Swift side
         *   is responsible for mapping them onto Firebase's `Analytics.logEvent`.
         */
        fun configure(logEvent: (String, Map<String, Any>) -> Unit) {
            bridge = AnalyticsBridge(logEvent = logEvent)
        }
    }
}

private data class AnalyticsBridge(
    val logEvent: (String, Map<String, Any>) -> Unit,
)
