package pl.cuyer.rusthub.util

import com.google.android.libraries.ads.mobile.sdk.common.Ad
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import io.github.aakira.napier.Napier
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

private const val TAG = "ads_diag_revenue"

/**
 * Turns the SDK's paid-event callback into the analytics event Google
 * Analytics sums as ad revenue. Every format's event callback calls this from
 * `onAdPaid`; the next-gen SDK reports revenue nowhere else.
 */
fun AppAnalytics.logAdPaid(ad: Ad, responseInfo: ResponseInfo?, adFormat: String, value: AdValue) {
    val event = AnalyticsEvent.AdImpression(
        adFormat = adFormat,
        adUnitId = ad.adUnitId,
        adSource = responseInfo?.loadedAdSourceResponseInfo?.name,
        valueMicros = value.valueMicros,
        currencyCode = value.currencyCode,
        precision = value.precisionType.name,
    )
    Napier.d(
        tag = TAG,
        message = "ad_impression: format=$adFormat unit=${ad.adUnitId} " +
            "source=${event.adSource} micros=${value.valueMicros} ${value.currencyCode} " +
            "precision=${value.precisionType}",
    )
    log(event)
}
