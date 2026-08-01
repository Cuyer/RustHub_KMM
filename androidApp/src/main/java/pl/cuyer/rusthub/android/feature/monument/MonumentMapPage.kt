package pl.cuyer.rusthub.android.feature.monument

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.DrawableMapDialog
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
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
            imageResId = getImageByFileName("il_legend").drawableResId,
            contentDescription = stringResource(SharedRes.strings.map_legend.resourceId),
        ) { showLegend = false }
    }

    showImageUrl?.let { imageUrl ->
        MapDialog(
            imageUrl = imageUrl,
            contentDescription = stringResource(SharedRes.strings.rust_map_image.resourceId),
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
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.monument_map_preview_notice.resourceId),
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
                    text = stringResource(SharedRes.strings.map_legend.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                val legendRes = getImageByFileName("il_legend").drawableResId
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Image(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clickable { showLegend = true },
                        painter = painterResource(id = legendRes),
                        contentDescription = stringResource(
                            SharedRes.strings.map_legend.resourceId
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
                text = stringResource(SharedRes.strings.maps.resourceId),
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
        items(
            items = mapUrls,
            key = { it },
            contentType = { "map_image" }
        ) { mapUrl ->
            val imageRequest = rememberImageRequest(mapUrl)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clickable { showImageUrl = mapUrl },
                    model = imageRequest,
                    contentDescription = stringResource(
                        SharedRes.strings.rust_map_image.resourceId
                    ),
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
                                    SharedRes.strings.error_image_emote.resourceId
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
            val context = LocalContext.current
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
                                    message = SharedRes.strings.error_opening_uri.getString(context)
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
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Text(
                    text = stringResource(SharedRes.strings.map_creator_credit.resourceId),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
