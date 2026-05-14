package pl.cuyer.rusthub.android.ads

import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer

@Composable
fun NativeAdDetailCard(
    modifier: Modifier = Modifier,
    nativeAd: NativeAd?,
    adId: String?,
    isLoading: Boolean = false,
    hasFailed: Boolean = false,
    bannerAdUnitId: String = "",
    /** Called when the user taps the close/X button. Null hides the button. */
    onDismissClick: (() -> Unit)? = null,
) {
    if (nativeAd == null) {
        when {
            isLoading -> NativeAdDetailLoadingCard(modifier = modifier)
            hasFailed -> BannerAdFallbackCard(
                adUnitId = bannerAdUnitId,
                modifier = modifier,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                shadowElevation = 1.dp,
                tonalElevation = 0.dp,
            )
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    val mediaContent = nativeAd.mediaContent

    // Obserwacja cyklu życia do obsługi odtwarzania wideo.
    // adId is a great key here. If the ad slot gets a new ad, this resets.
    DisposableEffect(lifecycleOwner, adId) {
        val observer = LifecycleEventObserver { _, event ->
            val mediaContent = nativeAd.mediaContent
            val videoController = mediaContent.videoController

            if (!mediaContent.hasVideoContent || videoController == null) {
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
            // Safely pause on dispose to prevent audio leaks when scrolled off-screen
            nativeAd.mediaContent.videoController?.pause()
        }
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 1.dp,
        tonalElevation = 0.dp,
        shape = MaterialTheme.shapes.medium,
    ) {
        NativeAdView(nativeAd = nativeAd) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Górny wiersz: Plakietka "Reklama" + opcjonalny przycisk X
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NativeAdAttribution(
                        text = stringResource(id = SharedRes.strings.ad_label.resourceId),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (onDismissClick != null) {
                        IconButton(
                            onClick = onDismissClick,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(
                                    SharedRes.strings.remove_ads_for_duration_button.resourceId,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 2. Wiersz nagłówkowy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (nativeAd.icon != null) {
                        NativeAdIconView(modifier = Modifier.size(56.dp)) {
                            AsyncImage(
                                model = nativeAd.icon?.drawable,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val headline = nativeAd.headline
                        if (!headline.isNullOrBlank()) {
                            NativeAdHeadlineView {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val starRating = nativeAd.starRating
                            val advertiser = nativeAd.advertiser

                            if (starRating != null && starRating > 0.0) {
                                val ratingText = remember(starRating) {
                                    String.format(java.util.Locale.getDefault(), "%.1f", starRating)
                                }
                                NativeAdStarRatingView {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = MaterialTheme.shapes.extraSmall,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = 8.dp,
                                                    vertical = 4.dp,
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = ratingText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme
                                                        .onSecondaryContainer
                                                )
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme
                                                        .onSecondaryContainer,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (!advertiser.isNullOrBlank()) {
                                NativeAdAdvertiserView {
                                    Text(
                                        text = advertiser,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. MediaView
                // FIX: `mediaContent` is now a key. When a new ad loads into this reused row,
                // the aspect ratio is guaranteed to recalculate accurately.
                val mediaAspectRatio = remember(mediaContent) {
                    val rawAspect = mediaContent.aspectRatio
                    if (rawAspect.isFinite() && rawAspect > 0f) {
                        rawAspect
                    } else {
                        16f / 9f
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val mediaHeight = remember(maxWidth, mediaAspectRatio) {
                        if (maxWidth.value.isFinite() && maxWidth.value > 0f) {
                            (maxWidth / mediaAspectRatio).coerceIn(150.dp, 220.dp)
                        } else {
                            180.dp
                        }
                    }

                    NativeAdMediaView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(mediaHeight),
                        scaleType = ImageView.ScaleType.FIT_CENTER,
                    )
                }

                // 4. Opis reklamy (Body)
                val bodyText = nativeAd.body
                if (!bodyText.isNullOrBlank()) {
                    NativeAdBodyView {
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 5. Stopka: Cena, Sklep, CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val price = nativeAd.price
                    val store = nativeAd.store
                    val cta = nativeAd.callToAction

                    if (!price.isNullOrBlank()) {
                        NativeAdPriceView {
                            Text(
                                text = price,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (!store.isNullOrBlank()) {
                        NativeAdStoreView {
                            Text(
                                text = store,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    if (!cta.isNullOrBlank()) {
                        NativeAdCallToActionText(text = cta)
                    }
                }
            }
        }
    }
}


@Composable
private fun NativeAdDetailLoadingCard(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 1.dp,
        tonalElevation = 0.dp,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. "Reklama" badge placeholder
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

            // 2. Header row: icon + title + rating
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .shimmer(),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlaceholderLine(widthFraction = 0.7f, height = 22.dp)
                    PlaceholderLine(widthFraction = 0.4f, height = 14.dp)
                }
            }

            // 3. Media view placeholder (key difference vs NativeAdCard shimmer)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .shimmer(),
            )

            // 4. Body text placeholder
            PlaceholderLine(widthFraction = 1f, height = 16.dp)
            PlaceholderLine(widthFraction = 0.85f, height = 16.dp)

            // 5. Footer: price/store/CTA placeholders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaceholderBox(width = 48.dp, height = 18.dp)
                Spacer(modifier = Modifier.width(8.dp))
                PlaceholderBox(width = 48.dp, height = 18.dp)
                Spacer(modifier = Modifier.width(12.dp))
                PlaceholderBox(width = 112.dp, height = 40.dp)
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
