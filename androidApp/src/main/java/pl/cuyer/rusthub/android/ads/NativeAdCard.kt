package pl.cuyer.rusthub.android.ads

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAdView
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.R
import pl.cuyer.rusthub.android.util.composeUtil.stringResource
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    mediaHeight: Dp = 180.dp
) {
    val nativeAd = ad ?: return
    val adLabel = stringResource(SharedRes.strings.ad_label)
    val ratedText = nativeAd.starRating?.let { rating ->
        stringResource(SharedRes.strings.rated, rating)
    }
    val mediaHeightPx = with(LocalDensity.current) { mediaHeight.roundToPx() }
    val cardContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
    val cardContentColor = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            val inflater = LayoutInflater.from(viewContext)
            val root = inflater.inflate(R.layout.native_ad_card, null, false)
            val cardView = root.findViewById<CardView>(R.id.native_ad_card_root)
                ?: (root as? CardView)
            val adView = root.findViewById<NativeAdView>(R.id.native_ad_view)
            val iconView = root.findViewById<ImageView>(R.id.ad_icon)
            val headlineView = root.findViewById<TextView>(R.id.ad_headline)
            val starRatingView = root.findViewById<TextView>(R.id.ad_star_rating)
            val advertiserView = root.findViewById<TextView>(R.id.ad_advertiser)
            val bodyView = root.findViewById<TextView>(R.id.ad_body)
            val mediaView = root.findViewById<MediaView>(R.id.ad_media)
            val priceView = root.findViewById<TextView>(R.id.ad_price)
            val storeView = root.findViewById<TextView>(R.id.ad_store)
            val callToActionView = root.findViewById<TextView>(R.id.ad_call_to_action)
            val attributionView = root.findViewById<TextView>(R.id.ad_attribution)
            adView.iconView = iconView
            adView.headlineView = headlineView
            adView.starRatingView = starRatingView
            adView.advertiserView = advertiserView
            adView.bodyView = bodyView
            adView.mediaView = mediaView
            adView.priceView = priceView
            adView.storeView = storeView
            adView.callToActionView = callToActionView
            cardView?.setCardBackgroundColor(cardContainerColor)
            root.tag = NativeAdViewHolder(
                adView = adView,
                iconView = iconView,
                headlineView = headlineView,
                starRatingView = starRatingView,
                advertiserView = advertiserView,
                bodyView = bodyView,
                mediaView = mediaView,
                priceView = priceView,
                storeView = storeView,
                callToActionView = callToActionView,
                attributionView = attributionView
            )
            root
        },
        update = { view ->
            val cardView = view.findViewById<CardView>(R.id.native_ad_card_root)
                ?: (view as? CardView)
            cardView?.setCardBackgroundColor(cardContainerColor)
            val holder = view.tag as? NativeAdViewHolder ?: return@AndroidView
            holder.headlineView.setTextColor(cardContentColor)
            holder.bodyView.setTextColor(cardContentColor)
            holder.advertiserView.setTextColor(cardContentColor)
            holder.starRatingView.setTextColor(cardContentColor)
            holder.priceView.setTextColor(cardContentColor)
            holder.storeView.setTextColor(cardContentColor)
            holder.callToActionView.setTextColor(cardContentColor)
            holder.attributionView.text = adLabel
            holder.headlineView.bindText(nativeAd.headline)
            holder.bodyView.bindText(nativeAd.body)
            holder.advertiserView.bindText(nativeAd.advertiser)
            holder.starRatingView.bindText(ratedText)
            holder.priceView.bindText(nativeAd.price)
            holder.storeView.bindText(nativeAd.store)
            holder.callToActionView.bindText(nativeAd.callToAction)
            holder.iconView.bindDrawable(nativeAd.icon?.drawable)
            holder.mediaView.layoutParams = holder.mediaView.layoutParams.apply {
                height = mediaHeightPx
            }
            holder.mediaView.visibility = if (nativeAd.mediaContent == null) View.GONE else View.VISIBLE
            holder.mediaView.mediaContent = nativeAd.mediaContent
            holder.adView.iconView = holder.iconView
            holder.adView.headlineView = holder.headlineView
            holder.adView.starRatingView = holder.starRatingView
            holder.adView.advertiserView = holder.advertiserView
            holder.adView.bodyView = holder.bodyView
            holder.adView.mediaView = holder.mediaView
            holder.adView.priceView = holder.priceView
            holder.adView.storeView = holder.storeView
            holder.adView.callToActionView = holder.callToActionView
            holder.adView.setNativeAd(nativeAd)
            holder.adView.tag = nativeAd
        }
    )
}

private fun TextView.bindText(text: String?) {
    this.text = text.orEmpty()
    visibility = if (text.isNullOrBlank()) View.GONE else View.VISIBLE
}

private fun ImageView.bindDrawable(drawable: android.graphics.drawable.Drawable?) {
    setImageDrawable(drawable)
    visibility = if (drawable == null) View.GONE else View.VISIBLE
}

private data class NativeAdViewHolder(
    val adView: NativeAdView,
    val iconView: ImageView,
    val headlineView: TextView,
    val starRatingView: TextView,
    val advertiserView: TextView,
    val bodyView: TextView,
    val mediaView: MediaView,
    val priceView: TextView,
    val storeView: TextView,
    val callToActionView: TextView,
    val attributionView: TextView
)
