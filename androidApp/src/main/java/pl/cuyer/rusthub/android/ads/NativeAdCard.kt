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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.isVisible
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import pl.cuyer.rusthub.android.R
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

private data class NativeAdCardViews(
    val cardView: CardView,
    val nativeAdView: NativeAdView,
    val attributionView: TextView,
    val iconView: ImageView?,
    val headlineView: TextView,
    val ratingView: TextView,
    val advertiserView: TextView,
    val bodyView: TextView,
    val priceView: TextView,
    val storeView: TextView,
    val callToActionView: TextView,
)

data class NativeAdPalette(
    val cardBackground: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val attributionBackground: Color,
    val attributionText: Color,
    val ctaBackground: Color,
    val ctaText: Color,
)

@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    isLoading: Boolean = false,
) {
    if (ad == null) {
        if (isLoading) {
            NativeAdLoadingCard(modifier = modifier)
        }
        return
    }

    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    val palette = NativeAdPalette(
        cardBackground = colorScheme.surfaceContainerLow,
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
                R.layout.native_ad_card,
                FrameLayout(context),
                false,
            ).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                tag = bindCardViews()
            }
        },
        update = { root: View ->
            val views = root.tag as? NativeAdCardViews
                ?: root.bindCardViews().also { root.tag = it }
            views.bind(
                nativeAd = ad,
                palette = palette,
                context = context,
            )
        },
    )
}

private fun View.bindCardViews(): NativeAdCardViews {
    val cardView = this as CardView
    val nativeAdView = findViewById<NativeAdView>(R.id.native_ad_view)

    return NativeAdCardViews(
        cardView = cardView,
        nativeAdView = nativeAdView,
        attributionView = findViewById(R.id.ad_attribution),
        iconView = findViewById(R.id.ad_icon),
        headlineView = findViewById(R.id.ad_headline),
        ratingView = findViewById(R.id.ad_star_rating),
        advertiserView = findViewById(R.id.ad_advertiser),
        bodyView = findViewById(R.id.ad_body),
        priceView = findViewById(R.id.ad_price),
        storeView = findViewById(R.id.ad_store),
        callToActionView = findViewById(R.id.ad_call_to_action),
    )
}

private fun NativeAdCardViews.bind(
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
    listOf(ratingView, advertiserView, priceView, storeView).forEach {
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
    bindText(ratingView, ratedText)
    bindText(advertiserView, nativeAd.advertiser)
    bindText(bodyView, nativeAd.body)
    bindText(priceView, nativeAd.price)
    bindText(storeView, nativeAd.store)
    bindText(callToActionView, nativeAd.callToAction)

    // Register asset sub-views so the next-gen SDK can wire clicks /
    // impressions and AdChoices automatically. NativeAdView resolves the
    // associated NativeAd through the loader callback that produced it; no
    // explicit setNativeAd(...) call is required.
    nativeAdView.iconView = iconView.takeIf { it?.isVisible == true }
    nativeAdView.headlineView = headlineView.takeIf { it.isVisible }
    nativeAdView.starRatingView = ratingView.takeIf { it.isVisible }
    nativeAdView.advertiserView = advertiserView.takeIf { it.isVisible }
    nativeAdView.bodyView = bodyView.takeIf { it.isVisible }
    nativeAdView.priceView = priceView.takeIf { it.isVisible }
    nativeAdView.storeView = storeView.takeIf { it.isVisible }
    nativeAdView.callToActionView = callToActionView.takeIf { it.isVisible }
    nativeAdView.registerNativeAd(nativeAd.nativeAd, null)
}

private fun bindText(textView: TextView, value: String?) {
    textView.isVisible = !value.isNullOrBlank()
    textView.text = value.orEmpty()
}

@Composable
private fun NativeAdLoadingCard(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.small,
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
                        .shimmer(),
                )
                Spacer(modifier = Modifier.size(24.dp))
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shimmer(),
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
            .shimmer(),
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
            .shimmer(),
    )
}