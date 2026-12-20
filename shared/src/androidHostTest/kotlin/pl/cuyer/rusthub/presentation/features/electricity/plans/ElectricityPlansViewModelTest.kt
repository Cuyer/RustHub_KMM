package pl.cuyer.rusthub.presentation.features.electricity.plans

import kotlinx.coroutines.flow.MutableStateFlow
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlanSyncUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanSyncScheduler
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanSyncStore
import pl.cuyer.rusthub.domain.usecase.electricity.RequestElectricityPlanSyncUseCase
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.usecase.electricity.CreateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.FakeCatalogDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FakeCatalogRepository
import pl.cuyer.rusthub.domain.usecase.electricity.FakeStorageCatalogDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlansUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.electricity_create_failed
import pl.cuyer.rusthub.electricity_new_plan_name
import pl.cuyer.rusthub.electricity_new_plan_name_numbered
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityPlansViewModelTest {
    private val syncStore = FakePlanSyncStore()
    private val syncScheduler = FakePlanSyncScheduler()
    private val online = MutableStateFlow(true)


    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val strings = mockk<StringProvider>(relaxed = true)
    private val plans = FakePlanDataSource()
    private val components = CatalogFixtures.all.values.toList()
    private val cache = FakeCatalogDataSource(components)
    private val repository = FakeCatalogRepository(Result.Success(components))
    private var lastId = 0

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        // Identity, not equality: host tests merge no resources, so every id is 0.
        every { strings.get(any<StringResource>(), *anyVararg()) } answers {
            val res = firstArg<StringResource>()
            val args = it.invocation.args[1] as Array<*>
            when {
                res === SharedRes.strings.electricity_new_plan_name -> "New plan"
                res === SharedRes.strings.electricity_new_plan_name_numbered ->
                    "New plan ${args[0]}"
                res === SharedRes.strings.electricity_create_failed -> "create_failed"
                else -> "other"
            }
        }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Screen(
        val vm: ElectricityPlansViewModel,
        val states: List<ElectricityPlansState>,
        val events: List<UiEvent>,
        val snackbars: List<String>,
    ) {
        val state: ElectricityPlansState get() = vm.state.value
        fun act(action: ElectricityPlansAction) = vm.onAction(action)
    }

    private fun TestScope.open(
        isDebug: Boolean = false,
        newId: () -> String = { "new-${++lastId}" },
    ): Screen {
        val vm = ElectricityPlansViewModel(
            observePlans = ObserveElectricityPlansUseCase(plans),
            observeCatalog = ObserveElectricityCatalogUseCase(cache),
            refreshCatalog = RefreshElectricityCatalogUseCase(
                repository,
                cache,
                RefreshElectricityStorageCatalogUseCase(repository, FakeStorageCatalogDataSource()),
            ),
            createPlan = CreateElectricityPlanUseCase(plans, FixedClock(1_000), newId),
            savePlan = SaveElectricityPlanUseCase(plans, FixedClock(2_000)),
            analytics = analytics,
            snackbarController = SnackbarController,
            stringProvider = strings,
            currentLanguage = { Language.GERMAN },
            isDebug = isDebug,
            requestSync = RequestElectricityPlanSyncUseCase(
                syncStore,
                syncScheduler,
                FixedClock(3_000),
            ),
            observeSync = ObserveElectricityPlanSyncUseCase(syncStore, online),
        )
        val states = mutableListOf<ElectricityPlansState>()
        val events = mutableListOf<UiEvent>()
        val snackbars = mutableListOf<String>()
        val unconfined = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(unconfined) { vm.state.toList(states) }
        backgroundScope.launch(unconfined) { vm.uiEvent.toList(events) }
        backgroundScope.launch(unconfined) {
            SnackbarController.events.collect { snackbars += it.message }
        }
        advanceUntilIdle()
        return Screen(vm, states, events, snackbars)
    }

    private fun store(id: String, name: String, updatedAtMs: Long = 1, imported: Boolean = false) {
        val plan = ElectricityPlan(id, name, createdAtMs = 1, updatedAtMs = updatedAtMs)
        plans.plans[id] = PlanDecodeResult.Decoded(plan) to imported
    }

    private fun cloudOf(screen: Screen, id: String) =
        screen.state.plans.single { it.id == id }.cloud

    @Test
    fun `a pending plan shows no badge while the phone is online and sync works`() = runTest {
        store("p", "Base")

        val screen = open()

        assertEquals(PlanCloudBadge.NONE, cloudOf(screen, "p"))
    }

    @Test
    fun `a pending plan shows not synced when the phone is offline`() = runTest {
        store("p", "Base")
        store("s", "Synced")
        plans.syncStates["s"] = PlanSyncState.SYNCED
        val screen = open()

        online.value = false
        advanceUntilIdle()

        assertEquals(PlanCloudBadge.NOT_SYNCED, cloudOf(screen, "p"))
        assertEquals(PlanCloudBadge.NONE, cloudOf(screen, "s"))
    }

    @Test
    fun `a pending plan shows not synced after a failed attempt`() = runTest {
        store("p", "Base")
        val screen = open()

        syncStore.checkpointState.value =
            syncStore.checkpointState.value.copy(lastAttemptFailed = true)
        advanceUntilIdle()

        assertEquals(PlanCloudBadge.NOT_SYNCED, cloudOf(screen, "p"))
    }

    @Test
    fun `an invalid plan shows not synced`() = runTest {
        store("p", "Base")
        plans.syncStates["p"] = PlanSyncState.INVALID

        val screen = open()

        assertEquals(PlanCloudBadge.NOT_SYNCED, cloudOf(screen, "p"))
    }

    @Test
    fun `a plan over the limit shows the limit`() = runTest {
        store("p", "Base")
        plans.syncStates["p"] = PlanSyncState.OVER_LIMIT

        val screen = open()

        assertEquals(PlanCloudBadge.OVER_LIMIT, cloudOf(screen, "p"))
        assertEquals(100, screen.state.planLimit)
    }

    @Test
    fun `opening the list asks for a sync`() = runTest {
        syncStore.pending = true

        open()

        assertEquals(1, syncScheduler.syncedNow)
    }

    @Test
    fun `opening refreshes the catalog once`() = runTest {
        val screen = open()
        assertEquals(listOf(Language.GERMAN), repository.asked)
        assertEquals(CatalogStatus.READY, screen.state.catalog)
        assertFalse(screen.state.refreshing)
    }

    @Test
    fun `a cached catalog is READY even when the refresh fails`() = runTest {
        repository.result = Result.Error(IllegalStateException("offline"))
        val screen = open()
        assertEquals(CatalogStatus.READY, screen.state.catalog)
        assertEquals(1, repository.asked.size)
    }

    @Test
    fun `no cached catalog and a failed refresh is OFFLINE, and Retry refreshes again`() =
        runTest {
            cache.cached = emptyList()
            repository.result = Result.Error(IllegalStateException("offline"))
            val screen = open()
            assertEquals(CatalogStatus.OFFLINE, screen.state.catalog)
            repository.result = Result.Success(components)
            // The second Retry finds the first still running and does nothing.
            screen.act(ElectricityPlansAction.Retry)
            screen.act(ElectricityPlansAction.Retry)
            advanceUntilIdle()
            val afterRetry = screen.states.dropWhile { it.catalog != CatalogStatus.OFFLINE }
            assertTrue(afterRetry.any { it.catalog == CatalogStatus.LOADING && it.refreshing })
            assertEquals(2, repository.asked.size)
            assertEquals(CatalogStatus.READY, screen.state.catalog)
            assertFalse(screen.state.refreshing)
        }

    @Test
    fun `rows follow the stored plans, newest change first`() = runTest {
        store("a", "Old", updatedAtMs = 100)
        store("b", "Newest", updatedAtMs = 300)
        store("c", "Shared", updatedAtMs = 200, imported = true)
        val screen = open()
        assertTrue(screen.state.plansLoaded)
        assertEquals(
            listOf(
                PlanRowUi("b", "Newest", 0, 300, imported = false),
                PlanRowUi("c", "Shared", 0, 200, imported = true),
                PlanRowUi("a", "Old", 0, 100, imported = false),
            ),
            screen.state.plans,
        )
    }

    @Test
    fun `new plan creates "New plan", logs it and opens it`() = runTest {
        val screen = open()
        screen.act(ElectricityPlansAction.NewPlan)
        advanceUntilIdle()
        assertEquals("New plan", plans.stored("new-1")!!.name)
        assertEquals(listOf<UiEvent>(UiEvent.Navigate(ElectricityEditor("new-1"))), screen.events)
        verify(exactly = 1) { analytics.log(AnalyticsEvent.ElectricityPlanCreated("new")) }
        assertEquals(listOf("new-1"), screen.state.plans.map { it.id })
        assertFalse(screen.state.creating)
    }

    @Test
    fun `a taken name is numbered from 2`() = runTest {
        store("a", "New plan")
        store("b", "New plan 2")
        val screen = open()
        screen.act(ElectricityPlansAction.NewPlan)
        advanceUntilIdle()
        assertEquals("New plan 3", plans.stored("new-1")!!.name)
    }

    @Test
    fun `a failed create says so and opens nothing`() = runTest {
        store("taken", "Garage")
        // Room refuses a repeated id, so the create fails.
        val screen = open(newId = { "taken" })
        screen.act(ElectricityPlansAction.NewPlan)
        advanceUntilIdle()
        assertEquals(listOf("create_failed"), screen.snackbars)
        assertEquals(emptyList(), screen.events)
        assertFalse(screen.state.creating)
        verify(exactly = 0) { analytics.log(any()) }
    }

    @Test
    fun `AddStressPlan is ignored outside debug builds`() = runTest {
        val screen = open(isDebug = false)
        assertFalse(screen.state.stressPlanAvailable)
        screen.act(ElectricityPlansAction.AddStressPlan)
        advanceUntilIdle()
        assertEquals(emptyList(), plans.plans.keys.toList())
        assertEquals(emptyList(), screen.events)
    }

    @Test
    fun `AddStressPlan in a debug build stores the test plan and opens it`() = runTest {
        val screen = open(isDebug = true)
        assertTrue(screen.state.stressPlanAvailable)
        screen.act(ElectricityPlansAction.AddStressPlan)
        advanceUntilIdle()
        val stored = plans.stored("new-1")!!
        assertEquals(100, stored.elements.size)
        assertEquals(DemoPlans.STRESS_PLAN_NAME, stored.name)
        assertEquals(listOf<UiEvent>(UiEvent.Navigate(ElectricityEditor("new-1"))), screen.events)
    }

    @Test
    fun `opening a row opens its plan`() = runTest {
        store("a", "Garage")
        val screen = open()
        screen.act(ElectricityPlansAction.OpenPlan("a"))
        advanceUntilIdle()
        assertEquals(listOf<UiEvent>(UiEvent.Navigate(ElectricityEditor("a"))), screen.events)
    }
}
