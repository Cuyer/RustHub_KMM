@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.verified_only
import pl.cuyer.rusthub.verified_servers_hint
import pl.cuyer.rusthub.presentation.model.CHECKBOX_VERIFIED
import pl.cuyer.rusthub.presentation.model.RANGE_RANKING
import pl.cuyer.rusthub.active_filters
import pl.cuyer.rusthub.apply_filters
import pl.cuyer.rusthub.filter_options
import pl.cuyer.rusthub.no_filters_available
import pl.cuyer.rusthub.remove_filter
import pl.cuyer.rusthub.reset_filters
import pl.cuyer.rusthub.server_type
import pl.cuyer.rusthub.show_servers
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.CountryRegionMapper
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.model.ActiveFilterUi
import pl.cuyer.rusthub.presentation.model.FilterCheckboxOption
import pl.cuyer.rusthub.presentation.model.FilterDropdownOption
import pl.cuyer.rusthub.presentation.model.FilterBucketOption
import pl.cuyer.rusthub.presentation.model.FilterRangeOption
import pl.cuyer.rusthub.presentation.model.FilterServerTypeUi
import pl.cuyer.rusthub.presentation.model.FilterSortOption
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.isRankingCapped
import pl.cuyer.rusthub.presentation.model.withDerivedUi
import pl.cuyer.rusthub.util.StringProvider

