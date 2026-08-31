package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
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
            imageUrl = imageUrl,
            contentDescription = stringResource(SharedRes.strings.cctv_camera),
        ) {
            showImage = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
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
    val copyLabel = stringResource(SharedRes.strings.copy_code)
    val identifier = camera.identifier.orEmpty()
    val imageRequest = rememberImageRequest(camera.image)
    // Every still used to be labelled just "CCTV camera", so eight cameras read the identical
    // phrase eight times. The identifier is what a player actually types into a computer
    // station, so it is what distinguishes one preview from the next.
    val cameraLabel = stringResource(SharedRes.strings.cctv_camera)
    val imageDescription = if (identifier.isNotBlank()) {
        "$identifier — $cameraLabel"
    } else {
        cameraLabel
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            AppListItem(
                modifier = Modifier.fillMaxWidth(),
                trailingContent = {
                    IconButton(
                        modifier = Modifier.size(48.dp),
                        onClick = {
                            clipboardHandler.copyToClipboard(copyLabel, identifier)
                        },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = copyLabel,
                        )
                    }
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = identifier,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium)
                    .padding(bottom = spacing.xmedium),
            ) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MonumentPreviewImageHeight)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .clickable(enabled = camera.image != null) { onImageClick() },
                    model = imageRequest,
                    contentScale = ContentScale.Fit,
                    contentDescription = imageDescription,
                    loading = {
                        Box(modifier = Modifier.matchParentSize().shimmer())
                    },
                    error = {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(
                                    getImageByFileName("ic_fallback")
                                ),
                                // The enclosing SubcomposeAsyncImage already carries the
                                // description; repeating it here announces it twice.
                                contentDescription = null,
                                modifier = Modifier.size(96.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}
