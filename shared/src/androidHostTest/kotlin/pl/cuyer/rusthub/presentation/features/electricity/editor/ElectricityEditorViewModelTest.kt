package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import androidx.lifecycle.ViewModelStore
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_circuit_hbhf_alarm_name
import pl.cuyer.rusthub.electricity_circuit_inserted
import pl.cuyer.rusthub.electricity_circuit_parts
import pl.cuyer.rusthub.electricity_circuit_parts_left_out
import pl.cuyer.rusthub.electricity_circuit_wires
import pl.cuyer.rusthub.electricity_copy_name
import pl.cuyer.rusthub.electricity_duplicate_failed
import pl.cuyer.rusthub.electricity_plan_removed
import pl.cuyer.rusthub.electricity_save_failed
import pl.cuyer.rusthub.electricity_undo
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.usecase.FakeUserPreferencesRepository
import pl.cuyer.rusthub.domain.usecase.electricity.DeleteElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DuplicateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakeCatalogDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityToursSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RenameElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SetElectricityTourSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.StartElectricitySimulationUseCase
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakeStorageCatalogDataSource
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.assertNotNull
import pl.cuyer.rusthub.electricity_container_partial
import pl.cuyer.rusthub.electricity_container_refused
import pl.cuyer.rusthub.domain.model.Language
import io.mockk.coEvery
import io.mockk.coVerify
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.electricity_lists_failed
import pl.cuyer.rusthub.electricity_board_cleared

