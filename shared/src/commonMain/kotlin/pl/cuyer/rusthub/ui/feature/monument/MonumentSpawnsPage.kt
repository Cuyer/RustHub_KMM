package pl.cuyer.rusthub.ui.feature.monument

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.collectable
import pl.cuyer.rusthub.container
import pl.cuyer.rusthub.monument_spawns_randomized_notice
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.other
import pl.cuyer.rusthub.scientist
import pl.cuyer.rusthub.vehicle
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.features.monument.MonumentSpawnsUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnGroupUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi
import pl.cuyer.rusthub.ui.util.format1

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentSpawnsPage(
    spawns: MonumentSpawnsUi,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap)
    ) {
        if (spawns.hasRandomized) {
            item(key = "spawn-randomized-notice", contentType = "notice") {
                AppListItem(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = stringResource(
                            SharedRes.strings.monument_spawns_randomized_notice
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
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
        item(key = "spawn-section-${title}", contentType = "section_title") {
            Text(
                modifier = Modifier
                    .padding(
                        start = spacing.xmedium,
                        top = spacing.medium,
                        end = spacing.xmedium,
                        bottom = spacing.xsmall,
                    )
                    .semantics { heading() },
                text = stringResource(title),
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
    MonumentSectionCard(modifier = modifier.fillMaxWidth()) {
        Column {
            if (group.amount != null || group.respawn != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    group.amount?.let { amount ->
                        val amountLabel = stringResource(
                            SharedRes.strings.multiplier_format,
                            amount,
                        )
                        AppFigure(
                            text = if (group.randomized == true) "~ $amountLabel" else amountLabel,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                    }
                    group.respawn?.let { respawn ->
                        Text(
                            text = respawn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            group.options.forEachIndexed { index, option ->
                SpawnOptionListItem(option = option)
                if (index < group.options.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpawnOptionListItem(
    option: SpawnOptionUi,
    modifier: Modifier = Modifier,
) {
    val chanceText = option.chance?.let { chance ->
        val percent = if (chance <= 1) chance * 100 else chance
        "${(percent).toDouble().format1()}%"
    }
    AppListItem(
        modifier = modifier,
        leadingContent = {
            AppAsyncImage(
                imageUrl = option.image,
                // The row headline already announces option.name; labelling the image with
                // the same string makes the merged row read it twice.
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        trailingContent = chanceText?.let { chance ->
            {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                ) {
                    AppFigure(
                        text = chance,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    Text(
                        text = stringResource(SharedRes.strings.chance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Text(
            text = option.name.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonumentSpawnsPagePreview() {
    RustHubTheme {
        MonumentSpawnsPage(
            spawns = MonumentSpawnsUi(
                container = persistentListOf(
                    SpawnGroupUi(
                        key = "crate",
                        options = persistentListOf(
                            SpawnOptionUi(key = "crate-basic", name = "Basic Crate", chance = 0.6),
                            SpawnOptionUi(
                                key = "crate-military",
                                name = "Military Crate",
                                chance = 0.4
                            )
                        ),
                        amount = 6,
                        respawn = "20 min"
                    )
                ),
                scientist = persistentListOf(
                    SpawnGroupUi(
                        key = "scientist",
                        options = persistentListOf(
                            SpawnOptionUi(key = "scientist", name = "Scientist", chance = 1.0)
                        ),
                        amount = 4,
                        randomized = true
                    )
                )
            )
        )
    }
}
