package pl.cuyer.rusthub.android.ads

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.R
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

private data class NativeAdDetailViews(
    val cardView: CardView,
    val nativeAdView: NativeAdView,
    val attributionView: TextView,
    val mediaView: MediaView,
    val iconView: ImageView?,
    val headlineView: TextView,
    val advertiserView: TextView,
    val ratingView: TextView,
    val bodyView: TextView,
    val storeView: TextView,
    val priceView: TextView,
    val callToActionView: TextView,
)

@Composable
fun NativeAdDetailCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    adId: String?,
) {
    val nativeAd = ad ?: return
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    DisposableEffect(lifecycleOwner, adId) {
        val observer = LifecycleEventObserver { _, event ->
            val mediaContent = nativeAd.mediaContent
            val videoController = mediaContent?.videoController
            // `hasVideoContent` is a property in the next-gen MediaContent.
            if (mediaContent == null || !mediaContent.hasVideoContent || videoController == null) {
                return@LifecycleEventObserver
            }
            when (event) {
                Lifecycle.Event.ON_START -> videoController.play()
                Lifecycle.Event.ON_STOP -> videoController.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            nativeAd.mediaContent?.videoController?.pause()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val palette = NativeAdPalette(
        cardBackground = colorScheme.surfaceContainer,
        primaryText = colorScheme.onSurface,
        secondaryText = colorScheme.onSurfaceVariant,
        attributionBackground = colorScheme.secondaryContainer,
        attributionText = colorScheme.onSecondaryContainer,
        ctaBackground = colorScheme.primary,
        ctaText = colorScheme.onPrimary,
    )

    AndroidView(
        modifier = modifier,
        factory = {
            LayoutInflater.from(context).inflate(
                R.layout.native_ad_detail_card,
                FrameLayout(context),
                false,
            ).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                tag = bindDetailViews()
            }
        },
        update = { root: View ->
            val views = root.tag as? NativeAdDetailViews
                ?: root.bindDetailViews().also { root.tag = it }
            views.bind(nativeAd, palette, context)
        },
    )
}

private fun View.bindDetailViews(): NativeAdDetailViews {
    val cardView = this as CardView
    val nativeAdView = findViewById<NativeAdView>(R.id.native_ad_view)

    return NativeAdDetailViews(
        cardView = cardView,
        nativeAdView = nativeAdView,
        attributionView = findViewById(R.id.ad_attribution),
        mediaView = findViewById(R.id.ad_media),
        iconView = findViewById(R.id.ad_icon),
        headlineView = findViewById(R.id.ad_headline),
        advertiserView = findViewById(R.id.ad_advertiser),
        ratingView = findViewById(R.id.ad_star_rating),
        bodyView = findViewById(R.id.ad_body),
        storeView = findViewById(R.id.ad_store),
        priceView = findViewById(R.id.ad_price),
        callToActionView = findViewById(R.id.ad_call_to_action),
    )
}

private fun NativeAdDetailViews.bind(
    nativeAd: NativeAdWrapper,
    palette: NativeAdPalette,
    context: Context
) {
    val adLabel = context.getString(SharedRes.strings.ad_label.resourceId)
    val ratedText = nativeAd.starRating?.let { rating ->
        context.getString(SharedRes.strings.rated.resourceId, rating)
    }
    cardView.setCardBackgroundColor(palette.cardBackground.toArgb())

    listOf(headlineView, bodyView, callToActionView).forEach { it.setTextColor(palette.primaryText.toArgb()) }
    listOf(advertiserView, ratingView, storeView, priceView).forEach {
        it.setTextColor(palette.secondaryText.toArgb())
    }

    attributionView.text = adLabel
    attributionView.setTextColor(palette.attributionText.toArgb())
    attributionView.backgroundTintList = ColorStateList.valueOf(palette.attributionBackground.toArgb())

    callToActionView.backgroundTintList = ColorStateList.valueOf(palette.ctaBackground.toArgb())
    callToActionView.setTextColor(palette.ctaText.toArgb())

    iconView?.isVisible = nativeAd.icon != null
    iconView?.setImageDrawable(nativeAd.icon?.drawable)

    bindText(headlineView, nativeAd.headline)
    bindText(advertiserView, nativeAd.advertiser)
    bindText(ratingView, ratedText)
    bindText(bodyView, nativeAd.body)
    bindText(storeView, nativeAd.store)
    bindText(priceView, nativeAd.price)
    bindText(callToActionView, nativeAd.callToAction)

    nativeAdView.iconView = iconView.takeIf { it?.isVisible == true }
    nativeAdView.headlineView = headlineView.takeIf { it.isVisible }
    nativeAdView.advertiserView = advertiserView.takeIf { it.isVisible }
    nativeAdView.starRatingView = ratingView.takeIf { it.isVisible }
    nativeAdView.bodyView = bodyView.takeIf { it.isVisible }
    nativeAdView.storeView = storeView.takeIf { it.isVisible }
    nativeAdView.priceView = priceView.takeIf { it.isVisible }
    nativeAdView.callToActionView = callToActionView.takeIf { it.isVisible }

    // MediaView binding. `registerNativeAd(nativeAd, mediaView)` should bind
    // MediaContent automatically, but mediation responses sometimes don't
    // propagate it to the compat layer in time for the first frame, so we
    // also assign `mediaContent` explicitly. When the ad has no media at all
    // (some mediation responses, including bidding/native fallbacks), we
    // collapse the MediaView so we don't reserve empty space — this fixes
    // the "card with a blank rectangle where the video should be" symptom.
    val mediaContent = nativeAd.mediaContent
    val hasMedia = mediaContent != null &&
        (mediaContent.hasVideoContent || mediaContent.mainImage != null)
    mediaView.isVisible = hasMedia
    if (hasMedia) {
        mediaView.mediaContent = mediaContent
    }
    nativeAdView.registerNativeAd(nativeAd.nativeAd, mediaView.takeIf { hasMedia })
}

private fun bindText(textView: TextView, value: String?) {
    textView.isVisible = !value.isNullOrBlank()
    textView.text = value.orEmpty()
}
