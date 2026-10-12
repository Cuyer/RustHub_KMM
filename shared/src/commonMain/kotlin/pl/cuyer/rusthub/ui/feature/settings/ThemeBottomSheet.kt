@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package pl.cuyer.rusthub.ui.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.dark
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.dynamic_colors
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.light
import pl.cuyer.rusthub.select_theme
import pl.cuyer.rusthub.system
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.AppSwitch
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.ui.util.supportsDynamicColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemeBottomSheet(
    sheetState: SheetState,
    current: Theme,
    dynamicColors: Boolean,
    useSystemColors: Boolean,
    onThemeChange: (Theme) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onUseSystemColorsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        // No dividers. Expressive separates with tonal containers and spacing;
        // a rule between a heading and the one control it names was drawing a
        // boundary that is not there.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = spacing.medium,
                    end = spacing.medium,
                    bottom = spacing.medium,
                ),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = stringResource(SharedRes.strings.select_theme),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            // Three short, mutually exclusive labels: the canonical connected
            // button group. As check-mark list rows the selection was carried by
            // a tick plus a 4 dp corner delta - effectively invisible. A segment
            // group states the whole choice in one glance, morphs its corners on
            // selection and ticks under the finger.
            val options = listOf(
                ThemeOption(
                    label = stringResource(SharedRes.strings.system),
                    selected = useSystemColors,
                    onSelect = { onUseSystemColorsChange(true) },
                ),
                ThemeOption(
                    label = stringResource(SharedRes.strings.light),
                    selected = !useSystemColors && current == Theme.LIGHT,
                    onSelect = {
                        onThemeChange(Theme.LIGHT)
                        if (useSystemColors) onUseSystemColorsChange(false)
                    },
                ),
                ThemeOption(
                    label = stringResource(SharedRes.strings.dark),
                    selected = !useSystemColors && current == Theme.DARK,
                    onSelect = {
                        onThemeChange(Theme.DARK)
                        if (useSystemColors) onUseSystemColorsChange(false)
                    },
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(SegmentGap),
            ) {
                options.forEachIndexed { index, option ->
                    AppSegment(
                        checked = option.selected,
                        onClick = option.onSelect,
                        position = segmentPosition(index, options.size),
                        modifier = Modifier.weight(1f),
                    ) {
                        // Equal weights, so the longest translation decides the
                        // fit ("Systemowy", "Системная"). Ellipsis rather than a
                        // second line keeps the three segments the same height.
                        Text(
                            text = option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (supportsDynamicColor) {
                ThemeSwitchRow(
                    text = stringResource(SharedRes.strings.dynamic_colors),
                    checked = dynamicColors,
                    onCheckedChange = onDynamicColorsChange,
                )
            }
        }
    }
}

/** One segment of the theme picker. */
private data class ThemeOption(
    val label: String,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

@Composable
private fun ThemeSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val checkedStateDescription = stringResource(
        if (checked) SharedRes.strings.enabled
        else SharedRes.strings.disabled
    )
    AppListItem(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                stateDescription = checkedStateDescription
            },
        trailingContent = {
            // AppSwitch, not a bare Switch: the wrapper draws the thumb check
            // mark, the only cue besides colour that the switch is on. Semantics
            // cleared because the row already publishes the switch role, toggle
            // state and state description for the whole target.
            Box(modifier = Modifier.clearAndSetSemantics { }) {
                AppSwitch(
                    isChecked = { checked },
                    onCheckedChange = onCheckedChange,
                )
            }
        },
    ) {
        Text(text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeBottomSheetPreview() {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    RustHubTheme {
        ThemeBottomSheet(
            sheetState = sheetState,
            current = Theme.LIGHT,
            dynamicColors = false,
            useSystemColors = false,
            onThemeChange = {},
            onDynamicColorsChange = {},
            onUseSystemColorsChange = {},
            onDismiss = {}
        )
    }
}
