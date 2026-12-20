package pl.cuyer.rusthub.presentation.features.electricity.circuits

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_circuit_button_toggle_description
import pl.cuyer.rusthub.electricity_circuit_button_toggle_name
import pl.cuyer.rusthub.electricity_circuit_hbhf_alarm_description
import pl.cuyer.rusthub.electricity_circuit_hbhf_alarm_name
import pl.cuyer.rusthub.electricity_circuit_night_lights_description
import pl.cuyer.rusthub.electricity_circuit_night_lights_name
import pl.cuyer.rusthub.electricity_circuit_pad_trap_description
import pl.cuyer.rusthub.electricity_circuit_pad_trap_name
import pl.cuyer.rusthub.electricity_circuit_smart_lights_description
import pl.cuyer.rusthub.electricity_circuit_smart_lights_name
import pl.cuyer.rusthub.electricity_circuit_solar_battery_description
import pl.cuyer.rusthub.electricity_circuit_solar_battery_name
import pl.cuyer.rusthub.electricity_circuit_timer_light_description
import pl.cuyer.rusthub.electricity_circuit_timer_light_name
import pl.cuyer.rusthub.electricity_circuit_turret_defense_description
import pl.cuyer.rusthub.electricity_circuit_turret_defense_name

/**
 * The circuits the palette offers, in its order (doc §10.12). Each one's claim, what its
 * description promises, is checked against the engine by `CircuitClaimsTest`.
 */
object ElectricityCircuits {

    private const val SOLAR = "electric.solarpanel.large"
    private const val BRANCH = "electrical.branch"
    private const val COMBINER = "electrical.combiner"
    private const val SPLITTER = "electric.splitter"
    private const val GENERATOR = "electric.fuelgenerator.small"
    private const val BUTTON = "electric.button"
    private const val CEILING_LIGHT = "ceilinglight"

    private const val POWER_IN = "Power In"
    private const val POWER_OUT = "Power Out"
    private const val SOLAR_OUT = "Electric Output"
    private const val BATTERY_OUT = "Power Output"

