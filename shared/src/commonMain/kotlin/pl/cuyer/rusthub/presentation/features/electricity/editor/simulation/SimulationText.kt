package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_event_empty
import pl.cuyer.rusthub.electricity_event_full
import pl.cuyer.rusthub.electricity_event_limit_reached
import pl.cuyer.rusthub.electricity_event_power_lost
import pl.cuyer.rusthub.electricity_event_power_restored
import pl.cuyer.rusthub.electricity_event_rain_started
import pl.cuyer.rusthub.electricity_event_rain_stopped
import pl.cuyer.rusthub.electricity_event_released
import pl.cuyer.rusthub.electricity_event_switched_off
import pl.cuyer.rusthub.electricity_event_switched_on
import pl.cuyer.rusthub.electricity_event_triggered
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.electricity_event_moved
import pl.cuyer.rusthub.electricity_event_out_of_fuel
import pl.cuyer.rusthub.electricity_event_oven_full

/**
 * What the event log says about [event]: after the element's name, or alone for the
 * weather.
 */
fun eventText(event: SimulationEvent): StringResource = when (event.type) {
    SimulationEventType.POWER_LOST -> SharedRes.strings.electricity_event_power_lost
    SimulationEventType.POWER_RESTORED -> SharedRes.strings.electricity_event_power_restored
    SimulationEventType.EMPTY -> SharedRes.strings.electricity_event_empty
    SimulationEventType.FULL -> SharedRes.strings.electricity_event_full
    SimulationEventType.TRIGGERED -> SharedRes.strings.electricity_event_triggered
    SimulationEventType.RELEASED -> SharedRes.strings.electricity_event_released
    SimulationEventType.SWITCHED_ON -> SharedRes.strings.electricity_event_switched_on
    SimulationEventType.SWITCHED_OFF -> SharedRes.strings.electricity_event_switched_off
    SimulationEventType.RAIN_STARTED -> SharedRes.strings.electricity_event_rain_started
    SimulationEventType.RAIN_STOPPED -> SharedRes.strings.electricity_event_rain_stopped
    SimulationEventType.LIMIT_REACHED -> SharedRes.strings.electricity_event_limit_reached
    SimulationEventType.MOVED -> SharedRes.strings.electricity_event_moved
    SimulationEventType.OUT_OF_FUEL -> SharedRes.strings.electricity_event_out_of_fuel
    SimulationEventType.OVEN_FULL -> SharedRes.strings.electricity_event_oven_full
}
