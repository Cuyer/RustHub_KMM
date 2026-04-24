package pl.cuyer.rusthub.android.ads

import android.util.Log
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesView
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

private class NativeAdComposeRefs {
    var adView: NativeAdView? = null
    var mediaView: MediaView? = null
}

private val LocalNativeAdRefs = staticCompositionLocalOf<NativeAdComposeRefs?> { null }

@Composable
fun NativeAdComposeView(
    nativeAd: NativeAdWrapper,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = remember { NativeAdComposeRefs() }
    val currentAd by rememberUpdatedState(nativeAd)
    val lastRegisteredAd = remember { mutableStateOf<Any?>(null) }
    val lastRegisteredMediaView = remember { mutableStateOf<MediaView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val composeView = ComposeView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
            NativeAdView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                addView(composeView)
                refs.adView = this
            }
        },
        update = { view ->
            refs.adView = view
            val composeView = view.getChildAt(0) as? ComposeView
            composeView?.setContent {
                CompositionLocalProvider(LocalNativeAdRefs provides refs) {
                    content()
                }
            }
        },
    )

    SideEffect {
        val ad = currentAd.nativeAd
        val mediaView = refs.mediaView
        if (lastRegisteredAd.value !== ad || lastRegisteredMediaView.value !== mediaView) {
            refs.adView?.register(ad, mediaView)
            lastRegisteredAd.value = ad
            lastRegisteredMediaView.value = mediaView
        }
    }
}

@Composable
fun NativeAdHeadlineView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.headlineView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdBodyView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.bodyView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdAdvertiserView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.advertiserView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdStarRatingView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.starRatingView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdPriceView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.priceView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdStoreView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.storeView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdCallToActionView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.callToActionView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdIconView(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context -> ComposeView(context) },
        modifier = modifier,
        update = { view ->
            refs.adView?.iconView = view
            view.setContent(content)
        },
    )
}

@Composable
fun NativeAdMediaView(
    modifier: Modifier = Modifier,
    scaleType: ImageView.ScaleType? = null,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context ->
            if (refs.mediaView == null) {
                refs.mediaView = MediaView(context)
            }
            refs.mediaView!!
        },
        modifier = modifier,
        update = { view ->
            // Nie przypisuj ponownie jeśli już jest ten sam obiekt
            if (refs.mediaView !== view) {
                refs.mediaView = view
            }
            scaleType?.let { type -> view.imageScaleType = type }
        },
    )

    DisposableEffect(Unit) {
        onDispose {
            refs.mediaView = null
        }
    }
}

@Composable
fun NativeAdChoicesView(
    modifier: Modifier = Modifier,
) {
    val refs = LocalNativeAdRefs.current ?: error("NativeAdComposeView missing")
    AndroidView(
        factory = { context ->
            AdChoicesView(context).apply {
                minimumWidth = 15
                minimumHeight = 15
            }
        },
        modifier = modifier,
        update = { view ->
            refs.adView?.adChoicesView = view
        },
    )
}

@Composable
fun NativeAdAttribution(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(Color.DarkGray, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
fun NativeAdButton(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Black,
    contentColor: Color = Color.White,
    shape: Shape = MaterialTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
) {
    Box(
        modifier = modifier
            .background(containerColor, shape)
            .padding(contentPadding),
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private fun NativeAdView.register(
    nativeAd: com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd,
    mediaView: MediaView?,
) {
    if (mediaView != null) {
        mediaView.post { registerNativeAd(nativeAd, mediaView) }
    } else {
        registerNativeAd(nativeAd, null)
    }
}
