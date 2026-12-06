package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console_source_note
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.no_servers_available
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerAction
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerState
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.slots
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.DetailsRow
import pl.cuyer.rusthub.ui.designsystem.LabelRow
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.ui.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.resolveListAppendState
import pl.cuyer.rusthub.ui.theme.spacing
import kotlinx.collections.immutable.toImmutableList

private val ConsoleListMaxWidth = 720.dp

/**
 * The Rust Console list: the same search bar and filter entry as the PC list,
 * over Double Eleven's listing. Rows open a details sheet rather than a screen,
 * since there is nothing live to show and nowhere to navigate on from.
 */
@Composable
fun ConsoleServerScreen(
    state: State<ConsoleServerState>,
    onAction: (ConsoleServerAction) -> Unit,
    pagedList: LazyPagingItems<ConsoleServer>,
    platformSwitch: @Composable () -> Unit,
) {
    val query by remember(state) { derivedStateOf { state.value.query } }
    val activeFiltersCount by remember(state) { derivedStateOf { state.value.activeFiltersCount } }
    val isFilterSheetOpen by remember(state) { derivedStateOf { state.value.isFilterSheetOpen } }
    val selected by remember(state) { derivedStateOf { state.value.selected } }
    val textFieldState = rememberTextFieldState(query.name.orEmpty())
    val appendState = remember(pagedList) { derivedStateOf { resolveListAppendState(pagedList.loadState.append) } }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            Column {
                RustSearchBarTopAppBar(
                    textFieldState = textFieldState,
                    onSearchTriggered = { onAction(ConsoleServerAction.OnSearch(textFieldState.text.toString())) },
                    onOpenFilters = { onAction(ConsoleServerAction.OnOpenFilters) },
                    searchQueryUi = persistentListOf(),
                    onDelete = {},
                    onClearSearchQuery = { onAction(ConsoleServerAction.OnClearSearch) },
                    showFiltersIcon = true,
                    activeFiltersCount = activeFiltersCount,
                )
                platformSwitch()
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val refresh = pagedList.loadState.refresh
            when {
                pagedList.itemCount == 0 && refresh is LoadState.Loading -> LazyColumn(
                    modifier = Modifier.widthIn(max = ConsoleListMaxWidth).fillMaxSize(),
                    userScrollEnabled = false,
                ) {
                    items(6) { ServerListItemShimmer(modifier = Modifier.padding(horizontal = spacing.xmedium)) }
                }
                pagedList.itemCount == 0 && refresh is LoadState.Error -> ConsoleMessage(
                    message = stringResource(SharedRes.strings.error_oops),
                    actionLabel = stringResource(SharedRes.strings.refresh),
                    onAction = { pagedList.retry() },
                )
                pagedList.itemCount == 0 -> ConsoleMessage(
                    message = stringResource(SharedRes.strings.no_servers_available),
                )
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = ConsoleListMaxWidth).fillMaxSize(),
                    contentPadding = PaddingValues(bottom = spacing.large),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    items(
                        count = pagedList.itemCount,
                        key = pagedList.itemKey { it.hashId },
                        contentType = pagedList.itemContentType { "console_server" },
                    ) { index ->
                        pagedList[index]?.let { server ->
                            ConsoleServerRow(
                                server = server,
                                onClick = { onAction(ConsoleServerAction.OnServerClick(server)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .padding(horizontal = spacing.xmedium),
                            )
                        }
                    }
                    item(key = "append", contentType = "append") {
                        ListAppendFooter(appendState = appendState, onRetry = { pagedList.retry() })
                    }
                    item(key = "source", contentType = "source") {
                        Text(
                            text = stringResource(SharedRes.strings.console_source_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(spacing.medium),
                        )
                    }
                }
            }
        }
    }

    if (isFilterSheetOpen) {
        ConsoleFilterSheet(
            query = query,
            onChange = { onAction(ConsoleServerAction.OnFilterChange(it)) },
            onDismiss = { onAction(ConsoleServerAction.OnDismissFilters) },
        )
    }
    selected?.let { server ->
        ConsoleServerDetailsSheet(
            server = server,
            onCopyName = { onAction(ConsoleServerAction.OnCopyName) },
            onDismiss = { onAction(ConsoleServerAction.OnDismissDetails) },
        )
    }
}

@Composable
private fun ConsoleServerRow(
    server: ConsoleServer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slots = stringResource(SharedRes.strings.slots)
    val teamLimit = stringResource(SharedRes.strings.team_limit)
    val teamLimitValue = server.teamLimit?.let { teamLimitLabel(it) }
    val details = buildList {
        server.maxPlayers?.let { add(DetailUi(title = slots, value = it.toString())) }
        teamLimitValue?.let { add(DetailUi(title = teamLimit, value = it)) }
    }.toImmutableList()
    AppListItem(
        onClick = onClick,
        modifier = modifier,
        overlineContent = server.region?.let { region -> { Text(region.label()) } },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                LabelRow(labels = server.chips())
                if (details.isNotEmpty()) DetailsRow(details = details)
            }
        },
    ) {
        Text(
            text = server.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConsoleMessage(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            AppTextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