@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityEditorViewModelTest {

    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val refreshStorage = mockk<RefreshElectricityStorageCatalogUseCase>()
    private val strings = mockk<StringProvider>(relaxed = true)
    private val plans = FakePlanDataSource()
    private val toursSeen = FakeUserPreferencesRepository(
        UserPreferences(electricityToursSeen = ElectricityTour.entries.toSet()),
    )
    private val catalog = FakeCatalogDataSource(CatalogFixtures.all.values.toList())
    private val storage = FakeStorageCatalogDataSource(TestStorage.catalog)

    private val sourceToConsumer = plan(
        elements = listOf(element("e1", "test.source"), element("e2", "test.consumer", x = 200f)),
        wires = listOf(Wire("w1", "e1", "Power Out A", "e2", "Power In", IoKind.ELECTRIC)),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        // Identity, not equality: host tests merge no resources, so every id is 0.
        every { strings.get(any<StringResource>(), *anyVararg()) } answers {
            val res = firstArg<StringResource>()
            val args = it.invocation.args[1] as Array<*>
            when {
                res === SharedRes.strings.electricity_copy_name -> "${args[0]} (copy)"
                res === SharedRes.strings.electricity_save_failed -> "save_failed"
                res === SharedRes.strings.electricity_plan_removed -> "plan_removed"
                res === SharedRes.strings.electricity_duplicate_failed -> "duplicate_failed"
                res === SharedRes.strings.electricity_circuit_inserted ->
                    "inserted ${args[0]}: ${args[1]}, ${args[2]}"
                res === SharedRes.strings.electricity_circuit_hbhf_alarm_name -> "HBHF alarm"
                res === SharedRes.strings.electricity_undo -> "undo"
                res === SharedRes.strings.electricity_container_refused ->
                    "${args[0]} refuses ${args[1]}"
                res === SharedRes.strings.electricity_lists_failed -> "lists_failed"
                res === SharedRes.strings.electricity_board_cleared -> "cleared"
                res === SharedRes.strings.electricity_container_partial ->
                    "added ${args[0]} ${args[1]}, ${args[2]} left"
                else -> "other"
            }
        }
        every { strings.getPlural(any<PluralsResource>(), any(), *anyVararg()) } answers {
            val res = firstArg<PluralsResource>()
            val quantity = secondArg<Int>()
            when {
                res === SharedRes.plurals.electricity_circuit_parts -> "$quantity parts"
                res === SharedRes.plurals.electricity_circuit_wires -> "$quantity wires"
                res === SharedRes.plurals.electricity_circuit_parts_left_out ->
                    "$quantity left out"
                else -> "other"
            }
        }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Editor(
        val vm: ElectricityEditorViewModel,
        val states: List<ElectricityEditorState>,
        val events: List<UiEvent>,
        val snackbarEvents: List<SnackbarEvent>,
    ) {
        val state: ElectricityEditorState get() = vm.state.value
        val snackbars: List<String> get() = snackbarEvents.map { it.message }
        fun act(action: ElectricityEditorAction) = vm.onAction(action)
    }

    private fun TestScope.open(
        planId: String = "p",
        guard: ElectricityPlanEditGuard = ElectricityPlanEditGuard(),
    ): Editor {
        val vm = ElectricityEditorViewModel(
            planId = planId,
            getPlan = GetElectricityPlanUseCase(plans),
            autosaver = ElectricityPlanAutosaver(
                SaveElectricityPlanUseCase(plans, FixedClock(500), guard),
                backgroundScope,
                guard = guard,
            ),
            renamePlan = RenameElectricityPlanUseCase(plans, FixedClock(600)),
            duplicatePlan = DuplicateElectricityPlanUseCase(plans, FixedClock(700)) { "copy-1" },
            deletePlan = DeleteElectricityPlanUseCase(plans),
            observeCatalog = ObserveElectricityCatalogUseCase(catalog),
            observeStorage = ObserveElectricityStorageCatalogUseCase(storage),
            readPlan = ReadElectricityPlanUseCase(),
            startSimulation = StartElectricitySimulationUseCase(),
            // Both tours seen: these tests are about editing and running, not the tours.
            observeToursSeen = ObserveElectricityToursSeenUseCase(toursSeen),
            setTourSeen = SetElectricityTourSeenUseCase(toursSeen),
            analytics = analytics,
            snackbarController = SnackbarController,
            stringProvider = strings,
            refreshStorage = refreshStorage,
            currentLanguage = { Language.ENGLISH },
            computeDispatcher = StandardTestDispatcher(testScheduler),
        )
        val states = mutableListOf<ElectricityEditorState>()
        val events = mutableListOf<UiEvent>()
        val snackbars = mutableListOf<SnackbarEvent>()
        val unconfined = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(unconfined) { vm.state.toList(states) }
        backgroundScope.launch(unconfined) { vm.uiEvent.toList(events) }
        backgroundScope.launch(unconfined) {
            SnackbarController.events.collect { snackbars += it }
        }
        advanceUntilIdle()
        return Editor(vm, states, events, snackbars)
    }

    private fun store(plan: ElectricityPlan) {
        plans.plans[plan.id] = PlanDecodeResult.Decoded(plan) to false
    }

    @Test
    fun `adding items to a container stores its start contents as one undo step`() = runTest {
        store(plan(elements = listOf(element("b", "box.wooden"))))
        val editor = open()

        editor.act(ElectricityEditorAction.AddContainerItems("b", "metal.ore", 2500))
        runCurrent()

        assertEquals(
            listOf(
                SlotStack(0, "metal.ore", 1000),
                SlotStack(1, "metal.ore", 1000),
                SlotStack(2, "metal.ore", 500),
            ),
            assertNotNull(editor.state.plan).elements.single().settings.contents,
        )
        assertTrue(editor.state.canUndo)
        editor.act(ElectricityEditorAction.Undo)
        runCurrent()
        assertEquals(
            emptyList(),
            assertNotNull(editor.state.plan).elements.single().settings.contents,
        )
    }

    @Test
    fun `a furnace given stones says why and keeps its contents`() = runTest {
        store(plan(elements = listOf(element("f", "furnace"))))
        val editor = open()

        editor.act(ElectricityEditorAction.AddContainerItems("f", "stones", 100))
        runCurrent()

        assertEquals(
            emptyList(),
            assertNotNull(editor.state.plan).elements.single().settings.contents,
        )
        assertFalse(editor.state.canUndo)
        assertEquals(listOf("Furnace refuses Stones"), editor.snackbars)
    }

    @Test
    fun `trying the storage lists again downloads them and says when that fails`() = runTest {
        coEvery { refreshStorage(Language.ENGLISH) } returns Result.Error(IllegalStateException())
        store(sourceToConsumer)
        val editor = open()

        editor.act(ElectricityEditorAction.RetryStorageLists)
        runCurrent()

        coVerify(exactly = 1) { refreshStorage(Language.ENGLISH) }
        assertEquals(listOf("lists_failed"), editor.snackbars)
    }

    @Test
    fun `clearing the board empties the plan in one undo step, and its snackbar undoes it`() =
        runTest {
            store(sourceToConsumer)
            val editor = open()

            editor.act(ElectricityEditorAction.Clear)
            runCurrent()

            val cleared = assertNotNull(editor.state.plan)
            assertEquals(emptyList(), cleared.elements)
            assertEquals(emptyList(), cleared.wires)
            assertEquals(sourceToConsumer.name, cleared.name)
            assertEquals(listOf("cleared"), editor.snackbars)

            assertNotNull(editor.snackbarEvents.single().action).action()
            runCurrent()
            assertEquals(sourceToConsumer.elements, assertNotNull(editor.state.plan).elements)
            assertFalse(editor.state.canUndo)
        }

    @Test
    fun `clearing an empty board does nothing`() = runTest {
        store(plan())
        val editor = open()

        editor.act(ElectricityEditorAction.Clear)
        runCurrent()

        assertFalse(editor.state.canUndo)
        assertEquals(emptyList(), editor.snackbars)
    }

    @Test
    fun `an add that only partly fits says how much stayed out`() = runTest {
        store(plan(elements = listOf(element("f", "furnace"))))
        val editor = open()

        editor.act(ElectricityEditorAction.AddContainerItems("f", "metal.ore", 5000))
        runCurrent()

        val added = assertNotNull(editor.state.plan).elements.single().settings.contents
            .sumOf { it.amount }
        assertTrue(added in 1..4999, "added $added")
        assertEquals(listOf("added $added Metal Ore, ${5000 - added} left"), editor.snackbars)
    }

    @Test
    fun `the editor holds its plan open until it is cleared`() = runTest {
        store(sourceToConsumer)
        val guard = ElectricityPlanEditGuard()
        val editor = open(guard = guard)
        assertTrue(guard.withLock { guard.isOpen("p") })

        ViewModelStore().apply { put("editor", editor.vm) }.clear()
        advanceUntilIdle()

        assertFalse(guard.withLock { guard.isOpen("p") })
    }

    @Test
    fun `a stored plan opens READY with readings and logs plan opened`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        val state = editor.state
        assertEquals(EditorStatus.READY, state.status)
        assertEquals(sourceToConsumer, state.plan)
        assertTrue(state.readings!!.snapshot.elements.getValue("e2").powered)
        assertTrue(state.palette.any { it.shortName == "test.source" })
        assertTrue("test.consumer" in state.catalog)
        verify(exactly = 1) { analytics.log(AnalyticsEvent.ElectricityPlanOpened(2)) }
    }

    @Test
    fun `a plan from a newer app opens NEWER_SCHEMA and is never written`() = runTest {
        plans.plans["p"] = PlanDecodeResult.NewerSchema(2) to false
        val editor = open()
        assertEquals(EditorStatus.NEWER_SCHEMA, editor.state.status)
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        editor.act(ElectricityEditorAction.SetStartHour(6.0))
        editor.act(ElectricityEditorAction.Stop)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(emptyList(), plans.updateCalls)
        assertNull(editor.state.plan)
        verify(exactly = 0) { analytics.log(any()) }
    }

    @Test
    fun `an unreadable row opens UNREADABLE and a missing id opens MISSING`() = runTest {
        plans.plans["p"] = PlanDecodeResult.Invalid to false
        assertEquals(EditorStatus.UNREADABLE, open("p").state.status)
        assertEquals(EditorStatus.MISSING, open("nope").state.status)
    }

    @Test
    fun `an edit is saved after 600 ms of quiet`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 10f, 20f))
        advanceTimeBy(599)
        runCurrent()
        assertEquals(emptyList(), plans.updateCalls)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("test.source"), plans.stored("p")!!.elements.map { it.shortName })
        assertEquals(1, plans.updateCalls.size)
    }

    @Test
    fun `Stop saves the pending edit at once`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 10f, 20f))
        editor.act(ElectricityEditorAction.Stop)
        runCurrent()
        assertEquals(listOf("test.source"), plans.stored("p")!!.elements.map { it.shortName })
    }

    @Test
    fun `NavigateUp saves the pending edit and navigates up`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 10f, 20f))
        editor.act(ElectricityEditorAction.NavigateUp)
        runCurrent()
        assertEquals(listOf("test.source"), plans.stored("p")!!.elements.map { it.shortName })
        assertEquals(listOf<UiEvent>(UiEvent.NavigateUp), editor.events)
    }

    @Test
    fun `a move is one undo step and one save, with no new readings run`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        val before = editor.state
        editor.act(ElectricityEditorAction.MoveElement("e2", 300f, 40f))
        advanceTimeBy(1_000)
        runCurrent()
        val moved = editor.state
        assertSame(before.readings, moved.readings)
        val e2 = moved.plan!!.elements.first { it.id == "e2" }
        assertEquals(300f to 40f, e2.x to e2.y)
        assertEquals(1, plans.updateCalls.size)
        editor.act(ElectricityEditorAction.Undo)
        runCurrent()
        assertEquals(sourceToConsumer.elements, editor.state.plan!!.elements)
        assertFalse(editor.state.canUndo)
    }

    @Test
    fun `undo and redo restore plans, save them and clear a vanished selection`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 10f, 20f))
        runCurrent()
        val id = editor.state.plan!!.elements.single().id
        editor.act(ElectricityEditorAction.Select(EditorSelection.Element(id)))
        editor.act(ElectricityEditorAction.Undo)
        runCurrent()
        assertEquals(emptyList(), editor.state.plan!!.elements)
        assertEquals(EditorSelection.None, editor.state.selection)
        assertTrue(editor.state.canRedo)
        advanceTimeBy(600)
        runCurrent()
        assertEquals(emptyList(), plans.stored("p")!!.elements)
        editor.act(ElectricityEditorAction.Redo)
        runCurrent()
        assertEquals(listOf(id), editor.state.plan!!.elements.map { it.id })
        assertTrue(editor.state.canUndo)
        advanceTimeBy(600)
        runCurrent()
        assertEquals(listOf(id), plans.stored("p")!!.elements.map { it.id })
    }

    @Test
    fun `a refused connection reports why and changes nothing`() = runTest {
        val plan = plan(
            elements = listOf(element("e1", "test.source"), element("e2", "water.barrel")),
        )
        store(plan)
        val editor = open()
        editor.act(
            ElectricityEditorAction.Connect(
                PortRef("e1", "Power Out A"),
                PortRef("e2", "Water In"),
            ),
        )
        runCurrent()
        assertEquals(ConnectRejection.KIND_MISMATCH, editor.state.rejection)
        assertEquals(plan, editor.state.plan)
        assertFalse(editor.state.canUndo)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(emptyList(), plans.updateCalls)
        editor.act(ElectricityEditorAction.RejectionShown)
        runCurrent()
        assertNull(editor.state.rejection)
    }

    @Test
    fun `a connection the board refused shows why and changes nothing`() = runTest {
        val plan = plan(elements = listOf(element("e1", "test.source")))
        store(plan)
        val editor = open()
        editor.act(ElectricityEditorAction.Refused(ConnectRejection.PORT_TAKEN))
        runCurrent()
        assertEquals(ConnectRejection.PORT_TAKEN, editor.state.rejection)
        assertEquals(plan, editor.state.plan)
        assertFalse(editor.state.canUndo)
    }

    @Test
    fun `wire mode connects two tapped ports and leaves wire mode armed`() = runTest {
        store(plan(elements = listOf(element("e1", "test.source"), element("e2", "test.consumer"))))
        val editor = open()
        editor.act(ElectricityEditorAction.ToggleWireMode)
        editor.act(ElectricityEditorAction.TapPort(PortRef("e2", "Power In")))
        runCurrent()
        assertEquals(PortRef("e2", "Power In"), editor.state.pendingPort)
        editor.act(ElectricityEditorAction.TapPort(PortRef("e1", "Power Out A")))
        runCurrent()
        val wire = Wire("w1", "e1", "Power Out A", "e2", "Power In", IoKind.ELECTRIC)
        assertEquals(listOf(wire), editor.state.plan!!.wires)
        assertNull(editor.state.pendingPort)
        assertTrue(editor.state.wireMode)
    }

    @Test
    fun `tapping the pending port again lets it go`() = runTest {
        store(plan(elements = listOf(element("e1", "test.source"))))
        val editor = open()
        editor.act(ElectricityEditorAction.ToggleWireMode)
        editor.act(ElectricityEditorAction.TapPort(PortRef("e1", "Power Out A")))
        editor.act(ElectricityEditorAction.TapPort(PortRef("e1", "Power Out A")))
        runCurrent()
        assertNull(editor.state.pendingPort)
        assertEquals(emptyList(), editor.state.plan!!.wires)
    }

    @Test
    fun `tapping a taken port in wire mode reports PORT_TAKEN`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.ToggleWireMode)
        editor.act(ElectricityEditorAction.TapPort(PortRef("e2", "Power In")))
        runCurrent()
        assertEquals(ConnectRejection.PORT_TAKEN, editor.state.rejection)
        assertNull(editor.state.pendingPort)
    }

    @Test
    fun `two quick edits show readings for the second only`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        advanceTimeBy(100)
        runCurrent()
        editor.act(ElectricityEditorAction.AddElement("test.consumer", 200f, 0f))
        advanceUntilIdle()
        val seen = editor.states.mapNotNull { it.readings?.snapshot?.elements?.keys }
        assertFalse(setOf("e1") in seen)
        assertEquals(setOf("e1", "e2"), editor.state.readings!!.snapshot.elements.keys)
    }

    @Test
    fun `an unknown element keeps its wires, has no reading and is a problem`() = runTest {
        val plan = plan(
            elements = listOf(element("e1", "test.source"), element("e2", "mystery.box")),
            wires = listOf(Wire("w1", "e1", "Power Out A", "e2", "Power In", IoKind.ELECTRIC)),
        )
        store(plan)
        val editor = open()
        val readings = editor.state.readings!!
        assertEquals(plan, editor.state.plan)
        assertNull(readings.snapshot.elements["e2"])
        val unknown = PlanProblem(PlanProblemType.UNKNOWN_ELEMENT, elementId = "e2")
        assertTrue(unknown in readings.problems)
        editor.act(ElectricityEditorAction.MoveElement("e1", 50f, 50f))
        advanceTimeBy(600)
        runCurrent()
        assertEquals(plan.wires, plans.stored("p")!!.wires)
        assertEquals(listOf("e1", "e2"), plans.stored("p")!!.elements.map { it.id })
    }

    @Test
    fun `deleting the open plan drops its pending save and navigates up`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        editor.act(ElectricityEditorAction.Delete)
        runCurrent()
        assertFalse("p" in plans.plans)
        assertEquals(listOf<UiEvent>(UiEvent.NavigateUp), editor.events)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(emptyList(), plans.updateCalls)
        assertEquals(emptyList(), editor.snackbars)
    }

    @Test
    fun `rename saves the pending edit first and keeps both`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        editor.act(ElectricityEditorAction.Rename("  Garage  "))
        runCurrent()
        // Written by the rename's flush, not by the quiet timer 600 ms later.
        assertEquals(1, plans.updateCalls.size)
        val stored = plans.stored("p")!!
        assertEquals("Garage", stored.name)
        assertEquals(listOf("test.source"), stored.elements.map { it.shortName })
        assertEquals("Garage", editor.state.plan!!.name)
    }

    @Test
    fun `undo keeps a renamed plan's new name`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        editor.act(ElectricityEditorAction.Rename("Garage"))
        runCurrent()
        editor.act(ElectricityEditorAction.Undo)
        runCurrent()
        assertEquals("Garage", editor.state.plan!!.name)
        assertEquals(emptyList(), editor.state.plan!!.elements)
    }

    @Test
    fun `a save that finds the plan gone shows MISSING`() = runTest {
        store(plan())
        val editor = open()
        editor.act(ElectricityEditorAction.AddElement("test.source", 0f, 0f))
        plans.plans.remove("p")
        advanceTimeBy(600)
        runCurrent()
        assertEquals(EditorStatus.MISSING, editor.state.status)
        assertEquals(listOf("plan_removed"), editor.snackbars)
    }

    @Test
    fun `duplicate opens the copy`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.MoveElement("e1", 5f, 5f))
        editor.act(ElectricityEditorAction.Duplicate)
        runCurrent()
        assertEquals(listOf<UiEvent>(UiEvent.Navigate(ElectricityEditor("copy-1"))), editor.events)
        val copy = plans.stored("copy-1")!!
        assertEquals("Base (copy)", copy.name)
        // The pending move was saved before the copy was made.
        assertEquals(5f, copy.elements.first { it.id == "e1" }.x)
    }

    @Test
    fun `duplicate logs plan created`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.Duplicate)
        runCurrent()
        verify(exactly = 1) {
            analytics.log(AnalyticsEvent.ElectricityPlanCreated("duplicate"))
        }
    }

    @Test
    fun `a wire problem focuses the wire's source element and selects the wire`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        val problem = PlanProblem(PlanProblemType.INVALID_WIRE, wireId = "w1")
        editor.act(ElectricityEditorAction.FocusProblem(problem))
        runCurrent()
        assertEquals("e1", editor.state.focusElementId)
        assertEquals(EditorSelection.Wire("w1"), editor.state.selection)
        editor.act(ElectricityEditorAction.FocusConsumed)
        runCurrent()
        assertNull(editor.state.focusElementId)
    }

    @Test
    fun `inserting a circuit is one undo step and fits the view to it`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        val before = editor.state.plan!!
        val fitBefore = editor.state.fitRequest

        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()

        val added = editor.state.plan!!.elements.drop(before.elements.size).map { it.id }
        assertEquals(4, added.size)
        assertEquals(added.toSet(), editor.state.fitElementIds)
        assertEquals(fitBefore + 1, editor.state.fitRequest)

        editor.act(ElectricityEditorAction.Undo)
        runCurrent()
        assertEquals(before, editor.state.plan)
    }

    @Test
    fun `insert circuit logs the circuit and shows the count`() = runTest {
        store(sourceToConsumer)
        val editor = open()

        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()

        verify(exactly = 1) {
            analytics.log(AnalyticsEvent.ElectricityCircuitInserted("hbhf_alarm", 0))
        }
        assertEquals(listOf("inserted HBHF alarm: 4 parts, 3 wires"), editor.snackbars)
        assertEquals("undo", editor.snackbarEvents.single().action?.name)
    }

    @Test
    fun `the snackbar undo takes the circuit out`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()

        editor.snackbarEvents.single().action!!.action()
        runCurrent()

        assertEquals(sourceToConsumer, editor.state.plan)
    }

    @Test
    fun `the snackbar undo leaves a later edit alone`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()
        val newPart = editor.state.plan!!.elements.last().id
        editor.act(ElectricityEditorAction.MoveElement(newPart, 5f, 5f))
        runCurrent()
        val moved = editor.state.plan

        editor.snackbarEvents.single().action!!.action()
        runCurrent()

        assertEquals(moved, editor.state.plan)
    }

    @Test
    fun `fit to view fits the whole plan again after an insert`() = runTest {
        store(sourceToConsumer)
        val editor = open()
        editor.act(ElectricityEditorAction.InsertCircuit("hbhf_alarm"))
        runCurrent()

        editor.act(ElectricityEditorAction.FitToView)
        runCurrent()

        assertEquals(emptySet(), editor.state.fitElementIds)
    }

    private companion object {
        fun element(id: String, shortName: String, x: Float = 0f, y: Float = 0f) =
            PlacedElement(id, shortName, x, y)

        fun plan(
            elements: List<PlacedElement> = emptyList(),
            wires: List<Wire> = emptyList(),
        ) = ElectricityPlan(
            id = "p",
            name = "Base",
            createdAtMs = 1,
            updatedAtMs = 1,
            elements = elements,
            wires = wires,
        )
    }
}
