package pl.cuyer.rusthub.android.feature.settings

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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.displayName

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LanguageBottomSheet(
    sheetState: SheetState,
    current: Language,
    onSelect: (Language) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Text(
                modifier = Modifier
                    .padding(horizontal = spacing.medium)
                    .semantics { heading() },
                text = stringResource(SharedRes.strings.select_language.resourceId),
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
                    )
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(spacing.xxxsmall),
            ) {
                Language.entries.forEach { language ->
                    val isSelected = language == current
                    ListItem(
                        selected = isSelected,
                        onClick = {
                            onSelect(language)
                            onDismiss()
                        },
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
                        Text(language.displayName)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun LanguageBottomSheetPreview() {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    RustHubTheme {
        LanguageBottomSheet(
            sheetState = sheetState,
            current = Language.ENGLISH,
            onSelect = {},
            onDismiss = {}
        )
    }
}
