package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.toImageResource

/** One menu row at font scale 1; the visible-row budget scales from here. */
private val MenuRowHeight = 48.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppExposedDropdownMenu(
    label: String,
    options: ImmutableList<String>,
    selectedValue: Int?,
    onSelectionChanged: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    maxVisibleItems: Int = 8,
    allowEmptySelection: Boolean = false,
    enabled: Boolean = true,
    supportingText: String? = null,
    enabledForIndex: (Int) -> Boolean = { true }
) {
    var expanded by remember { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState(options.getOrElse(selectedValue ?: -1) { "" })
    val focusManager = LocalFocusManager.current
    val flagsByOption = remember(options) { options.associateWith { Flag.fromDisplayName(it) } }
    var textFieldWidth by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedValue) {
        textFieldState.setTextAndPlaceCursorAtEnd(options.getOrElse(selectedValue ?: -1) { "" })
    }
    LaunchedEffect(expanded) {
        if (!expanded) focusManager.clearFocus(true)
    }

    // A disabled control must not be left stuck open if it is disabled while
    // the menu is showing.
    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .onSizeChanged { textFieldWidth = it.width },
            state = textFieldState,
            readOnly = true,
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            label = { Text(label) },
            supportingText = supportingText?.let { { Text(it) } },
            trailingIcon = {
                val description = if (expanded) stringResource(SharedRes.strings.expanded)
                else stringResource(SharedRes.strings.collapsed)
                Box(Modifier.semantics { contentDescription = description }) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .width(with(LocalDensity.current) { textFieldWidth.toDp() })
        ) {
            val totalItems = options.size + if (allowEmptySelection) 1 else 0
            val visibleItems = totalItems.coerceAtMost(maxVisibleItems)
            // A row is only 48dp tall at font scale 1. Sizing the menu to a
            // hard `visibleItems * 48.dp` meant that at 1.3x the rows no longer
            // fit the box they were counted into and the last one was cut
            // through the middle of its glyphs. Scaling the budget with the
            // font scale keeps "about this many rows visible" true, and
            // heightIn lets a short menu wrap its content instead of padding
            // itself out to a full eight rows.
            val menuRowHeight = MenuRowHeight * LocalDensity.current.fontScale
            LazyColumn(
                modifier = Modifier
                    .width(with(LocalDensity.current) { textFieldWidth.toDp() })
                    .heightIn(max = visibleItems * menuRowHeight)
            ) {
                if (allowEmptySelection) {
                    item(key = "empty", contentType = "empty") {
                        DropdownMenuItem(
                            text = { Text("", style = MaterialTheme.typography.bodyLarge) },
                            onClick = {
                                textFieldState.setTextAndPlaceCursorAtEnd("")
                                expanded = false
                                onSelectionChanged(null)
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
                itemsIndexed(
                    items = options,
                    key = { index, option -> "${option}_$index" },
                    contentType = { _, _ -> "option" }
                ) { index, option ->
                    DropdownMenuItem(
                        text = { Text(option, style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            textFieldState.setTextAndPlaceCursorAtEnd(option)
                            expanded = false
                            onSelectionChanged(index)
                        },
                        enabled = enabledForIndex(index),
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        trailingIcon = {
                            flagsByOption[option]?.let { flag ->
                                if (label != stringResource(SharedRes.strings.region)) {
                                    Image(
                                        painter = painterResource(flag.toImageResource()),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp).clearAndSetSemantics {}
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
