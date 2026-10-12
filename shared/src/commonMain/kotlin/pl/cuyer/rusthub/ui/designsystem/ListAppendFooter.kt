package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.paging.LoadState
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.ui.theme.spacing

/** What the footer under a paged list should show. */
enum class ListAppendState {
    Idle,
    Loading,
    Error
}

/**
 * Maps Paging's append load state to the footer state. Shared by the Server,
 * Item and Monument list screens so the three stay in lockstep, the same way
 * [resolveListContentState] keeps their body states aligned.
 */
fun resolveListAppendState(append: LoadState): ListAppendState {
    return when (append) {
        is LoadState.Loading -> ListAppendState.Loading
        is LoadState.Error -> ListAppendState.Error
        else -> ListAppendState.Idle
    }
}

/**
 * Footer rendered as the last item of a paged list.
 *
 * The error branch exists because a failed append used to be invisible: the
 * sync coordinator answered a transient failure with `endOfPaginationReached`,
 * which Paging treats as "this query is exhausted" and does not revisit for the
 * rest of the generation. The list simply stopped growing. Now the failure
 * reaches [LoadState.Error] and the user gets somewhere to press.
 *
 * Takes the [State] rather than the value so the read happens inside the lazy
 * item, keeping append transitions from recomposing the whole list.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListAppendFooter(
    appendState: State<ListAppendState>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (appendState.value) {
        ListAppendState.Idle -> Unit

        ListAppendState.Loading -> Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            LoadingIndicator()
        }

        ListAppendState.Error -> Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium, vertical = spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            Text(
                text = stringResource(SharedRes.strings.error_oops),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            AppFilledButton(onClick = onRetry) {
                Text(stringResource(SharedRes.strings.refresh))
            }
        }
    }
}
