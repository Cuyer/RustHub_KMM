package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.electricity_add_label
import pl.cuyer.rusthub.electricity_charging
import pl.cuyer.rusthub.electricity_decrease
import pl.cuyer.rusthub.electricity_delete
import pl.cuyer.rusthub.electricity_draining
import pl.cuyer.rusthub.electricity_duplicate
import pl.cuyer.rusthub.electricity_increase
import pl.cuyer.rusthub.electricity_problem_unknown_element
import pl.cuyer.rusthub.electricity_setting_branch_amount
import pl.cuyer.rusthub.electricity_setting_counter_target
import pl.cuyer.rusthub.electricity_setting_label
import pl.cuyer.rusthub.electricity_setting_rf_frequency
import pl.cuyer.rusthub.electricity_setting_start_level
import pl.cuyer.rusthub.electricity_setting_switched_on
import pl.cuyer.rusthub.electricity_setting_timer_seconds
import pl.cuyer.rusthub.electricity_setting_water_fresh
import pl.cuyer.rusthub.electricity_setting_water_salt
import pl.cuyer.rusthub.electricity_setting_water_source
import pl.cuyer.rusthub.electricity_setting_wind
import pl.cuyer.rusthub.electricity_unknown_element
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.electricity_setting_lit

/**
 * A tapped element: its name and live value with Duplicate and Delete beside them, its
 * problems, then one control per setting the engine reads (ElementSettingsSpec). An element
 * the catalog no longer lists says so and offers Delete only. Typed values are kept on screen
 * and saved when the field is left or done, so a word is one undo step, not one per letter.
 */
@Composable
internal fun ElementSheet(
    element: PlacedElement,
    component: ElectricityComponent?,
    reading: ElementReading?,
    problems: ImmutableList<PlanProblem>,
    rules: ElectricityRules,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
    storage: StorageCatalog = StorageCatalog.Empty,
    /** False in simulation mode: the industrial sections show without changing the plan. */
    editable: Boolean = true,
    editLabel: Boolean = false,
    onLabelOpened: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.medium)
            .padding(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        val edits = sheetEdits(editable = editable, known = component != null)
        ElementHeader(
            component = component,
            reading = reading,
            storage = storage,
            onDuplicate = if (edits.duplicate) {
                { onAction(ElectricityEditorAction.DuplicateElement(element.id)) }
            } else {
                null
            },
            onDelete = if (edits.delete) {
                { onAction(ElectricityEditorAction.DeleteElement(element.id)) }
            } else {
                null
            },
        )
        problems.forEach { problem -> ProblemLine(problem.type) }
        if (component == null) {
            val missing = setOf(PlanProblemType.UNKNOWN_ELEMENT, PlanProblemType.LISTS_MISSING)
            if (problems.none { it.type in missing }) {
                ProblemLine(PlanProblemType.UNKNOWN_ELEMENT)
            }
        } else {
            val defaults = remember(element.shortName, rules) {
                ElementSettingsSpec.defaults(element.shortName, rules)
            }
            val update: (ElementSettings) -> Unit = { settings ->
                if (settings != element.settings) {
                    onAction(ElectricityEditorAction.UpdateSettings(element.id, settings))
                }
            }
            if (edits.settings) ElementSettingsSpec.kinds(element.shortName).forEach { kind ->
                SettingControl(
                    kind = kind,
                    element = element,
                    defaults = defaults,
                    rules = rules,
                    update = update,
                    editLabel = editLabel,
                    onLabelOpened = onLabelOpened,
                )
            }
            if (element.shortName in IndustrialParts.containers) {
                ContainerSection(
                    shortName = element.shortName,
                    contents = if (editable) {
                        element.settings.contents
                    } else {
                        reading?.contents ?: element.settings.contents
                    },
                    storage = storage,
                    editable = editable,
                    onAdd = { item, amount ->
                        onAction(
                            ElectricityEditorAction.AddContainerItems(element.id, item, amount),
                        )
                    },
                    onFill = { item ->
                        onAction(ElectricityEditorAction.FillContainer(element.id, item))
                    },
                    onClear = { update(element.settings.copy(contents = emptyList())) },
                )
            }
            if (element.shortName == IndustrialParts.CONVEYOR) {
                ConveyorSection(
                    settings = element.settings.conveyor,
                    storage = storage,
                    rules = rules,
                    editable = editable,
                    onChange = { update(element.settings.copy(conveyor = it)) },
                )
            }
        }
    }
}

