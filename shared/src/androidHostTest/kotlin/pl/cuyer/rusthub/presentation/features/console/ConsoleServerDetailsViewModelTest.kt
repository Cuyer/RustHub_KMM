package pl.cuyer.rusthub.presentation.features.console

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.toAnalyticsScreenName
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.ClipboardHandler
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
    private val followCoordinator = mockk<ConsoleFollowCoordinator>()
    private val clipboard = mockk<ClipboardHandler>(relaxed = true)
    private val share = mockk<ShareHandler>(relaxed = true)
    private val strings = mockk<StringProvider>()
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
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ConsoleServerDetailsViewModel(
        hashId = "a1",
        serverName = "Bloodforge",
        getConsoleServerDetailsUseCase = getDetails,
        getMonumentDetailsUseCase = getMonument,
        consoleFollowCoordinator = followCoordinator,
        clipboardHandler = clipboard,
        shareHandler = share,
        snackbarController = SnackbarController,
        stringProvider = strings,
    )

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
