package pl.cuyer.rusthub.ui.designsystem

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val context = LocalContext.current
    val webView = remember {
        WebView(context).apply {
            webViewClient = WebViewClient()
            settings.javaScriptEnabled = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }
    AndroidView(
        modifier = modifier,
        factory = { webView.apply { loadUrl(url) } },
    )
}
