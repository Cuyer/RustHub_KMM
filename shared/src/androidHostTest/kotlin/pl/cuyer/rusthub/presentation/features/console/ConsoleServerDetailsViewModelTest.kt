package pl.cuyer.rusthub.presentation.features.console

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.usecase.GetConsoleServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetMonumentDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.RecordConsoleJoinIntentUseCase
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.toAnalyticsScreenName
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerDetailsViewModelTest {
    private val getDetails = mockk<GetConsoleServerDetailsUseCase>()
    private val getMonument = mockk<GetMonumentDetailsUseCase>()
    private val recordJoinIntent = mockk<RecordConsoleJoinIntentUseCase>()
    private val followCoordinator = mockk<ConsoleFollowCoordinator>()
    private val clipboard = mockk<ClipboardHandler>(relaxed = true)
    private val share = mockk<ShareHandler>(relaxed = true)
    private val strings = mockk<StringProvider>()
    private val connectivity = mockk<ConnectivityObserver>()
    private val connected = MutableStateFlow(true)
    private val server = ConsoleServer(
        hashId = "a1",
        name = "Bloodforge",
        platform = ConsolePlatform.PSN,
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { getDetails("a1") } returns flowOf(Result.Success(server))
        coEvery { followCoordinator.toggleFollow(any()) } returns ConsoleFollowOutcome(changed = true)
        coEvery { followCoordinator.acceptWipeAlertPrompt(any()) } returns WipeAlertPromptResult.Allowed()
        coEvery { followCoordinator.dismissWipeAlertPrompt() } returns Unit
        every { strings.get(any(), *anyVararg()) } returns "Server name"
        every { getMonument(any(), any()) } returns flowOf(null)
        every { recordJoinIntent(any()) } returns flowOf(Result.Success(Unit))
        every { connectivity.isConnected } returns connected
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ConsoleServerDetailsViewModel(
        hashId = "a1",
        serverName = "Bloodforge",
        getConsoleServerDetailsUseCase = getDetails,
        getMonumentDetailsUseCase = getMonument,
        recordConsoleJoinIntentUseCase = recordJoinIntent,
        consoleFollowCoordinator = followCoordinator,
        clipboardHandler = clipboard,
        shareHandler = share,
        snackbarController = SnackbarController,
        stringProvider = strings,
        connectivityObserver = connectivity,
    )

    @Test
    fun cachedRowShowsBeforeTheNetworkAnswers() {
        val cached = server.copy(name = "Bloodforge (cached)")
        val network = Channel<Result<ConsoleServer>>(Channel.UNLIMITED)
        every { getDetails("a1") } returns flow {
            emit(Result.Success(cached))
            emitAll(network)
        }

        val vm = viewModel()

        assertEquals(cached, vm.state.value.server)
        assertFalse(vm.state.value.isLoading)

        network.trySend(Result.Success(server))
        network.close()

        assertEquals(server, vm.state.value.server)
    }

    @Test
    fun networkFailureAfterCachedRowKeepsContentWithoutError() {
        every { getDetails("a1") } returns flowOf(
            Result.Success(server),
            Result.Error(IllegalStateException("offline")),
        )

        val vm = viewModel()

        assertEquals(server, vm.state.value.server)
        assertFalse(vm.state.value.hasError)
        assertFalse(vm.state.value.isUnavailable)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun notFoundAfterCachedRowShowsUnavailable() {
        every { getDetails("a1") } returns flowOf(
            Result.Success(server),
            Result.Error(NotFoundException("gone")),
        )

        val vm = viewModel()

        assertNull(vm.state.value.server)
        assertTrue(vm.state.value.isUnavailable)
        assertFalse(vm.state.value.hasError)
    }

    @Test
    fun refreshFailureWithContentSendsASnackbar() = runTest {
        every { getDetails("a1") } returnsMany listOf(
            flowOf(Result.Success(server)),
            flowOf(Result.Success(server), Result.Error(IllegalStateException("Network down"))),
        )
        val vm = viewModel()
        val event = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) {
            SnackbarController.events.first()
        }

        vm.onAction(ConsoleServerDetailsAction.OnRefresh)

        assertEquals("Network down", event.await().message)
        assertEquals(server, vm.state.value.server)
        assertFalse(vm.state.value.hasError)
    }

    @Test
    fun refreshSetsAndClearsIsRefreshing() {
        val network = Channel<Result<ConsoleServer>>(Channel.UNLIMITED)
        every { getDetails("a1") } returnsMany listOf(
            flowOf(Result.Success(server)),
            network.receiveAsFlow(),
        )
        val vm = viewModel()
        assertFalse(vm.state.value.isRefreshing)

        vm.onAction(ConsoleServerDetailsAction.OnRefresh)
        assertTrue(vm.state.value.isRefreshing)

        network.trySend(Result.Success(server))
        network.close()

        assertFalse(vm.state.value.isRefreshing)
        verify(exactly = 2) { getDetails("a1") }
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
    fun initialLoadRequestsHashIdAndExposesServer() {
        val vm = viewModel()

        assertEquals(server, vm.state.value.server)
        assertFalse(vm.state.value.isLoading)
        verify(exactly = 1) { getDetails("a1") }
    }

    @Test
    fun retryReloadsAfterGenericError() {
        every { getDetails("a1") } returnsMany listOf(
            flowOf(Result.Error(IllegalStateException("offline"))),
            flowOf(Result.Success(server)),
        )
        val vm = viewModel()
        assertTrue(vm.state.value.hasError)
        assertFalse(vm.state.value.isUnavailable)

        vm.onAction(ConsoleServerDetailsAction.OnRetry)

        assertEquals(server, vm.state.value.server)
        assertFalse(vm.state.value.hasError)
        verify(exactly = 2) { getDetails("a1") }
    }

    @Test
    fun notFoundShowsNoLongerListedTreatment() {
        every { getDetails("a1") } returns flowOf(Result.Error(NotFoundException("gone")))

        val vm = viewModel()

        assertTrue(vm.state.value.isUnavailable)
        assertFalse(vm.state.value.hasError)
    }

    @Test
    fun failedFollowRevertsOptimisticHeart() {
        lateinit var vm: ConsoleServerDetailsViewModel
        coEvery { followCoordinator.toggleFollow(any()) } answers {
            assertEquals(true, vm.state.value.followOverride)
            ConsoleFollowOutcome(changed = false)
        }
        vm = viewModel()

        vm.onAction(ConsoleServerDetailsAction.OnToggleFollow)

        assertNull(vm.state.value.followOverride)
        assertFalse(vm.state.value.isFollowInProgress)
    }

    @Test
    fun firstFollowPromptAcceptAndDismissMatchListPolicy() {
        val prompt = ConsoleWipeAlertPrompt("a1", "Bloodforge")
        coEvery { followCoordinator.toggleFollow(any()) } returns
            ConsoleFollowOutcome(changed = true, wipeAlertPrompt = prompt)
        val vm = viewModel()

        vm.onAction(ConsoleServerDetailsAction.OnToggleFollow)
        assertEquals(prompt, vm.state.value.wipeAlertPrompt)
        vm.onAction(ConsoleServerDetailsAction.OnAcceptWipeAlertPrompt)
        assertNull(vm.state.value.wipeAlertPrompt)
        coVerify { followCoordinator.acceptWipeAlertPrompt(prompt) }

        vm.onAction(ConsoleServerDetailsAction.OnToggleFollow)
        vm.onAction(ConsoleServerDetailsAction.OnDismissWipeAlertPrompt)
        coVerify { followCoordinator.dismissWipeAlertPrompt() }
    }

    @Test
    fun copyAndShareUseServerName() {
        val vm = viewModel()

        vm.onAction(ConsoleServerDetailsAction.OnCopyName)
        vm.onAction(ConsoleServerDetailsAction.OnShare)

        verify { clipboard.copyToClipboard("Server name", "Bloodforge") }
        verify { share.share("Bloodforge") }
    }

    @Test
    fun copyNameRecordsJoinIntentOnlyWhileConnected() {
        val online = viewModel()
        online.onAction(ConsoleServerDetailsAction.OnCopyName)
        verify { recordJoinIntent("a1") }

        connected.value = false
        val offline = viewModel()
        offline.onAction(ConsoleServerDetailsAction.OnCopyName)

        verify { clipboard.copyToClipboard("Server name", "Bloodforge") }
        verify(exactly = 1) { recordJoinIntent("a1") }
        connected.value = true
    }

    @Test
    fun failedJoinIntentDoesNotBlockOrReplaceCopyName() {
        every { recordJoinIntent("a1") } returns flowOf(Result.Error(IllegalStateException("offline")))
        val vm = viewModel()

        vm.onAction(ConsoleServerDetailsAction.OnCopyName)

        verify { clipboard.copyToClipboard("Server name", "Bloodforge") }
        verify { recordJoinIntent("a1") }
        assertEquals("Bloodforge", vm.state.value.serverName)
    }

    @Test
    fun monumentActionNavigatesToExactSlug() = runTest {
        val vm = viewModel()
        val event = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            val navigation = assertIs<UiEvent.Navigate>(vm.uiEvent.first())
            assertEquals(MonumentDetails("lighthouse"), navigation.destination)
        }

        vm.onAction(ConsoleServerDetailsAction.OnMonumentClick("lighthouse"))

        event.join()
    }

    @Test
    fun monumentNamesComeFromTheLocalCacheAndFallBackToTheSlug() {
        every { getDetails("a1") } returns flowOf(
            Result.Success(
                server.copy(
                    monuments = listOf(ConsoleMonument("launch-site", 1), ConsoleMonument("large-oil-rig", 1)),
                ),
            ),
        )
        every { getMonument("launch-site", any()) } returns flowOf(Monument(name = "Startplatz", slug = "launch-site"))

        val vm = viewModel()

        assertEquals(
            mapOf("launch-site" to "Startplatz", "large-oil-rig" to "Large Oil Rig"),
            vm.state.value.monumentNames,
        )
    }

    @Test
    fun destinationHasStableAnalyticsName() {
        assertEquals("ConsoleServerDetails", ConsoleServerDetails("a1", "Bloodforge").toAnalyticsScreenName())
    }
}
