package pl.cuyer.rusthub.presentation.features.electricity.editor

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireColor
import pl.cuyer.rusthub.domain.usecase.FakeUserPreferencesRepository
import pl.cuyer.rusthub.domain.usecase.electricity.DeleteElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DuplicateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ElectricitySimulationSession
import pl.cuyer.rusthub.domain.usecase.electricity.FakeCatalogDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import pl.cuyer.rusthub.domain.usecase.electricity.ForecastJob
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityToursSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RenameElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SetElectricityTourSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.StartElectricitySimulationUseCase
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastVerdict
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.SimulationChart
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakeStorageCatalogDataSource
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.Language

/** Simulation mode in the editor (doc §10.9; plan 3b, Task 6). */
@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityEditorSimulationTest {

    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val strings = mockk<StringProvider>(relaxed = true)
    private val plans = FakePlanDataSource()
    private val toursSeen = FakeUserPreferencesRepository(
        UserPreferences(electricityToursSeen = ElectricityTour.entries.toSet()),
    )
    private val catalog = FakeCatalogDataSource(CatalogFixtures.all.values.toList())
    private val storage = FakeStorageCatalogDataSource(TestStorage.catalog)

    /** A source feeding a ceiling light through a switch that starts on. */
    private val switchedLamp = plan(
        elements = listOf(
            element("src", "test.source"),
            element("sw", "electric.switch", 100f, ElementSettings(switchedOn = true)),
            element("lamp", "ceilinglight", x = 200f),
        ),
        wires = listOf(
            Wire("w1", "src", "Power Out A", "sw", "Power In", IoKind.ELECTRIC),
            Wire("w2", "sw", "Power Out", "lamp", "Power In", IoKind.ELECTRIC),
        ),
    )

    /** A conveyor moving Metal Ore from box a to box b. */
    private val boxToBox = plan(
        elements = listOf(
            element("src", "test.source"),
            element(
                "a",
                "box.wooden",
                x = 0f,
                settings = ElementSettings(contents = listOf(SlotStack(0, "metal.ore", 1000))),
            ),
            element(
                "cv",
                "industrial.conveyor",
                x = 100f,
                settings = ElementSettings(switchedOn = true),
            ),
            element("b", "box.wooden", x = 200f),
        ),
        wires = listOf(
            Wire("w1", "src", "Power Out A", "cv", "Power In", IoKind.ELECTRIC),
            Wire("w2", "a", "Industrial Out", "cv", "Industrial Input", IoKind.INDUSTRIAL),
            Wire("w3", "cv", "Industrial Output", "b", "Industrial In", IoKind.INDUSTRIAL),
        ),
    )

    /** A solar panel charging a battery that feeds a consumer. */
    private val battery = plan(
        elements = listOf(
            element("s", "electric.solarpanel.large"),
            element(
                "b",
                "electric.battery.rechargable.large",
                x = 100f,
                settings = ElementSettings(startLevelPercent = 50),
            ),
            element("c", "test.consumer", x = 200f),
        ),
        wires = listOf(
            Wire("w1", "s", "Electric Output", "b", "Power In", IoKind.ELECTRIC),
            Wire("w2", "b", "Power Output", "c", "Power In", IoKind.ELECTRIC),
        ),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Editor(
        val vm: ElectricityEditorViewModel,
        /** Every state the screen saw, in order. */
        val history: List<ElectricityEditorState>,
    ) {
        val state: ElectricityEditorState get() = vm.state.value
        val sim: SimulationUiState get() = assertNotNull(state.simulation)
        fun act(action: ElectricityEditorAction) = vm.onAction(action)
    }

    /** Each block of engine or forecast work takes [ms] of the test's virtual time. */
    private class SlowCompute(private val scope: CoroutineScope, private val ms: Long) :
        CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            scope.launch {
                delay(ms)
                block.run()
            }
        }
    }

    private fun TestScope.open(
        plan: ElectricityPlan,
        startSimulation: StartElectricitySimulationUseCase = StartElectricitySimulationUseCase(),
        compute: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
        reportError: (Throwable) -> Unit = {},
    ): Editor {
        plans.plans[plan.id] = PlanDecodeResult.Decoded(plan) to false
        val vm = ElectricityEditorViewModel(
            planId = plan.id,
            getPlan = GetElectricityPlanUseCase(plans),
            autosaver = ElectricityPlanAutosaver(
                SaveElectricityPlanUseCase(plans, FixedClock(500)),
                backgroundScope,
            ),
            renamePlan = RenameElectricityPlanUseCase(plans, FixedClock(600)),
            duplicatePlan = DuplicateElectricityPlanUseCase(plans, FixedClock(700)) { "copy-1" },
            deletePlan = DeleteElectricityPlanUseCase(plans),
            observeCatalog = ObserveElectricityCatalogUseCase(catalog),
            observeStorage = ObserveElectricityStorageCatalogUseCase(storage),
            readPlan = ReadElectricityPlanUseCase(),
            startSimulation = startSimulation,
            // Both tours seen: these tests are about editing and running, not the tours.
            observeToursSeen = ObserveElectricityToursSeenUseCase(toursSeen),
            setTourSeen = SetElectricityTourSeenUseCase(toursSeen),
            analytics = analytics,
            snackbarController = SnackbarController,
            stringProvider = strings,
            refreshStorage = mockk(relaxed = true),
            currentLanguage = { Language.ENGLISH },
            computeDispatcher = compute,
            elapsedMs = { testScheduler.currentTime },
            reportError = reportError,
        )
        // The state is shared while subscribed: keep it subscribed, as the screen does.
        val history = mutableListOf<ElectricityEditorState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect { history += it }
        }
        advanceUntilIdle()
        return Editor(vm, history)
    }

    private fun TestScope.started(plan: ElectricityPlan): Editor = open(plan).also {
        it.act(ElectricityEditorAction.StartSimulation)
        runCurrent()
    }

    private fun Editor.powered(id: String) =
        assertNotNull(state.readings).snapshot.elements.getValue(id).powered

    @Test
    fun `starting shows the clock at the start time, playing at 10x, and logs the event`() =
        runTest {
            val editor = started(switchedLamp)

            assertEquals(0.0, editor.sim.clock.gameSeconds)
            assertEquals(12.0, editor.sim.clock.hourOfDay, 1e-9)
            assertEquals(SimulationSpeed.X10, editor.sim.speed)
            assertFalse(editor.sim.paused)
            verify(exactly = 1) {
                analytics.log(AnalyticsEvent.ElectricitySimulationStarted("10x", 3))
            }
        }

    @Test
    fun `a plan with a box, a conveyor and a box moves items in simulation`() = runTest {
        val editor = open(boxToBox)
        val readings = assertNotNull(editor.state.readings)
        assertTrue(readings.problems.none { it.type == PlanProblemType.UNKNOWN_ELEMENT })

        editor.act(ElectricityEditorAction.StartSimulation)
        runCurrent()
        repeat(3) {
            editor.act(ElectricityEditorAction.SimulationTick(0.5))
            runCurrent()
        }

        val b = assertNotNull(editor.state.readings).snapshot.elements.getValue("b")
        assertTrue(assertNotNull(b.contents).sumOf { it.amount } >= 128)
    }

    @Test
    fun `a conveyor run is one log line with its items, a token and flowing pipes`() = runTest {
        val editor = started(boxToBox)

        repeat(3) {
            editor.act(ElectricityEditorAction.SimulationTick(0.5))
            runCurrent()
        }

        val run = editor.sim.log.first { it.event.type == SimulationEventType.MOVED }
        assertEquals("cv", run.event.elementId)
        assertEquals(listOf(ItemAmount("metal.ore", 128)), run.moved.take(1))
        assertEquals(setOf("w2", "w3"), editor.sim.activePipes)
        assertTrue(editor.sim.tokens.isNotEmpty())
        assertEquals(listOf("w2", "w3"), editor.sim.tokens.first().route)
    }

    @Test
    fun `at high speed a conveyor is one log line per update, in time order with events`() =
        runTest {
            val editor = started(boxToBox)
            editor.act(ElectricityEditorAction.SetSpeed(SimulationSpeed.HOUR_PER_SECOND))
            editor.act(ElectricityEditorAction.SimulationTick(0.5))
            runCurrent()

            val log = editor.sim.log
            val runs = log.filter { it.event.type == SimulationEventType.MOVED }
            assertEquals(1000, runs.sumOf { run -> run.moved.sumOf { it.amount } })
            assertTrue(runs.size <= 5, "run lines ${runs.size}")
            val empty = log.indexOfFirst {
                it.event.type == SimulationEventType.EMPTY && it.event.elementId == "a"
            }
            assertTrue(empty >= 0, "the source box's empty event is logged")
            val emptyAt = log[empty].event.gameSeconds
            assertTrue(log.take(empty).all { it.event.gameSeconds >= emptyAt })
        }

    @Test
    fun `pausing grounds the item tokens and restart stops the flow`() = runTest {
        val editor = started(boxToBox)
        repeat(3) {
            editor.act(ElectricityEditorAction.SimulationTick(0.5))
            runCurrent()
        }
        assertTrue(editor.sim.tokens.isNotEmpty())

        editor.act(ElectricityEditorAction.TogglePause)
        runCurrent()

        assertEquals(emptyList(), editor.sim.tokens)
        editor.act(ElectricityEditorAction.RestartSimulation)
        runCurrent()
        assertEquals(emptySet(), editor.sim.activePipes)
    }

    @Test
    fun `a tick advances the clock by the speed`() = runTest {
        val editor = started(switchedLamp)

        editor.act(ElectricityEditorAction.SimulationTick(0.1))
        runCurrent()
        assertEquals(1.0, editor.sim.clock.gameSeconds, 1e-9)
        editor.act(ElectricityEditorAction.SetSpeed(SimulationSpeed.X60))
        editor.act(ElectricityEditorAction.SimulationTick(0.1))
        runCurrent()
        assertEquals(7.0, editor.sim.clock.gameSeconds, 1e-9)
    }

    @Test
    fun `a tick of a minute advances at most half a second of real time`() = runTest {
        val editor = started(switchedLamp)

        editor.act(ElectricityEditorAction.SimulationTick(60.0))
        runCurrent()

        assertEquals(5.0, editor.sim.clock.gameSeconds, 1e-9)
    }

    @Test
    fun `ticks during a slow tick merge into the next`() = runTest {
        lateinit var editor: Editor
        val advances = mutableListOf<Double>()
        val session = spyk(
            ElectricitySimulationSession(
                switchedLamp,
                CatalogFixtures.all,
                ElectricityRules.Default,
            ),
        )
        every { session.advance(any(), any()) } answers {
            advances += firstArg<Double>()
            // Two ticks arrive while the first one runs.
            if (advances.size == 1) {
                repeat(2) { editor.act(ElectricityEditorAction.SimulationTick(0.1)) }
            }
            callOriginal()
        }
        val start = mockk<StartElectricitySimulationUseCase>()
        every { start(any(), any(), any(), any()) } returns session
        editor = open(switchedLamp, start)
        editor.act(ElectricityEditorAction.StartSimulation)
        runCurrent()

        editor.act(ElectricityEditorAction.SimulationTick(0.1))
        runCurrent()

        // The merged 0.2 s runs in one tick job, as two 0.1 s turns on the engine.
        assertEquals(3, advances.size)
        advances.forEach { assertEquals(0.1, it, 1e-9) }
        assertEquals(3.0, editor.sim.clock.gameSeconds, 1e-9)
    }

    @Test
    fun `pause stops ticks, step advances one game second only while paused`() = runTest {
        val editor = started(switchedLamp)

        editor.act(ElectricityEditorAction.TogglePause)
        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        runCurrent()
        assertTrue(editor.sim.paused)
        assertEquals(0.0, editor.sim.clock.gameSeconds)
        editor.act(ElectricityEditorAction.StepSimulation)
        runCurrent()
        assertEquals(1.0, editor.sim.clock.gameSeconds, 1e-9)
        editor.act(ElectricityEditorAction.TogglePause)
        editor.act(ElectricityEditorAction.StepSimulation)
        runCurrent()
        assertEquals(1.0, editor.sim.clock.gameSeconds, 1e-9)
    }

    @Test
    fun `a tap on a switch toggles it and the readings follow, a tap on a lamp does nothing`() =
        runTest {
            val editor = started(switchedLamp)
            editor.act(ElectricityEditorAction.SimulationTick(0.3))
            runCurrent()
            assertTrue(editor.powered("lamp"))

            editor.act(ElectricityEditorAction.PlayerTap("lamp"))
            runCurrent()
            assertTrue(editor.powered("lamp"))
            assertTrue(
                editor.sim.log.none { it.event.elementId == "lamp" && it.event.gameSeconds > 3.0 },
            )

            editor.act(ElectricityEditorAction.PlayerTap("sw"))
            editor.act(ElectricityEditorAction.SimulationTick(0.1))
            runCurrent()
            assertFalse(editor.powered("lamp"))
            val switched = editor.sim.log.first { it.event.elementId == "sw" }
            assertEquals(SimulationEventType.SWITCHED_OFF, switched.event.type)
        }

    @Test
    fun `rain is logged and shown`() = runTest {
        val editor = started(switchedLamp)

        editor.act(ElectricityEditorAction.SetRain(true))
        runCurrent()

        assertTrue(editor.sim.raining)
        assertEquals(SimulationEventType.RAIN_STARTED, editor.sim.log.first().event.type)
    }

    @Test
    fun `each log entry carries the hour of day it happened at`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        runCurrent()

        editor.act(ElectricityEditorAction.SetRain(true))
        runCurrent()

        val entry = editor.sim.log.first()
        assertEquals(editor.sim.clock.hourOfDay, entry.hourOfDay, 1e-6)
    }

    @Test
    fun `restart returns the clock to the start and empties the log`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        editor.act(ElectricityEditorAction.SetRain(true))
        runCurrent()
        assertTrue(editor.sim.log.isNotEmpty())

        editor.act(ElectricityEditorAction.RestartSimulation)
        runCurrent()

        assertEquals(0.0, editor.sim.clock.gameSeconds)
        assertEquals(emptyList(), editor.sim.log)
        assertFalse(editor.sim.raining)
    }

    @Test
    fun `a forecast fills the verdict and the chart for a battery plan`() = runTest {
        val editor = started(battery)

        advanceUntilIdle()

        val verdict = assertNotNull(editor.sim.verdict)
        assertTrue(verdict is ForecastVerdict.Lasts || verdict is ForecastVerdict.RunsOut)
        assertEquals("b", verdict.elementId)
        val hour = assertNotNull(editor.sim.verdictHour)
        assertTrue(hour >= 0.0 && hour < 24.0)
        assertNotNull(assertNotNull(editor.sim.chart).battery)
        assertNull(editor.sim.chart?.water)
        assertFalse(editor.sim.forecasting)
    }

    @Test
    fun `a quick forecast never shows the forecasting label`() = runTest {
        val editor = started(battery)

        advanceUntilIdle()

        assertNotNull(editor.sim.verdict)
        assertTrue(editor.history.none { it.simulation?.forecasting == true })
    }

    @Test
    fun `a slow forecast shows the label after 400 ms and keeps it up for 500 ms`() = runTest {
        // Start lands at 300 ms, the forecast is asked for then and lands at 900 ms.
        val editor = open(battery, compute = SlowCompute(backgroundScope, 300L))
        val t0 = currentTime
        editor.act(ElectricityEditorAction.StartSimulation)

        advanceTimeBy(699L)
        runCurrent()
        assertEquals(t0 + 699L, currentTime)
        assertFalse(editor.sim.forecasting)

        advanceTimeBy(2L)
        runCurrent()
        assertTrue(editor.sim.forecasting)
        assertNull(editor.sim.verdict)

        advanceTimeBy(300L)
        runCurrent()
        assertNotNull(editor.sim.verdict)
        assertTrue(editor.sim.forecasting)

        advanceTimeBy(250L)
        runCurrent()
        assertFalse(editor.sim.forecasting)
    }

    @Test
    fun `restarting keeps the chart and the verdict on screen until the new forecast`() =
        runTest {
            val editor = started(battery)
            editor.act(ElectricityEditorAction.SimulationTick(0.5))
            advanceUntilIdle()
            assertNotNull(editor.sim.chart)
            assertNotNull(editor.sim.verdict)
            val before = editor.history.size

            editor.act(ElectricityEditorAction.RestartSimulation)
            advanceUntilIdle()

            val after = editor.history.drop(before).mapNotNull { it.simulation }
            assertTrue(after.isNotEmpty())
            assertTrue(after.all { it.chart != null && it.verdict != null })
            assertEquals(0.0, editor.sim.clock.gameSeconds)
        }

    @Test
    fun `restarting keeps the chart lines drawn until the new forecast lands`() = runTest {
        val editor = open(battery, compute = SlowCompute(backgroundScope, 300L))
        // Slow work runs in the background scope, which advanceUntilIdle does not wait for.
        editor.act(ElectricityEditorAction.StartSimulation)
        advanceTimeBy(2_000L)
        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        advanceTimeBy(2_000L)
        runCurrent()
        val before = assertNotNull(editor.sim.chart)
        assertTrue(before.drawn())
        val seen = editor.history.size

        editor.act(ElectricityEditorAction.RestartSimulation)
        repeat(3) {
            advanceTimeBy(100L)
            editor.act(ElectricityEditorAction.SimulationTick(0.1))
        }
        advanceTimeBy(5_000L)
        runCurrent()

        val charts = editor.history.drop(seen).mapNotNull { it.simulation?.chart }
        assertTrue(charts.isNotEmpty())
        assertTrue(charts.all { it.drawn() }, "a chart after the restart drew no line")
        assertNotEquals(before, editor.sim.chart)
    }

    /** Whether the battery total shows a line: one needs two points. */
    private fun SimulationChart.drawn(): Boolean =
        battery?.let { it.past.size >= 2 || it.forecast.size >= 2 } == true

    @Test
    fun `a failing forecast takes the label down, lets the chart move and is reported`() =
        runTest {
            val reported = mutableListOf<Throwable>()
            val session = spyk(
                ElectricitySimulationSession(
                    battery,
                    CatalogFixtures.all,
                    ElectricityRules.Default,
                ),
            )
            val broken = mockk<ForecastJob>()
            every { broken.fromGameSeconds } returns 0.0
            coEvery { broken.run() } coAnswers {
                delay(600L)
                error("engine bug")
            }
            every { session.forecastJob() } returns broken
            val start = mockk<StartElectricitySimulationUseCase>()
            every { start(any(), any(), any(), any()) } returns session
            val editor = open(battery, start, reportError = { reported += it })
            editor.act(ElectricityEditorAction.StartSimulation)
            runCurrent()

            advanceTimeBy(500L)
            runCurrent()
            assertTrue(editor.sim.forecasting)
            advanceTimeBy(2_000L)
            runCurrent()
            assertFalse(editor.sim.forecasting)
            assertEquals(listOf("engine bug"), reported.map { it.message })

            editor.act(ElectricityEditorAction.SetSpeed(SimulationSpeed.HOUR_PER_SECOND))
            repeat(3) {
                editor.act(ElectricityEditorAction.SimulationTick(0.5))
                runCurrent()
            }
            editor.act(ElectricityEditorAction.RestartSimulation)
            advanceTimeBy(2_000L)
            runCurrent()
            val afterFailure = editor.sim.chart
            repeat(2) {
                editor.act(ElectricityEditorAction.SimulationTick(0.5))
                runCurrent()
            }
            assertNotEquals(afterFailure, editor.sim.chart, "the chart stayed held after a failure")
        }

    @Test
    fun `a tap during a long tick lands before the tick ends`() = runTest {
        lateinit var editor: Editor
        val order = mutableListOf<String>()
        val session = spyk(
            ElectricitySimulationSession(
                switchedLamp,
                CatalogFixtures.all,
                ElectricityRules.Default,
            ),
        )
        every { session.advance(any(), any()) } answers {
            order += "advance"
            if (order.size == 1) editor.act(ElectricityEditorAction.PlayerTap("sw"))
            callOriginal()
        }
        every { session.act(any()) } answers {
            order += "act"
            callOriginal()
        }
        val start = mockk<StartElectricitySimulationUseCase>()
        every { start(any(), any(), any(), any()) } returns session
        editor = open(switchedLamp, start)
        editor.act(ElectricityEditorAction.StartSimulation)
        runCurrent()
        editor.act(ElectricityEditorAction.SetSpeed(SimulationSpeed.HOUR_PER_SECOND))

        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        runCurrent()

        assertEquals(1, order.count { it == "act" })
        assertEquals("advance", order.last(), "the tap waited for the whole tick: $order")
    }

    @Test
    fun `log entries keep their ids as newer ones arrive`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.PlayerTap("sw"))
        runCurrent()
        val first = editor.sim.log.toList()
        assertTrue(first.isNotEmpty())

        editor.act(ElectricityEditorAction.PlayerTap("sw"))
        runCurrent()

        val later = editor.sim.log
        assertTrue(later.size > first.size)
        assertEquals(later.map { it.id }.distinct(), later.map { it.id })
        assertEquals(first, later.takeLast(first.size))
        assertTrue(later.first().id > first.first().id)
    }

    @Test
    fun `a plan with no store has no chart, no verdict and is not forecasting`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.SimulationTick(0.5))
        editor.act(ElectricityEditorAction.PlayerTap("sw"))

        advanceUntilIdle()

        assertNull(editor.sim.chart)
        assertNull(editor.sim.verdict)
        assertFalse(editor.sim.forecasting)
    }

    @Test
    fun `adding, deleting, wiring, settings, undo and redo do nothing while simulating`() =
        runTest {
            val editor = open(switchedLamp)
            editor.act(ElectricityEditorAction.MoveElement("lamp", 300f, 0f))
            runCurrent()
            val moved = assertNotNull(editor.state.plan)
            editor.act(ElectricityEditorAction.StartSimulation)
            runCurrent()

            listOf(
                ElectricityEditorAction.AddElement("test.source", 0f, 0f),
                ElectricityEditorAction.DeleteElement("lamp"),
                ElectricityEditorAction.DuplicateElement("lamp"),
                ElectricityEditorAction.UpdateSettings("sw", ElementSettings(switchedOn = false)),
                ElectricityEditorAction.DeleteWire("w2"),
                ElectricityEditorAction.SetWireColor("w2", WireColor.RED),
                ElectricityEditorAction.SetStartHour(6.0),
                ElectricityEditorAction.Undo,
                ElectricityEditorAction.Redo,
                ElectricityEditorAction.ToggleWireMode,
                ElectricityEditorAction.Select(EditorSelection.Element("lamp")),
            ).forEach(editor::act)
            runCurrent()

            assertEquals(moved, editor.state.plan)
            assertFalse(editor.state.wireMode)
            assertEquals(EditorSelection.None, editor.state.selection)
            assertNotNull(editor.state.simulation)
        }

    @Test
    fun `insert circuit is refused while simulating`() = runTest {
        val editor = open(switchedLamp)
        editor.act(ElectricityEditorAction.StartSimulation)
        runCurrent()
        val before = editor.state.plan

        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()

        assertEquals(before, editor.state.plan)
        assertNotNull(editor.state.simulation)
    }

    @Test
    fun `a move while simulating keeps the run and saves the move`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.SimulationTick(0.3))
        runCurrent()
        val clock = editor.sim.clock
        val readings = editor.state.readings

        editor.act(ElectricityEditorAction.MoveElement("lamp", 300f, 40f))
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(clock, editor.sim.clock)
        assertEquals(readings, editor.state.readings)
        val saved = assertNotNull(plans.stored("p")).elements.single { it.id == "lamp" }
        assertEquals(300f to 40f, saved.x to saved.y)
    }

    @Test
    fun `ending returns to edit readings`() = runTest {
        val editor = started(switchedLamp)
        editor.act(ElectricityEditorAction.SimulationTick(0.3))
        runCurrent()
        editor.act(ElectricityEditorAction.PlayerTap("sw"))
        editor.act(ElectricityEditorAction.SimulationTick(0.1))
        runCurrent()
        assertFalse(editor.powered("lamp"))

        editor.act(ElectricityEditorAction.EndSimulation)
        advanceUntilIdle()

        assertNull(editor.state.simulation)
        assertTrue(editor.powered("lamp"))
    }

    @Test
    fun `the first edit or simulation start sets engaged`() = runTest {
        val edited = open(switchedLamp)
        assertFalse(edited.state.engaged)
        edited.act(ElectricityEditorAction.MoveElement("lamp", 10f, 10f))
        runCurrent()
        assertTrue(edited.state.engaged)

        val simulated = open(switchedLamp)
        assertFalse(simulated.state.engaged)
        simulated.act(ElectricityEditorAction.StartSimulation)
        runCurrent()
        assertTrue(simulated.state.engaged)
    }

    private companion object {
        fun element(
            id: String,
            shortName: String,
            x: Float = 0f,
            settings: ElementSettings = ElementSettings(),
        ) = PlacedElement(id, shortName, x, 0f, settings)

        fun plan(elements: List<PlacedElement>, wires: List<Wire>) = ElectricityPlan(
            id = "p",
            name = "Base",
            createdAtMs = 1,
            updatedAtMs = 1,
            elements = elements,
            wires = wires,
        )
    }
}