@Composable
private fun ElementHeader(
    component: ElectricityComponent?,
    reading: ElementReading?,
    storage: StorageCatalog,
    onDuplicate: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val value = nodeValue(component, reading, storage).localized(storage)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        Box(
            modifier = Modifier
                .size(HeaderIconBox)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AppAsyncImage(
                imageUrl = component?.iconUrl,
                contentDescription = null,
                modifier = Modifier.size(HeaderIcon),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = component?.name
                    ?: stringResource(SharedRes.strings.electricity_unknown_element),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onDuplicate != null) {
            IconButton(onClick = onDuplicate, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(SharedRes.strings.electricity_duplicate),
                )
            }
        }
        if (onDelete != null) DeleteIconButton(onClick = onDelete)
    }
}

/** What a tapped element's sheet lets the player change. */
internal data class SheetEdits(val duplicate: Boolean, val delete: Boolean, val settings: Boolean)

/**
 * The edits a sheet offers: none while it is read-only (in simulation), and for a part the
 * catalog no longer lists only Delete.
 */
internal fun sheetEdits(editable: Boolean, known: Boolean): SheetEdits =
    SheetEdits(duplicate = editable && known, delete = editable, settings = editable && known)

/** The sheets' Delete: a bin in the header. Undo brings back what it removes. */
@Composable
internal fun DeleteIconButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
        ),
    ) {
        Icon(
            imageVector = Icons.Filled.Delete,
            contentDescription = stringResource(SharedRes.strings.electricity_delete),
        )
    }
}

@Composable
private fun ProblemLine(type: PlanProblemType) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(type.message()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun SettingControl(
    kind: SettingKind,
    element: PlacedElement,
    defaults: ElementSettings,
    rules: ElectricityRules,
    update: (ElementSettings) -> Unit,
    editLabel: Boolean,
    onLabelOpened: () -> Unit,
) {
    val settings = element.settings
    val range = ElementSettingsSpec.range(kind, element.shortName, rules) ?: TimerRange
    when (kind) {
        SettingKind.LABEL -> LabelSetting(
            label = settings.label,
            editRequest = editLabel,
            onEditStarted = onLabelOpened,
            onCommit = { update(settings.copy(label = it)) },
        )
        SettingKind.BRANCH_AMOUNT -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_branch_amount),
            value = settings.branchAmount ?: defaults.branchAmount ?: range.first,
            min = range.first,
            max = range.last,
            onValue = { update(settings.copy(branchAmount = it)) },
        )
        SettingKind.TIMER_SECONDS -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_timer_seconds),
            value = settings.timerSeconds ?: defaults.timerSeconds ?: range.first,
            min = range.first,
            max = range.last,
            onValue = { update(settings.copy(timerSeconds = it)) },
        )
        SettingKind.COUNTER_TARGET -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_counter_target),
            value = settings.counterTarget ?: defaults.counterTarget ?: range.first,
            min = range.first,
            max = range.last,
            onValue = { update(settings.copy(counterTarget = it)) },
        )
        SettingKind.RF_FREQUENCY -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_rf_frequency),
            value = settings.rfFrequency ?: defaults.rfFrequency ?: range.first,
            min = range.first,
            max = range.last,
            onValue = { update(settings.copy(rfFrequency = it)) },
        )
        SettingKind.SWITCHED_ON -> SwitchSetting(
            label = stringResource(
                if (element.shortName in ElementSettingsSpec.litFurnaces) {
                    SharedRes.strings.electricity_setting_lit
                } else {
                    SharedRes.strings.electricity_setting_switched_on
                },
            ),
            checked = settings.switchedOn,
            onCheckedChange = { update(settings.copy(switchedOn = it)) },
        )
        SettingKind.WATER_SOURCE -> WaterSetting(
            source = settings.waterSource ?: defaults.waterSource ?: WaterSource.FRESH,
            onSource = { update(settings.copy(waterSource = it)) },
        )
        SettingKind.WIND_PERCENT -> PercentSetting(
            label = stringResource(SharedRes.strings.electricity_setting_wind),
            value = settings.windPercent ?: defaults.windPercent ?: 0,
            onValue = { update(settings.copy(windPercent = it)) },
        )
        SettingKind.START_LEVEL -> PercentSetting(
            label = stringResource(SharedRes.strings.electricity_setting_start_level),
            value = settings.startLevelPercent,
            onValue = { update(settings.copy(startLevelPercent = it)) },
        )
    }
}

