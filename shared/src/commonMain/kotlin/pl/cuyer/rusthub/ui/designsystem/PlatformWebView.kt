package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** In-app web content: WebView on Android, WKWebView on iOS. */
@Composable
expect fun PlatformWebView(url: String, modifier: Modifier = Modifier)
