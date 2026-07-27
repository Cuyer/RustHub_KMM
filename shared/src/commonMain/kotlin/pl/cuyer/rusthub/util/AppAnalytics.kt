package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

/**
 * Product analytics sink. Every event is declared in [AnalyticsEvent]; this
 * type only routes them to the platform backend.
 *
 * Replaces the former `MonetizationAnalytics`, which exposed one method per
 * event and covered only subscription and rewarded-ad flows.
 */
expect class AppAnalytics() {
    fun log(event: AnalyticsEvent)
}
