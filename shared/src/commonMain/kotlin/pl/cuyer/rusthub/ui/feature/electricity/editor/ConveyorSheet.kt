package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.electricity_conveyor_add
import pl.cuyer.rusthub.electricity_conveyor_category
import pl.cuyer.rusthub.electricity_conveyor_count
import pl.cuyer.rusthub.electricity_conveyor_hint_all
import pl.cuyer.rusthub.electricity_conveyor_hint_any
import pl.cuyer.rusthub.electricity_conveyor_hint_except
import pl.cuyer.rusthub.electricity_conveyor_limit_buffer
import pl.cuyer.rusthub.electricity_conveyor_limit_keep
import pl.cuyer.rusthub.electricity_conveyor_limit_max
import pl.cuyer.rusthub.electricity_conveyor_limits_note
import pl.cuyer.rusthub.electricity_conveyor_mode_all
import pl.cuyer.rusthub.electricity_conveyor_mode_any
import pl.cuyer.rusthub.electricity_conveyor_mode_except
import pl.cuyer.rusthub.electricity_conveyor_remove
import pl.cuyer.rusthub.electricity_conveyor_title
import pl.cuyer.rusthub.electricity_pipe_all
import pl.cuyer.rusthub.electricity_pipe_everything
import pl.cuyer.rusthub.electricity_pipe_except
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConveyorEdits
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * "What goes down the pipe" (doc §10.13): the conveyor's mode and filters. [editable] is false
 * in simulation mode, where the sheet shows the filters without changing them.
 */
