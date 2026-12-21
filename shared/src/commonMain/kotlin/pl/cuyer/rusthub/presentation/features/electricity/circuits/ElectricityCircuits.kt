package pl.cuyer.rusthub.presentation.features.electricity.circuits

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.electricity_circuit_button_toggle_description
import pl.cuyer.rusthub.electricity_circuit_button_toggle_name
import pl.cuyer.rusthub.electricity_circuit_farm_sprinklers_description
import pl.cuyer.rusthub.electricity_circuit_farm_sprinklers_name
import pl.cuyer.rusthub.electricity_circuit_hbhf_alarm_description
import pl.cuyer.rusthub.electricity_circuit_hbhf_alarm_name
import pl.cuyer.rusthub.electricity_circuit_night_lights_description
import pl.cuyer.rusthub.electricity_circuit_night_lights_name
import pl.cuyer.rusthub.electricity_circuit_pad_trap_description
import pl.cuyer.rusthub.electricity_circuit_pad_trap_name
import pl.cuyer.rusthub.electricity_circuit_sea_water_description
import pl.cuyer.rusthub.electricity_circuit_sea_water_name
import pl.cuyer.rusthub.electricity_circuit_smart_lights_description
import pl.cuyer.rusthub.electricity_circuit_smart_lights_name
import pl.cuyer.rusthub.electricity_circuit_solar_battery_description
import pl.cuyer.rusthub.electricity_circuit_solar_battery_name
import pl.cuyer.rusthub.electricity_circuit_sprinkler_switch_description
import pl.cuyer.rusthub.electricity_circuit_sprinkler_switch_name
import pl.cuyer.rusthub.electricity_circuit_timer_light_description
import pl.cuyer.rusthub.electricity_circuit_timer_light_name
import pl.cuyer.rusthub.electricity_circuit_turret_defense_description
import pl.cuyer.rusthub.electricity_circuit_turret_defense_name
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.electricity_circuit_loot_sorter_description
import pl.cuyer.rusthub.electricity_circuit_loot_sorter_name
import pl.cuyer.rusthub.electricity_circuit_smelt_sorted_description
import pl.cuyer.rusthub.electricity_circuit_smelt_sorted_name
import pl.cuyer.rusthub.electricity_circuit_smelt_electric_description
import pl.cuyer.rusthub.electricity_circuit_smelt_electric_name
import pl.cuyer.rusthub.electricity_circuit_smelt_furnaces_description
import pl.cuyer.rusthub.electricity_circuit_smelt_furnaces_name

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
    private const val SPRINKLER = "electric.sprinkler"
    private const val CONVEYOR = "industrial.conveyor"
    private const val PIPE_SPLITTER = "industrial.splitter"
    private const val PIPE_COMBINER = "industrial.combiner"
    private const val LARGE_BOX = "box.wooden.large"
    private const val FURNACE = "furnace"
    private const val LARGE_FURNACE = "furnace.large"
    private const val ELECTRIC_FURNACE = "electric.furnace"
    private const val METAL_ORE = "metal.ore"
    private const val SULFUR_ORE = "sulfur.ore"
    private const val WOOD = "wood"
    private const val FULL_STACK = 1000
    private const val CONVEYOR_IN = "Industrial Input"
    private const val CONVEYOR_OUT = "Industrial Output"
    private const val CONTAINER_IN = "Industrial In"
    private const val CONTAINER_OUT = "Industrial Out"

    /** The game's `ItemCategory` names the loot sorter's conveyors filter on. */
    private const val RESOURCES = "Resources"
    private const val COMPONENTS = "Component"
    private const val WEAPONS = "Weapon"

    /** The sorted smelter's first conveyor: Metal Fragments, in Any mode. */
    private val fragments = ConveyorSettings(filters = listOf(ConveyorFilter("metal.fragments")))

    /** A loot sorter's conveyor at [x]: on, moving only [category]. */
    private fun sorter(x: Float, category: String) = CircuitPart(
        CONVEYOR,
        x,
        360f,
        switchedOn = true,
        conveyor = ConveyorSettings(filters = listOf(ConveyorFilter(category = category))),
    )

    /** A run's loot: resources, components, weapons and ammunition nothing sorts. */
    private val loot = listOf(
        SlotStack(0, "metal.fragments", 1000),
        SlotStack(1, "stones", 1000),
        SlotStack(2, "gears", 20),
        SlotStack(3, "techparts", 50),
        SlotStack(4, "rifle.ak", 1),
        SlotStack(5, "ammo.rifle", 128),
    )

    /**
     * The ore box through a splitter into two furnaces (parts 4 to 6), their combiner (7) and
     * the second conveyor (9) into the output box (10).
     */
    private val smeltingPipes = listOf(
        CircuitWire(0, CONTAINER_OUT, 3, CONVEYOR_IN),
        CircuitWire(3, CONVEYOR_OUT, 4, CONTAINER_IN),
        CircuitWire(4, "Industrial Out 1", 5, CONTAINER_IN),
        CircuitWire(4, "Industrial Out 2", 6, CONTAINER_IN),
        CircuitWire(5, CONTAINER_OUT, 7, "Industrial In 1"),
        CircuitWire(6, CONTAINER_OUT, 7, "Industrial In 2"),
        CircuitWire(7, CONTAINER_OUT, 9, CONVEYOR_IN),
        CircuitWire(9, CONVEYOR_OUT, 10, CONTAINER_IN),
    )

    /** Wood furnaces: the generator powers both conveyors through two splitters. */
    private val smeltingWires = listOf(
        CircuitWire(1, POWER_OUT, 2, POWER_IN),
        CircuitWire(2, "Power Out 1", 3, POWER_IN),
        CircuitWire(2, "Power Out 2", 8, POWER_IN),
        CircuitWire(8, "Power Out 1", 9, POWER_IN),
    ) + smeltingPipes

    private const val POWER_IN = "Power In"
    private const val POWER_OUT = "Power Out"
    private const val SOLAR_OUT = "Electric Output"
    private const val BATTERY_OUT = "Power Output"
    private const val WATER_IN = "Water In"

    val all: List<ElectricityCircuit> = listOf(
        ElectricityCircuit(
            id = "night_lights",
            name = SharedRes.strings.electricity_circuit_night_lights_name,
            description = SharedRes.strings.electricity_circuit_night_lights_description,
            parts = listOf(
                CircuitPart(SOLAR, 220f, 0f),
                CircuitPart(BRANCH, 220f, 180f),
                CircuitPart("electric.battery.rechargable.small", 0f, 360f),
                CircuitPart("electric.blocker", 220f, 540f),
                CircuitPart(CEILING_LIGHT, 220f, 720f),
                CircuitPart(CEILING_LIGHT, 440f, 900f),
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
                CircuitPart(SOLAR, 240f, 0f),
                CircuitPart(COMBINER, 120f, 180f),
                CircuitPart("electric.battery.rechargable.medium", 120f, 360f),
                CircuitPart(SPLITTER, 120f, 540f),
                CircuitPart(CEILING_LIGHT, 0f, 720f),
                CircuitPart(CEILING_LIGHT, 240f, 720f),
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
                CircuitPart("generator.wind.scrap", 120f, 0f),
                CircuitPart("electric.battery.rechargable.large", 120f, 180f),
                CircuitPart(BRANCH, 120f, 360f, branchAmount = 25),
                CircuitPart("samsite", 300f, 540f),
                CircuitPart(SPLITTER, 0f, 540f),
                CircuitPart("autoturret", -120f, 720f),
                CircuitPart("autoturret", 120f, 720f),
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
                CircuitPart("electric.battery.rechargable.small", 0f, 180f),
                CircuitPart("electric.hbhfsensor", 0f, 360f),
                CircuitPart("electric.sirenlight", 0f, 540f),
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
                CircuitPart("electric.pressurepad", 0f, 180f),
                CircuitPart("electric.teslacoil", 0f, 360f),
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
                CircuitPart(GENERATOR, 120f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 120f, 180f),
                CircuitPart(BUTTON, 300f, 360f),
                CircuitPart("electrical.memorycell", 120f, 540f),
                CircuitPart(CEILING_LIGHT, 120f, 720f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, "Power Out 1", 3, POWER_IN),
                CircuitWire(1, "Power Out 3", 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, "Toggle"),
                CircuitWire(3, "Output", 4, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "timer_light",
            name = SharedRes.strings.electricity_circuit_timer_light_name,
            description = SharedRes.strings.electricity_circuit_timer_light_description,
            parts = listOf(
                CircuitPart(GENERATOR, 120f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 120f, 180f),
                CircuitPart(BUTTON, 300f, 360f),
                CircuitPart("electric.timer", 120f, 540f, timerSeconds = 30),
                CircuitPart(CEILING_LIGHT, 120f, 720f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, "Power Out 1", 3, POWER_IN),
                CircuitWire(1, "Power Out 3", 2, POWER_IN),
                CircuitWire(2, POWER_OUT, 3, "Toggle On"),
                CircuitWire(3, POWER_OUT, 4, POWER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "smart_lights",
            name = SharedRes.strings.electricity_circuit_smart_lights_name,
            description = SharedRes.strings.electricity_circuit_smart_lights_description,
            parts = listOf(
                CircuitPart(SOLAR, 240f, 0f),
                CircuitPart("electric.battery.rechargable.medium", 240f, 180f),
                CircuitPart("smart.switch", 240f, 360f),
                CircuitPart(SPLITTER, 240f, 540f),
                CircuitPart(CEILING_LIGHT, 0f, 720f),
                CircuitPart(CEILING_LIGHT, 240f, 720f),
                CircuitPart(CEILING_LIGHT, 480f, 720f),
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
        ElectricityCircuit(
            id = "farm_sprinklers",
            name = SharedRes.strings.electricity_circuit_farm_sprinklers_name,
            description = SharedRes.strings.electricity_circuit_farm_sprinklers_description,
            parts = listOf(
                CircuitPart("water.catcher.large", 240f, 0f, startLevelPercent = 50),
                CircuitPart("fluid.splitter", 240f, 180f),
                CircuitPart(SPRINKLER, 0f, 360f),
                CircuitPart(SPRINKLER, 240f, 360f),
                CircuitPart(SPRINKLER, 480f, 360f),
            ),
            wires = listOf(
                CircuitWire(0, "Water Out", 1, WATER_IN),
                CircuitWire(1, "Water Out 1", 2, WATER_IN),
                CircuitWire(1, "Water Out 2", 3, WATER_IN),
                CircuitWire(1, "Water Out 3", 4, WATER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "sea_water",
            name = SharedRes.strings.electricity_circuit_sea_water_name,
            description = SharedRes.strings.electricity_circuit_sea_water_description,
            parts = listOf(
                CircuitPart(GENERATOR, 240f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 240f, 180f),
                CircuitPart("waterpump", 120f, 360f, waterSource = WaterSource.SALT),
                CircuitPart("powered.water.purifier", 360f, 540f),
                CircuitPart("water.barrel", 360f, 720f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, "Power Out 1", 2, POWER_IN),
                CircuitWire(1, "Power Out 3", 3, POWER_IN),
                CircuitWire(2, "Water Output", 3, WATER_IN),
                CircuitWire(3, "Water Out", 4, WATER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "sprinkler_switch",
            name = SharedRes.strings.electricity_circuit_sprinkler_switch_name,
            description = SharedRes.strings.electricity_circuit_sprinkler_switch_description,
            parts = listOf(
                CircuitPart(GENERATOR, 360f, 0f, switchedOn = true),
                CircuitPart("electric.switch", 360f, 180f),
                CircuitPart("water.barrel", 120f, 180f, startLevelPercent = 100),
                CircuitPart("fluid.switch", 240f, 360f),
                CircuitPart(SPRINKLER, 240f, 540f),
                CircuitPart(SPRINKLER, 460f, 720f),
            ),
            wires = listOf(
                CircuitWire(0, POWER_OUT, 1, POWER_IN),
                CircuitWire(1, POWER_OUT, 3, "Toggle"),
                CircuitWire(2, "Water Out", 3, "Fluid Input"),
                CircuitWire(3, "Fluid Output", 4, WATER_IN),
                CircuitWire(4, "Passthrough", 5, WATER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "smelt_furnaces",
            name = SharedRes.strings.electricity_circuit_smelt_furnaces_name,
            description = SharedRes.strings.electricity_circuit_smelt_furnaces_description,
            parts = listOf(
                CircuitPart(
                    LARGE_BOX,
                    240f,
                    0f,
                    contents = stacks(METAL_ORE to 1, SULFUR_ORE to 1, WOOD to 2),
                ),
                CircuitPart(GENERATOR, 720f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 720f, 180f),
                CircuitPart(CONVEYOR, 240f, 360f, switchedOn = true),
                CircuitPart(PIPE_SPLITTER, 240f, 540f),
                CircuitPart(FURNACE, 0f, 720f),
                CircuitPart(FURNACE, 480f, 720f),
                CircuitPart(PIPE_COMBINER, 240f, 900f),
                CircuitPart(SPLITTER, 720f, 900f),
                CircuitPart(CONVEYOR, 240f, 1080f, switchedOn = true),
                CircuitPart(LARGE_BOX, 240f, 1260f),
            ),
            wires = smeltingWires,
        ),
        ElectricityCircuit(
            id = "smelt_electric",
            name = SharedRes.strings.electricity_circuit_smelt_electric_name,
            description = SharedRes.strings.electricity_circuit_smelt_electric_description,
            parts = listOf(
                CircuitPart(
                    LARGE_BOX,
                    240f,
                    0f,
                    contents = stacks(METAL_ORE to 1, SULFUR_ORE to 1),
                ),
                CircuitPart(GENERATOR, 720f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 720f, 180f),
                CircuitPart(CONVEYOR, 240f, 360f, switchedOn = true),
                CircuitPart(PIPE_SPLITTER, 240f, 540f),
                CircuitPart(ELECTRIC_FURNACE, 0f, 720f),
                CircuitPart(ELECTRIC_FURNACE, 480f, 720f),
                CircuitPart(PIPE_COMBINER, 240f, 900f),
                CircuitPart(SPLITTER, 720f, 540f),
                CircuitPart(CONVEYOR, 240f, 1080f, switchedOn = true),
                CircuitPart(LARGE_BOX, 240f, 1260f),
            ),
            wires = listOf(
                CircuitWire(1, POWER_OUT, 2, POWER_IN),
                CircuitWire(2, "Power Out 1", 3, POWER_IN),
                CircuitWire(2, "Power Out 2", 6, POWER_IN),
                CircuitWire(2, "Power Out 3", 8, POWER_IN),
                CircuitWire(8, "Power Out 1", 5, POWER_IN),
                CircuitWire(8, "Power Out 2", 9, POWER_IN),
            ) + smeltingPipes,
        ),
        ElectricityCircuit(
            id = "smelt_sorted",
            name = SharedRes.strings.electricity_circuit_smelt_sorted_name,
            description = SharedRes.strings.electricity_circuit_smelt_sorted_description,
            parts = listOf(
                CircuitPart(
                    LARGE_BOX,
                    240f,
                    0f,
                    contents = stacks(METAL_ORE to 1, SULFUR_ORE to 1, WOOD to 2),
                ),
                CircuitPart(GENERATOR, 720f, 0f, switchedOn = true),
                CircuitPart(SPLITTER, 720f, 180f),
                CircuitPart(CONVEYOR, 240f, 360f, switchedOn = true),
                CircuitPart(LARGE_FURNACE, 240f, 540f),
                CircuitPart(PIPE_SPLITTER, 240f, 720f),
                CircuitPart(CONVEYOR, 0f, 900f, switchedOn = true, conveyor = fragments),
                CircuitPart(
                    CONVEYOR,
                    480f,
                    900f,
                    switchedOn = true,
                    conveyor = fragments.copy(mode = ConveyorMode.EXCEPT),
                ),
                CircuitPart(LARGE_BOX, 0f, 1080f),
                CircuitPart(LARGE_BOX, 480f, 1080f),
            ),
            wires = listOf(
                CircuitWire(1, POWER_OUT, 2, POWER_IN),
                CircuitWire(2, "Power Out 1", 3, POWER_IN),
                CircuitWire(2, "Power Out 2", 6, POWER_IN),
                CircuitWire(2, "Power Out 3", 7, POWER_IN),
                CircuitWire(0, CONTAINER_OUT, 3, CONVEYOR_IN),
                CircuitWire(3, CONVEYOR_OUT, 4, CONTAINER_IN),
                CircuitWire(4, CONTAINER_OUT, 5, CONTAINER_IN),
                CircuitWire(5, "Industrial Out 1", 6, CONVEYOR_IN),
                CircuitWire(5, "Industrial Out 2", 7, CONVEYOR_IN),
                CircuitWire(6, CONVEYOR_OUT, 8, CONTAINER_IN),
                CircuitWire(7, CONVEYOR_OUT, 9, CONTAINER_IN),
            ),
        ),
        ElectricityCircuit(
            id = "loot_sorter",
            name = SharedRes.strings.electricity_circuit_loot_sorter_name,
            description = SharedRes.strings.electricity_circuit_loot_sorter_description,
            parts = listOf(
                CircuitPart(LARGE_BOX, 240f, 0f, contents = loot),
                CircuitPart(GENERATOR, 720f, 0f, switchedOn = true),
                CircuitPart(PIPE_SPLITTER, 240f, 180f),
                CircuitPart(SPLITTER, 720f, 180f),
                sorter(0f, RESOURCES),
                sorter(240f, COMPONENTS),
                sorter(480f, WEAPONS),
                CircuitPart(LARGE_BOX, 0f, 540f),
                CircuitPart(LARGE_BOX, 240f, 540f),
                CircuitPart(LARGE_BOX, 480f, 540f),
            ),
            wires = listOf(
                CircuitWire(1, POWER_OUT, 3, POWER_IN),
                CircuitWire(3, "Power Out 1", 4, POWER_IN),
                CircuitWire(3, "Power Out 2", 5, POWER_IN),
                CircuitWire(3, "Power Out 3", 6, POWER_IN),
                CircuitWire(0, CONTAINER_OUT, 2, CONTAINER_IN),
                CircuitWire(2, "Industrial Out 1", 4, CONVEYOR_IN),
                CircuitWire(2, "Industrial Out 2", 5, CONVEYOR_IN),
                CircuitWire(2, "Industrial Out 3", 6, CONVEYOR_IN),
                CircuitWire(4, CONVEYOR_OUT, 7, CONTAINER_IN),
                CircuitWire(5, CONVEYOR_OUT, 8, CONTAINER_IN),
                CircuitWire(6, CONVEYOR_OUT, 9, CONTAINER_IN),
            ),
        ),
    )

    private val byIds = all.associateBy { it.id }

    /** Full stacks of each item, one slot each from slot 0. */
    private fun stacks(vararg items: Pair<String, Int>): List<SlotStack> {
        var slot = 0
        return items.flatMap { (item, stackCount) ->
            List(stackCount) { SlotStack(slot++, item, FULL_STACK) }
        }
    }

    fun byId(id: String): ElectricityCircuit? = byIds[id]
}
