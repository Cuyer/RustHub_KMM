package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.ItemTooltipImage
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer

import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.common.getImageByFileName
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
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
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
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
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

private fun MonumentPuzzleUi.key(index: Int): String {
    val bringKey = needToBring.joinToString("|") { it.keyPart() }
    val activateKey = needToActivate.joinToString("|") { it.keyPart() }
    val entityKey = entityGroups.joinToString("|") { it.key }
    return "puzzle-$index-$bringKey-$activateKey-$entityKey"
}

private fun PuzzleRequirement.keyPart(): String {
    return "${name.orEmpty()}:${image.orEmpty()}:$amount"
}