// Indices into FilterUi.lists (see FilterUiMapper): the sheet arranges them into
// chip groups and dropdowns instead of one flat stack of dropdowns. Sort is not
// here — it lives in FilterUi.sort as a multi-select.
private const val LIST_MAP = 0
private const val LIST_COUNTRY = 1
private const val LIST_REGION = 2
private const val LIST_DIFFICULTY = 3
private const val LIST_WIPE = 4

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterBottomSheet(
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    resultCount: Int?,
    onDismiss: () -> Unit,
    onAction: (ServerAction) -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        val header = stringResource(SharedRes.strings.filter_options)
        Text(
            text = header,
            style = MaterialTheme.typography.titleLargeEmphasized,
            modifier = Modifier
                .padding(horizontal = spacing.medium)
                .semantics {
                    heading()
                    contentDescription = header
                }
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = isLoadingFilters,
            transitionSpec = { fadeTransition }
        ) { loading ->
            if (loading) {
                FilterBottomSheetShimmer(
                    modifier = Modifier.fillMaxHeight(0.85f)
                )
            } else {
                if (filters == null || (filters.lists.isEmpty() &&
                            filters.checkboxes.isEmpty() &&
                            filters.ranges.isEmpty())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight(0.85f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(SharedRes.strings.no_filters_available),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                } else {
                    FilterBottomSheetLoaded(
                        filters = filters,
                        resultCount = resultCount,
                        onAction = onAction,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterBottomSheetLoaded(
    filters: FilterUi,
    resultCount: Int?,
    onAction: (ServerAction) -> Unit,
    onDismiss: () -> Unit,
    stringProvider: StringProvider = koinInject()
) {
    Column(modifier = Modifier.fillMaxHeight(0.85f)) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = spacing.medium)
        ) {
            ActiveFiltersSection(chips = filters.activeChips, onAction = onAction)

            FilterSection(title = stringResource(SharedRes.strings.server_type)) {
                ServerTypeSegmented(
                    serverType = filters.serverType,
                    onAction = onAction
                )
                filters.checkboxes.getOrNull(CHECKBOX_VERIFIED)?.let { verified ->
                    VerifiedToggle(
                        checked = verified.isChecked,
                        onCheckedChange = { onAction(ServerAction.OnCheckboxChange(CHECKBOX_VERIFIED, it)) },
                    )
                }
            }

            filters.lists.getOrNull(LIST_REGION)?.let { region ->
                FilterSection(title = region.label) {
                    FilterChipGroup(option = region, index = LIST_REGION, onAction = onAction)
                }
            }

            filters.lists.getOrNull(LIST_COUNTRY)?.let { country ->
                val selectedRegion = filters.lists.getOrNull(LIST_REGION)?.let { opt ->
                    opt.selectedIndex?.let { idx ->
                        opt.options.getOrNull(idx)?.let { Region.fromDisplayName(it, stringProvider) }
                    }
                }
                FilterSection(title = country.label) {
                    AppExposedDropdownMenu(
                        modifier = Modifier.fillMaxWidth(),
                        label = country.label,
                        options = country.options,
                        selectedValue = country.selectedIndex,
                        onSelectionChanged = { selected ->
                            onAction(ServerAction.OnDropdownChange(LIST_COUNTRY, selected))
                        },
                        allowEmptySelection = true,
                        enabledForIndex = { idx ->
                            selectedRegion?.let { region ->
                                Flag.fromDisplayName(country.options[idx])?.let { flag ->
                                    CountryRegionMapper.regionForFlag(flag) == region
                                } ?: false
                            } ?: true
                        }
                    )
                }
            }

            filters.lists.getOrNull(LIST_MAP)?.let { map ->
                FilterSection(title = map.label) {
                    FilterChipGroup(option = map, index = LIST_MAP, onAction = onAction)
                }
            }

            filters.lists.getOrNull(LIST_DIFFICULTY)?.let { difficulty ->
                FilterSection(title = difficulty.label) {
                    FilterChipGroup(option = difficulty, index = LIST_DIFFICULTY, onAction = onAction)
                }
            }

            filters.lists.getOrNull(LIST_WIPE)?.let { wipe ->
                FilterSection(title = wipe.label) {
                    FilterChipGroup(option = wipe, index = LIST_WIPE, onAction = onAction)
                }
            }

            if (filters.sort.options.isNotEmpty()) {
                FilterSection(title = filters.sort.label) {
                    SortChipGroup(option = filters.sort, onAction = onAction)
                }
            }

            // A section each, rather than one "Limits" block: these read as
            // three separate questions, and each is now a chip row like every
            // other filter in the sheet.
            filters.ranges.forEachIndexed { index, range ->
                val isOffered = index != RANGE_RANKING || filters.isRankingCapped
                if (range.buckets.isNotEmpty() && isOffered) {
                    key(range.label) {
                        FilterSection(title = range.label) {
                            FilterBucketGroup(
                                option = range,
                                index = index,
                                onAction = onAction,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(spacing.medium))
        }

        FilterApplyBar(
            resultCount = resultCount,
            onReset = { onAction(ServerAction.OnClearFilters) },
            onApply = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.medium)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(spacing.small))
        content()
    }
}

// A single line the height of one chip, kept even while no filter is active.
// A minimum rather than a fixed height: the guarantee this row exists for is
// that it never *shrinks*, and at large font scales a hard 48dp clipped the
// chip labels instead.
private val ActiveFiltersRowMinHeight = 48.dp

/**
 * The active-filter chips, rendered with constant geometry.
 *
 * The section is always composed and the chip row is a fixed-height,
 * single-line, horizontally scrolling list, so toggling any filter can never
 * change the sheet's vertical layout. Every previous attempt to compensate
 * for this section growing, shrinking or disappearing (scroll-offset
 * correction on resize) still left a visible jump in some viewport position —
 * geometry that never changes is the only variant that cannot jump.
 *
 * The chip list itself is built in the presentation layer
 * (FilterUi.activeChips via withDerivedUi); this section only renders it and
 * dispatches the per-chip remove action.
 */
@Composable
private fun ActiveFiltersSection(
    chips: ImmutableList<ActiveFilterUi>,
    onAction: (ServerAction) -> Unit
) {
    FilterSection(title = stringResource(SharedRes.strings.active_filters)) {
        val removeLabel = stringResource(SharedRes.strings.remove_filter)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ActiveFiltersRowMinHeight),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                items = chips,
                key = { it.key },
                contentType = { "active_filter_chip" }
            ) { chip ->
                val remove = chip.removeAction
                if (remove == null) {
                    DefaultSortChip(label = chip.label, modifier = Modifier.animateItem())
                    return@items
                }
                InputChip(
                    // The chip announces the filter it stands for, but tapping
                    // it *removes* that filter — and the close icon that says so
                    // visually is decorative. Without this label the action
                    // reads as "activate Europe" and does the opposite.
                    modifier = Modifier
                        .animateItem()
                        .semantics {
                            onClick(label = removeLabel) {
                                onAction(remove)
                                true
                            }
                        },
                    selected = true,
                    onClick = { onAction(remove) },
                    label = { Text(chip.label) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

/** The sort the list falls back to: shown among the active chips, but with nothing to take away. */
@Composable
private fun DefaultSortChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = InputChipDefaults.shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = InputChipDefaults.Height)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Verified is a yes/no question of its own, independent of official/modded,
 * so it is a switch row under the type control rather than a fourth segment.
 * The row is the control: the switch's own semantics are cleared so it is
 * announced once, with its label and hint.
 */
@Composable
private fun VerifiedToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val stateText = stringResource(if (checked) SharedRes.strings.enabled else SharedRes.strings.disabled)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.small)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(SharedRes.strings.verified_only),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(SharedRes.strings.verified_servers_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(modifier = Modifier.clearAndSetSemantics { }) {
            AppSwitch(isChecked = { checked }, onCheckedChange = onCheckedChange)
        }
    }
}

// Options and the selected index come precomputed from the presentation layer
// (FilterUi.serverType); the view only maps taps back to checkbox actions.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerTypeSegmented(
    serverType: FilterServerTypeUi,
    onAction: (ServerAction) -> Unit
) {
    val selectedIndex = serverType.selectedIndex
    // Connected button group — the Expressive successor of the segmented
    // button, with per-position corner shapes and press morphing.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        serverType.options.forEachIndexed { index, label ->
            ToggleButton(
                checked = selectedIndex == index,
                onCheckedChange = {
                    when (index) {
                        0 -> {
                            if (selectedIndex == 1) onAction(ServerAction.OnCheckboxChange(0, false))
                            if (selectedIndex == 2) onAction(ServerAction.OnCheckboxChange(1, false))
                        }

                        1 -> onAction(ServerAction.OnCheckboxChange(0, true))
                        else -> onAction(ServerAction.OnCheckboxChange(1, true))
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    serverType.options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(label)
            }
        }
    }
}

/**
 * The one chip row every filter group in this sheet is built from.
 *
 * Single-select and multi-select differ only in what a tap dispatches, so they
 * share the geometry, the wrapping and the selected-state treatment rather than
 * each spelling out its own `FlowRow` — which is how only one of them ended up
 * with a gap between wrapped lines.
 *
 * Selection carries a check as well as the container colour: a dozen chips are
 * visible at once here, and colour alone is both easy to miss and the one cue a
 * colour-blind player does not get.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterChipRow(
    count: Int,
    labelAt: (Int) -> String,
    selectedAt: (Int) -> Boolean,
    onToggle: (Int) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        repeat(count) { index ->
            val label = labelAt(index)
            key(label) {
                val selected = selectedAt(index)
                FilterChip(
                    selected = selected,
                    onClick = { onToggle(index) },
                    label = { Text(label) },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize)
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@Composable
private fun FilterChipGroup(
    option: FilterDropdownOption,
    index: Int,
    onAction: (ServerAction) -> Unit
) {
    FilterChipRow(
        count = option.options.size,
        labelAt = { option.options[it] },
        selectedAt = { option.selectedIndex == it },
        onToggle = { optionIndex ->
            onAction(
                ServerAction.OnDropdownChange(
                    index,
                    if (option.selectedIndex == optionIndex) null else optionIndex
                )
            )
        },
    )
}

// Same look as [FilterChipGroup], but multi-select: several sort keys can be
// active at once (their pick order is the sort priority), so a chip toggles
// itself instead of replacing the selection. Only the default sort stands alone.
@Composable
private fun SortChipGroup(
    option: FilterSortOption,
    onAction: (ServerAction) -> Unit
) {
    FilterChipRow(
        count = option.options.size,
        labelAt = { option.options[it] },
        selectedAt = { it in option.selected },
        onToggle = { onAction(ServerAction.OnSortToggle(it)) },
    )
}

/** The filter sheet's footer: reset, and apply with the live result count when known. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterApplyBar(
    resultCount: Int?,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    val animatedResultCount by animateIntAsState(
        targetValue = resultCount ?: 0,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "filter_result_count"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.large, vertical = spacing.small),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppOutlinedButton(
                onClick = onReset,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = stringResource(SharedRes.strings.reset_filters))
            }
            AppButton(
                onClick = onApply,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    // The one control that closes the sheet; emphasis is the
                    // weight it can carry, as AppButton has no shape slot.
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    text = resultCount?.let {
                        stringResource(
                            SharedRes.strings.show_servers,
                            animatedResultCount
                        )
                    } ?: stringResource(SharedRes.strings.apply_filters)
                )
            }
        }
    }
}

/**
 * A bounded filter as a row of chips — the same control as every other filter
 * group in this sheet.
 *
 * These were sliders over ranges the server sets, and the ceilings make that
 * unusable: ranking runs to nearly 20,000 and group limit to 999,999, so a
 * pixel of drag moved the filter by hundreds and no player could land on a
 * round number. The ladder is built in the presentation layer by
 * [pl.cuyer.rusthub.presentation.model.FilterBuckets]; this only renders it and
 * maps a tap back to the value the filter already used, so nothing about what
 * gets sent to the API changed — only how it is picked.
 *
 * Tapping the selected chip clears the filter, matching [FilterChipGroup].
 */
@Composable
private fun FilterBucketGroup(
    option: FilterRangeOption,
    index: Int,
    onAction: (ServerAction) -> Unit
) {
    FilterChipRow(
        count = option.buckets.size,
        labelAt = { option.buckets[it].label },
        selectedAt = { option.value == option.buckets[it].value },
        onToggle = { bucketIndex ->
            val bucket = option.buckets[bucketIndex]
            onAction(
                ServerAction.OnRangeChange(
                    index,
                    if (option.value == bucket.value) null else bucket.value
                )
            )
        },
    )
}

@Composable
private fun FilterBottomSheetShimmer(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        repeat(5) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(40.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        }
    }
}


private fun sampleFilterUi(): FilterUi = FilterUi(
    lists = persistentListOf(
        FilterDropdownOption(
            label = "Map",
            options = persistentListOf("Procedural", "Barren", "Custom"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Country",
            options = persistentListOf("Germany", "France", "United States"),
            selectedIndex = null,
        ),
        FilterDropdownOption(
            label = "Region",
            options = persistentListOf("Europe", "North America", "Asia"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Difficulty",
            options = persistentListOf("Vanilla", "Softcore", "Hardcore", "PvE"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Wipe schedule",
            options = persistentListOf("Weekly", "Biweekly", "Monthly"),
            selectedIndex = null,
        ),
    ),
    sort = FilterSortOption(
        label = "Sort",
        options = persistentListOf("Last wipe", "Closest wipe", "Ranking", "Player count"),
        selected = persistentListOf(0),
    ),
    checkboxes = persistentListOf(
        FilterCheckboxOption(label = "Official", isChecked = true),
        FilterCheckboxOption(label = "Modded", isChecked = false),
        FilterCheckboxOption(label = "Verified", isChecked = true),
    ),
    ranges = persistentListOf(
        FilterRangeOption(
            label = "Max player count",
            max = 620,
            value = 200,
            buckets = persistentListOf(
                FilterBucketOption("100", 100),
                FilterBucketOption("200", 200),
                FilterBucketOption("300", 300),
                FilterBucketOption("400", 400),
                FilterBucketOption("500", 500),
                FilterBucketOption("600", 600),
            ),
        ),
        FilterRangeOption(
            label = "Group limit",
            max = 999_999,
            value = null,
            buckets = persistentListOf(
                FilterBucketOption("Solo", 1),
                FilterBucketOption("Duo", 2),
                FilterBucketOption("Trio", 3),
                FilterBucketOption("4", 4),
                FilterBucketOption("5", 5),
                FilterBucketOption("6", 6),
                FilterBucketOption("No limit", 999_999),
            ),
        ),
        FilterRangeOption(
            label = "Max ranking",
            max = 19_998,
            value = 500,
            buckets = persistentListOf(
                FilterBucketOption("Top 100", 100),
                FilterBucketOption("Top 500", 500),
                FilterBucketOption("Top 1000", 1_000),
                FilterBucketOption("Top 2500", 2_500),
                FilterBucketOption("Top 5000", 5_000),
                FilterBucketOption("Top 10000", 10_000),
            ),
        ),
    ),
    serverType = FilterServerTypeUi(
        options = persistentListOf("All", "Official", "Modded"),
    ),
).withDerivedUi()

