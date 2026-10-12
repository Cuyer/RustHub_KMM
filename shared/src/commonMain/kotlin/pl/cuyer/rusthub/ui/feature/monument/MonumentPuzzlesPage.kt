@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.feature.monument

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.collapse
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.entities
import pl.cuyer.rusthub.expand
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.need_to_activate
import pl.cuyer.rusthub.need_to_bring
import pl.cuyer.rusthub.or_str
import pl.cuyer.rusthub.puzzles
import pl.cuyer.rusthub.unknown
import pl.cuyer.rusthub.ui.util.format1
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.PuzzleRequirement
import pl.cuyer.rusthub.presentation.features.monument.MonumentPuzzleUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnGroupUi
import pl.cuyer.rusthub.presentation.features.monument.SpawnOptionUi

@Composable
fun MonumentPuzzlesPage(
    puzzles: ImmutableList<MonumentPuzzleUi>,
    modifier: Modifier = Modifier,
) {
    // Each key concatenates every requirement and entity group in the puzzle, so building it
    // inside the `key` lambda re-ran that join on every recomposition of the list. The puzzles
    // themselves only change when the state does, so the keys are cached against them.
    val puzzleKeys = remember(puzzles) {
        puzzles.mapIndexed { index, puzzle -> puzzle.key(index) }
    }

    // One subcomposition for the whole page: the two-column threshold only depends on the
    // page width, so it is answered here once and passed down as a plain Boolean. Its previous
    // home — a BoxWithConstraints inside every expanded puzzle row — subcomposed during the
    // LazyColumn's measure pass for each visible puzzle.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Measured here, before the per-item horizontal padding is applied, so the padding is
        // subtracted to keep the breakpoint equivalent to the previous per-row measurement.
        val isWide = maxWidth - spacing.xmedium * 2 >= 600.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = appDetailsContentPadding(),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            itemsIndexed(
                items = puzzles,
                key = { index, _ -> puzzleKeys[index] },
                contentType = { _, _ -> "puzzle" },
            ) { index, puzzle ->
                PuzzleRoute(
                    puzzle = puzzle,
                    index = index,
                    showRouteHeader = puzzles.size > 1,
                    isWide = isWide,
                    modifier = Modifier
                        .fillMaxWidth()
                        // Fade only. A route animates its OWN height when it is
                        // expanded or collapsed, and a placement animation
                        // re-targets every route below it on each frame of that
                        // height change, so toggling puzzle 1 on a monument with
                        // two or three of them made the list flicker. Same shape
                        // as the raid cost cards in ItemDetailsScreen, and the
                        // same half of animateItem() is kept.
                        .animateItem(placementSpec = null)
                        .padding(horizontal = spacing.xmedium),
                )
            }
        }
    }
}

@Composable
private fun PuzzleRoute(
    puzzle: MonumentPuzzleUi,
    index: Int,
    showRouteHeader: Boolean,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(index) { mutableStateOf(index == 0) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        if (showRouteHeader) {
            PuzzleRouteHeader(
                index = index,
                puzzle = puzzle,
                expanded = expanded,
                onToggle = { expanded = !expanded },
            )
        }

        AppExpandableContent(expanded = !showRouteHeader || expanded) {
            PuzzleRouteContent(puzzle = puzzle, isWide = isWide)
        }
    }
}

