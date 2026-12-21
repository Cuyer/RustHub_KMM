package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.domain.model.electricity.ContainerRules
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.electricity_container_add
import pl.cuyer.rusthub.electricity_container_add_confirm
import pl.cuyer.rusthub.electricity_container_amount
import pl.cuyer.rusthub.electricity_container_clear
import pl.cuyer.rusthub.electricity_container_empty
import pl.cuyer.rusthub.electricity_container_fill
import pl.cuyer.rusthub.electricity_container_furnace_note
import pl.cuyer.rusthub.electricity_container_live
import pl.cuyer.rusthub.electricity_container_one_stack
import pl.cuyer.rusthub.electricity_container_start_note
import pl.cuyer.rusthub.electricity_container_title
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_container_electric_note

/**
 * A container's slots and, while [editable], its start contents (doc §10.13): add items by
 * search with an amount, One stack or Fill, or clear them. In simulation mode it shows what the
 * container holds now.
 */
@Composable
internal fun ContainerSection(
    shortName: String,
    contents: List<SlotStack>,
    storage: StorageCatalog,
    editable: Boolean,
    onAdd: (item: String, amount: Int) -> Unit,
    onFill: (item: String) -> Unit,
    onClear: () -> Unit,
) {
    val slots = storage.containers[shortName]?.slots ?: 0
    var picking by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
        Text(
            text = stringResource(
                if (editable) {
                    SharedRes.strings.electricity_container_title
                } else {
                    SharedRes.strings.electricity_container_live
                },
            ),
            style = MaterialTheme.typography.titleSmall,
        )
        // While the picker is open the grid steps aside, so the keyboard never hides the
        // results under 48 slots; the header still says how many are in use.
        val showGrid = !(editable && picking)
        val bySlot = contents.associateBy(SlotStack::slot)
        if (showGrid) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CellGap),
                verticalArrangement = Arrangement.spacedBy(CellGap),
            ) {
                repeat(slots) { slot -> SlotCell(bySlot[slot], storage) }
            }
        }
        if (showGrid && contents.isEmpty()) {
            Text(
                text = stringResource(SharedRes.strings.electricity_container_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (editable) {
            val item = picked
            when {
                item != null -> AddRow(
                    item = item,
                    storage = storage,
                    onAdd = { amount ->
                        onAdd(item, amount)
                        picked = null
                    },
                    onFill = {
                        onFill(item)
                        picked = null
                    },
                    onCancel = { picked = null },
                )
                picking -> ItemPicker(
                    storage = storage,
                    includeCategories = false,
                    onItem = {
                        picked = it.shortName
                        picking = false
                    },
                    onCategory = {},
                    onDismiss = { picking = false },
                )
                else -> Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
                    OutlinedButton(
                        onClick = { picking = true },
                        enabled = storage.items.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(SharedRes.strings.electricity_container_add))
                    }
                    TextButton(onClick = onClear, enabled = contents.isNotEmpty()) {
                        Text(text = stringResource(SharedRes.strings.electricity_container_clear))
                    }
                }
            }
            Text(
                text = stringResource(SharedRes.strings.electricity_container_start_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val furnace = IndustrialParts.containers[shortName]
        if (furnace != null && furnace != ContainerRules.PLAIN) {
            Text(
                text = stringResource(
                    if (furnace == ContainerRules.ELECTRIC_FURNACE) {
                        SharedRes.strings.electricity_container_electric_note
                    } else {
                        SharedRes.strings.electricity_container_furnace_note
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SlotCell(stack: SlotStack?, storage: StorageCatalog) {
    val item = stack?.let { storage.items[it.item] }
    val label = stack?.let { "${item?.name ?: it.item} × ${it.amount}" }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .size(CellSize)
            .semantics { if (label != null) contentDescription = label },
    ) {
        if (stack != null) {
            Box {
                AppAsyncImage(
                    imageUrl = item?.iconUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(CellIcon)
                        .align(Alignment.Center),
                )
                Text(
                    text = stack.amount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun AddRow(
    item: String,
    storage: StorageCatalog,
    onAdd: (Int) -> Unit,
    onFill: () -> Unit,
    onCancel: () -> Unit,
) {
    val info = storage.items[item]
    val stack = info?.stackSize?.coerceAtLeast(1) ?: 1
    var amount by rememberSaveable(item) { mutableStateOf(stack.toString()) }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            AppAsyncImage(
                imageUrl = info?.iconUrl,
                contentDescription = null,
                modifier = Modifier.size(CellIcon),
            )
            Text(
                text = info?.name ?: item,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { typed ->
                    amount = typed.filter(Char::isDigit).take(AMOUNT_DIGITS)
                },
                label = { Text(stringResource(SharedRes.strings.electricity_container_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
            AssistChip(onClick = { amount = HUNDRED.toString() }, label = { Text("$HUNDRED") })
            AssistChip(
                onClick = { amount = stack.toString() },
                label = { Text(stringResource(SharedRes.strings.electricity_container_one_stack)) },
            )
            AssistChip(
                onClick = onFill,
                label = { Text(stringResource(SharedRes.strings.electricity_container_fill)) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
            Button(
                onClick = { amount.toIntOrNull()?.takeIf { it > 0 }?.let(onAdd) },
                enabled = (amount.toIntOrNull() ?: 0) > 0,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_container_add_confirm))
            }
            TextButton(onClick = onCancel) {
                Text(text = stringResource(SharedRes.strings.cancel))
            }
        }
    }
}

private const val HUNDRED = 100
private const val AMOUNT_DIGITS = 6
private val CellSize = 48.dp
private val CellIcon = 32.dp
private val CellGap = 4.dp
