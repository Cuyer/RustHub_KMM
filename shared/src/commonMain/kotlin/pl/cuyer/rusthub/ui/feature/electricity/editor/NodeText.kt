package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.electricity_a11y_slots
import pl.cuyer.rusthub.electricity_charging
import pl.cuyer.rusthub.electricity_conveyor_idle_destination_full
import pl.cuyer.rusthub.electricity_conveyor_idle_limit_reached
import pl.cuyer.rusthub.electricity_conveyor_idle_no_destination
import pl.cuyer.rusthub.electricity_conveyor_idle_no_power
import pl.cuyer.rusthub.electricity_conveyor_idle_no_source
import pl.cuyer.rusthub.electricity_conveyor_idle_nothing_matches
import pl.cuyer.rusthub.electricity_conveyor_idle_off
import pl.cuyer.rusthub.electricity_draining

/** Why a conveyor is idle, as its node and sheet say it (doc §10.13). */
internal fun ConveyorIdle.label(): StringResource = when (this) {
    ConveyorIdle.NO_POWER -> SharedRes.strings.electricity_conveyor_idle_no_power
    ConveyorIdle.OFF -> SharedRes.strings.electricity_conveyor_idle_off
    ConveyorIdle.NO_SOURCE -> SharedRes.strings.electricity_conveyor_idle_no_source
    ConveyorIdle.NO_DESTINATION -> SharedRes.strings.electricity_conveyor_idle_no_destination
    ConveyorIdle.NOTHING_MATCHES -> SharedRes.strings.electricity_conveyor_idle_nothing_matches
    ConveyorIdle.DESTINATION_FULL -> SharedRes.strings.electricity_conveyor_idle_destination_full
    ConveyorIdle.LIMIT_REACHED -> SharedRes.strings.electricity_conveyor_idle_limit_reached
}

/** Every idle reason's words, in the current language. */
@Composable
internal fun conveyorIdleWords(): Map<ConveyorIdle, String> =
    ConveyorIdle.entries.associateWith { stringResource(it.label()) }

/**
 * [this] value as the sheet and the screen reader say it: translated trend words, item names
 * from [storage], idle reasons, and for a container "4 of 48 slots" when [spoken].
 */
@Composable
internal fun NodeValue.localized(storage: StorageCatalog, spoken: Boolean = false): String {
    if (spoken && this is NodeValue.Slots) {
        return stringResource(SharedRes.strings.electricity_a11y_slots, used, total)
    }
    val idleWords = conveyorIdleWords()
    return text(
        charging = stringResource(SharedRes.strings.electricity_charging),
        draining = stringResource(SharedRes.strings.electricity_draining),
        itemName = { storage.items[it]?.name ?: it },
        idle = { idleWords.getValue(it) },
    )
}
