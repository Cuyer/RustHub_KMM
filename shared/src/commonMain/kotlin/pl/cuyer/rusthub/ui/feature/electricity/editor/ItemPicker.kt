package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.electricity_item_categories
import pl.cuyer.rusthub.electricity_item_none
import pl.cuyer.rusthub.electricity_item_search
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * A search over the storage lists' items, and the categories when [includeCategories]: a tap
 * picks one. Shows at most [PICKER_LIMIT] items; the search narrows them.
 */
@Composable
internal fun ItemPicker(
    storage: StorageCatalog,
    includeCategories: Boolean,
    onItem: (StorageItem) -> Unit,
    onCategory: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val needle = query.trim()
    val categories = remember(storage, includeCategories) {
        if (!includeCategories) {
            emptyList()
        } else {
            storage.items.values.mapNotNull { it.category }.distinct().sorted()
        }
    }
    val shownCategories = remember(categories, needle) {
        categories.filter { needle.isEmpty() || it.contains(needle, ignoreCase = true) }
    }
    val items = remember(storage, needle) { pickerItems(storage.items.values, needle) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(SharedRes.strings.electricity_item_search)) },
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(SharedRes.strings.cancel),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = PickerHeight)
                .verticalScroll(rememberScrollState()),
        ) {
            if (shownCategories.isNotEmpty()) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_item_categories),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(vertical = spacing.xsmall),
                )
                shownCategories.forEach { category ->
                    PickerRow(name = category, iconUrl = null) { onCategory(category) }
                }
            }
            items.forEach { item -> PickerRow(item.name, item.iconUrl) { onItem(item) } }
            if (shownCategories.isEmpty() && items.isEmpty()) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_item_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.small),
                )
            }
        }
    }
}

/**
 * The items whose name holds [query], best match first: the exact name, then names that start
 * with it, then the rest, each group by name; at most [limit].
 */
internal fun pickerItems(
    items: Collection<StorageItem>,
    query: String,
    limit: Int = PICKER_LIMIT,
): List<StorageItem> {
    val needle = query.trim()
    return items
        .filter { needle.isEmpty() || it.name.contains(needle, ignoreCase = true) }
        .sortedWith(
            compareBy<StorageItem>(
                { !it.name.equals(needle, ignoreCase = true) },
                { !it.name.startsWith(needle, ignoreCase = true) },
            ).thenBy { it.name.lowercase() },
        )
        .take(limit)
}

@Composable
private fun PickerRow(name: String, iconUrl: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = spacing.xsmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        if (iconUrl != null) {
            AppAsyncImage(
                imageUrl = iconUrl,
                contentDescription = null,
                modifier = Modifier.size(IconSize),
            )
        } else {
            Spacer(modifier = Modifier.size(IconSize))
        }
        Text(text = name, style = MaterialTheme.typography.bodyLarge)
    }
}

private const val PICKER_LIMIT = 60
private val PickerHeight = 320.dp
private val RowHeight = 48.dp
private val IconSize = 32.dp
