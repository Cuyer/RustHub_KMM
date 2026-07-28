package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.ItemTooltipImage
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.PuzzleRequirement
import pl.cuyer.rusthub.presentation.features.monument.MonumentPuzzleUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnGroupUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentPuzzlesPage(
    puzzles: ImmutableList<MonumentPuzzleUi>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        itemsIndexed(
            items = puzzles,
            key = { index, puzzle -> puzzle.key(index) },
            contentType = { _, _ -> "puzzle" }
        ) { _, puzzle ->
            PuzzleCard(
                puzzle = puzzle,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PuzzleCard(
    puzzle: MonumentPuzzleUi,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            puzzle.needToBring.takeIf { it.isNotEmpty() }?.let { requirements ->
                PuzzleRequirementRow(
                    title = stringResource(SharedRes.strings.need_to_bring.resourceId),
                    requirements = requirements
                )
            }
            puzzle.needToActivate.takeIf { it.isNotEmpty() }?.let { requirements ->
                PuzzleRequirementRow(
                    title = stringResource(SharedRes.strings.need_to_activate.resourceId),
                    requirements = requirements
                )
            }
            puzzle.entityGroups.takeIf { it.isNotEmpty() }?.let { groups ->
                Text(
                    text = stringResource(SharedRes.strings.entities.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                    groups.forEach { group ->
                        PuzzleSpawnGroupRow(group)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PuzzleRequirementRow(
    title: String,
    requirements: ImmutableList<PuzzleRequirement>
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLargeEmphasized
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            requirements.forEach { requirement ->
                requirement.image?.let { image ->
                    ItemTooltipImage(
                        imageUrl = image,
                        tooltipText = requirement.name,
                        overlayText = requirement.amount?.let { "x$it" }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PuzzleSpawnGroupRow(group: SpawnGroupUi) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
        group.amount?.let { amount ->
            Text(
                text = "x$amount",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private fun MonumentPuzzleUi.key(index: Int): String {
    val bringKey = needToBring.joinToString("|") { it.keyPart() }
    val activateKey = needToActivate.joinToString("|") { it.keyPart() }
    val entityKey = entityGroups.joinToString("|") { it.key }
    return "puzzle-$index-$bringKey-$activateKey-$entityKey"
}

private fun PuzzleRequirement.keyPart(): String {
    return "${name.orEmpty()}:${image.orEmpty()}:$amount"
}

@Preview
@Composable
private fun MonumentPuzzlesPagePreview() {
    RustHubTheme {
        MonumentPuzzlesPage(
            puzzles = persistentListOf(
                MonumentPuzzleUi(
                    needToBring = persistentListOf(
                        PuzzleRequirement(name = "Green Keycard", amount = 1),
                        PuzzleRequirement(name = "Electric Fuse", amount = 1)
                    ),
                    needToActivate = persistentListOf(
                        PuzzleRequirement(name = "Timer Switch", amount = 2)
                    ),
                    entityGroups = persistentListOf(
                        SpawnGroupUi(
                            key = "crate",
                            options = persistentListOf(
                                SpawnOptionUi(key = "crate", name = "Basic Crate", chance = 0.75)
                            ),
                            amount = 3
                        )
                    )
                )
            )
        )
    }
}