/**
 * A part without a label offers "+ Label"; a tap opens the field, focused. Saved when left,
 * on Done, or when the sheet goes; blank clears the label and brings the button back.
 * [editRequest] (a hold menu's label pick) opens and focuses the field the same way, labelled
 * or not, and [onEditStarted] reports it taken.
 */
@Composable
private fun LabelSetting(
    label: String?,
    editRequest: Boolean,
    onEditStarted: () -> Unit,
    onCommit: (String?) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var focusWanted by remember { mutableStateOf(false) }
    LaunchedEffect(editRequest) {
        if (editRequest) {
            editing = true
            focusWanted = true
            onEditStarted()
        }
    }
    if (!showsLabelField(label, editing)) {
        TextButton(
            onClick = {
                editing = true
                focusWanted = true
            },
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(text = stringResource(SharedRes.strings.electricity_add_label))
        }
        return
    }
    var text by rememberSaveable(label) { mutableStateOf(label.orEmpty()) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    // A field reports "not focused" as it appears; only leaving it after focus saves.
    var hadFocus by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState {
        if (text != label.orEmpty()) onCommit(text.trim().ifEmpty { null })
    }
    DisposableEffect(Unit) { onDispose { commit() } }
    // A blank field is open because the player asked for it: back after a rotation, it asks
    // for focus again.
    LaunchedEffect(Unit) {
        if (label.isNullOrBlank()) focusWanted = true
    }
    LaunchedEffect(focusWanted) {
        if (focusWanted) {
            focusRequester.requestFocus()
            focusWanted = false
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.length <= LABEL_MAX_LENGTH) text = it },
        label = { Text(text = stringResource(SharedRes.strings.electricity_setting_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged {
                if (it.isFocused) {
                    hadFocus = true
                } else if (hadFocus) {
                    hadFocus = false
                    commit()
                    editing = false
                }
            },
    )
}

/** Whether the label shows its field: when the part has one, or the player asked to add one. */
internal fun showsLabelField(label: String?, editing: Boolean): Boolean =
    editing || !label.isNullOrBlank()

/**
 * Farming's connected stepper: − | the value | +, with the label above. The value can be
 * typed too (timers go to a day); − and + step by one, and a typed value is clamped to
 * [range] when it is saved.
 */
@Composable
private fun NumberSetting(label: String, value: Int, min: Int, max: Int, onValue: (Int) -> Unit) {
    val range = min..max
    var text by rememberSaveable(value) { mutableStateOf(value.toString()) }
    val focusManager = LocalFocusManager.current
    val commit by rememberUpdatedState {
        val typed = text.toIntOrNull()?.coerceIn(range)
        if (typed != null && typed != value) onValue(typed) else text = value.toString()
    }
    DisposableEffect(Unit) { onDispose { commit() } }
    val stepBy: (Int) -> Unit = { step ->
        val next = stepNumber(text, value, range, step)
        text = next.toString()
        if (next != value) onValue(next)
    }
    val shown = text.toIntOrNull()?.coerceIn(range) ?: value
    val leading = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val middle = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val trailing = ButtonGroupDefaults.connectedTrailingButtonShapes()
    val plateColor = MaterialTheme.colorScheme.onSecondaryContainer
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            FilledTonalIconButton(
                onClick = { stepBy(-1) },
                enabled = shown > range.first,
                shapes = IconButtonDefaults.shapes(
                    shape = leading.shape,
                    pressedShape = leading.pressedShape,
                ),
                modifier = Modifier.size(StepperHeight),
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = stringResource(SharedRes.strings.electricity_decrease),
                )
            }
            Surface(
                shape = middle.shape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = plateColor,
                modifier = Modifier
                    .weight(1f)
                    .height(StepperHeight),
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { typed ->
                        text = typed.filter(Char::isDigit).take(MAX_DIGITS)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = plateColor,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(plateColor),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    // The whole plate is the field, so a tap anywhere on it types.
                    decorationBox = { field ->
                        Box(
                            modifier = Modifier.padding(horizontal = spacing.small),
                            contentAlignment = Alignment.Center,
                        ) { field() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = label }
                        .onFocusChanged { if (!it.isFocused) commit() },
                )
            }
            FilledTonalIconButton(
                onClick = { stepBy(1) },
                enabled = shown < range.last,
                shapes = IconButtonDefaults.shapes(
                    shape = trailing.shape,
                    pressedShape = trailing.pressedShape,
                ),
                modifier = Modifier.size(StepperHeight),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(SharedRes.strings.electricity_increase),
                )
            }
        }
    }
}

