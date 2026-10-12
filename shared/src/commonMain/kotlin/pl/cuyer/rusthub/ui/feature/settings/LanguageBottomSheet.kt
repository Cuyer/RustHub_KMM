package pl.cuyer.rusthub.ui.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.select_language
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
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
        // Stays a list rather than becoming a segmented group: eight languages
        // will not fit three-across, and a wrapping button group loses the
        // connected silhouette that makes a segment group readable. The divider
        // is gone all the same - expressive separates with tonal containers.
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
                text = stringResource(SharedRes.strings.select_language),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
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
                            .defaultMinSize(minHeight = AppListItemDefaults.MinHeight)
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
                        // The check mark was carrying the selection on its own,
                        // and it sits at the far edge of a full-width row - the
                        // one place the eye is not when scanning a language name.
                        // A filled secondaryContainer marks the whole row, and it
                        // survives the check icon being missed or unseen. Set on
                        // the `selected*` slots, not `containerColor`: this is the
                        // selectable ListItem overload, so those are the slots it
                        // actually reads while `selected` is true.
                        colors = ListItemDefaults.colors(
                            containerColor =
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                            draggedContainerColor =
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            selectedContainerColor =
                                MaterialTheme.colorScheme.secondaryContainer,
                            selectedContentColor =
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTrailingContentColor =
                                MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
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
