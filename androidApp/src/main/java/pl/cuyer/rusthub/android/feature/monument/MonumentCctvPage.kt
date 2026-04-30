package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.CctvCamera
import pl.cuyer.rusthub.util.ClipboardHandler

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentCctvPage(
    cameras: ImmutableList<CctvCamera>,
    modifier: Modifier = Modifier,
) {
    var showImage by remember { mutableStateOf<String?>(null) }

    showImage?.let { imageUrl ->
        MapDialog(
            imageModel = imageUrl,
            contentDescription = stringResource(SharedRes.strings.cctv_camera.resourceId),
        ) {
            showImage = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = spacing.medium,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() +
                spacing.medium,
            start = 0.dp,
            end = 0.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        items(
            items = cameras,
            key = { "${it.identifier.orEmpty()}-${it.image.orEmpty()}" },
            contentType = { "cctv_camera" }
        ) { camera ->
            CctvCameraCard(
                camera = camera,
                onImageClick = { camera.image?.let { showImage = it } },
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CctvCameraCard(
    camera: CctvCamera,
    onImageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboardHandler = koinInject<ClipboardHandler>()
    val copyLabel = stringResource(SharedRes.strings.copy_code.resourceId)
    val identifier = camera.identifier.orEmpty()
    val imageRequest = rememberImageRequest(camera.image)

    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium, vertical = spacing.medium)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.size(48.dp))
                Text(
                    modifier = Modifier.weight(1f),
                    text = identifier,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        clipboardHandler.copyToClipboard(copyLabel, identifier)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = copyLabel
                    )
                }
            }
            SubcomposeAsyncImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clickable(enabled = camera.image != null) { onImageClick() },
                model = imageRequest,
                contentScale = ContentScale.Fit,
                contentDescription = stringResource(SharedRes.strings.cctv_camera.resourceId),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .shimmer()
                    )
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(
                                getImageByFileName("ic_fallback").drawableResId
                            ),
                            contentDescription = stringResource(
                                SharedRes.strings.cctv_camera.resourceId
                            ),
                            modifier = Modifier.size(96.dp)
                        )
                    }
                }
            )
        }
    }
}
