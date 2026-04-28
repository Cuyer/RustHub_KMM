package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.CountryRegionMapper
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.model.FilterCheckboxOption
import pl.cuyer.rusthub.presentation.model.FilterDropdownOption
import pl.cuyer.rusthub.presentation.model.FilterRangeOption
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.util.StringProvider
import kotlin.math.roundToInt

private const val RANGE_SLIDER_DEBOUNCE_MS = 1_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterBottomSheet(
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    onDismiss: () -> Unit,
    onAction: (ServerAction) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        val header = stringResource(SharedRes.strings.filter_options.resourceId)
        Text(
            text = header,
            style = MaterialTheme.typography.titleLargeEmphasized,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(horizontal = spacing.medium)
                .semantics {
                    heading()
                    contentDescription = header
                }
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
        AnimatedContent(
            targetState = isLoadingFilters,
            transitionSpec = { defaultFadeTransition() }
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
                    Column(
                        modifier = Modifier
                            .fillMaxHeight(0.85f)
                            .verticalScroll(scrollState)
                    ) {
                        val listOptions = remember(filters.lists) {
                            filters.lists.toImmutableList()
                        }
                        val checkboxOptions = remember(filters.checkboxes) {
                            filters.checkboxes.toImmutableList()
                        }
                        val rangeOptions = remember(filters.ranges) {
                            filters.ranges.toImmutableList()
                        }
                        val onListChange: (Int, Int?) -> Unit = remember(onAction) {
                            { index, selected ->
                                onAction(ServerAction.OnDropdownChange(index, selected))
                            }
                        }
                        val onCheckboxChange: (Int, Boolean) -> Unit = remember(onAction) {
                            { index, checked ->
                                onAction(ServerAction.OnCheckboxChange(index, checked))
                            }
                        }
                        val onRangeChange: (Int, Int?) -> Unit = remember(onAction) {
                            { index, value ->
                                onAction(ServerAction.OnRangeChange(index, value))
                            }
                        }
                        FilterBottomSheetContent(
                            lists = listOptions,
                            onListChange = onListChange,
                            checkboxes = checkboxOptions,
                            onCheckboxChange = onCheckboxChange,
                            ranges = rangeOptions,
                            onRangeChange = onRangeChange
                        )
                        Spacer(Modifier.height(spacing.medium))
                        ButtonsSection(
                            modifier = Modifier.fillMaxWidth(),
                            onAction = onAction,
                            onDismiss = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterBottomSheetContent(
    lists: ImmutableList<FilterDropdownOption>,
    onListChange: (Int, Int?) -> Unit,
    checkboxes: ImmutableList<FilterCheckboxOption>,
    onCheckboxChange: (Int, Boolean) -> Unit,
    ranges: ImmutableList<FilterRangeOption>,
    onRangeChange: (Int, Int?) -> Unit
) {
    Column(
        modifier = Modifier.padding(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        DropdownFilters(
            options = lists,
            onOptionChange = onListChange
        )
        CheckboxFilters(
            options = checkboxes,
            onOptionChange = onCheckboxChange
        )
        RangeFilters(
            options = ranges,
            onOptionsChange = onRangeChange
        )
    }
}

@Composable
private fun DropdownFilters(
    options: ImmutableList<FilterDropdownOption>,
    onOptionChange: (Int, Int?) -> Unit
) {
    val stringProvider = koinInject<StringProvider>()
    val selectedCountry = options.getOrNull(1)?.let { opt ->
        opt.selectedIndex?.let { idx ->
            opt.options.getOrNull(idx)?.let { Flag.fromDisplayName(it) }
        }
    }
    val selectedRegion = options.getOrNull(2)?.let { opt ->
        opt.selectedIndex?.let { idx ->
            opt.options.getOrNull(idx)?.let { Region.fromDisplayName(it, stringProvider) }
        }
    }
    options.forEachIndexed { index, option ->
        key(option.label) {
            val enabledForIndex: (Int) -> Boolean = when (index) {
                1 -> { idx ->
                    selectedRegion?.let { region ->
                        Flag.fromDisplayName(option.options[idx])?.let { flag ->
                            CountryRegionMapper.regionForFlag(flag) == region
                        } ?: false
                    } ?: true
                }

                2 -> { idx ->
                    selectedCountry?.let { flag ->
                        val countryRegion = CountryRegionMapper.regionForFlag(flag)
                        val region = Region.fromDisplayName(option.options[idx], stringProvider)
                        countryRegion == region
                    } ?: true
                }

                else -> { _ -> true }
            }
            AppExposedDropdownMenu(
                label = option.label,
                options = remember(option.options) { option.options.toImmutableList() },
                selectedValue = option.selectedIndex,
                onSelectionChanged = { selected ->
                    onOptionChange(index, selected)
                },
                allowEmptySelection = true,
                enabledForIndex = enabledForIndex
            )
        }
    }
}

@Composable
private fun CheckboxFilters(
    options: ImmutableList<FilterCheckboxOption>,
    onOptionChange: (Int, Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        options.forEachIndexed { index, option ->
            key(option.label) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SwitchWithText(
                        text = option.label,
                        isChecked = { option.isChecked },
                        onCheckedChange = { newChecked ->
                            onOptionChange(index, newChecked)
                        }
                    )
                }
            }
        }
    }
}

private fun getVirtualValueForPlayerCount(realValue: Float?, maxIntValue: Int): Float {
    if (realValue == null) return 0f
    val stepSize = 50
    val steps = maxIntValue / stepSize
    val value = realValue.toInt()
    if (value >= maxIntValue) return steps.toFloat()
    return (value / stepSize).toFloat()
}

private fun getRealValueForPlayerCount(virtualValue: Float, maxIntValue: Int): Int {
    val stepSize = 50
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
                        val stepSize = 50
                        val positions = (maxIntValue / stepSize) + 1 // np. 1000/50=20, +1=21 pozycji
                        val steps = positions - 1 // 20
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ButtonsSection(
    modifier: Modifier = Modifier,
    onAction: (ServerAction) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.large, vertical = spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        AppButton(
            onClick = {
                onAction(ServerAction.OnClearFilters)
                onDismiss()
            },
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            Text(
                text = stringResource(SharedRes.strings.reset_filters.resourceId),
            )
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
    val sheetState = rememberModalBottomSheetState()
    val coroutineScope = rememberCoroutineScope()
    RustHubTheme {
        Surface(
            modifier = Modifier
                .fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            FilterBottomSheet(
                onDismiss = {
                    coroutineScope.launch {
                        sheetState.hide()
                    }
                },
                filters = FilterUi(),
                onAction = { },
                isLoadingFilters = false
            )
        }
    }
}
