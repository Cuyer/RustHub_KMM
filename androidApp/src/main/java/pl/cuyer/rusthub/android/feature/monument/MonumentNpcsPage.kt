package pl.cuyer.rusthub.android.feature.monument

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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppAsyncImage
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.MonumentNpc
import pl.cuyer.rusthub.domain.model.NpcMission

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
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        leadingContent = mission.image?.let { image ->
            {
                AppAsyncImage(
                    imageUrl = image,
                    contentDescription = mission.name,
                    modifier = Modifier.size(40.dp),
                )
            }
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Text(
            text = mission.name.orEmpty(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
    val photoRequest = rememberImageRequest(npc.photo)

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
                leadingContent = npc.image?.let { image ->
                    {
                        AppAsyncImage(
                            imageUrl = image,
                            contentDescription = npc.name,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                },
                colors = AppListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = npc.name.orEmpty(),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            npc.missions?.takeIf { it.isNotEmpty() }?.let { missions ->
                Column(
                    modifier = Modifier.padding(horizontal = spacing.xmedium),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    Text(
                        modifier = Modifier.semantics { heading() },
                        text = stringResource(
                            SharedRes.strings.available_missions.resourceId
                        ),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    missions.forEach { mission ->
                        NpcMissionRow(mission = mission)
                    }
                }
            }
            if (npc.photo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                        .padding(bottom = spacing.xmedium),
                ) {
                    SubcomposeAsyncImage(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .clickable { onPhotoClick() },
                        model = photoRequest,
                        contentScale = ContentScale.Fit,
                        contentDescription = stringResource(
                            SharedRes.strings.npc_location.resourceId
                        ),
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
                                        getImageByFileName("ic_fallback").drawableResId
                                    ),
                                    contentDescription = stringResource(
                                        SharedRes.strings.npc_location.resourceId
                                    ),
                                    modifier = Modifier.size(96.dp),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
