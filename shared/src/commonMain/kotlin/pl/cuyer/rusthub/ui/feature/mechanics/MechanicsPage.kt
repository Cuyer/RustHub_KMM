@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.feature.mechanics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.collapse
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.expand
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.presentation.features.mechanics.MechanicGroupUi
import pl.cuyer.rusthub.presentation.features.mechanics.MechanicMetricUi
import pl.cuyer.rusthub.presentation.features.mechanics.MechanicRowUi
import pl.cuyer.rusthub.presentation.features.mechanics.MechanicsPageUi
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.AppMetricGrid
import pl.cuyer.rusthub.ui.designsystem.AppMetricGridDefaults
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding

/**
 * A shared field guide for item and monument mechanics. Requirements stay visible while long
 * ingredient, reward and genetics lists can fold away. Rows belong to the outer lazy list, so
 * opening a generator with many conversions never composes its whole table at once.
 */
@Composable
fun MechanicsPage(
    page: MechanicsPageUi,
    modifier: Modifier = Modifier,
) {
    var expandedGroups by rememberSaveable(page.id) {
        mutableStateOf(page.groups.filter { it.initiallyExpanded }.map { it.id })
    }
    val accent = mechanicAccent(page.id)
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
            val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val columns = AppMetricGridDefaults.columnCount(
                availableWidth = maxWidth - 72.dp,
                // Facts wrap rather than truncate. Two columns at 360dp / 1.3x keep the
                // overview useful without requiring a full screen per handful of values.
                minCellWidth = 104.dp * fontScale,
                maxColumns = if (maxWidth < 600.dp) 2 else 3,
            )
            val compact = maxWidth / fontScale < 420.dp
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("mechanics-${page.id}"),
                contentPadding = appDetailsContentPadding(bottom = 24.dp),
            ) {
                item(key = "${page.id}-overview", contentType = "mechanic_overview") {
                    MechanicsOverview(page, accent, columns)
                }
                page.groups.forEach { group ->
                    val expanded = group.id in expandedGroups
                    val hasVisibleRows = expanded && group.rows.isNotEmpty()
                    item(key = "${page.id}-${group.id}-heading", contentType = "mechanic_group") {
                        MechanicGroupHeader(
                            group = group,
                            expanded = expanded,
                            hasVisibleRows = hasVisibleRows,
                            columns = columns,
                            accent = accent,
                            onToggle = {
                                expandedGroups = if (expanded) {
                                    expandedGroups - group.id
                                } else {
                                    expandedGroups + group.id
                                }
                            },
                        )
                    }
                    if (hasVisibleRows) {
                        itemsIndexed(
                            items = group.rows,
                            key = { index, row -> "${page.id}-${group.id}-${row.id}-$index" },
                            contentType = { _, _ -> "mechanic_row" },
                        ) { index, row ->
                            MechanicRow(
                                row = row,
                                isLast = index == group.rows.lastIndex,
                                compact = compact,
                                accent = accent,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = effects,
                                    placementSpec = null,
                                    fadeOutSpec = effects,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MechanicsOverview(page: MechanicsPageUi, accent: Color, columns: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLargeIncreased,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = accent,
                    contentColor = mechanicOnAccent(page.id),
                ) {
                    Icon(
                        imageVector = mechanicIcon(page.id),
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp).size(28.dp),
                    )
                }
                Text(
                    text = stringResource(page.title),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            Text(
                text = stringResource(page.summary),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MechanicMetrics(page.metrics, columns, accent, emphasized = true)
        }
    }
}

@Composable
private fun MechanicGroupHeader(
    group: MechanicGroupUi,
    expanded: Boolean,
    hasVisibleRows: Boolean,
    columns: Int,
    accent: Color,
    onToggle: () -> Unit,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    val stateLabel = stringResource(
        if (expanded) SharedRes.strings.expanded else SharedRes.strings.collapsed,
    )
    val actionLabel = stringResource(
        if (expanded) SharedRes.strings.collapse else SharedRes.strings.expand,
    )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (hasVisibleRows) {
            shape.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp))
        } else {
            shape
        },
    ) {
        Column {
            val canExpand = group.rows.isNotEmpty() || group.metrics.isNotEmpty() || !group.summary.isNullOrBlank()
            val headingModifier = if (canExpand) {
                Modifier
                    .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = stateLabel }
            } else {
                Modifier
            }
            Row(
                modifier = headingModifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                group.image?.let { image ->
                    AppAsyncImage(
                        imageUrl = image,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).testTag("mechanics-tool-${group.id}"),
                    )
                }
                Text(
                    text = group.title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                if (group.rows.isNotEmpty()) {
                    AppFigure(
                        text = group.rows.size.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canExpand) AppExpandCollapseChevron(expanded, contentDescription = null)
            }
            if (expanded && (!group.summary.isNullOrBlank() || group.metrics.isNotEmpty())) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    group.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MechanicMetrics(group.metrics, columns, accent)
                }
            }
        }
    }
}

@Composable
private fun MechanicMetrics(
    metrics: ImmutableList<MechanicMetricUi>,
    columns: Int,
    accent: Color,
    emphasized: Boolean = false,
) {
    AppMetricGrid(items = metrics, columnCount = columns, equalRowHeights = true) { metric, mod ->
        Surface(
            modifier = mod.semantics(mergeDescendants = true) {},
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(metric.label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = metric.value,
                    style = if (emphasized) {
                        MaterialTheme.typography.headlineSmallEmphasized
                    } else {
                        MaterialTheme.typography.titleMediumEmphasized
                    },
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun MechanicRow(
    row: MechanicRowUi,
    isLast: Boolean,
    compact: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (isLast) {
            shape.copy(topStart = CornerSize(0.dp), topEnd = CornerSize(0.dp))
        } else {
            RectangleShape
        },
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(16.dp).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.image?.let { url ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            AppAsyncImage(
                                imageUrl = url,
                                contentDescription = null,
                                modifier = Modifier.padding(6.dp).size(44.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(row.title, style = MaterialTheme.typography.titleMedium)
                        row.subtitle?.let { subtitle ->
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (compact) row.value?.let { value ->
                            Text(
                                value,
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                color = accent,
                            )
                        }
                    }
                    if (!compact) row.value?.let { value ->
                        Text(
                            value,
                            modifier = Modifier.widthIn(max = 160.dp),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = accent,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.metrics.forEach { metric ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(metric.label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(metric.value, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun mechanicAccent(id: String): Color = when (id) {
    "animal", "livestock", "harvesting" -> MaterialTheme.colorScheme.tertiary
    "trading", "helipad" -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.primary
}

@Composable
private fun mechanicOnAccent(id: String): Color = when (id) {
    "animal", "livestock", "harvesting" -> MaterialTheme.colorScheme.onTertiary
    "trading", "helipad" -> MaterialTheme.colorScheme.onSecondary
    else -> MaterialTheme.colorScheme.onPrimary
}

private fun mechanicIcon(id: String): ImageVector = when (id) {
    "animal", "livestock" -> Icons.Filled.Pets
    "harvesting", "biofuel" -> Icons.Filled.Eco
    "trading" -> Icons.Filled.SwapHoriz
    "powergrid" -> Icons.Filled.Bolt
    "helipad" -> Icons.Filled.Engineering
    else -> Icons.Filled.Science
}
