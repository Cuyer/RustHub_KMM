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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
fun NativeAdCard(
    modifier: Modifier = Modifier,
    nativeAd: NativeAd?,
    adId: String? = null,
    isLoading: Boolean = false,
    hasFailed: Boolean = false,
    bannerAdUnitId: String = "",
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    /** Called when the user taps the close/X button. Null hides the button. */
    onDismissClick: (() -> Unit)? = null,
) {
    if (nativeAd == null) {
        when {
            isLoading -> NativeAdLoadingCard(
                modifier = modifier,
                containerColor = containerColor,
                shape = shape,
                shadowElevation = shadowElevation,
                tonalElevation = tonalElevation,
            )
            hasFailed -> BannerAdFallbackCard(
                adUnitId = bannerAdUnitId,
                modifier = modifier,
                containerColor = containerColor,
                shape = shape,
                shadowElevation = shadowElevation,
                tonalElevation = tonalElevation,
            )
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val mediaContent = nativeAd.mediaContent

    DisposableEffect(lifecycleOwner, adId, nativeAd) {
        val observer = LifecycleEventObserver { _, event ->
            val currentMediaContent = nativeAd.mediaContent
            val videoController = currentMediaContent.videoController

            if (!currentMediaContent.hasVideoContent || videoController == null) {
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
            nativeAd.mediaContent.videoController?.pause()
        }
    }

    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = shadowElevation,
        tonalElevation = tonalElevation,
        shape = shape,
    ) {
        // Główny wrapper SDK dla natywnej reklamy.
        NativeAdView(nativeAd = nativeAd) {
            // OPTIMIZATION 1: Extract properties once to avoid repeated SDK getter calls
            val icon = nativeAd.icon
            val headline = nativeAd.headline
            val starRating = nativeAd.starRating
            val advertiser = nativeAd.advertiser
            val body = nativeAd.body
            val price = nativeAd.price
            val store = nativeAd.store
            val callToAction = nativeAd.callToAction

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Górny wiersz: plakietka "Reklama" + opcjonalny przycisk X
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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

                // Wiersz główny: Ikona, Nagłówek i Ocena / Reklamodawca
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (icon != null) {
                        NativeAdIconView(modifier = Modifier.size(48.dp)) {
                            // Renderowanie Drawable za pomocą Coil AsyncImage
                            AsyncImage(
                                model = icon.drawable,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!headline.isNullOrBlank()) {
                            NativeAdHeadlineView {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Pokaż ocenę tylko gdy istnieje i jest większa niż 0.
                            if (starRating != null && starRating > 0.0) {
                                // OPTIMIZATION 2: Cache string formatting
                                val ratingText = remember(starRating) {
                                    String.format(java.util.Locale.getDefault(), "%.1f", starRating)
                                }
                                NativeAdStarRatingView {
                                    // Mała etykietka z wartością oceny i ikoną gwiazdki
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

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
                            (maxWidth / mediaAspectRatio).coerceIn(120.dp, 180.dp)
                        } else {
                            150.dp
                        }
                    }

                    NativeAdMediaView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(mediaHeight)
                            .clipToBounds(),
                        scaleType = ImageView.ScaleType.FIT_CENTER,
                    )
                }

                // Tekst reklamowy (Body)
                if (!body.isNullOrBlank()) {
                    NativeAdBodyView {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Dolny wiersz: Cena, Sklep i Przycisk akcji (CTA)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!price.isNullOrBlank()) {
                        NativeAdPriceView {
                            Text(
                                text = price,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (!store.isNullOrBlank()) {
                        NativeAdStoreView {
                            Text(
                                text = store,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (!callToAction.isNullOrBlank()) {
                        NativeAdCallToActionText(text = callToAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeAdLoadingCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = shadowElevation,
        tonalElevation = tonalElevation,
        shape = shape,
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .shimmer(),
            )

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
