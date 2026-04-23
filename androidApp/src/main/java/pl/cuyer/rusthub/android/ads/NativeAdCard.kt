package pl.cuyer.rusthub.android.ads

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier,
    ad: NativeAdWrapper?,
    isLoading: Boolean = false,
    mediaHeight: Dp = 180.dp,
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

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        NativeAdComposeView(
            nativeAd = nativeAd,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NativeAdAttribution(text = adLabel)
                    Spacer(modifier = Modifier.weight(1f))
                    NativeAdChoicesView()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    nativeAd.icon?.drawable?.toBitmap()?.let { bitmap ->
                        NativeAdIconView(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.medium),
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (nativeAd.icon != null) 8.dp else 0.dp),
                    ) {
                        nativeAd.headline?.let {
                            NativeAdHeadlineView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                        ratedText?.let {
                            NativeAdStarRatingView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        nativeAd.advertiser?.let {
                            NativeAdAdvertiserView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                nativeAd.body?.let {
                    NativeAdBodyView {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                NativeAdMediaView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mediaHeight),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    nativeAd.price?.let {
                        NativeAdPriceView(modifier = Modifier.padding(end = 8.dp)) {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    nativeAd.store?.let {
                        NativeAdStoreView(modifier = Modifier.padding(end = 8.dp)) {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    nativeAd.callToAction?.let {
                        NativeAdCallToActionView {
                            NativeAdButton(text = it)
                        }
                    }
                }
            }
        }
    }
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
