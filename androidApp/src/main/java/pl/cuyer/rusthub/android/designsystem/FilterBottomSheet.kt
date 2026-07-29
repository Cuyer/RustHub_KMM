package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.CountryRegionMapper
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.model.FilterCheckboxOption
import pl.cuyer.rusthub.presentation.model.FilterDropdownOption
import pl.cuyer.rusthub.presentation.model.FilterRangeOption
import pl.cuyer.rusthub.presentation.model.FilterSortOption
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.util.StringProvider
import kotlin.math.roundToInt

private const val RANGE_SLIDER_DEBOUNCE_MS = 1_000L

// Indices into FilterUi.lists (see FilterUiMapper): the sheet arranges them into
// chip groups and dropdowns instead of one flat stack of dropdowns. Sort is not
// here — it lives in FilterUi.sort as a multi-select.
private const val LIST_MAP = 0
private const val LIST_COUNTRY = 1
private const val LIST_REGION = 2
private const val LIST_DIFFICULTY = 3
private const val LIST_WIPE = 4

private data class ActiveFilterChip(
    val label: String,
    val onRemove: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterBottomSheet(
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    resultCount: Int?,
    onDismiss: () -> Unit,
    onAction: (ServerAction) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        val header = stringResource(SharedRes.strings.filter_options.resourceId)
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
                            text = stringResource(SharedRes.strings.no_filters_available.resourceId),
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
            // Wrapped rather than modified directly: the section composes
            // nothing at all when no filter is active, and a node that is not
            // there cannot report that it just lost its height.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .anchorScrolledContentBelow(scrollState)
            ) {
                ActiveFiltersSection(filters = filters, onAction = onAction)
            }

            FilterSection(title = stringResource(SharedRes.strings.server_type.resourceId)) {
                ServerTypeSegmented(
                    checkboxes = remember(filters.checkboxes) {
                        filters.checkboxes.toImmutableList()
                    },
                    onAction = onAction
                )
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
                        options = remember(country.options) { country.options.toImmutableList() },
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
                    AppExposedDropdownMenu(
                        modifier = Modifier.fillMaxWidth(),
                        label = map.label,
                        options = remember(map.options) { map.options.toImmutableList() },
                        selectedValue = map.selectedIndex,
                        onSelectionChanged = { selected ->
                            onAction(ServerAction.OnDropdownChange(LIST_MAP, selected))
                        },
                        allowEmptySelection = true
                    )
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

            if (filters.ranges.isNotEmpty()) {
                FilterSection(title = stringResource(SharedRes.strings.limits.resourceId)) {
                    RangeFilters(
                        options = remember(filters.ranges) { filters.ranges.toImmutableList() },
                        onOptionsChange = { index, value ->
                            onAction(ServerAction.OnRangeChange(index, value))
                        }
                    )
                }
            }

            if (filters.sort.options.isNotEmpty()) {
                FilterSection(title = filters.sort.label) {
                    SortChipGroup(option = filters.sort, onAction = onAction)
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
private fun FilterSection(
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

private const val UNMEASURED_HEIGHT = -1

/**
 * Keeps the content below this element visually still when it changes height.
 *
 * The sheet body is one `verticalScroll` Column, so its position is an absolute
 * pixel offset. When an element above the viewport resizes, every section below
 * it slides by that much while the offset stays where it was. Toggling the last
 * sort chip removes the whole active-filters section, which is easily enough to
 * push the sort chips the user just tapped off screen. Feeding the height delta
 * back into the offset cancels the shift out.
 */
@Composable
private fun Modifier.anchorScrolledContentBelow(scrollState: ScrollState): Modifier {
    var measuredHeight by remember { mutableIntStateOf(UNMEASURED_HEIGHT) }
    // Part of a correction that the scroll range could not absorb yet, see below.
    var pendingCorrection by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pendingCorrection) {
        if (pendingCorrection == 0f) return@LaunchedEffect
        scrollState.scrollBy(pendingCorrection)
        pendingCorrection = 0f
    }

    return this.onSizeChanged { size ->
        val previousHeight = measuredHeight
        measuredHeight = size.height
        if (previousHeight == UNMEASURED_HEIGHT || previousHeight == size.height) {
            return@onSizeChanged
        }

        // Correct only for a resize the user cannot see. While any part of this
        // element is still on screen its resize is the feedback for the tap, and
        // sliding the sheet out from under them would be the worse bug.
        val offset = scrollState.value
        if (offset <= 0 || previousHeight > offset) return@onSizeChanged

        // This runs while measuring, before the scroll container has widened its
        // range to match the taller content, so a correction that scrolls further
        // down than the old range allowed gets clipped here. Whatever is left
        // over is applied by the effect above, once the range has caught up.
        val delta = (size.height - previousHeight).toFloat()
        pendingCorrection = delta - scrollState.dispatchRawDelta(delta)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFiltersSection(
    filters: FilterUi,
    onAction: (ServerAction) -> Unit
) {
    val chips = buildList {
        filters.lists.forEachIndexed { index, opt ->
            val selected = opt.selectedIndex ?: return@forEachIndexed
            val label = opt.options.getOrNull(selected) ?: return@forEachIndexed
            add(ActiveFilterChip(label) { onAction(ServerAction.OnDropdownChange(index, null)) })
        }
        filters.sort.selected.forEach { optionIndex ->
            val label = filters.sort.options.getOrNull(optionIndex) ?: return@forEach
            add(ActiveFilterChip(label) { onAction(ServerAction.OnSortToggle(optionIndex)) })
        }
        filters.checkboxes.forEachIndexed { index, checkbox ->
            if (checkbox.isChecked) {
                add(ActiveFilterChip(checkbox.label) {
                    onAction(ServerAction.OnCheckboxChange(index, false))
                })
            }
        }
        filters.ranges.forEachIndexed { index, range ->
            val value = range.value
            if (value != null && value != 0) {
                add(ActiveFilterChip("${range.label}: $value") {
                    onAction(ServerAction.OnRangeChange(index, null))
                })
            }
        }
    }
    if (chips.isEmpty()) return
    FilterSection(title = stringResource(SharedRes.strings.active_filters.resourceId)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            chips.forEach { chip ->
                key(chip.label) {
                    InputChip(
                        selected = true,
                        onClick = chip.onRemove,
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerTypeSegmented(
    checkboxes: ImmutableList<FilterCheckboxOption>,
    onAction: (ServerAction) -> Unit
) {
    val official = checkboxes.getOrNull(0)?.isChecked == true
    val modded = checkboxes.getOrNull(1)?.isChecked == true
    val selectedIndex = when {
        modded -> 2
        official -> 1
        else -> 0
    }
    val labels = listOf(
        stringResource(SharedRes.strings.all.resourceId),
        stringResource(SharedRes.strings.official.resourceId),
        stringResource(SharedRes.strings.modded.resourceId)
    )
    // Connected button group — the Expressive successor of the segmented
    // button, with per-position corner shapes and press morphing.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            ToggleButton(
                checked = selectedIndex == index,
                onCheckedChange = {
                    when (index) {
                        0 -> {
                            if (official) onAction(ServerAction.OnCheckboxChange(0, false))
                            if (modded) onAction(ServerAction.OnCheckboxChange(1, false))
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
                    labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(label)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipGroup(
    option: FilterDropdownOption,
    index: Int,
    onAction: (ServerAction) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        option.options.forEachIndexed { optionIndex, label ->
            key(label) {
                val selected = option.selectedIndex == optionIndex
                FilterChip(
                    selected = selected,
                    onClick = {
                        onAction(
                            ServerAction.OnDropdownChange(
                                index,
                                if (selected) null else optionIndex
                            )
                        )
                    },
                    label = { Text(label) }
                )
            }
        }
    }
}

// Same look as [FilterChipGroup], but multi-select: several sort keys can be
// active at once (their pick order is the sort priority), so a chip toggles
// itself instead of replacing the selection.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortChipGroup(
    option: FilterSortOption,
    onAction: (ServerAction) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        option.options.forEachIndexed { optionIndex, label ->
            key(label) {
                FilterChip(
                    selected = optionIndex in option.selected,
                    onClick = { onAction(ServerAction.OnSortToggle(optionIndex)) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun FilterApplyBar(
    resultCount: Int?,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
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
                Text(text = stringResource(SharedRes.strings.reset_filters.resourceId))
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
                    text = resultCount?.let {
                        stringResource(SharedRes.strings.show_servers.resourceId, it)
                    } ?: stringResource(SharedRes.strings.apply_filters.resourceId)
                )
            }
        }
    }
}

private fun getVirtualValueForPlayerCount(realValue: Float?, maxIntValue: Int): Float {
    if (realValue == null) return 0f
    val stepSize = 100
    val steps = maxIntValue / stepSize
    val value = realValue.toInt()
    if (value >= maxIntValue) return steps.toFloat()
    return (value / stepSize).toFloat()
}

private fun getRealValueForPlayerCount(virtualValue: Float, maxIntValue: Int): Int {
    val stepSize = 100
    val steps = maxIntValue / stepSize
    val idx = virtualValue.roundToInt().coerceIn(0, steps)
    return if (idx == steps) maxIntValue else (idx * stepSize)
}

private fun getVirtualValueForRanking(realValue: Float?, maxIntValue: Int): Float {
    if (realValue == null) return 0f
    val stepSize = 100
    val steps = maxIntValue / stepSize
    val value = realValue.toInt()
    if (value >= maxIntValue) return steps.toFloat()
    return (value / stepSize).toFloat()
}

private fun getRealValueForRanking(virtualValue: Float, maxIntValue: Int): Int {
    val stepSize = 100
    val steps = maxIntValue / stepSize
    val idx = virtualValue.roundToInt().coerceIn(0, steps)
    return if (idx == steps) maxIntValue else (idx * stepSize)
}

private fun getVirtualValueForIndex1(realValue: Float?, maxIntValue: Int): Float {
    return when (realValue?.toInt()) {
        0 -> 0f
        1 -> 1f
        2 -> 2f
        3 -> 3f
        4 -> 4f
        5 -> 5f
        6 -> 6f
        maxIntValue -> 7f
        null -> 0f
        else -> 7f // Unknown values map to MAX
    }
}

private fun getRealValueForIndex1(virtualValue: Float, maxIntValue: Int): Int {
    return when (virtualValue.roundToInt().coerceIn(0, 7)) {
        0 -> 0
        1 -> 1
        2 -> 2
        3 -> 3
        4 -> 4
        5 -> 5
        6 -> 6
        else -> maxIntValue // Position 7 and others map to MAX
    }
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
private fun SingleRangeSlider(
    label: String,
    initialValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    formatValue: (Float) -> String,
    valueForChange: (Float) -> Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val coercedInitialValue = initialValue.coerceIn(valueRange.start, valueRange.endInclusive)
    val sliderState = rememberSliderState(
        value = coercedInitialValue,
        valueRange = valueRange,
        steps = steps
    )
    val currentValueForChange by rememberUpdatedState(valueForChange)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var lastSyncedValue by remember { mutableStateOf(currentValueForChange(coercedInitialValue)) }

    LaunchedEffect(coercedInitialValue, valueRange, steps) {
        if (sliderState.value != coercedInitialValue) {
            sliderState.value = coercedInitialValue
        }
        lastSyncedValue = currentValueForChange(coercedInitialValue)
    }

    LaunchedEffect(sliderState) {
        snapshotFlow { currentValueForChange(sliderState.value) }
            .distinctUntilChanged()
            .debounce(RANGE_SLIDER_DEBOUNCE_MS)
            .collect { value ->
                if (value == lastSyncedValue) {
                    return@collect
                }
                lastSyncedValue = value
                currentOnValueChange(value)
            }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        Text(
            text = "$label: ${formatValue(sliderState.value)}",
            style = MaterialTheme.typography.bodyMedium
        )
        Slider(
            state = sliderState
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeFilters(
    options: ImmutableList<FilterRangeOption>,
    onOptionsChange: (Int, Int?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        options.forEachIndexed { index, option ->
            key(option.label) {
                val maxIntValue = option.max
                when (index) {
                    0 -> { // Player count slider
                        val stepSize = 100
                        val positions = (maxIntValue / stepSize) + 1
                        val steps = positions - 1
                        val virtualValueRange = 0f..steps.toFloat() // 0..20
                        val initialValue = remember(option.value, maxIntValue) {
                            getVirtualValueForPlayerCount(option.value?.toFloat(), maxIntValue)
                        }
                        SingleRangeSlider(
                            label = option.label,
                            initialValue = initialValue,
                            valueRange = virtualValueRange,
                            steps = steps,
                            formatValue = { virtualValue ->
                                getRealValueForPlayerCount(virtualValue, maxIntValue).toString()
                            },
                            valueForChange = { virtualValue ->
                                getRealValueForPlayerCount(virtualValue, maxIntValue)
                            },
                            onValueChange = { value -> onOptionsChange(index, value) }
                        )
                    }
                    2 -> { // Ranking slider
                        val stepSize = 100
                        val positions = (maxIntValue / stepSize) + 1 // np. 3500/100=35, +1=36 pozycji
                        val steps = positions - 1 // 35
                        val virtualValueRange = 0f..steps.toFloat() // 0..35
                        val initialValue = remember(option.value, maxIntValue) {
                            getVirtualValueForRanking(option.value?.toFloat(), maxIntValue)
                        }
                        SingleRangeSlider(
                            label = option.label,
                            initialValue = initialValue,
                            valueRange = virtualValueRange,
                            steps = steps,
                            formatValue = { virtualValue ->
                                getRealValueForRanking(virtualValue, maxIntValue).toString()
                            },
                            valueForChange = { virtualValue ->
                                getRealValueForRanking(virtualValue, maxIntValue)
                            },
                            onValueChange = { value -> onOptionsChange(index, value) }
                        )
                    }
                    1 -> { // Group limit slider
                        val positions = 8 // 0..6 + max
                        val steps = positions - 1 // 7
                        val virtualValueRange = 0f..steps.toFloat() // 0..7
                        val initialValue = remember(option.value, maxIntValue) {
                            getVirtualValueForIndex1(option.value?.toFloat(), maxIntValue)
                        }
                        SingleRangeSlider(
                            label = option.label,
                            initialValue = initialValue,
                            valueRange = virtualValueRange,
                            steps = steps,
                            formatValue = { virtualValue ->
                                getRealValueForIndex1(virtualValue, maxIntValue).toString()
                            },
                            valueForChange = { virtualValue ->
                                getRealValueForIndex1(virtualValue, maxIntValue)
                            },
                            onValueChange = { value -> onOptionsChange(index, value) }
                        )
                    }
                    else -> {
                        val initialValue = remember(option.value, option.max.toFloat(), index) {
                            option.value?.toFloat() ?: option.max.toFloat()
                        }
                        SingleRangeSlider(
                            label = option.label,
                            initialValue = initialValue,
                            valueRange = 0f..option.max.toFloat(),
                            steps = 0,
                            formatValue = { realValue ->
                                realValue.toInt().toString()
                            },
                            valueForChange = { realValue -> realValue.toInt() },
                            onValueChange = { value -> onOptionsChange(index, value) }
                        )
                    }
                }
            }
        }
    }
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

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun FilterBottomSheetPreview() {
    RustHubTheme {
        Surface(
            modifier = Modifier
                .fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            FilterBottomSheet(
                onDismiss = { },
                filters = FilterUi(),
                resultCount = 142,
                onAction = { },
                isLoadingFilters = false
            )
        }
    }
}

private fun sampleFilterUi(): FilterUi = FilterUi(
    lists = listOf(
        FilterDropdownOption(
            label = "Map",
            options = listOf("Procedural", "Barren", "Custom"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Country",
            options = listOf("Germany", "France", "United States"),
            selectedIndex = null,
        ),
        FilterDropdownOption(
            label = "Region",
            options = listOf("Europe", "North America", "Asia"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Difficulty",
            options = listOf("Vanilla", "Softcore", "Hardcore", "PvE"),
            selectedIndex = 0,
        ),
        FilterDropdownOption(
            label = "Wipe schedule",
            options = listOf("Weekly", "Biweekly", "Monthly"),
            selectedIndex = null,
        ),
    ),
    sort = FilterSortOption(
        label = "Sort",
        options = listOf("Ranking", "Player count", "Closest wipe"),
        selected = listOf(0),
    ),
    checkboxes = listOf(
        FilterCheckboxOption(label = "Official", isChecked = true),
        FilterCheckboxOption(label = "Modded", isChecked = false),
    ),
    ranges = listOf(
        FilterRangeOption(label = "Max player count", max = 2000, value = 200),
        FilterRangeOption(label = "Group limit", max = 8, value = null),
        FilterRangeOption(label = "Max ranking", max = 3500, value = null),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "Filters — loaded", showBackground = true, heightDp = 920)
@Composable
private fun FilterBottomSheetLoadedPreview() {
    val context = LocalContext.current
    RustHubTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            FilterBottomSheetLoaded(
                filters = sampleFilterUi(),
                resultCount = 142,
                onAction = { },
                onDismiss = { },
                stringProvider = StringProvider(context),
            )
        }
    }
}
