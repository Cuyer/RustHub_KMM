package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * Remembers a Coil [ImageRequest] for [data]; multiplatform via
 * [LocalPlatformContext] (Context on Android, no-op context on iOS).
 */
@Composable
fun rememberImageRequest(data: String?): ImageRequest {
    val context = LocalPlatformContext.current
    return remember(data, context) {
        ImageRequest.Builder(context)
            .data(data)
            .crossfade(true)
            .build()
    }
}
