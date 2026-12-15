package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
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
import pl.cuyer.rusthub.ui.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.theme.spacing
import kotlin.math.roundToInt

/**
 * A tapped element: its name and live value, its problems, one control per setting the
 * engine reads (ElementSettingsSpec), then Duplicate and Delete. An element the catalog no
 * longer lists says so and offers Delete only. Typed values are kept on screen and saved
 * when the field is left or done, so a word is one undo step, not one per letter.
 */
@Composable
internal fun ElementSheet(
    element: PlacedElement,
    component: ElectricityComponent?,
    reading: ElementReading?,
    problems: List<PlanProblem>,
    rules: ElectricityRules,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.medium)
            .padding(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        ElementHeader(component = component, reading = reading)
        problems.forEach { problem -> ProblemLine(problem.type) }
        if (component == null) {
            if (problems.none { it.type == PlanProblemType.UNKNOWN_ELEMENT }) {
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
            ElementSettingsSpec.kinds(element.shortName).forEach { kind ->
                SettingControl(
                    kind = kind,
                    element = element,
                    defaults = defaults,
                    rules = rules,
                    update = update,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
            if (component != null) {
                AppOutlinedButton(
                    onClick = { onAction(ElectricityEditorAction.DuplicateElement(element.id)) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(SharedRes.strings.electricity_duplicate))
                }
            }
            AppOutlinedButton(
                onClick = { onAction(ElectricityEditorAction.DeleteElement(element.id)) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_delete))
            }
        }
    }
}

@Composable
private fun ElementHeader(component: ElectricityComponent?, reading: ElementReading?) {
    val value = nodeValue(component, reading).text(
        charging = stringResource(SharedRes.strings.electricity_charging),
        draining = stringResource(SharedRes.strings.electricity_draining),
    )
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
) {
    val settings = element.settings
    val range = ElementSettingsSpec.range(kind, element.shortName, rules) ?: TimerRange
    when (kind) {
        SettingKind.LABEL -> LabelSetting(
            label = settings.label,
            onCommit = { update(settings.copy(label = it)) },
        )
        SettingKind.BRANCH_AMOUNT -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_branch_amount),
            value = settings.branchAmount ?: defaults.branchAmount ?: range.first,
            range = range,
            onValue = { update(settings.copy(branchAmount = it)) },
        )
        SettingKind.TIMER_SECONDS -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_timer_seconds),
            value = settings.timerSeconds ?: defaults.timerSeconds ?: range.first,
            range = range,
            onValue = { update(settings.copy(timerSeconds = it)) },
        )
        SettingKind.COUNTER_TARGET -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_counter_target),
            value = settings.counterTarget ?: defaults.counterTarget ?: range.first,
            range = range,
            onValue = { update(settings.copy(counterTarget = it)) },
        )
        SettingKind.RF_FREQUENCY -> NumberSetting(
            label = stringResource(SharedRes.strings.electricity_setting_rf_frequency),
            value = settings.rfFrequency ?: defaults.rfFrequency ?: range.first,
            range = range,
            onValue = { update(settings.copy(rfFrequency = it)) },
        )
        SettingKind.SWITCHED_ON -> SwitchSetting(
            label = stringResource(SharedRes.strings.electricity_setting_switched_on),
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

/** Saved when left, on Done, or when the sheet goes; blank clears the label. */
@Composable
private fun LabelSetting(label: String?, onCommit: (String?) -> Unit) {
    var text by rememberSaveable(label) { mutableStateOf(label.orEmpty()) }
    val focusManager = LocalFocusManager.current
    val commit by rememberUpdatedState {
        if (text != label.orEmpty()) onCommit(text.trim().ifEmpty { null })
    }
    DisposableEffect(Unit) { onDispose { commit() } }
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
            .onFocusChanged { if (!it.isFocused) commit() },
    )
}

/** − and + step by one; a typed value is clamped to [range] when it is saved. */
@Composable
private fun NumberSetting(label: String, value: Int, range: IntRange, onValue: (Int) -> Unit) {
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        IconButton(
            onClick = { stepBy(-1) },
            enabled = shown > range.first,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = stringResource(SharedRes.strings.electricity_decrease),
            )
        }
        OutlinedTextField(
            value = text,
            onValueChange = { typed -> text = typed.filter(Char::isDigit).take(MAX_DIGITS) },
            label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { if (!it.isFocused) commit() },
        )
        IconButton(
            onClick = { stepBy(1) },
            enabled = shown < range.last,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(SharedRes.strings.electricity_increase),
            )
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
