package pl.cuyer.rusthub.presentation.features.console

import androidx.paging.PagingData
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleOrder
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncResult
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.DeleteConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleTabsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import pl.cuyer.rusthub.domain.usecase.SaveConsoleSearchQueryUseCase
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerViewModelTest {
    private val useCase = mockk<GetPagedConsoleServersUseCase>()
    private val tabsUseCase = mockk<GetConsoleTabsUseCase>()
    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val strings = mockk<StringProvider>()
    private val followCoordinator = mockk<ConsoleFollowCoordinator>()
    private val server = ConsoleServer(hashId = "a1", name = "Bloodforge 67", platform = ConsolePlatform.PSN)
    private val sharedFollows = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val syncCoordinator = mockk<ConsoleQuerySyncCoordinator>()
    private val connectivity = mockk<ConnectivityObserver>()
    private val connected = MutableStateFlow(true)
    private val getHistory = mockk<GetConsoleSearchQueriesUseCase>()
    private val history = MutableStateFlow<List<SearchQuery>>(emptyList())
    private val saveHistory = mockk<SaveConsoleSearchQueryUseCase>()
    private val deleteHistory = mockk<DeleteConsoleSearchQueriesUseCase>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { useCase(any()) } returns flowOf(PagingData.empty())
        every { tabsUseCase() } returns flowOf(ConsoleTabs(wipingSoon = false))
        every { strings.get(any(), *anyVararg()) } answers {
            val args = it.invocation.args[1] as Array<*>
            when {
                args.isEmpty() -> "Server name"
                else -> "Saved ${args.first()}"
            }
        }
        coEvery { followCoordinator.toggleFollow(any()) } returns ConsoleFollowOutcome(changed = true)
        coEvery { followCoordinator.acceptWipeAlertPrompt(any()) } returns WipeAlertPromptResult.Allowed()
        coEvery { followCoordinator.dismissWipeAlertPrompt() } returns Unit
        every { followCoordinator.follows } returns sharedFollows
        every { connectivity.isConnected } returns connected
        every { getHistory() } returns history
        coEvery { saveHistory(any()) } returns Unit
        coEvery { deleteHistory() } returns Unit
        coEvery { deleteHistory(any()) } returns Unit
        every { syncCoordinator.observeResultCount(any()) } returns flowOf(null)
        coEvery { syncCoordinator.refresh(any(), any()) } returns ServerQuerySyncResult(endReached = false)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ConsoleServerViewModel(
        getPagedConsoleServers = useCase,
        getConsoleTabs = tabsUseCase,
        snackbarController = SnackbarController,
        stringProvider = strings,
        analytics = analytics,
        consoleFollowCoordinator = followCoordinator,
        consoleQuerySyncCoordinator = syncCoordinator,
        connectivityObserver = connectivity,
        getConsoleSearchQueries = getHistory,
        saveConsoleSearchQuery = saveHistory,
        deleteConsoleSearchQueries = deleteHistory,
    )

    @Test
    fun searchTrimsTheNameAndBlankClearsIt() {
        val vm = viewModel()
        vm.onAction(ConsoleServerAction.OnSearch("  blood forge "))
        assertEquals("blood forge", vm.state.value.query.name)
        verify { analytics.log(AnalyticsEvent.SearchPerformed("console_servers")) }
        vm.onAction(ConsoleServerAction.OnSearch("   "))
        assertNull(vm.state.value.query.name)
        vm.onAction(ConsoleServerAction.OnSearch("x"))
        vm.onAction(ConsoleServerAction.OnClearSearch)
        assertNull(vm.state.value.query.name)
    }

    @Test
    fun filterChangeKeepsTheSearchAndReloadsThePager() = runTest {
        val vm = viewModel()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }
        vm.onAction(ConsoleServerAction.OnSearch("rust"))
        vm.onAction(ConsoleServerAction.OnFilterChange(ConsoleQuery(region = ConsoleRegion.EUROPE, platform = ConsolePlatform.PSN)))
        assertEquals(
            ConsoleQuery(name = "rust", region = ConsoleRegion.EUROPE, platform = ConsolePlatform.PSN),
            vm.state.value.query,
        )
        verify { useCase(ConsoleQuery()) }
        verify { useCase(ConsoleQuery(name = "rust", region = ConsoleRegion.EUROPE, platform = ConsolePlatform.PSN)) }
        collector.cancel()
    }

    @Test
    fun tabSegmentsRebuildThePagerWithTheTab() = runTest {
        val vm = viewModel()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }
        vm.onAction(ConsoleServerAction.OnSearch("rust"))
        vm.onAction(ConsoleServerAction.OnFilterChange(ConsoleQuery(region = ConsoleRegion.EUROPE)))

        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.FAVOURITES))
        assertEquals(ConsoleListTab.FAVOURITES, vm.state.value.query.tab)
        verify { useCase(ConsoleQuery(name = "rust", region = ConsoleRegion.EUROPE, tab = ConsoleListTab.FAVOURITES)) }

        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.WIPING_SOON))
        verify { useCase(ConsoleQuery(name = "rust", region = ConsoleRegion.EUROPE, tab = ConsoleListTab.WIPING_SOON)) }

        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.ALL))
        verify { useCase(ConsoleQuery(name = "rust", region = ConsoleRegion.EUROPE)) }
        collector.cancel()
    }

    @Test
    fun wipingSoonIsOfferedOnlyWhenTheBackendHasTheData() {
        assertFalse(viewModel().state.value.wipingSoonAvailable)

        every { tabsUseCase() } returns flowOf(ConsoleTabs(wipingSoon = true))
        assertTrue(viewModel().state.value.wipingSoonAvailable)

        // The stored answer comes first; the backend's later answer replaces it.
        every { tabsUseCase() } returns flowOf(ConsoleTabs(wipingSoon = true), ConsoleTabs(wipingSoon = false))
        assertFalse(viewModel().state.value.wipingSoonAvailable)
    }

    @Test
    fun recommendedSelectionRebuildsThePagerWithItsOwnQuery() = runTest {
        every { tabsUseCase() } returns flowOf(ConsoleTabs(recommended = true))
        val vm = viewModel()
        val pager = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }

        vm.onAction(ConsoleServerAction.OnFilterChange(ConsoleQuery(order = ConsoleOrder.RECOMMENDED)))

        assertTrue(vm.state.value.recommendedAvailable)
        verify { useCase(ConsoleQuery(order = ConsoleOrder.RECOMMENDED)) }
        pager.cancel()
    }

    @Test
    fun closingRecommendedGateResetsTheOrderImmediately() {
        val tabs = MutableStateFlow(ConsoleTabs(recommended = true))
        every { tabsUseCase() } returns tabs
        val vm = viewModel()
        vm.onAction(ConsoleServerAction.OnFilterChange(ConsoleQuery(order = ConsoleOrder.RECOMMENDED)))
        assertEquals(ConsoleOrder.RECOMMENDED, vm.state.value.query.order)

        tabs.value = ConsoleTabs(recommended = false)

        assertFalse(vm.state.value.recommendedAvailable)
        assertEquals(ConsoleOrder.DEFAULT, vm.state.value.query.order)
    }

    @Test
    fun resetQueryPreservesNameAndTabButClearsOrderAndFilters() {
        val vm = viewModel()
        vm.onAction(ConsoleServerAction.OnSearch("rust"))
        vm.onAction(
            ConsoleServerAction.OnFilterChange(
                ConsoleQuery(
                    name = "rust",
                    region = ConsoleRegion.EUROPE,
                    platform = ConsolePlatform.PSN,
                    official = true,
                    teamLimit = 4,
                    pve = true,
                    tab = ConsoleListTab.FAVOURITES,
                    order = ConsoleOrder.RECOMMENDED,
                ),
            ),
        )

        vm.onAction(
            ConsoleServerAction.OnFilterChange(
                ConsoleQuery(name = "rust", tab = ConsoleListTab.FAVOURITES),
            ),
        )

        assertEquals(ConsoleQuery(name = "rust", tab = ConsoleListTab.FAVOURITES), vm.state.value.query)
        assertEquals(0, vm.state.value.activeFiltersCount)
    }

    @Test
    fun failedToggleRevertsOptimisticHeart() {
        lateinit var vm: ConsoleServerViewModel
        coEvery { followCoordinator.toggleFollow(any()) } answers {
            assertEquals(true, vm.state.value.followOverrides["a1"])
            ConsoleFollowOutcome(changed = false)
        }
        vm = viewModel()

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))

        assertNull(vm.state.value.followOverrides["a1"])
        assertTrue(vm.state.value.followsInProgress.isEmpty())
    }

    @Test
    fun limitFailureRevertsHeartAndShowsPcLimitCopy() = runTest {
        coEvery { followCoordinator.toggleFollow(any()) } returns
            ConsoleFollowOutcome(changed = false, limitReached = true)
        every { strings.get(SharedRes.strings.favourite_limit_reached) } returns "limit"
        val vm = viewModel()
        val event = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            assertEquals("limit", SnackbarController.events.first().message)
        }

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))

        event.join()
        assertNull(vm.state.value.followOverrides["a1"])
    }

    @Test
    fun doubleTapWhileRequestIsInFlightInvokesCoordinatorOnce() {
        lateinit var vm: ConsoleServerViewModel
        coEvery { followCoordinator.toggleFollow(any()) } answers {
            assertTrue("a1" in vm.state.value.followsInProgress)
            vm.onAction(ConsoleServerAction.OnToggleFollow(server))
            ConsoleFollowOutcome(changed = true)
        }
        vm = viewModel()

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))

        coVerify(exactly = 1) { followCoordinator.toggleFollow(any()) }
        assertTrue(vm.state.value.followsInProgress.isEmpty())
    }

    @Test
    fun followInAllKeepsTheListWhereItIs() = runTest {
        val vm = viewModel()
        val refreshes = mutableListOf<Unit>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.listRefresh.collect { refreshes += it } }

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))
        assertEquals(true, vm.state.value.followOverrides["a1"])
        vm.onAction(ConsoleServerAction.OnToggleFollow(server.copy(isFavorite = true)))
        assertEquals(false, vm.state.value.followOverrides["a1"])

        assertTrue(refreshes.isEmpty())
        collector.cancel()
    }

    @Test
    fun unfollowInFavouritesReloadsTheListOnce() = runTest {
        val vm = viewModel()
        val refreshes = mutableListOf<Unit>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) { vm.listRefresh.collect { refreshes += it } }
        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.FAVOURITES))

        vm.onAction(ConsoleServerAction.OnToggleFollow(server.copy(isFavorite = true)))

        assertEquals(1, refreshes.size)
        collector.cancel()
    }

    @Test
    fun followMadeOnTheDetailsScreenShowsInTheList() {
        val vm = viewModel()
        sharedFollows.value = mapOf("a1" to true)
        assertEquals(true, vm.state.value.followOverrides["a1"])
        sharedFollows.value = mapOf("a1" to false)
        assertEquals(false, vm.state.value.followOverrides["a1"])
    }

    @Test
    fun firstFollowPromptAcceptAndDismissDelegateToCoordinator() {
        val prompt = ConsoleWipeAlertPrompt("a1", "Bloodforge 67")
        coEvery { followCoordinator.toggleFollow(any()) } returns
            ConsoleFollowOutcome(changed = true, wipeAlertPrompt = prompt)
        val vm = viewModel()

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))
        assertEquals(prompt, vm.state.value.wipeAlertPrompt)
        vm.onAction(ConsoleServerAction.OnAcceptWipeAlertPrompt)
        assertNull(vm.state.value.wipeAlertPrompt)
        coVerify { followCoordinator.acceptWipeAlertPrompt(prompt) }

        vm.onAction(ConsoleServerAction.OnToggleFollow(server))
        vm.onAction(ConsoleServerAction.OnDismissWipeAlertPrompt)
        assertNull(vm.state.value.wipeAlertPrompt)
        coVerify { followCoordinator.dismissWipeAlertPrompt() }
    }

    @Test
    fun serverClickNavigatesToItsDetailsWithHashIdAndName() = runTest {
        val vm = viewModel()
        vm.onAction(ConsoleServerAction.OnServerClick(server))
        assertEquals(
            UiEvent.Navigate(ConsoleServerDetails(hashId = "a1", name = "Bloodforge 67")),
            vm.uiEvent.first(),
        )
    }

    @Test
    fun refreshForcesASyncOfTheCurrentQueryAndClearsIsRefreshing() {
        val gate = CompletableDeferred<ServerQuerySyncResult>()
        coEvery { syncCoordinator.refresh(any(), any()) } coAnswers { gate.await() }
        val vm = viewModel()
        vm.onAction(ConsoleServerAction.OnSearch("rust"))

        vm.onAction(ConsoleServerAction.OnRefresh)

        assertTrue(vm.state.value.isRefreshing)
        coVerify(exactly = 1) { syncCoordinator.refresh(ConsoleQuery(name = "rust"), true) }
        gate.complete(ServerQuerySyncResult(endReached = false))
        assertFalse(vm.state.value.isRefreshing)
    }

    @Test
    fun refreshFailureSendsASnackbar() = runTest {
        coEvery { syncCoordinator.refresh(any(), any()) } throws IllegalStateException("Fetch failed")
        val vm = viewModel()
        val event = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { SnackbarController.events.first() }

        vm.onAction(ConsoleServerAction.OnRefresh)

        assertEquals("Fetch failed", event.await().message)
        assertFalse(vm.state.value.isRefreshing)
    }

    @Test
    fun refreshWhileRefreshingIsIgnored() {
        val gate = CompletableDeferred<ServerQuerySyncResult>()
        coEvery { syncCoordinator.refresh(any(), any()) } coAnswers { gate.await() }
        val vm = viewModel()

        vm.onAction(ConsoleServerAction.OnRefresh)
        vm.onAction(ConsoleServerAction.OnRefresh)

        coVerify(exactly = 1) { syncCoordinator.refresh(any(), any()) }
        gate.complete(ServerQuerySyncResult(endReached = false))
    }

    // A Pager that has scrolled to the end of a list keeps "end reached" until a refresh of
    // its own writes the cache. The pull writes page 0 outside it, so refreshing that same
    // Pager drops its request for page 1, and on device the list stopped at 25 rows. A new
    // Pager starts without the flag and loads the rest from the fresh cache.
    @Test
    fun successfulRefreshRebuildsThePager() = runTest {
        val vm = viewModel()
        val refreshes = mutableListOf<Unit>()
        val pager = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }
        val reloads = launch(UnconfinedTestDispatcher(testScheduler)) { vm.listRefresh.collect { refreshes += it } }
        verify(exactly = 1) { useCase(ConsoleQuery()) }

        vm.onAction(ConsoleServerAction.OnRefresh)

        verify(exactly = 2) { useCase(ConsoleQuery()) }
        assertTrue(refreshes.isEmpty())
        pager.cancel()
        reloads.cancel()
    }

    @Test
    fun failedRefreshKeepsThePager() = runTest {
        coEvery { syncCoordinator.refresh(any(), any()) } throws IllegalStateException("Fetch failed")
        val vm = viewModel()
        val pager = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }

        vm.onAction(ConsoleServerAction.OnRefresh)

        verify(exactly = 1) { useCase(ConsoleQuery()) }
        pager.cancel()
    }

    @Test
    fun onErrorSendsASnackbar() = runTest {
        val vm = viewModel()
        val event = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { SnackbarController.events.first() }

        vm.onAction(ConsoleServerAction.OnError(IllegalStateException("Page failed")))

        assertEquals("Page failed", event.await().message)
    }

    @Test
    fun isConnectedFollowsConnectivity() {
        val vm = viewModel()
        assertTrue(vm.state.value.isConnected)

        connected.value = false
        assertFalse(vm.state.value.isConnected)

        connected.value = true
        assertTrue(vm.state.value.isConnected)
    }

    @Test
    fun searchSavesToHistory() {
        val vm = viewModel()

        vm.onAction(ConsoleServerAction.OnSearch("  rust "))
        vm.onAction(ConsoleServerAction.OnSearch("   "))

        coVerify(exactly = 1) { saveHistory(any()) }
        coVerify { saveHistory(match { it.query == "rust" && it.id == null }) }
    }

    @Test
    fun historyDeletesOneQueryAndAll() {
        val at = Instant.parse("2026-12-07T10:00:00Z")
        history.value = listOf(SearchQuery(id = 1, query = "rust", timestamp = at))
        val vm = viewModel()
        assertEquals(listOf(SearchQueryUi(id = 1, query = "rust", timestamp = at)), vm.state.value.searchQueries)

        vm.onAction(ConsoleServerAction.DeleteSearchQueryByQuery("rust"))
        coVerify(exactly = 1) { deleteHistory("rust") }

        vm.onAction(ConsoleServerAction.DeleteSearchQueries)
        coVerify(exactly = 1) { deleteHistory() }
    }

    @Test
    fun resultCountFollowsTheCurrentKey() {
        every { syncCoordinator.observeResultCount(ConsoleQuery().toCacheKey()) } returns flowOf(42)
        every { syncCoordinator.observeResultCount(ConsoleQuery(region = ConsoleRegion.EUROPE).toCacheKey()) } returns flowOf(7)
        val vm = viewModel()
        assertEquals(42, vm.state.value.resultCount)

        vm.onAction(ConsoleServerAction.OnFilterChange(ConsoleQuery(region = ConsoleRegion.EUROPE)))

        assertEquals(7, vm.state.value.resultCount)
    }

    @Test
    fun wipingSoonFollowsTheTabsFlow() {
        val tabs = MutableStateFlow(ConsoleTabs(wipingSoon = false))
        every { tabsUseCase() } returns tabs
        val vm = viewModel()
        assertFalse(vm.state.value.wipingSoonAvailable)

        tabs.value = ConsoleTabs(wipingSoon = true)

        assertTrue(vm.state.value.wipingSoonAvailable)
    }

    @Test
    fun queryChangeScrollsToTop() {
        val vm = viewModel()
        assertNull(vm.state.value.scrollToIndex)

        vm.onAction(ConsoleServerAction.OnSearch("rust"))
        assertEquals(0, vm.state.value.scrollToIndex)
        vm.onAction(ConsoleServerAction.OnScrollConsumed)
        assertNull(vm.state.value.scrollToIndex)

        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.FAVOURITES))
        assertEquals(0, vm.state.value.scrollToIndex)
        vm.onAction(ConsoleServerAction.OnScrollConsumed)

        // The same tab again changes nothing, so the list stays where it is.
        vm.onAction(ConsoleServerAction.OnTabChange(ConsoleListTab.FAVOURITES))
        assertNull(vm.state.value.scrollToIndex)
    }
}