@Composable
internal fun ConveyorSection(
    settings: ConveyorSettings?,
    storage: StorageCatalog,
    rules: ElectricityRules,
    editable: Boolean,
    onChange: (ConveyorSettings) -> Unit,
) {
    val current = settings ?: ConveyorSettings()
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            text = stringResource(SharedRes.strings.electricity_conveyor_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            ConveyorMode.entries.forEachIndexed { index, mode ->
                AppSegment(
                    checked = current.mode == mode,
                    onClick = { if (editable) onChange(ConveyorEdits.setMode(current, mode)) },
                    position = segmentPosition(index, ConveyorMode.entries.size),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(mode.label()), maxLines = 1)
                }
            }
        }
        Text(
            text = stringResource(current.mode.hint()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        current.filters.forEachIndexed { index, filter ->
            FilterRow(
                filter = filter,
                storage = storage,
                editable = editable,
                onLimits = { max, buffer, keep ->
                    onChange(ConveyorEdits.setLimits(current, index, max, buffer, keep))
                },
                onRemove = { onChange(ConveyorEdits.remove(current, index)) },
            )
        }
        if (current.filters.isNotEmpty()) {
            Text(
                text = stringResource(SharedRes.strings.electricity_conveyor_limits_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(
                SharedRes.strings.electricity_conveyor_count,
                current.filters.size,
                ConveyorEdits.maxFilters(rules),
            ),
            style = MaterialTheme.typography.labelMedium,
        )
        if (editable) {
            if (picking) {
                ItemPicker(
                    storage = storage,
                    includeCategories = true,
                    onItem = { item ->
                        onChange(ConveyorEdits.addItem(current, item.shortName, rules))
                        picking = false
                    },
                    onCategory = { category ->
                        onChange(ConveyorEdits.addCategory(current, category, rules))
                        picking = false
                    },
                    onDismiss = { picking = false },
                )
            } else {
                OutlinedButton(
                    onClick = { picking = true },
                    enabled = ConveyorEdits.canAdd(current, rules) && storage.items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(SharedRes.strings.electricity_conveyor_add))
                }
            }
        }
    }
}

@Composable
private fun FilterRow(
    filter: ConveyorFilter,
    storage: StorageCatalog,
    editable: Boolean,
    onLimits: (max: Int, buffer: Int, keep: Int) -> Unit,
    onRemove: () -> Unit,
) {
    val item = filter.item?.let(storage.items::get)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(spacing.small),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                AppAsyncImage(
                    imageUrl = item?.iconUrl,
                    contentDescription = null,
                    modifier = Modifier.size(FilterIcon),
                )
                Text(
                    text = filterName(filter, storage),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (editable) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(
                                SharedRes.strings.electricity_conveyor_remove,
                            ),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                LimitField(
                    label = stringResource(SharedRes.strings.electricity_conveyor_limit_max),
                    value = filter.maxInDestination,
                    enabled = editable,
                    onValue = { onLimits(it, filter.buffer, filter.keepInSource) },
                    modifier = Modifier.weight(1f),
                )
                LimitField(
                    label = stringResource(SharedRes.strings.electricity_conveyor_limit_buffer),
                    value = filter.buffer,
                    enabled = editable,
                    onValue = { onLimits(filter.maxInDestination, it, filter.keepInSource) },
                    modifier = Modifier.weight(1f),
                )
                LimitField(
                    label = stringResource(SharedRes.strings.electricity_conveyor_limit_keep),
                    value = filter.keepInSource,
                    enabled = editable,
                    onValue = { onLimits(filter.maxInDestination, filter.buffer, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A limit typed in digits, committed when the field loses focus or on Done. */
@Composable
private fun LimitField(
    label: String,
    value: Int,
    enabled: Boolean,
    onValue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable(value) { mutableStateOf(value.toString()) }
    val focusManager = LocalFocusManager.current
    val commit by rememberUpdatedState {
        val typed = text.toIntOrNull()
        if (typed != null && typed != value) onValue(typed) else text = value.toString()
    }
    OutlinedTextField(
        value = text,
        onValueChange = { typed -> text = typed.filter(Char::isDigit).take(LIMIT_DIGITS) },
        label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = modifier.onFocusChanged { if (!it.isFocused) commit() },
    )
}

/** What a filter matches, by name: the item's, or "Category: Resources". */
@Composable
internal fun filterName(filter: ConveyorFilter, storage: StorageCatalog): String {
    val item = filter.item
    return when {
        item != null -> storage.items[item]?.name ?: item
        else -> stringResource(
            SharedRes.strings.electricity_conveyor_category,
            filter.category.orEmpty(),
        )
    }
}

/** What a pipe carries under [settings]: the pipe chip's words (doc §10.13). */
@Composable
internal fun pipeCarries(settings: ConveyorSettings?, storage: StorageCatalog): String {
    val names = settings?.filters.orEmpty().associateWith { filterName(it, storage) }
    val everything = stringResource(SharedRes.strings.electricity_pipe_everything)
    val allOf = SharedRes.strings.electricity_pipe_all
    val except = SharedRes.strings.electricity_pipe_except
    val listed = names.values.joinToString(", ")
    val allOfText = if (names.isEmpty()) "" else stringResource(allOf, listed)
    val exceptText = if (names.isEmpty()) "" else stringResource(except, listed)
    return pipeCarriesText(
        settings = settings,
        name = { names.getValue(it) },
        everything = everything,
        allOf = { allOfText },
        except = { exceptText },
    )
}

/**
 * The pipe chip's words for [settings], from the given words: with no filters a conveyor
 * moves everything in every mode, as the engine does (§11.4); else its filters' [name]s, as
 * "all of" them or "everything except" them by mode.
 */
internal fun pipeCarriesText(
    settings: ConveyorSettings?,
    name: (ConveyorFilter) -> String,
    everything: String,
    allOf: (String) -> String,
    except: (String) -> String,
): String {
    val current = settings ?: ConveyorSettings()
    if (current.filters.isEmpty()) return everything
    val names = current.filters.joinToString(", ") { name(it) }
    return when (current.mode) {
        ConveyorMode.ANY -> names
        ConveyorMode.ALL -> allOf(names)
        ConveyorMode.EXCEPT -> except(names)
    }
}

private fun ConveyorMode.label(): StringResource = when (this) {
    ConveyorMode.ANY -> SharedRes.strings.electricity_conveyor_mode_any
    ConveyorMode.ALL -> SharedRes.strings.electricity_conveyor_mode_all
    ConveyorMode.EXCEPT -> SharedRes.strings.electricity_conveyor_mode_except
}

private fun ConveyorMode.hint(): StringResource = when (this) {
    ConveyorMode.ANY -> SharedRes.strings.electricity_conveyor_hint_any
    ConveyorMode.ALL -> SharedRes.strings.electricity_conveyor_hint_all
    ConveyorMode.EXCEPT -> SharedRes.strings.electricity_conveyor_hint_except
}

private const val LIMIT_DIGITS = 5
private val FilterIcon = 32.dp
