package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable
import com.google.android.gms.ads.MediaContent
import com.google.android.gms.ads.nativead.NativeAd

/**
 * Android wrapper around the legacy GMS Google Mobile Ads [NativeAd].
 * The shared layer only sees this wrapper, so SDK types stay platform-local.
 */
@Immutable
actual class NativeAdWrapper(
    val nativeAd: NativeAd,
) {
    val headline: String?
        get() = nativeAd.headline

    val body: String?
        get() = nativeAd.body

    val advertiser: String?
        get() = nativeAd.advertiser

    val starRating: Double?
        get() = nativeAd.starRating

    val price: String?
        get() = nativeAd.price

    val store: String?
        get() = nativeAd.store

    val callToAction: String?
        get() = nativeAd.callToAction

    val icon
        get() = nativeAd.icon

    val mediaContent: MediaContent?
        get() = nativeAd.mediaContent

    fun destroy() {
        nativeAd.destroy()
    }
}
