package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.hundredElementsPlan
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.measureTime

/** Doc §4.4. */
class ForecastRunnerTest {

    /**
     * Battery "b" at [startLevel] %, charged by large solar panel "s" when [solar], feeding a
     * 5 rW load "c", through switch "sw" when [switched].
     */
    private fun batteryPlan(
        battery: ElectricityComponent = electricBatteryRechargableSmall,
        startLevel: Int = 0,
        solar: Boolean = true,
        switched: Boolean = false,
        startHour: Double = 12.0,
    ): ElectricityPlan = PlanBuilder().apply {
        add(battery, "b", ElementSettings(startLevelPercent = startLevel))
        if (solar) {
            add(electricSolarpanelLarge, "s")
            wire("s", "Electric Output", "b", "Power In")
        }
        add(genericConsumer, "c")
        if (switched) {
            add(electricSwitch, "sw", ElementSettings(switchedOn = true))
            wire("b", "Power Output", "sw", "Power In")
            wire("sw", "Power Out", "c", "Power In")
        } else {
            wire("b", "Power Output", "c", "Power In")
        }
    }.build(startHour)

    @Test
    fun `checkpoints come often and change nothing in the forecast`() {
        val plan = batteryPlan(startLevel = 50)
        var checks = 0

        val plain = ForecastRunner.forecast(simOf(plan))
        val checked = ForecastRunner.forecast(simOf(plan)) { checks++ }

        assertEquals(plain, checked)
        assertTrue(checks >= 20, "only $checks checkpoints in a cycle")
    }

    @Test
    fun `forecast matches running the live simulation forward`() {
        val plan = batteryPlan(startLevel = 50, switched = true)
        val live = simOf(plan)
        live.advanceSeconds(600.0)
        live.act(PlayerAction.Toggle("sw"))
        live.advanceSeconds(300.0)

        val forecast = ForecastRunner.forecast(live)
        val seen = live.samples.size
        live.advanceSeconds(live.clock.cycleSeconds)

        assertTrue(forecast.samples.isNotEmpty())
        assertTrue(forecast.samples.first().gameSeconds > 900.0)
        assertEquals(live.samples.drop(seen), forecast.samples)
    }

    @Test
    fun `battery that runs out at night reports when`() {
        val plan = batteryPlan(startHour = 15.0)
        val live = simOf(plan)
        val dusk = live.clock.gameSecondsAfterHours(3.0)
        live.advanceSeconds(dusk)
        val atDusk = live.snapshot().elements.getValue("b").stored!!
        live.advanceSeconds(live.clock.cycleSeconds - dusk)
        val liveEmpty = live.events.first { it.elementId == "b" && it.type == EMPTY }.gameSeconds

        val battery = ForecastRunner.forecast(simOf(plan)).storages.single { it.elementId == "b" }

        assertEquals(liveEmpty, battery.emptyAtSeconds)
        val expected = dusk + (atDusk - 5) / 5.0
        assertTrue(abs(liveEmpty - expected) <= 3.0, "empty at $liveEmpty, expected $expected")
        assertEquals(0, battery.minPercent)
    }

    @Test
    fun `full battery reports its minimum and no empty time`() {
        val plan = batteryPlan(
            battery = electricBatteryRechargableLarge,
            startLevel = 100,
            solar = false,
        )

        val live = simOf(plan)
        live.advanceSeconds(live.clock.cycleSeconds)
        val levels = live.samples.drop(1).map { it.gameSeconds to it.levels.getValue("b") }
        val lowest = levels.minOf { it.second }

        val battery = ForecastRunner.forecast(simOf(plan)).storages.single()

        assertEquals("b", battery.elementId)
        assertTrue(lowest in 1..99, "lowest $lowest")
        assertEquals(lowest, battery.minPercent)
        assertEquals(levels.first { it.second == lowest }.first, battery.minAtSeconds)
        assertNull(battery.emptyAtSeconds)
        assertNull(battery.fullAtSeconds)
    }

    @Test
    fun `forecast leaves the live simulation untouched`() {
        val plan = batteryPlan(startLevel = 50, switched = true)
        val live = simOf(plan)
        live.advanceSeconds(600.0)
        live.act(PlayerAction.Toggle("sw"))
        live.advanceSeconds(300.0)
        val before = live.snapshot()
        val events = live.events.toList()
        val samples = live.samples.toList()

        ForecastRunner.forecast(live)

        assertEquals(before, live.snapshot())
        assertEquals(events, live.events)
        assertEquals(samples, live.samples)
    }

    @Test
    fun `forecast five cycles into a run costs what one at the start does`() {
        val start = simOf(hundredElementsPlan())
        val later = simOf(hundredElementsPlan())
        later.advanceSeconds(5 * later.clock.cycleSeconds)
        // A fresh JVM keeps compiling through the first runs: the engine is timed once settled.
        repeat(3) {
            ForecastRunner.forecast(start)
            ForecastRunner.forecast(later)
        }

        val atStart = fastest { ForecastRunner.forecast(start) }
        val fiveCyclesIn = fastest { ForecastRunner.forecast(later) }

        assertTrue(
            fiveCyclesIn < atStart * 1.5,
            "five cycles in: $fiveCyclesIn, at the start: $atStart",
        )
    }

    private fun fastest(run: () -> Unit): Duration = List(3) { measureTime(run) }.min()
}
