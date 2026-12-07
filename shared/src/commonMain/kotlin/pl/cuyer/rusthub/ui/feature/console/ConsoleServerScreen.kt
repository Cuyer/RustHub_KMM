package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.console_no_favourites
import pl.cuyer.rusthub.console_source_note
import pl.cuyer.rusthub.console_wipe_alert_prompt_body
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.formatLastWipe
import pl.cuyer.rusthub.domain.model.formatNextWipe
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.favourites
import pl.cuyer.rusthub.last_wipe
import pl.cuyer.rusthub.next_wipe
import pl.cuyer.rusthub.no_servers_available
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerAction
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerState
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.slots
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.wiping_soon
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.DetailsRow
import pl.cuyer.rusthub.ui.designsystem.LabelRow
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.designsystem.ServerFollowToggle
import pl.cuyer.rusthub.ui.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.resolveListAppendState
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.util.StringProvider

private val ConsoleListMaxWidth = 720.dp

@Composable
fun ConsoleServerScreen(
    state: State<ConsoleServerState>,
    onAction: (ConsoleServerAction) -> Unit,
    pagedList: LazyPagingItems<ConsoleServer>,
    listRefresh: Flow<Unit>,
    platformSwitch: @Composable () -> Unit,
) {
    val query by remember(state) { derivedStateOf { state.value.query } }
    val activeFiltersCount by remember(state) { derivedStateOf { state.value.activeFiltersCount } }
    val isFilterSheetOpen by remember(state) { derivedStateOf { state.value.isFilterSheetOpen } }
    val followOverrides by remember(state) { derivedStateOf { state.value.followOverrides } }
    val followsInProgress by remember(state) { derivedStateOf { state.value.followsInProgress } }
    val wipeAlertPrompt by remember(state) { derivedStateOf { state.value.wipeAlertPrompt } }
    val wipingSoonAvailable by remember(state) { derivedStateOf { state.value.wipingSoonAvailable } }
    val textFieldState = rememberTextFieldState(query.name.orEmpty())
    val appendState = remember(pagedList) { derivedStateOf { resolveListAppendState(pagedList.loadState.append) } }
    val stringProvider = koinInject<StringProvider>()

    val currentPagedList by rememberUpdatedState(pagedList)
    LaunchedEffect(listRefresh) {
        listRefresh.collect { currentPagedList.refresh() }
    }

    // The console list is where most console follows start, and it can be the only
    // screen composed after a configuration change: moko needs the controller bound to the
    // Activity before the follow asks about notifications, as on the PC list.
    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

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
                ConsoleTabsRow(
                    selected = query.tab,
                    wipingSoonAvailable = wipingSoonAvailable,
                    onSelect = { onAction(ConsoleServerAction.OnTabChange(it)) },
                    modifier = Modifier.padding(horizontal = spacing.xmedium),
                )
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
                    message = if (query.tab == ConsoleListTab.FAVOURITES) {
                        stringResource(SharedRes.strings.console_no_favourites)
                    } else {
                        stringResource(SharedRes.strings.no_servers_available)
                    },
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
                                stringProvider = stringProvider,
                                isFollowing = followOverrides[server.hashId] ?: server.isFavorite,
                                followPending = server.hashId in followsInProgress,
                                onToggleFollow = { onAction(ConsoleServerAction.OnToggleFollow(server)) },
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
    wipeAlertPrompt?.let { prompt ->
        WipeAlertPromptSheet(
            serverName = prompt.serverName,
            onAllow = { onAction(ConsoleServerAction.OnAcceptWipeAlertPrompt) },
            onNotNow = { onAction(ConsoleServerAction.OnDismissWipeAlertPrompt) },
            body = SharedRes.strings.console_wipe_alert_prompt_body,
        )
    }
}

/**
 * All | Favourites | Wiping soon, as on the PC list. "Wiping soon" joins only once the
 * backend has enough wipe history to forecast from, so the row grows by itself; it lights
 * in tertiary, the live accent, like PC's.
 */
@Composable
private fun ConsoleTabsRow(
    selected: ConsoleListTab,
    wipingSoonAvailable: Boolean,
    onSelect: (ConsoleListTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showWipingSoon = wipingSoonAvailable || selected == ConsoleListTab.WIPING_SOON
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        AppSegment(
            checked = selected == ConsoleListTab.ALL,
            onClick = { onSelect(ConsoleListTab.ALL) },
            position = SegmentPosition.LEADING,
        ) {
            Text(stringResource(SharedRes.strings.all))
        }
        AppSegment(
            checked = selected == ConsoleListTab.FAVOURITES,
            onClick = { onSelect(ConsoleListTab.FAVOURITES) },
            position = if (showWipingSoon) SegmentPosition.MIDDLE else SegmentPosition.TRAILING,
        ) {
            Text(stringResource(SharedRes.strings.favourites))
        }
        if (showWipingSoon) {
            AppSegment(
                checked = selected == ConsoleListTab.WIPING_SOON,
                onClick = { onSelect(ConsoleListTab.WIPING_SOON) },
                position = SegmentPosition.TRAILING,
                colors = ToggleButtonDefaults.colors(
                    checkedContainerColor = MaterialTheme.colorScheme.tertiary,
                    checkedContentColor = MaterialTheme.colorScheme.onTertiary,
                ),
            ) {
                Text(stringResource(SharedRes.strings.wiping_soon))
            }
        }
    }
}

@Composable
private fun ConsoleServerRow(
    server: ConsoleServer,
    stringProvider: StringProvider,
    isFollowing: Boolean,
    followPending: Boolean,
    onToggleFollow: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slots = stringResource(SharedRes.strings.slots)
    val teamLimit = stringResource(SharedRes.strings.team_limit)
    val teamLimitValue = server.teamLimit?.let { teamLimitLabel(it) }
    val details = buildList {
        server.maxPlayers?.let { add(DetailUi(title = slots, value = it.toString())) }
        teamLimitValue?.let { add(DetailUi(title = teamLimit, value = it)) }
        server.lastWipeAt?.let {
            add(
                DetailUi(
                    title = stringResource(SharedRes.strings.last_wipe),
                    value = formatLastWipe(it, stringProvider),
                ),
            )
        }
        server.nextWipeAt?.let {
            add(
                DetailUi(
                    title = stringResource(SharedRes.strings.next_wipe),
                    value = formatNextWipe(it, stringProvider),
                ),
            )
        }
    }.toImmutableList()
    AppListItem(
        onClick = onClick,
        modifier = modifier,
        overlineContent = server.region?.let { region -> { Text(region.label()) } },
        trailingContent = {
            ServerFollowToggle(
                isFollowing = isFollowing,
                onToggleFollow = onToggleFollow,
                enabled = !followPending,
            )
        },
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
