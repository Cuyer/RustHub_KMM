package pl.cuyer.rusthub.util

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

actual class AppAnalytics actual constructor() : KoinComponent {
    private val firebaseAnalytics: FirebaseAnalytics
        get() = get()

    actual fun log(event: AnalyticsEvent) {
        firebaseAnalytics.logEvent(event.name, event.params.toAnalyticsBundle())
    }
}

/**
 * Event parameters as the [Bundle] `FirebaseAnalytics.logEvent` takes. Shared with the FCM
 * service, which logs `push_received` without waiting for Koin, so both paths send the same
 * parameter types.
 */
internal fun Map<String, Any>.toAnalyticsBundle(): Bundle? {
    if (isEmpty()) return null
    val maxLength = AnalyticsEvent.MAX_PARAM_VALUE_LENGTH
    return Bundle().apply {
        forEach { (key, value) ->
            when (value) {
                is String -> putString(key, value.take(maxLength))
                is Boolean -> putLong(key, if (value) 1L else 0L)
                is Int -> putLong(key, value.toLong())
                is Long -> putLong(key, value)
                is Double -> putDouble(key, value)
                else -> putString(key, value.toString().take(maxLength))
            }
        }
    }
}
