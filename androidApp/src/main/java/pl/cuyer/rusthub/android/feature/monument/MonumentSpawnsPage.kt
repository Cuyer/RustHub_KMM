package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.features.monument.MonumentSpawnsUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnGroupUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentSpawnsPage(
    spawns: MonumentSpawnsUi,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        if (spawns.hasRandomized) {
            item(key = "spawn-randomized-notice", contentType = "notice") {
                ElevatedCard(
                    elevation = appElevatedCardElevation(),
                    colors = appElevatedCardColors(),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                ) {
                    Text(
                        modifier = Modifier.padding(spacing.xmedium),
                        text = stringResource(
                            SharedRes.strings.monument_spawns_randomized_notice.resourceId
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        spawnSection(spawns.container, SharedRes.strings.container)
        spawnSection(spawns.collectable, SharedRes.strings.collectable)
        spawnSection(spawns.vehicle, SharedRes.strings.vehicle)
        spawnSection(spawns.scientist, SharedRes.strings.scientist)
        spawnSection(spawns.other, SharedRes.strings.other)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.spawnSection(
    groups: ImmutableList<SpawnGroupUi>,
    title: StringResource
) {
    groups.takeIf { it.isNotEmpty() }?.let { list ->
        item(key = "spawn-section-${title.resourceId}", contentType = "section_title") {
            Text(
                modifier = Modifier.padding(horizontal = spacing.xmedium),
                text = stringResource(title.resourceId),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
        }
        items(
            items = list,
            key = { it.key },
            contentType = { "spawn_group" }
        ) { group ->
            SpawnGroupCard(
                group = group,
                modifier = Modifier
                    .padding(horizontal = spacing.xmedium)
                    .animateItem()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpawnGroupCard(
    group: SpawnGroupUi,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(0.8f),
                verticalArrangement = Arrangement.spacedBy(spacing.small)
            ) {
                group.options.forEach { option ->
                    SpawnOptionRow(option)
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
            ) {
                group.amount?.let { amount ->
                    Text(
                        text = "${if (group.randomized == true) "~ " else ""}x$amount",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                group.respawn?.let { respawn ->
                    Text(
                        text = respawn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpawnOptionRow(option: SpawnOptionUi) {
    val imageRequest = rememberImageRequest(option.image)
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SubcomposeAsyncImage(
            modifier = Modifier.size(48.dp),
            model = imageRequest,
            contentDescription = option.name,
            loading = {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .shimmer()
                )
            },
            error = {
                Image(
                    painter = painterResource(getImageByFileName("ic_fallback").drawableResId),
                    contentDescription = option.name,
                    modifier = Modifier.matchParentSize()
                )
            }
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
            Text(
                text = option.name.orEmpty(),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            option.chance?.let { chance ->
                val percent = if (chance <= 1) chance * 100 else chance
                val label = stringResource(SharedRes.strings.chance.resourceId)
                Text(
                    text = "$label ${"%.1f".format(percent)}%",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
