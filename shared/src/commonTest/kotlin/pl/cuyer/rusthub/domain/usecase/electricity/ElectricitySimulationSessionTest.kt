package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed.HOUR_PER_SECOND
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed.X1
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed.X10
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed.X60
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Simulation mode's live run (doc §10.9). */
class ElectricitySimulationSessionTest {

    private val start = StartElectricitySimulationUseCase()

    /** A panel charging battery "b", which feeds load "c" through switch "sw". */
    private fun plan(startHour: Double = 12.0): ElectricityPlan = PlanBuilder().apply {
        add(electricSolarpanelLarge, "s")
        add(electricBatteryRechargableSmall, "b", ElementSettings(startLevelPercent = 50))
        add(electricSwitch, "sw", ElementSettings(switchedOn = true))
        add(genericConsumer, "c")
        wire("s", "Electric Output", "b", "Power In")
        wire("b", "Power Output", "sw", "Power In")
        wire("sw", "Power Out", "c", "Power In")
    }.build(startHour)

    private fun session(startHour: Double = 12.0) =
        start(plan(startHour), CatalogFixtures.all, ElectricityRules.Default)

    private fun ElectricitySimulationSession.seconds() = frame().clock.gameSeconds

    @Test
    fun `one real second is one, ten or sixty game seconds`() {
        for ((speed, expected) in listOf(X1 to 1.0, X10 to 10.0, X60 to 60.0)) {
            val session = session()
            repeat(2) { session.advance(0.5, speed) }
            assertEquals(expected, session.seconds(), 1e-9, speed.name)
        }
    }

    @Test
    fun `at one hour per second a day hour takes a second, a night hour too`() {
        val day = session(startHour = 12.0)
        val night = session(startHour = 0.0)

        repeat(2) {
            day.advance(0.5, HOUR_PER_SECOND)
            night.advance(0.5, HOUR_PER_SECOND)
        }

        assertEquals(225.0, day.seconds(), 1e-9)
        assertEquals(75.0, night.seconds(), 1e-9)
    }

    @Test
    fun `a long tick advances at most half a second of real time`() {
        val session = session()

        session.advance(60.0, X10)

        assertEquals(5.0, session.seconds(), 1e-9)
    }

    @Test
    fun `step advances one game second`() {
        val session = session()

        session.step()
        assertEquals(1.0, session.seconds(), 1e-9)
        session.step()
        assertEquals(2.0, session.seconds(), 1e-9)
    }

    @Test
    fun `the day counts from the start`() {
        val session = session(startHour = 12.0)
        val first = session.frame().clock
        repeat(23) { session.advance(0.5, HOUR_PER_SECOND) }
        val lateEvening = session.frame().clock
        repeat(2) { session.advance(0.5, HOUR_PER_SECOND) }
        val afterMidnight = session.frame().clock

        assertEquals(1, first.day)
        assertFalse(first.night)
        assertEquals(23.5, lateEvening.hourOfDay, 1e-6)
        assertEquals(1, lateEvening.day)
        assertTrue(lateEvening.night)
        assertEquals(0.5, afterMidnight.hourOfDay, 1e-6)
        assertEquals(2, afterMidnight.day)
    }

    @Test
    fun `game seconds map to the hour of day the run shows`() {
        val session = session(startHour = 12.0)
        repeat(23) { session.advance(0.5, HOUR_PER_SECOND) }
        val clock = session.frame().clock

        assertEquals(12.0, session.hourOfDay(0.0), 1e-6)
        assertEquals(clock.hourOfDay, session.hourOfDay(clock.gameSeconds), 1e-6)
    }

    @Test
    fun `restart returns to the start time with the start levels and no events`() {
        val session = session()
        val fresh = session().frame()
        repeat(20) { session.advance(0.5, X60) }
        session.act(PlayerAction.Toggle("sw"))
        session.act(PlayerAction.SetRain(true))

        session.restart()
        val restarted = session.frame()

        assertEquals(0.0, restarted.clock.gameSeconds)
        assertEquals(fresh.readings, restarted.readings)
        assertFalse(restarted.raining)
        assertEquals(emptyList(), restarted.events)
    }

    @Test
    fun `a frame hands over each event once`() {
        val session = session()
        session.advance(0.5, X10)
        session.act(PlayerAction.Toggle("sw"))
        session.advance(0.5, X10)

        val first = session.frame()
        val second = session.frame()

        assertTrue(first.events.any { it.type == SimulationEventType.SWITCHED_OFF })
        assertEquals(emptyList(), second.events)
    }

    @Test
    fun `a forecast job does not move the live run`() = runTest {
        val session = session()
        repeat(4) { session.advance(0.5, X60) }
        val before = session.frame()

        val job = session.forecastJob()
        val forecast = job.run()
        val after = session.frame()

        assertEquals(before.clock.gameSeconds, job.fromGameSeconds)
        assertTrue(forecast.storages.any { it.elementId == "b" })
        assertEquals(before.clock, after.clock)
        assertEquals(before.readings, after.readings)
    }

    @Test
    fun `a cancelled forecast job stops at its next checkpoint`() = runTest {
        val job = session().forecastJob()
        var outcome: Result<ForecastResult>? = null

        launch {
            cancel()
            outcome = runCatching { job.run() }
        }.join()

        assertIs<CancellationException>(outcome?.exceptionOrNull())
    }

    @Test
    fun `a forecast job runs once`() = runTest {
        val job = session().forecastJob()
        job.run()

        assertFailsWith<IllegalStateException> { job.run() }
    }

    @Test
    fun `readings carry the problems`() {
        val plan = PlanBuilder().apply { add(genericConsumer, "lonely") }.build()
        val session = start(plan, CatalogFixtures.all, ElectricityRules.Default)

        val problems = session.frame().readings.problems

        assertTrue(problems.any { it.elementId == "lonely" })
    }

    @Test
    fun `tappable parts say what a tap does`() {
        assertEquals(mapOf("sw" to PlayerActionKind.TOGGLE), session().actionKinds)
    }

    @Test
    fun `speeds name themselves for analytics`() {
        assertEquals(
            listOf("1x", "10x", "60x", "1h_per_s"),
            SimulationSpeed.entries.map { it.analyticsName },
        )
    }
}
