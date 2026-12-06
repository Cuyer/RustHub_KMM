package pl.cuyer.rusthub.presentation.features.console

import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.saved_to_clipboard
import pl.cuyer.rusthub.copy_name
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.StringProvider

/**
 * The Rust Console list. Search runs on submit, as on the PC list; every filter
 * change rebuilds the pager from page 0.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerViewModel(
    getPagedConsoleServers: GetPagedConsoleServersUseCase,
    private val clipboardHandler: ClipboardHandler,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
) : BaseViewModel() {
    private val _state = MutableStateFlow(ConsoleServerState())
    val state: StateFlow<ConsoleServerState> = _state.asStateFlow()

    val paging: Flow<PagingData<ConsoleServer>> = _state
        .map { it.query }
        .distinctUntilChanged()
        .flatMapLatest { getPagedConsoleServers(it) }
        .cachedIn(coroutineScope)

    /** Filters as the sheet opened, so closing it logs only a real change. */
    private var sheetBaseline: Int? = null

    fun onAction(action: ConsoleServerAction) {
        when (action) {
            is ConsoleServerAction.OnSearch -> {
                val name = action.query.trim().takeIf { it.isNotEmpty() }
                _state.update { it.copy(query = it.query.copy(name = name)) }
                if (name != null) analytics.log(AnalyticsEvent.SearchPerformed(SEARCH_FEATURE))
            }
            ConsoleServerAction.OnClearSearch ->
                _state.update { it.copy(query = it.query.copy(name = null)) }
            is ConsoleServerAction.OnFilterChange ->
                _state.update { it.copy(query = action.query.copy(name = it.query.name)) }
            ConsoleServerAction.OnOpenFilters -> {
                sheetBaseline = _state.value.query.hashCode()
                _state.update { it.copy(isFilterSheetOpen = true) }
            }
            ConsoleServerAction.OnDismissFilters -> {
                val current = _state.value
                if (sheetBaseline != null && sheetBaseline != current.query.hashCode()) {
                    analytics.log(AnalyticsEvent.FilterApplied(current.activeFiltersCount))
                }
                sheetBaseline = null
                _state.update { it.copy(isFilterSheetOpen = false) }
            }
            is ConsoleServerAction.OnServerClick -> _state.update { it.copy(selected = action.server) }
            ConsoleServerAction.OnDismissDetails -> _state.update { it.copy(selected = null) }
            ConsoleServerAction.OnCopyName -> copyName()
        }
    }

    private fun copyName() {
        val name = _state.value.selected?.name ?: return
        clipboardHandler.copyToClipboard(stringProvider.get(SharedRes.strings.copy_name), name)
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(SharedRes.strings.saved_to_clipboard, name),
                    duration = Duration.SHORT,
                )
            )
        }
    }

    private companion object {
        const val SEARCH_FEATURE = "console_servers"
    }
}
