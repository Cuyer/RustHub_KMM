package pl.cuyer.rusthub.util

import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.PagingDataPresenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

enum class IosLoadStateKind { Loading, NotLoading, Error }

data class IosLoadState(
    val kind: IosLoadStateKind,
    val endOfPaginationReached: Boolean,
    val errorMessage: String?,
)

data class IosCombinedLoadStates(
    val refresh: IosLoadState,
    val append: IosLoadState,
    val prepend: IosLoadState,
)

private fun LoadState.toIos(): IosLoadState = when (this) {
    is LoadState.Loading -> IosLoadState(IosLoadStateKind.Loading, endOfPaginationReached, null)
    is LoadState.NotLoading -> IosLoadState(IosLoadStateKind.NotLoading, endOfPaginationReached, null)
    is LoadState.Error -> IosLoadState(IosLoadStateKind.Error, endOfPaginationReached, error.message)
}

/**
 * iOS-side bridge over AndroidX `Flow<PagingData<T>>`.
 *
 * On Android, screens consume `Flow<PagingData<T>>` via Compose's
 * `LazyPagingItems`. That helper is in `paging-compose` (Android only) so it
 * doesn't exist on iOS. `PagingDataPresenter` is the public, multiplatform
 * primitive for non-Compose consumption (added in androidx.paging 3.3.0).
 *
 * This wrapper:
 *  - Subscribes to a `Flow<PagingData<T>>` on the main dispatcher.
 *  - Maintains a snapshot `StateFlow<List<T>>` that the Swift list view
 *    renders from directly (one row per element).
 *  - Exposes `CombinedLoadStates` so the Swift view can show refresh /
 *    append spinners and surface errors.
 *
 * The Swift `ObservableServerViewModel` (block 03) owns one of these per
 * screen, calls [start] on init, and [close] when the wrapper is torn down.
 */
class IosPagingPresenter<T : Any> {

    private val scope = CoroutineScope(Dispatchers.Main)

    private val presenter = object : PagingDataPresenter<T>() {
        override suspend fun presentPagingDataEvent(event: androidx.paging.PagingDataEvent<T>) {
            // Default presenter implementation handles diffing internally; we
            // only care about the resulting snapshot, which we publish below
            // via `onPagesUpdatedFlow`.
        }
    }

    private val _snapshot = MutableStateFlow<List<T>>(emptyList())
    val snapshot: StateFlow<List<T>> = _snapshot.asStateFlow()

    private val _loadStates = MutableStateFlow<IosCombinedLoadStates?>(null)
    val loadStates: StateFlow<IosCombinedLoadStates?> = _loadStates.asStateFlow()

    private var collectJob: Job? = null
    private var snapshotJob: Job? = null
    private var loadStateJob: Job? = null

    /**
     * Start consuming a `Flow<PagingData<T>>`. Calling [start] more than once
     * cancels the previous subscription.
     */
    fun start(flow: Flow<PagingData<T>>) {
        collectJob?.cancel()
        snapshotJob?.cancel()
        loadStateJob?.cancel()

        collectJob = scope.launch {
            flow.collectLatest { pagingData ->
                presenter.collectFrom(pagingData)
            }
        }

        snapshotJob = presenter.onPagesUpdatedFlow
            .onEach { _snapshot.value = presenter.snapshot().items.toList() }
            .launchIn(scope)

        loadStateJob = presenter.loadStateFlow
            .onEach { combined ->
                _loadStates.value = combined?.let {
                    IosCombinedLoadStates(
                        refresh = it.refresh.toIos(),
                        append = it.append.toIos(),
                        prepend = it.prepend.toIos(),
                    )
                }
            }
            .launchIn(scope)
    }

    /**
     * Manually retry the failed load, if any. Mirrors `LazyPagingItems.retry()`.
     */
    fun retry() {
        presenter.retry()
    }

    /**
     * Manually refresh from the start. Mirrors `LazyPagingItems.refresh()`.
     */
    fun refresh() {
        presenter.refresh()
    }

    /**
     * Cancel all subscriptions. Call from the Swift wrapper's `deinit` (via
     * the Closeable returned by `close()`-style API).
     */
    fun close() {
        collectJob?.cancel()
        snapshotJob?.cancel()
        loadStateJob?.cancel()
        scope.cancel()
    }
}
