package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.electricity_delete
import pl.cuyer.rusthub.electricity_duplicate
import pl.cuyer.rusthub.electricity_edit_label
import pl.cuyer.rusthub.electricity_setting_label
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import kotlin.math.roundToInt

/** What the menu a long press opens offers. */
enum class HoldMenuItem { DUPLICATE, ADD_LABEL, EDIT_LABEL, DELETE }

/**
 * The menu for [hold]: a part offers what its sheet does (duplicate, its label, delete), only
 * delete when its item left the catalog; a wire only delete. A port, or a part or wire the
 * plan no longer has, has no menu.
 */
fun holdMenuItems(
    hold: BoardHold,
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
): List<HoldMenuItem> = when (hold) {
    is BoardHold.Port -> emptyList()
    is BoardHold.Wire -> if (plan.wires.any { it.id == hold.id }) {
        listOf(HoldMenuItem.DELETE)
    } else {
        emptyList()
    }
    is BoardHold.Element -> {
        val element = plan.elements.firstOrNull { it.id == hold.id }
        when {
            element == null -> emptyList()
            element.shortName !in catalog -> listOf(HoldMenuItem.DELETE)
            element.settings.label.isNullOrBlank() ->
                listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.ADD_LABEL, HoldMenuItem.DELETE)
            else -> listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.EDIT_LABEL, HoldMenuItem.DELETE)
        }
    }
}

/**
 * What a pick of [item] on [hold]'s menu asks of the editor, as the sheet's icons do. A label
 * pick returns null: the screen selects the part and opens its sheet at the label instead.
 */
fun holdMenuAction(hold: BoardHold, item: HoldMenuItem): ElectricityEditorAction? =
    when (hold) {
        is BoardHold.Port -> null
        is BoardHold.Wire -> when (item) {
            HoldMenuItem.DELETE -> ElectricityEditorAction.DeleteWire(hold.id)
            else -> null
        }
        is BoardHold.Element -> when (item) {
            HoldMenuItem.DUPLICATE -> ElectricityEditorAction.DuplicateElement(hold.id)
            HoldMenuItem.DELETE -> ElectricityEditorAction.DeleteElement(hold.id)
            HoldMenuItem.ADD_LABEL, HoldMenuItem.EDIT_LABEL -> null
        }
    }

/** A menu a long press opened: what it holds, its items, and the board's spot it hangs from. */
data class BoardMenu(val hold: BoardHold, val items: List<HoldMenuItem>, val anchor: Rect)

/**
 * The menu for [hold] pressed at [at] (screen dp), or null when it has none. It hangs from the
 * node a part is drawn as, or from the press on a wire.
 */
fun boardMenu(
    hold: BoardHold,
    at: Offset,
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    transform: BoardTransform,
): BoardMenu? {
    val items = holdMenuItems(hold, plan, catalog)
    if (items.isEmpty()) return null
    val element = (hold as? BoardHold.Element)?.let { held ->
        plan.elements.firstOrNull { it.id == held.id }
    }
    val anchor = if (element != null) {
        Rect(
            center = transform.toScreen(Offset(element.x, element.y)),
            radius = NODE_RADIUS * transform.scale,
        )
    } else {
        Rect(center = at, radius = 0f)
    }
    return BoardMenu(hold, items, anchor)
}

/**
 * The open [menu], below its anchor or above it when the board has no room below. It stays
 * composed with the last menu while it closes, so it fades out with the items it had.
 */
@Composable
fun HoldMenu(
    menu: BoardMenu?,
    onPick: (BoardHold, HoldMenuItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val retained = remember { RetainedMenu() }
    if (menu != null) retained.menu = menu
    val shown = retained.menu ?: return
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (shown.anchor.left * density).roundToInt(),
                    (shown.anchor.top * density).roundToInt(),
                )
            }
            .size(shown.anchor.width.dp, shown.anchor.height.dp),
    ) {
        DropdownMenu(
            expanded = menu != null,
            onDismissRequest = onDismiss,
            offset = DpOffset(0.dp, MENU_GAP),
        ) {
            shown.items.forEach { item ->
                val danger = item == HoldMenuItem.DELETE
                val color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified
                DropdownMenuItem(
                    text = { Text(text = stringResource(item.text()), color = color) },
                    leadingIcon = {
                        Icon(
                            imageVector = item.icon(),
                            contentDescription = null,
                            tint = if (danger) color else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = { onPick(shown.hold, item) },
                )
            }
        }
    }
}

/** The last menu shown, kept while it closes; plain fields, so writing them recomposes nothing. */
private class RetainedMenu {
    var menu: BoardMenu? = null
}

private fun HoldMenuItem.text(): StringResource = when (this) {
    HoldMenuItem.DUPLICATE -> SharedRes.strings.electricity_duplicate
    HoldMenuItem.ADD_LABEL -> SharedRes.strings.electricity_setting_label
    HoldMenuItem.EDIT_LABEL -> SharedRes.strings.electricity_edit_label
    HoldMenuItem.DELETE -> SharedRes.strings.electricity_delete
}

private fun HoldMenuItem.icon(): ImageVector = when (this) {
    HoldMenuItem.DUPLICATE -> Icons.Filled.ContentCopy
    HoldMenuItem.ADD_LABEL -> Icons.AutoMirrored.Filled.Label
    HoldMenuItem.EDIT_LABEL -> Icons.Filled.Edit
    HoldMenuItem.DELETE -> Icons.Filled.Delete
}

private val MENU_GAP = 4.dp