@Composable
private fun PuzzleRouteHeader(
    index: Int,
    puzzle: MonumentPuzzleUi,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val expandedState = stringResource(
        if (expanded) SharedRes.strings.expanded
        else SharedRes.strings.collapsed,
    )
    val toggleLabel = stringResource(
        if (expanded) SharedRes.strings.collapse else SharedRes.strings.expand,
    )
    val bringTitle = stringResource(SharedRes.strings.need_to_bring)
    val activateTitle = stringResource(SharedRes.strings.need_to_activate)
    val entitiesTitle = stringResource(SharedRes.strings.entities)
    // Rebuilt on every recomposition of the row before — including each expand/collapse — even
    // though it only depends on the puzzle's section sizes and the three section titles.
    val summary = remember(puzzle, bringTitle, activateTitle, entitiesTitle) {
        buildList {
            puzzle.needToBring.takeIf { it.isNotEmpty() }?.let { add("$bringTitle ${it.size}") }
            puzzle.needToActivate.takeIf { it.isNotEmpty() }
                ?.let { add("$activateTitle ${it.size}") }
            puzzle.entityGroups.takeIf { it.isNotEmpty() }?.let { add("$entitiesTitle ${it.size}") }
        }.joinToString(" · ")
    }

    AppListItem(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                stateDescription = expandedState
                onClick(label = toggleLabel) {
                    onToggle()
                    true
                }
            },
        leadingContent = {
            MonumentSectionCard(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
        },
        trailingContent = {
            AppExpandCollapseChevron(
                expanded = expanded,
                contentDescription = null,
            )
        },
        supportingContent = summary.takeIf { it.isNotBlank() }?.let {
            {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = stringResource(SharedRes.strings.puzzles),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

@Composable
private fun PuzzleRouteContent(
    puzzle: MonumentPuzzleUi,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    val useTwoColumns = isWide &&
        puzzle.needToBring.isNotEmpty() && puzzle.needToActivate.isNotEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        if (useTwoColumns) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                verticalAlignment = Alignment.Top,
            ) {
                PuzzleRequirementSection(
                    title = stringResource(SharedRes.strings.need_to_bring),
                    requirements = puzzle.needToBring,
                    modifier = Modifier.weight(1f),
                )
                PuzzleRequirementSection(
                    title = stringResource(SharedRes.strings.need_to_activate),
                    requirements = puzzle.needToActivate,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            puzzle.needToBring.takeIf { it.isNotEmpty() }?.let { requirements ->
                PuzzleRequirementSection(
                    title = stringResource(SharedRes.strings.need_to_bring),
                    requirements = requirements,
                )
            }
            puzzle.needToActivate.takeIf { it.isNotEmpty() }?.let { requirements ->
                PuzzleRequirementSection(
                    title = stringResource(SharedRes.strings.need_to_activate),
                    requirements = requirements,
                )
            }
        }

        puzzle.entityGroups
            .filter { it.options.isNotEmpty() }
            .takeIf { it.isNotEmpty() }
            ?.let { groups ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    PuzzleSectionHeading(
                        title = stringResource(SharedRes.strings.entities),
                    )
                    groups.forEachIndexed { groupIndex, group ->
                        key(groupIndex, group.key) {
                            PuzzleEntityGroup(group = group)
                        }
                    }
                }
            }
    }
}

@Composable
private fun PuzzleRequirementSection(
    title: String,
    requirements: ImmutableList<PuzzleRequirement>,
    modifier: Modifier = Modifier,
) {
    PuzzleSectionSurface(modifier = modifier) {
        Text(
            text = title,
            modifier = Modifier
                .semantics { heading() }
                .padding(horizontal = spacing.xmedium, vertical = spacing.medium),
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        requirements.forEachIndexed { index, requirement ->
            key(index, requirement.name, requirement.image, requirement.amount) {
                PuzzleRequirementItem(requirement = requirement)
            }
            if (index < requirements.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun PuzzleRequirementItem(requirement: PuzzleRequirement) {
    val name = requirement.name?.trim().takeUnless { it.isNullOrBlank() }
        ?: stringResource(SharedRes.strings.unknown)
    AppListItem(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        leadingContent = {
            PuzzleImage(
                imageUrl = requirement.image,
            )
        },
        trailingContent = requirement.amount?.let { amount ->
            {
                Text(
                    text = stringResource(
                        SharedRes.strings.multiplier_format,
                        amount,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
        },
        colors = AppListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PuzzleSectionSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    MonumentSectionCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.drawBehind {
                drawRect(
                    color = accentColor,
                    size = size.copy(width = 3.dp.toPx()),
                )
            },
            content = content,
        )
    }
}

@Composable
private fun PuzzleSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Text(
        text = title,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    color = accentColor,
                    size = size.copy(width = 3.dp.toPx()),
                )
            }
            .semantics { heading() }
            .padding(start = spacing.xmedium, top = spacing.small, bottom = spacing.small),
        style = MaterialTheme.typography.titleLargeEmphasized,
    )
}

@Composable
private fun PuzzleEntityGroup(
    group: SpawnGroupUi,
    modifier: Modifier = Modifier,
) {
    if (group.options.size == 1) {
        PuzzleEntityOptionRow(
            option = group.options.first(),
            amount = group.amount,
            modifier = modifier,
        )
        return
    }

    MonumentSectionCard(modifier = modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.or_str).uppercase(),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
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
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            group.options.forEachIndexed { index, option ->
                key(index, option.key) {
                    PuzzleEntityOptionRow(option = option)
                }
                if (index < group.options.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun PuzzleEntityOptionRow(
    option: SpawnOptionUi,
    amount: Int? = null,
    modifier: Modifier = Modifier,
) {
    val name = option.name?.trim().takeUnless { it.isNullOrBlank() }
        ?: stringResource(SharedRes.strings.unknown)
    val chanceText = option.chance?.let(::formatChance)
    AppListItem(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        leadingContent = {
            PuzzleImage(
                imageUrl = option.image,
            )
        },
        trailingContent = if (amount != null || chanceText != null) {
            {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                ) {
                    amount?.let {
                        Text(
                            text = stringResource(
                                SharedRes.strings.multiplier_format,
                                it,
                            ),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                    }
                    chanceText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            text = stringResource(SharedRes.strings.chance),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            null
        },
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PuzzleImage(
    imageUrl: String?,
) {
    MonumentSectionCard(color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        AppAsyncImage(
            imageUrl = imageUrl,
            contentDescription = null,
            modifier = Modifier
                .size(56.dp)
                .padding(4.dp),
        )
    }
}

private fun formatChance(chance: Double): String {
    val percent = if (chance <= 1) chance * 100 else chance
    return percent.toDouble().format1() + "%"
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

@Composable
private fun MonumentPuzzlesPagePreview() {
    RustHubTheme {
        MonumentPuzzlesPage(
            puzzles = persistentListOf(
                MonumentPuzzleUi(
                    needToBring = persistentListOf(
                        PuzzleRequirement(name = "Green Keycard", amount = 1),
                        PuzzleRequirement(name = "Electric Fuse", amount = 2),
                    ),
                    needToActivate = persistentListOf(
                        PuzzleRequirement(name = "Timer Switch", amount = 1),
                    ),
                    entityGroups = persistentListOf(
                        SpawnGroupUi(
                            key = "crate",
                            options = persistentListOf(
                                SpawnOptionUi(
                                    key = "normal-crate",
                                    name = "Normal Crate",
                                    chance = 0.6,
                                ),
                                SpawnOptionUi(
                                    key = "military-crate",
                                    name = "Military Crate",
                                    chance = 0.4,
                                ),
                            ),
                            amount = 7,
                        ),
                    ),
                ),
            ),
        )
    }
}
