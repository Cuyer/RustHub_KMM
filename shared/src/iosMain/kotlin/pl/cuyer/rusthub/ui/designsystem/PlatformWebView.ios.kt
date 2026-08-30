package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val request = remember(url) {
        NSURL.URLWithString(url)?.let { NSURLRequest.requestWithURL(it) }
    }
    UIKitView(
        factory = {
            WKWebView().apply {
                request?.let { loadRequest(it) }
            }
        },
        modifier = modifier,
    )
}
