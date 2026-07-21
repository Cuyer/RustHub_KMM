package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.MonumentNpc
import pl.cuyer.rusthub.domain.model.NpcMission
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentNpcsPage(
    npcs: ImmutableList<MonumentNpc>,
    modifier: Modifier = Modifier,
) {
    var showImage by remember { mutableStateOf<String?>(null) }

    showImage?.let { imageUrl ->
        MapDialog(
            imageUrl = imageUrl,
            contentDescription = stringResource(SharedRes.strings.npc_location.resourceId),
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
            items = npcs,
            key = { "${it.name.orEmpty()}-${it.photo.orEmpty()}" },
            contentType = { "monument_npc" }
        ) { npc ->
            NpcCard(
                npc = npc,
                onPhotoClick = { npc.photo?.let { showImage = it } },
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NpcMissionRow(
    mission: NpcMission,
    modifier: Modifier = Modifier,
) {
    val imageRequest = rememberImageRequest(mission.image)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mission.image != null) {
            SubcomposeAsyncImage(
                modifier = Modifier.size(40.dp),
                model = imageRequest,
                contentDescription = mission.name,
                loading = {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer()
                    )
                },
                error = {
                    Image(
                        painter = painterResource(
                            getImageByFileName("ic_fallback").drawableResId
                        ),
                        contentDescription = mission.name,
                        modifier = Modifier.matchParentSize()
                    )
                }
            )
        }
        Text(
            text = mission.name.orEmpty(),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NpcCard(
    npc: MonumentNpc,
    onPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconRequest = rememberImageRequest(npc.image)
    val photoRequest = rememberImageRequest(npc.photo)

    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium, vertical = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (npc.image != null) {
                    SubcomposeAsyncImage(
                        modifier = Modifier.size(48.dp),
                        model = iconRequest,
                        contentDescription = npc.name,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .shimmer()
                            )
                        },
                        error = {
                            Image(
                                painter = painterResource(
                                    getImageByFileName("ic_fallback").drawableResId
                                ),
                                contentDescription = npc.name,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    )
                }
                Text(
                    modifier = Modifier.weight(1f),
                    text = npc.name.orEmpty(),
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
            }
            npc.missions?.takeIf { it.isNotEmpty() }?.let { missions ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                    Text(
                        text = stringResource(
                            SharedRes.strings.available_missions.resourceId
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    missions.forEach { mission ->
                        NpcMissionRow(mission = mission)
                    }
                }
            }
            if (npc.photo != null) {
                SubcomposeAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clickable { onPhotoClick() },
                    model = photoRequest,
                    contentScale = ContentScale.Fit,
                    contentDescription = stringResource(
                        SharedRes.strings.npc_location.resourceId
                    ),
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .shimmer()
                        )
                    },
                    error = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(
                                    getImageByFileName("ic_fallback").drawableResId
                                ),
                                contentDescription = stringResource(
                                    SharedRes.strings.npc_location.resourceId
                                ),
                                modifier = Modifier.size(96.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}
