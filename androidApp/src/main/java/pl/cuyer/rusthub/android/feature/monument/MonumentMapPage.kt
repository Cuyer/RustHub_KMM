package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.DrawableMapDialog
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent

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
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "warning", contentType = "warning") {
            ElevatedCard(
                elevation = appElevatedCardElevation(),
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            ) {
                Text(
                    text = stringResource(SharedRes.strings.monument_map_preview_notice.resourceId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.xmedium)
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
                    text = stringResource(SharedRes.strings.map_legend.resourceId),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = spacing.medium)
                )
                val legendRes = getImageByFileName("il_legend").drawableResId
                Image(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clickable { showLegend = true },
                    painter = painterResource(id = legendRes),
                    contentDescription = stringResource(SharedRes.strings.map_legend.resourceId)
                )
            }
        }
        item(key = "maps-title", contentType = "section_title") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            ) {
                Text(
                    text = stringResource(SharedRes.strings.maps.resourceId),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = spacing.medium)
                )
            }
        }
        items(
            items = mapUrls,
            key = { it },
            contentType = { "map_image" }
        ) { mapUrl ->
            val imageRequest = rememberImageRequest(mapUrl)
            SubcomposeAsyncImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .clickable { showImageUrl = mapUrl },
                model = imageRequest,
                contentDescription = stringResource(SharedRes.strings.rust_map_image.resourceId),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .shimmer()
                    )
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(SharedRes.strings.error_image_emote.resourceId),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                }
            )
        }
        item(key = "credit", contentType = "credit") {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            Text(
                text = stringResource(SharedRes.strings.map_creator_credit.resourceId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .clickable {
                        try {
                            uriHandler.openUri("https://steamcommunity.com/sharedfiles/filedetails/?id=2428742835")
                        } catch (e: Exception) {
                           scope.launch {
                               SnackbarController.sendEvent(
                                   event = SnackbarEvent(
                                       message = SharedRes.strings.error_opening_uri.getString(context)
                                   )
                               )
                           }
                        }
                    }
            )
        }
    }
}
