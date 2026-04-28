package pl.cuyer.rusthub.android.ads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

@Composable
fun NativeAdDetailCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    adId: String?,
) {
    val nativeAd = ad ?: return
    val lifecycleOwner = LocalLifecycleOwner.current

    // Obserwacja cyklu życia do obsługi odtwarzania wideo
    DisposableEffect(lifecycleOwner, adId) {
        val observer = LifecycleEventObserver { _, event ->
            val mediaContent = nativeAd.mediaContent
            val videoController = mediaContent?.videoController

            // `hasVideoContent` to właściwość w Next-Gen MediaContent.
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

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.medium,
    ) {
        NativeAdView(nativeAd = nativeAd) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Górny wiersz: Plakietka "Reklama"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    NativeAdAttribution(
                        text = stringResource(id = SharedRes.strings.ad_label.resourceId),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                // 2. Wiersz nagłówkowy: Ikona, Tytuł, Ocena/Reklamodawca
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
                        if (!nativeAd.headline.isNullOrBlank()) {
                            NativeAdHeadlineView {
                                Text(
                                    text = nativeAd.headline.orEmpty(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (nativeAd.starRating != null) {
                                NativeAdStarRatingView {
                                    Text(
                                        text = stringResource(id = SharedRes.strings.rated.resourceId, nativeAd.starRating ?: 0.0),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else if (!nativeAd.advertiser.isNullOrBlank()) {
                                NativeAdAdvertiserView {
                                    Text(
                                        text = nativeAd.advertiser.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. MediaView (Wideo/Obrazek główny): Przeniesione pod nagłówek, a nad body
                val mediaContent = nativeAd.mediaContent
                val hasMedia = mediaContent != null &&
                        (mediaContent.hasVideoContent || mediaContent.mainImage != null)

                if (hasMedia) {
                    NativeAdMediaView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 250.dp),
                        mediaContent = mediaContent
                    )
                }

                // 4. Opis reklamy (Body)
                if (!nativeAd.body.isNullOrBlank()) {
                    NativeAdBodyView {
                        Text(
                            text = nativeAd.body.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 5. Stopka: Cena, Sklep, Przycisk Call To Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!nativeAd.price.isNullOrBlank()) {
                        NativeAdPriceView {
                            Text(
                                text = nativeAd.price.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (!nativeAd.store.isNullOrBlank()) {
                        NativeAdStoreView {
                            Text(
                                text = nativeAd.store.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    if (!nativeAd.callToAction.isNullOrBlank()) {
                        NativeAdCallToActionView {
                            NativeAdButton(
                                text = nativeAd.callToAction.orEmpty(),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}