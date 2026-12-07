package pl.cuyer.rusthub.presentation.features.server

import androidx.paging.PagingData
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncResult
import pl.cuyer.rusthub.domain.usecase.ClearFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.EnsureDefaultFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersOptionsUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedServersUseCase
import pl.cuyer.rusthub.domain.usecase.GetSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.SaveFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.SaveSearchQueryUseCase
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ServerViewModelTest {
    private val pagedServers = mockk<GetPagedServersUseCase>()
    private val syncCoordinator = mockk<ServerQuerySyncCoordinator>()
    private val getFilters = mockk<GetFiltersUseCase>()
    private val getUser = mockk<GetUserUseCase>()
    private val getSearchQueries = mockk<GetSearchQueriesUseCase>()
    private val ensureDefaultFilters = mockk<EnsureDefaultFiltersUseCase>()
    private val forceWipeReminders = mockk<ForceWipeReminderCoordinator>()
    private val connectivity = mockk<ConnectivityObserver>()
    private val strings = mockk<StringProvider>()
    private val filters = ServerQuery()
    private val filterFlow = MutableStateFlow<ServerQuery?>(filters)
    private val pagerRequests = mutableListOf<Pair<String?, ServerQuery>>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        pagerRequests.clear()
        every { pagedServers(any(), any()) } answers {
            pagerRequests += firstArg<String?>() to secondArg()
            flowOf(PagingData.empty())
        }
        every { getFilters() } returns filterFlow
        every { getUser() } returns flowOf(null)
        every { getSearchQueries() } returns flowOf(emptyList<SearchQuery>())
        every { forceWipeReminders.preference } returns flowOf(false)
        every { connectivity.isConnected } returns flowOf(true)
        every { syncCoordinator.observeResultCount(any()) } returns flowOf(null)
        every { strings.get(any(), *anyVararg()) } returns "label"
        coEvery { ensureDefaultFilters() } returns Unit
        coEvery {
            syncCoordinator.refresh(any(), any(), any(), any())
        } returns ServerQuerySyncResult(endReached = false)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun successfulRefreshRebuildsThePager() = runTest {
        val vm = viewModel()
        val pager = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }
        try {
            runCurrent()
            assertEquals(1, pagerRequests.size)
            assertEquals("" to filters, pagerRequests.first())

            vm.onAction(ServerAction.OnRefresh)
            runCurrent()

            assertEquals(2, pagerRequests.size)
            assertEquals("" to filters, pagerRequests.last())
        } finally {
            pager.cancel()
            vm.coroutineScope.cancel()
        }
    }

    @Test
    fun failedRefreshKeepsThePager() = runTest {
        coEvery { syncCoordinator.refresh(any(), any(), any(), any()) } throws
            IllegalStateException("Fetch failed")
        val vm = viewModel()
        val pager = launch(UnconfinedTestDispatcher(testScheduler)) { vm.paging.collect {} }
        try {
            runCurrent()

            vm.onAction(ServerAction.OnRefresh)
            runCurrent()

            assertEquals(1, pagerRequests.size)
            assertEquals("" to filters, pagerRequests.first())
        } finally {
            pager.cancel()
            vm.coroutineScope.cancel()
        }
    }

    private fun viewModel() = ServerViewModel(
        clipboardHandler = mockk<ClipboardHandler>(relaxed = true),
        snackbarController = SnackbarController,
        getPagedServersUseCase = pagedServers,
        serverQuerySyncCoordinator = syncCoordinator,
        getFiltersUseCase = getFilters,
        getFiltersOptions = mockk<GetFiltersOptionsUseCase>(relaxed = true),
        saveFiltersUseCase = mockk<SaveFiltersUseCase>(relaxed = true),
        clearFiltersUseCase = mockk<ClearFiltersUseCase>(relaxed = true),
        analytics = mockk<AppAnalytics>(relaxed = true),
        saveSearchQueryUseCase = mockk<SaveSearchQueryUseCase>(relaxed = true),
        getSearchQueriesUseCase = getSearchQueries,
        deleteSearchQueriesUseCase = mockk<DeleteSearchQueriesUseCase>(relaxed = true),
        ensureDefaultFiltersUseCase = ensureDefaultFilters,
        stringProvider = strings,
        getUserUseCase = getUser,
        followServerCoordinator = mockk<FollowServerCoordinator>(relaxed = true),
        forceWipeReminderCoordinator = forceWipeReminders,
        connectivityObserver = connectivity,
    )
}
