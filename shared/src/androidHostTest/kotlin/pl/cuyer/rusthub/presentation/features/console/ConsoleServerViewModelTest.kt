package pl.cuyer.rusthub.presentation.features.console

import androidx.paging.PagingData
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
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerViewModelTest {
    private val useCase = mockk<GetPagedConsoleServersUseCase>()
    private val clipboard = mockk<ClipboardHandler>(relaxed = true)
    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val strings = mockk<StringProvider>()
    private val server = ConsoleServer(hashId = "a1", name = "Bloodforge 67", platform = ConsolePlatform.PSN)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { useCase(any()) } returns flowOf(PagingData.empty())
        // One vararg signature: no args is the clipboard label, one is the snackbar text.
        every { strings.get(any(), *anyVararg()) } answers {
            val args = it.invocation.args[1] as Array<*>
            if (args.isEmpty()) "Server name" else "Saved ${args.first()}"
        }
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ConsoleServerViewModel(useCase, clipboard, SnackbarController, strings, analytics)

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
        // Eager, so the pager is collecting before the first action.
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
    fun copyNameUsesTheClipboardAndShowsASnackbar() = runTest {
        val vm = viewModel()
        // Subscribed before the copy: the controller's flow does not replay.
        val event = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            assertEquals("Saved Bloodforge 67", SnackbarController.events.first().message)
        }
        vm.onAction(ConsoleServerAction.OnServerClick(server))
        assertEquals(server, vm.state.value.selected)
        vm.onAction(ConsoleServerAction.OnCopyName)
        verify { clipboard.copyToClipboard("Server name", "Bloodforge 67") }
        event.join()
        vm.onAction(ConsoleServerAction.OnDismissDetails)
        assertNull(vm.state.value.selected)
    }
}
