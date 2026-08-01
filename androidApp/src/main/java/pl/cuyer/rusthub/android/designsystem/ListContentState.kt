package pl.cuyer.rusthub.android.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.coroutines.delay

/** The four render states a paged list screen switches between. */
enum class ListContentState {
    Loading,
    Error,
    Empty,
    Content
}

/**
 * Maps Paging load state to the screen state. Shared by the Server, Item and
 * Monument list screens so the three stay in lockstep.
 */
fun resolveListContentState(
    itemCount: Int,
    refresh: LoadState,
    append: LoadState,
): ListContentState {
    return when (itemCount) {
        0 if refresh is LoadState.Loading -> ListContentState.Loading
        0 if refresh is LoadState.Error -> ListContentState.Error
        // An append can now fail rather than silently claiming the query is
        // exhausted, and with nothing on screen there is no footer to hang the
        // retry off — so the whole-screen error takes it instead of the
        // skeleton the `0 ->` fallback below would leave spinning forever.
        0 if append is LoadState.Error -> ListContentState.Error
        0 if refresh is LoadState.NotLoading &&
                append.endOfPaginationReached -> ListContentState.Empty
        0 -> ListContentState.Loading
        else -> ListContentState.Content
    }
}

private const val CONTENT_TO_LOADING_GRACE_MS = 450L

/**
 * The content state the screen should actually render.
 *
 * Changing filters or search rebuilds the Pager, and a fresh generation always
 * passes through `refresh = Loading` with zero items before its first page —
 * even when Room satisfies it within a frame. Rendering that raw value
 * crossfades the whole list to the skeleton and straight back on every filter
 * chip toggle. So a [ListContentState.Content] → [ListContentState.Loading]
 * switch is only shown once Loading has persisted for a grace period; every
 * other transition, and the cold start, applies immediately.
 */
@Composable
fun rememberDisplayedListContentState(raw: ListContentState): ListContentState {
    var displayed by remember { mutableStateOf(raw) }
    LaunchedEffect(raw) {
        if (raw == ListContentState.Loading && displayed == ListContentState.Content) {
            delay(CONTENT_TO_LOADING_GRACE_MS)
        }
        displayed = raw
    }
    return displayed
}

/**
 * The previous generation's rows to keep rendering while a Pager swap has
 * emptied the live list, or null when the live rows should render.
 *
 * [rememberDisplayedListContentState] keeps the screen in the Content branch
 * across a rebuild, but the presenter's list itself still passes through
 * empty until the new generation's first page lands — rendered live, that is
 * a blank list for anywhere between a frame and a network round trip. Feeding
 * these rows through the screen's existing peek/get accessors instead keeps
 * the old rows visibly in place until the new ones swap in (or the grace
 * period expires and the skeleton takes over).
 *
 * Capture happens during composition on purpose: the recomposition that first
 * sees `itemCount == 0` must already have the rows, so an effect would be one
 * frame late. The holder is deliberately not snapshot state — capturing must
 * not invalidate anything; readers are recomposed by the itemCount change
 * itself.
 */
@Composable
fun <T : Any> rememberPagerSwapGhostRows(pagedList: LazyPagingItems<T>): List<T>? {
    val holder = remember(pagedList) { GhostRowsHolder<T>() }
    val liveCount = pagedList.itemCount
    return if (liveCount > 0) {
        // Count-gated: page loads are the only growth worth tracking, and
        // re-snapshotting on every recomposition would allocate a copy of the
        // loaded window each time. itemCount includes placeholders, so it is
        // compared against the count it was captured at, not the rows' size.
        if (holder.capturedAtCount != liveCount) {
            holder.rows = pagedList.itemSnapshotList.items
            holder.capturedAtCount = liveCount
        }
        null
    } else {
        holder.rows.takeIf { it.isNotEmpty() }
    }
}

private class GhostRowsHolder<T> {
    var rows: List<T> = emptyList()
    var capturedAtCount = -1
}