@Composable
private fun SwitchSetting(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinRowHeight)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun WaterSetting(source: WaterSource, onSource: (WaterSource) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        Text(
            text = stringResource(SharedRes.strings.electricity_setting_water_source),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            AppSegment(
                checked = source == WaterSource.FRESH,
                onClick = { onSource(WaterSource.FRESH) },
                position = SegmentPosition.LEADING,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_setting_water_fresh))
            }
            AppSegment(
                checked = source == WaterSource.SALT,
                onClick = { onSource(WaterSource.SALT) },
                position = SegmentPosition.TRAILING,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_setting_water_salt))
            }
        }
    }
}

/** 0–100 %, saved when the thumb is let go: one undo step per drag. */
@Composable
private fun PercentSetting(label: String, value: Int, onValue: (Int) -> Unit) {
    val slider = rememberSliderState(value = value.toFloat(), trackRange = 0f..PERCENT_MAX)
    // Undo and redo move the thumb too.
    LaunchedEffect(value) { slider.value = value.toFloat() }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${slider.value.roundToInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            state = slider,
            onValueChange = { slider.value = it },
            onValueChangeFinished = {
                val picked = slider.value.roundToInt()
                if (picked != value) onValue(picked)
            },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

/**
 * The number a − or + tap saves: it steps from what the field shows, so a typed number is
 * kept, and only a blank or unreadable field steps from the saved [value].
 */
internal fun stepNumber(text: String, value: Int, range: IntRange, step: Int): Int {
    val from = text.toIntOrNull()?.coerceIn(range) ?: value
    return (from + step).coerceIn(range)
}

private const val LABEL_MAX_LENGTH = 32
private const val MAX_DIGITS = 9
private const val PERCENT_MAX = 100f

/** The game takes any timer length; the sheet keeps it to a day. */
private val TimerRange = 1..86_400

private val HeaderIconBox = 48.dp
private val HeaderIcon = 36.dp
private val MinRowHeight = 48.dp
private val StepperHeight = 48.dp
