package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import pl.cuyer.rusthub.ui.util.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ic_fallback

/**
 * Async image with the app-standard loading shimmer and `ic_fallback` error
 * image. A null [imageUrl] resolves through the error slot to the fallback.
 *
 * Uses [AsyncImage] rather than `SubcomposeAsyncImage`. The subcompose variant
 * composes its loading/error slot during the *measure* phase, once per instance
 * per constraints change — and this is the app-standard image, so that cost was
 * being paid on every row of the item, monument and detail lists while
 * scrolling. Here the shimmer is a sibling background gated on load state, so
 * the whole thing is one ordinary layout node.
 */
@Composable
fun AppAsyncImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    // Keyed on the url so a recycled row starts out shimmering again rather than
    // showing the previous item's settled state.
    var isLoading by remember(imageUrl) { mutableStateOf(true) }
    Box(
        modifier = if (isLoading) modifier.shimmer() else modifier,
    ) {
        AsyncImage(
            modifier = Modifier.matchParentSize(),
            model = rememberImageRequest(imageUrl),
            contentDescription = contentDescription,
            error = painterResource(SharedRes.images.ic_fallback),
            // Stops the sweep once there is something to show. Without it the
            // shimmer would keep animating behind the many Rust icons that have
            // transparent backgrounds.
            onLoading = { isLoading = true },
            onSuccess = { isLoading = false },
            onError = { isLoading = false },
        )
    }
}

@Composable
private fun AppAsyncImagePreview() {
    RustHubTheme {
        AppAsyncImage(
            imageUrl = null,
            contentDescription = null,
            modifier = Modifier.size(48.dp)
        )
    }
}
