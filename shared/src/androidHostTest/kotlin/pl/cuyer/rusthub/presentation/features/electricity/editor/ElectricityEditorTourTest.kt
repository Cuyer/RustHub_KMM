package pl.cuyer.rusthub.presentation.features.electricity.editor

import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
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
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakeStorageCatalogDataSource
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.Language

/** When the editor asks for its guided tours, and what it remembers about them. */
@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityEditorTourTest {

    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val strings = mockk<StringProvider>(relaxed = true)
    private val storage = FakeStorageCatalogDataSource(TestStorage.catalog)
    private val plans = FakePlanDataSource()

    private val sourceToConsumer = ElectricityPlan(
        id = "p",
        name = "Base",
        createdAtMs = 1,
        updatedAtMs = 1,
        elements = listOf(
            PlacedElement("e1", "test.source", 0f, 0f),
            PlacedElement("e2", "test.consumer", 200f, 0f),
        ),
        wires = listOf(Wire("w1", "e1", "Power Out A", "e2", "Power In", IoKind.ELECTRIC)),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        plans.plans["p"] = PlanDecodeResult.Decoded(sourceToConsumer) to false
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Editor(
        val vm: ElectricityEditorViewModel,
        val preferences: FakeUserPreferencesRepository,
    ) {
        val state: ElectricityEditorState get() = vm.state.value
        val seen: Set<ElectricityTour> get() = preferences.state.value.electricityToursSeen
        fun act(action: ElectricityEditorAction) = vm.onAction(action)
    }

    private fun TestScope.open(
        seen: Set<ElectricityTour> = emptySet(),
        catalog: FakeCatalogDataSource =
            FakeCatalogDataSource(CatalogFixtures.all.values.toList()),
    ): Editor {
        val preferences = FakeUserPreferencesRepository(
            UserPreferences(electricityToursSeen = seen),
        )
        val vm = ElectricityEditorViewModel(
            planId = "p",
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
            startSimulation = StartElectricitySimulationUseCase(),
            observeToursSeen = ObserveElectricityToursSeenUseCase(preferences),
            setTourSeen = SetElectricityTourSeenUseCase(preferences),
            analytics = analytics,
            snackbarController = SnackbarController,
            stringProvider = strings,
            refreshStorage = mockk(relaxed = true),
            currentLanguage = { Language.ENGLISH },
            computeDispatcher = StandardTestDispatcher(testScheduler),
        )
        // The state is shared while subscribed: keep it subscribed, as the screen does.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        return Editor(vm, preferences)
    }

    private fun TestScope.step(editor: Editor, action: ElectricityEditorAction) {
        editor.act(action)
        advanceUntilIdle()
    }

    @Test
    fun `the editor tour is requested on the first open and marked seen once shown`() =
        runTest {
            val editor = open()
            assertEquals(ElectricityTour.EDITOR, editor.state.tour)
            assertEquals(emptySet(), editor.seen)

            step(editor, ElectricityEditorAction.TourShown)
            assertEquals(setOf(ElectricityTour.EDITOR), editor.seen)
            assertEquals(ElectricityTour.EDITOR, editor.state.tour)
        }

    @Test
    fun `a seen editor tour is not requested again`() = runTest {
        val editor = open(seen = setOf(ElectricityTour.EDITOR))
        assertNull(editor.state.tour)
    }

    @Test
    fun `the editor tour waits for the catalog`() = runTest {
        val catalog = FakeCatalogDataSource(emptyList<ElectricityComponent>())
        val editor = open(catalog = catalog)
        assertNull(editor.state.tour)

        catalog.cached = CatalogFixtures.all.values.toList()
        advanceUntilIdle()
        assertEquals(ElectricityTour.EDITOR, editor.state.tour)
    }

    @Test
    fun `the simulation tour is requested on the first simulation`() = runTest {
        val editor = open(seen = setOf(ElectricityTour.EDITOR))
        step(editor, ElectricityEditorAction.StartSimulation)
        assertNotNull(editor.state.simulation)
        assertEquals(ElectricityTour.SIMULATION, editor.state.tour)

        step(editor, ElectricityEditorAction.TourShown)
        assertEquals(setOf(ElectricityTour.EDITOR, ElectricityTour.SIMULATION), editor.seen)
        step(editor, ElectricityEditorAction.EndSimulation)
        step(editor, ElectricityEditorAction.StartSimulation)
        assertNotNull(editor.state.simulation)
        assertNull(editor.state.tour)
    }

    @Test
    fun `ending the simulation ends its tour`() = runTest {
        val editor = open(seen = setOf(ElectricityTour.EDITOR))
        step(editor, ElectricityEditorAction.StartSimulation)
        assertEquals(ElectricityTour.SIMULATION, editor.state.tour)

        step(editor, ElectricityEditorAction.EndSimulation)
        assertNull(editor.state.tour)
        assertEquals(setOf(ElectricityTour.EDITOR), editor.seen)
        verify(exactly = 0) { analytics.log(ofType<AnalyticsEvent.ElectricityTourFinished>()) }

        // Never shown, so it comes back with the next run.
        step(editor, ElectricityEditorAction.StartSimulation)
        assertEquals(ElectricityTour.SIMULATION, editor.state.tour)
    }

    @Test
    fun `starting a simulation drops an editor tour`() = runTest {
        val editor = open(seen = setOf(ElectricityTour.SIMULATION))
        assertEquals(ElectricityTour.EDITOR, editor.state.tour)

        step(editor, ElectricityEditorAction.StartSimulation)
        assertNotNull(editor.state.simulation)
        assertNull(editor.state.tour)
    }

    @Test
    fun `Show guide requests the editor tour even when seen`() = runTest {
        val editor = open(seen = setOf(ElectricityTour.EDITOR, ElectricityTour.SIMULATION))
        assertNull(editor.state.tour)

        step(editor, ElectricityEditorAction.ShowTour)
        assertEquals(ElectricityTour.EDITOR, editor.state.tour)

        step(editor, ElectricityEditorAction.TourFinished(skipped = false))
        step(editor, ElectricityEditorAction.StartSimulation)
        step(editor, ElectricityEditorAction.ShowTour)
        assertNull(editor.state.tour)
    }

    @Test
    fun `finishing a tour clears it and logs whether it was skipped`() = runTest {
        val editor = open()
        step(editor, ElectricityEditorAction.TourShown)
        step(editor, ElectricityEditorAction.TourFinished(skipped = true))

        assertNull(editor.state.tour)
        verify(exactly = 1) {
            analytics.log(AnalyticsEvent.ElectricityTourFinished(tour = "editor", skipped = true))
        }
        step(editor, ElectricityEditorAction.TourFinished(skipped = false))
        verify(exactly = 1) { analytics.log(ofType<AnalyticsEvent.ElectricityTourFinished>()) }
    }
}
