package pl.cuyer.rusthub.android.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * Helper that creates and remembers a Coil [ImageRequest] for the provided [data].
 * Recreates the request only when [data] changes.
 */
@Composable
fun rememberImageRequest(data: String?): ImageRequest {
    val context = LocalContext.current
    return remember(data, context) {
        ImageRequest.Builder(context)
            .data(data)
            .crossfade(true)
            .build()
    }
}



