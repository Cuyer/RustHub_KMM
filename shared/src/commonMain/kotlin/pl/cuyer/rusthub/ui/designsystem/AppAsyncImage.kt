package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.common.getImageByFileName

/**
 * Async image with the app-standard loading shimmer and `ic_fallback` error
 * image. A null [imageUrl] resolves through the error slot to the fallback.
 */
@Composable
fun AppAsyncImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    SubcomposeAsyncImage(
        modifier = modifier,
        model = rememberImageRequest(imageUrl),
        contentDescription = contentDescription,
        loading = {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shimmer()
            )
        },
        error = {
            Image(
                painter = painterResource(getImageByFileName("ic_fallback")),
                contentDescription = contentDescription,
                modifier = Modifier.matchParentSize()
            )
        }
    )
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
