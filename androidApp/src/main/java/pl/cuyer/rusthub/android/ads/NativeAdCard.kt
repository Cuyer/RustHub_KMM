package pl.cuyer.rusthub.android.ads

import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.material.card.MaterialCardView
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.R
import pl.cuyer.rusthub.android.designsystem.shimmer
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    isLoading: Boolean = false,
    mediaHeight: Dp = 180.dp
) {
    val nativeAd = ad
    if (nativeAd == null) {
        if (isLoading) {
            NativeAdLoadingCard(
                modifier = modifier,
                mediaHeight = mediaHeight,
            )
        }
        return
    }

    val adLabel = stringResource(SharedRes.strings.ad_label.resourceId)
    val ratedText = nativeAd.starRating?.let { rating ->
        stringResource(SharedRes.strings.rated.resourceId, rating)
    }
    val mediaHeightPx = with(LocalDensity.current) { mediaHeight.roundToPx() }
    val cardContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
    val cardContentColor = MaterialTheme.colorScheme.onSurface.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            val inflater = LayoutInflater.from(viewContext)
            val root = inflater.inflate(R.layout.native_ad_card, null, false) as MaterialCardView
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
            view.setCardBackgroundColor(cardContainerColor)
            val holder = view.tag as NativeAdViewHolder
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

@Composable
private fun NativeAdLoadingCard(
    modifier: Modifier = Modifier,
    mediaHeight: Dp,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(20.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .shimmer()
                )
                Spacer(modifier = Modifier.size(24.dp))
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .shimmer()
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaceholderLine(widthFraction = 0.7f, height = 18.dp)
                    PlaceholderLine(widthFraction = 0.4f, height = 14.dp)
                    PlaceholderLine(widthFraction = 0.5f, height = 14.dp)
                }
            }

            PlaceholderLine(widthFraction = 1f, height = 14.dp)
            PlaceholderLine(widthFraction = 0.8f, height = 14.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mediaHeight)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .shimmer()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                PlaceholderBox(width = 44.dp, height = 16.dp)
                Spacer(modifier = Modifier.width(8.dp))
                PlaceholderBox(width = 44.dp, height = 16.dp)
                Spacer(modifier = Modifier.width(8.dp))
                PlaceholderBox(width = 96.dp, height = 36.dp)
            }
        }
    }
}

@Composable
private fun PlaceholderLine(
    widthFraction: Float,
    height: Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .shimmer()
    )
}

@Composable
private fun PlaceholderBox(
    width: Dp,
    height: Dp,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .shimmer()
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
