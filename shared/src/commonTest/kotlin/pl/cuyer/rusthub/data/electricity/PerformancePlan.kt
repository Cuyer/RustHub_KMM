package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.ceilinglight
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.SlotStack

/**
 * 100 elements: 10 large solar panels joined by root combiners, two splitters, four large
 * batteries, three of them through a branch, each feeding 15 ceiling lights in a row; the
 * first branch also powers a pump that fills a barrel over 10 sprinklers in a row.
 */
fun hundredElementsPlan(): ElectricityPlan =
    PlanBuilder().apply { mix(lightsPerBattery = List(4) { 15 }) }.build()

/**
 * 100 elements: [hundredElementsPlan]'s mix with 30 ceiling lights instead of 60, and ten box
 * → conveyor → box chains, each source box holding 12 full stacks of Metal Ore. The batteries'
 * rows of lights end in rows of 3, 3, 2 and 2 conveyors, each powering the next through its
 * Passthrough.
 */
fun hundredElementsIndustrialPlan(): ElectricityPlan = PlanBuilder().apply {
    val ends = mix(lightsPerBattery = listOf(8, 8, 7, 7))
    var n = 0
    ends.zip(listOf(3, 3, 2, 2)).forEach { (end, conveyors) ->
        var power = end
        repeat(conveyors) {
            val ore = List(12) { slot -> SlotStack(slot, "metal.ore", 1000) }
            add(woodBox, "box$n", ElementSettings(contents = ore))
            add(industrialConveyor, "conveyor$n", ElementSettings(switchedOn = true))
            add(woodBox, "dest$n")
            wire(power.first, power.second, "conveyor$n", "Power In")
            wire("box$n", "Industrial Out", "conveyor$n", "Industrial Input")
            wire("conveyor$n", "Industrial Output", "dest$n", "Industrial In")
            power = "conveyor$n" to "Passthrough"
            n++
        }
    }
}.build()

/**
 * The performance mix, with [lightsPerBattery] lights in each battery's row; returns the
 * element and port each row ends in.
 */
private fun PlanBuilder.mix(lightsPerBattery: List<Int>): List<Pair<String, String>> {
    var sources = (0 until 10).map {
        add(electricSolarpanelLarge, "panel$it") to "Electric Output"
    }
    var combiners = 0
    while (sources.size > 1) {
        sources = sources.chunked(2).map { pair ->
            if (pair.size == 1) return@map pair.single()
            val c = add(electricalCombiner, "combiner${combiners++}")
            wire(pair[0].first, pair[0].second, c, "Root Power 1")
            wire(pair[1].first, pair[1].second, c, "Root Power 2")
            c to "Combined Power Out"
        }
    }
    add(electricSplitter, "split0")
    add(electricSplitter, "split1")
    wire(sources.single().first, sources.single().second, "split0", "Power In")
    val batteries = (0 until 4).map {
        val half = ElementSettings(startLevelPercent = 50)
        add(electricBatteryRechargableLarge, "battery$it", half)
    }
    wire("split0", "Power Out 1", "battery0", "Power In")
    wire("split0", "Power Out 2", "battery1", "Power In")
    wire("split0", "Power Out 3", "split1", "Power In")
    wire("split1", "Power Out 1", "battery2", "Power In")
    wire("split1", "Power Out 2", "battery3", "Power In")
    val ends = batteries.mapIndexed { i, battery ->
        var previous = battery to "Power Output"
        if (i < 3) {
            val branch = add(electricalBranch, "branch$i", ElementSettings(branchAmount = 10))
            wire(battery, "Power Output", branch, "Power In")
            previous = branch to "Power Out"
        }
        repeat(lightsPerBattery[i]) { j ->
            val light = add(ceilinglight, "light$i.$j")
            wire(previous.first, previous.second, light, "Power In")
            previous = light to "Passthrough"
        }
        previous
    }
    add(waterpump, "pump")
    add(waterBarrel, "barrel")
    wire("branch0", "Branch Out", "pump", "Power In")
    wire("pump", "Water Output", "barrel", "Water In")
    var water = "barrel" to "Water Out"
    repeat(10) { j ->
        val sprinkler = add(electricSprinkler, "sprinkler$j")
        wire(water.first, water.second, sprinkler, "Water In")
        water = sprinkler to "Passthrough"
    }
    return ends
}
