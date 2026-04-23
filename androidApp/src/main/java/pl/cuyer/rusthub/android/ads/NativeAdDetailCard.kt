package pl.cuyer.rusthub.android.ads

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
            nativeAd.mediaContent.videoController?.pause()
        }
    }

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        NativeAdComposeView(
            nativeAd = nativeAd,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NativeAdAttribution(
                        text = stringResource(SharedRes.strings.ad_label.resourceId),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    NativeAdChoicesView()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    nativeAd.icon?.drawable?.toBitmap()?.let { bitmap ->
                        NativeAdIconView(modifier = Modifier.size(56.dp)) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (nativeAd.icon != null) 12.dp else 0.dp),
                    ) {
                        nativeAd.headline?.let {
                            NativeAdHeadlineView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                            }
                        }
                        nativeAd.advertiser?.let {
                            NativeAdAdvertiserView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        nativeAd.starRating?.let { rating ->
                            NativeAdStarRatingView {
                                Text(
                                    text = stringResource(
                                        SharedRes.strings.rated.resourceId,
                                        rating,
                                    ),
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
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                NativeAdMediaView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        nativeAd.store?.let {
                            NativeAdStoreView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                        nativeAd.price?.let {
                            NativeAdPriceView {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    nativeAd.callToAction?.let {
                        NativeAdCallToActionView {
                            NativeAdButton(
                                text = it,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 14.dp,
                                    vertical = 10.dp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
