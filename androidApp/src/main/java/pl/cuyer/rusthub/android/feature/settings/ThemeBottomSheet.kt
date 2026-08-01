package pl.cuyer.rusthub.android.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Theme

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Text(
                modifier = Modifier
                    .padding(horizontal = spacing.medium)
                    .semantics { heading() },
                text = stringResource(SharedRes.strings.select_theme.resourceId),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = spacing.medium,
                        end = spacing.medium,
                        bottom = spacing.medium,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.xxxsmall),
            ) {
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxxsmall),
                ) {
                    ThemeChoice(
                        text = stringResource(SharedRes.strings.system.resourceId),
                        selected = useSystemColors,
                        onClick = { onUseSystemColorsChange(true) },
                    )
                    ThemeChoice(
                        text = stringResource(SharedRes.strings.light.resourceId),
                        selected = !useSystemColors && current == Theme.LIGHT,
                        onClick = {
                            onThemeChange(Theme.LIGHT)
                            if (useSystemColors) onUseSystemColorsChange(false)
                        },
                    )
                    ThemeChoice(
                        text = stringResource(SharedRes.strings.dark.resourceId),
                        selected = !useSystemColors && current == Theme.DARK,
                        onClick = {
                            onThemeChange(Theme.DARK)
                            if (useSystemColors) onUseSystemColorsChange(false)
                        },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.xmedium))
                    ThemeSwitchRow(
                    text = stringResource(SharedRes.strings.dynamic_colors.resourceId),
                        checked = dynamicColors,
                        onCheckedChange = onDynamicColorsChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeChoice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isSelected = selected
    ListItem(
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.RadioButton
                this.selected = isSelected
            },
        trailingContent = if (isSelected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                )
            }
        } else {
            null
        },
        verticalAlignment = Alignment.CenterVertically,
        shapes = AppListItemDefaults.shapes(),
        colors = AppListItemDefaults.colors(),
        elevation = ListItemDefaults.elevation(),
        contentPadding = AppListItemDefaults.ContentPadding,
    ) {
        Text(text)
    }
}

@Composable
private fun ThemeSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val checkedStateDescription = stringResource(
        if (checked) SharedRes.strings.enabled.resourceId
        else SharedRes.strings.disabled.resourceId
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
            Switch(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
    ) {
        Text(text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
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