    val all: List<ElectricityCircuit> = listOf(
        ElectricityCircuit(
            id = "night_lights",
            name = SharedRes.strings.electricity_circuit_night_lights_name,
            description = SharedRes.strings.electricity_circuit_night_lights_description,
            parts = listOf(
                CircuitPart(SOLAR, 0f, 0f),
                CircuitPart(BRANCH, 0f, 190f),
                CircuitPart("electric.battery.rechargable.small", 0f, 380f),
                CircuitPart("electric.blocker", 250f, 380f),
                CircuitPart("electric.simplelight", 250f, 570f),
                CircuitPart("electric.simplelight", 500f, 570f),
            ),
            wires = listOf(
                CircuitWire(0, SOLAR_OUT, 1, POWER_IN),
                CircuitWire(1, "Branch Out", 3, "Block Passthrough"),
                CircuitWire(1, POWER_OUT, 2, POWER_IN),
                CircuitWire(2, BATTERY_OUT, 3, POWER_IN),
                CircuitWire(3, POWER_OUT, 4, POWER_IN),
                CircuitWire(4, "Passthrough", 5, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "solar_battery",
            name = SharedRes.strings.electricity_circuit_solar_battery_name,
            description = SharedRes.strings.electricity_circuit_solar_battery_description,
            parts = listOf(
                CircuitPart(SOLAR, 0f, 0f),
                CircuitPart(SOLAR, 250f, 0f),
                CircuitPart(COMBINER, 125f, 190f),
                CircuitPart("electric.battery.rechargable.medium", 125f, 380f),
                CircuitPart(SPLITTER, 125f, 570f),
                CircuitPart(CEILING_LIGHT, 0f, 760f),
                CircuitPart(CEILING_LIGHT, 250f, 760f),
            ),
            wires = listOf(
                CircuitWire(0, SOLAR_OUT, 2, "Root Power 1"),
                CircuitWire(1, SOLAR_OUT, 2, "Root Power 2"),
                CircuitWire(2, "Combined Power Out", 3, POWER_IN),
                CircuitWire(3, BATTERY_OUT, 4, POWER_IN),
                CircuitWire(4, "Power Out 1", 5, POWER_IN),
                CircuitWire(4, "Power Out 2", 6, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "turret_defense",
            name = SharedRes.strings.electricity_circuit_turret_defense_name,
            description = SharedRes.strings.electricity_circuit_turret_defense_description,
            parts = listOf(
                CircuitPart("generator.wind.scrap", 0f, 0f),
                CircuitPart("electric.battery.rechargable.large", 0f, 190f),
                CircuitPart(BRANCH, 0f, 380f, branchAmount = 25),
                CircuitPart("samsite", 250f, 380f),
                CircuitPart(SPLITTER, 0f, 570f),
                CircuitPart("autoturret", 0f, 760f),
                CircuitPart("autoturret", 250f, 760f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, BATTERY_OUT, 2, POWER_IN),
                CircuitWire(2, "Branch Out", 3, POWER_IN),
                CircuitWire(2, POWER_OUT, 4, POWER_IN),
                CircuitWire(4, "Power Out 1", 5, POWER_IN),
                CircuitWire(4, "Power Out 2", 6, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "hbhf_alarm",
            name = SharedRes.strings.electricity_circuit_hbhf_alarm_name,
            description = SharedRes.strings.electricity_circuit_hbhf_alarm_description,
            parts = listOf(
                CircuitPart(SOLAR, 0f, 0f),
                CircuitPart("electric.battery.rechargable.small", 0f, 190f),
                CircuitPart("electric.hbhfsensor", 0f, 380f),
                CircuitPart("electric.sirenlight", 250f, 380f),
            ),
            wires = listOf(
                CircuitWire(0, SOLAR_OUT, 1, POWER_IN),
                CircuitWire(1, BATTERY_OUT, 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "pad_trap",
            name = SharedRes.strings.electricity_circuit_pad_trap_name,
            description = SharedRes.strings.electricity_circuit_pad_trap_description,
            parts = listOf(
                CircuitPart(GENERATOR, 0f, 0f, switchedOn = true),
                CircuitPart("electric.pressurepad", 0f, 190f),
                CircuitPart("electric.teslacoil", 250f, 190f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, POWER_OUT, 2, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "button_toggle",
            name = SharedRes.strings.electricity_circuit_button_toggle_name,
            description = SharedRes.strings.electricity_circuit_button_toggle_description,
            parts = listOf(
                CircuitPart(GENERATOR, 0f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 0f, 190f),
                CircuitPart(BUTTON, 250f, 190f),
                CircuitPart("electrical.memorycell", 0f, 380f),
                CircuitPart(CEILING_LIGHT, 0f, 570f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, "Power Out 1", 3, POWER_IN),
                CircuitWire(1, "Power Out 2", 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, "Toggle"),
                CircuitWire(3, "Output", 4, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "timer_light",
            name = SharedRes.strings.electricity_circuit_timer_light_name,
            description = SharedRes.strings.electricity_circuit_timer_light_description,
            parts = listOf(
                CircuitPart(GENERATOR, 0f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 0f, 190f),
                CircuitPart(BUTTON, 250f, 190f),
                CircuitPart("electric.timer", 0f, 380f, timerSeconds = 30),
                CircuitPart(CEILING_LIGHT, 0f, 570f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, "Power Out 1", 3, POWER_IN),
                CircuitWire(1, "Power Out 2", 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, "Toggle On"),
                CircuitWire(3, POWER_OUT, 4, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "smart_lights",
            name = SharedRes.strings.electricity_circuit_smart_lights_name,
            description = SharedRes.strings.electricity_circuit_smart_lights_description,
            parts = listOf(
                CircuitPart(SOLAR, 0f, 0f),
                CircuitPart("electric.battery.rechargable.medium", 0f, 190f),
                CircuitPart("smart.switch", 0f, 380f),
                CircuitPart(SPLITTER, 0f, 570f),
                CircuitPart(CEILING_LIGHT, 0f, 760f),
                CircuitPart(CEILING_LIGHT, 250f, 760f),
                CircuitPart(CEILING_LIGHT, 500f, 760f),
            ),
            wires = listOf(
                CircuitWire(0, SOLAR_OUT, 1, POWER_IN),
                CircuitWire(1, BATTERY_OUT, 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, POWER_IN),
                CircuitWire(3, "Power Out 1", 4, POWER_IN),
                CircuitWire(3, "Power Out 2", 5, POWER_IN),
                CircuitWire(3, "Power Out 3", 6, POWER_IN),
            ),
        ),
    )

    private val byIds = all.associateBy { it.id }

    fun byId(id: String): ElectricityCircuit? = byIds[id]
}
