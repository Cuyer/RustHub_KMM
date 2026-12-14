package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Doc §4.4. */
class ForecastRunnerTest {

    private val runner = ForecastRunner(ElectricityRules.Default, CatalogFixtures.all)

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
    fun `forecast matches running the live simulation forward`() {
        val plan = batteryPlan(startLevel = 50, switched = true)
        val live = simOf(plan)
        live.advanceSeconds(600.0)
        live.act(PlayerAction.Toggle("sw"))
        live.advanceSeconds(300.0)

        val forecast = runner.forecast(plan, live.actions, live.frame)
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

        val battery = runner.forecast(plan, emptyList(), 0).storages.single { it.elementId == "b" }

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

        val battery = runner.forecast(plan, emptyList(), 0).storages.single()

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

        runner.forecast(plan, live.actions, live.frame)

        assertEquals(before, live.snapshot())
        assertEquals(events, live.events)
        assertEquals(samples, live.samples)
    }
}
