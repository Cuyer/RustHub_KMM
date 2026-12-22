package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.error_image_emote
import pl.cuyer.rusthub.error_opening_uri
import pl.cuyer.rusthub.il_legend
import pl.cuyer.rusthub.map_creator_credit
import pl.cuyer.rusthub.map_legend
import pl.cuyer.rusthub.maps
import pl.cuyer.rusthub.monument_map_preview_notice
import pl.cuyer.rusthub.rust_map_image
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.DrawableMapDialog
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.darkSurface
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentMapPage(
    mapUrls: ImmutableList<String>,
    modifier: Modifier = Modifier
) {
    var showImageUrl by remember { mutableStateOf<String?>(null) }
    var showLegend by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    if (showLegend) {
        DrawableMapDialog(
            imageResId = SharedRes.images.il_legend,
            contentDescription = stringResource(SharedRes.strings.map_legend),
        ) { showLegend = false }
    }

    showImageUrl?.let { imageUrl ->
        MapDialog(
            imageUrl = imageUrl,
            contentDescription = stringResource(SharedRes.strings.rust_map_image),
        ) { showImageUrl = null }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "warning", contentType = "warning") {
            AppListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.monument_map_preview_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        item(key = "legend", contentType = "legend") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            ) {
                Text(
                    modifier = Modifier
                        .padding(bottom = spacing.xmedium)
                        .semantics { heading() },
                    text = stringResource(SharedRes.strings.map_legend),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                val legendRes = SharedRes.images.il_legend
                MonumentSectionCard(color = MaterialTheme.colorScheme.darkSurface) {
                    Image(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MonumentPreviewImageHeight)
                            .clickable { showLegend = true },
                        painter = painterResource(legendRes),
                        contentDescription = stringResource(
                            SharedRes.strings.map_legend
                        ),
                    )
                }
            }
        }
        item(key = "maps-title", contentType = "section_title") {
            Text(
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .semantics { heading() },
                text = stringResource(SharedRes.strings.maps),
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        itemsIndexed(
            items = mapUrls,
            key = { _, mapUrl -> mapUrl },
            contentType = { _, _ -> "map_image" }
        ) { index, mapUrl ->
            val imageRequest = rememberImageRequest(mapUrl)
            // Every map used to carry the identical "Rust map image" label, so a monument with
            // three of them read the same phrase three times. The position is the only thing
            // that tells them apart here — the list holds bare URLs.
            val mapDescription = stringResource(SharedRes.strings.rust_map_image) +
                " ${index + 1}"
            MonumentSectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
            ) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MonumentPreviewImageHeight)
                        .clickable { showImageUrl = mapUrl },
                    model = imageRequest,
                    contentDescription = mapDescription,
                    loading = {
                        Box(modifier = Modifier.matchParentSize().shimmer())
                    },
                    error = {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    SharedRes.strings.error_image_emote
                                ),
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                            )
                        }
                    },
                )
            }
        }
        item(key = "credit", contentType = "credit") {
            val scope = rememberCoroutineScope()
            val errorOpeningUri = stringResource(SharedRes.strings.error_opening_uri)
            AppListItem(
                onClick = {
                    try {
                        uriHandler.openUri(
                            "https://steamcommunity.com/sharedfiles/filedetails/?id=2428742835"
                        )
                    } catch (e: Exception) {
                        scope.launch {
                            SnackbarController.sendEvent(
                                event = SnackbarEvent(
                                    message = errorOpeningUri
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                leadingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.map_creator_credit),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
