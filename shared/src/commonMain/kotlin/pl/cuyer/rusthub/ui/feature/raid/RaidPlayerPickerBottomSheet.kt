@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.feature.raid

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.flow.drop
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.add_players
import pl.cuyer.rusthub.away
import pl.cuyer.rusthub.busy
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.clear
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.enter_steam_id_or_name
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.error_service_unavailable
import pl.cuyer.rusthub.looking_to_play
import pl.cuyer.rusthub.looking_to_trade
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.raid_add_selected_players
import pl.cuyer.rusthub.raid_already_added
import pl.cuyer.rusthub.raid_change_server
import pl.cuyer.rusthub.raid_filter_players
import pl.cuyer.rusthub.raid_match_by_name
import pl.cuyer.rusthub.raid_no_current_players
import pl.cuyer.rusthub.raid_no_players_found
import pl.cuyer.rusthub.raid_no_servers_found
import pl.cuyer.rusthub.raid_picker_from_server
import pl.cuyer.rusthub.raid_picker_manual
import pl.cuyer.rusthub.raid_players
import pl.cuyer.rusthub.raid_search_minimum
import pl.cuyer.rusthub.raid_search_server
import pl.cuyer.rusthub.raid_search_server_hint
import pl.cuyer.rusthub.raid_search_server_info
import pl.cuyer.rusthub.raid_select_matching_profile
import pl.cuyer.rusthub.raid_select_players
import pl.cuyer.rusthub.raid_server_roster_not_queryable
import pl.cuyer.rusthub.raid_server_roster_partial
import pl.cuyer.rusthub.raid_server_roster_private
import pl.cuyer.rusthub.raid_server_roster_retry
import pl.cuyer.rusthub.raid_server_roster_silent
import pl.cuyer.rusthub.raid_server_roster_truncated
import pl.cuyer.rusthub.raid_server_roster_unavailable
import pl.cuyer.rusthub.search
import pl.cuyer.rusthub.search_players_info
import pl.cuyer.rusthub.snooze
import pl.cuyer.rusthub.unknown
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.ServerListItem
import pl.cuyer.rusthub.ui.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.PersonaColors
import pl.cuyer.rusthub.ui.theme.personaColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.rememberScreenHeightDp
import pl.cuyer.rusthub.domain.model.ServerPlayerCandidate
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterAvailability
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterReason
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidFormAction
import pl.cuyer.rusthub.presentation.features.raid.RaidFormState
import pl.cuyer.rusthub.presentation.features.raid.RaidPlayerPickerMode


/**
 * Below this window height the picker stops reserving a slice for the
 * scrim and takes the full sheet - phone landscape is around 400dp.
 */
private val PickerCompactHeight = 480.dp

@Composable
fun RaidPlayerPickerBottomSheet(
    state: RaidFormState,
    onAction: (RaidFormAction) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    // Kept in composition one beat longer than the ViewModel flag so a programmatic close
    // (after adding players) slides out instead of vanishing.
    var rendered by remember { mutableStateOf(false) }
    LaunchedEffect(state.searchDialogVisible) {
        if (state.searchDialogVisible) {
            rendered = true
        } else if (rendered) {
            runCatching { sheetState.hide() }
            rendered = false
        }
    }
    if (!rendered) return

    ModalBottomSheet(
        onDismissRequest = { onAction(RaidFormAction.OnDismissSearch) },
        sheetState = sheetState,
    ) {
        // One fixed height for every mode and result count. The sheet used to resize itself
        // per result bucket, which made it jump on each keystroke and tab switch.
        //
        // Keyed on the window, not on content, so that guarantee holds: in
        // landscape the window is ~400dp tall, and 0.85 of that left the header,
        // tab row, search field (which carries permanent supporting text) and
        // footer with almost no list between them - and the search field
        // auto-focuses, so the keyboard took what was left. Below the threshold
        // the sheet simply takes the full height it is given.
        val fraction = if (rememberScreenHeightDp() < PickerCompactHeight) {
            1f
        } else {
            state.playerPickerHeightFraction
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction),
        ) {
            PlayerPickerHeader()
            PlayerPickerModeSelector(
                selected = state.playerPickerMode,
                enabled = !state.isAddingServerPlayers,
                onSelected = { onAction(RaidFormAction.OnPlayerPickerModeChange(it)) },
            )

            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = state.playerPickerMode,
                transitionSpec = { fadeTransition },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { mode ->
                when (mode) {
                    RaidPlayerPickerMode.SERVER -> ServerPickerContent(
                        state = state,
                        onServerQueryChange = {
                            onAction(RaidFormAction.OnServerSearchQueryChange(it))
                        },
                        onSearchServers = { onAction(RaidFormAction.OnSearchServers) },
                        onServerSelected = { onAction(RaidFormAction.OnServerSelected(it)) },
                        onChangeServer = { onAction(RaidFormAction.OnChangeServer) },
                        onPlayerFilterChange = {
                            onAction(RaidFormAction.OnServerPlayerFilterChange(it))
                        },
                        onTogglePlayer = {
                            onAction(RaidFormAction.OnToggleServerPlayer(it))
                        },
                        onManualFallback = {
                            onAction(
                                RaidFormAction.OnPlayerPickerModeChange(
                                    RaidPlayerPickerMode.MANUAL
                                )
                            )
                        },
                        onRetryRoster = {
                            onAction(RaidFormAction.OnRetryServerRoster)
                        },
                    )

                    RaidPlayerPickerMode.MANUAL -> ManualPlayerPickerContent(
                        state = state,
                        onQueryChange = { onAction(RaidFormAction.OnSearchQueryChange(it)) },
                        onSearch = { onAction(RaidFormAction.OnSearchUser) },
                        onToggleUser = {
                            onAction(RaidFormAction.OnToggleFoundUser(it))
                        },
                    )
                }
            }

            if (state.playerPickerFooterVisible) {
                PlayerPickerFooter(
                    selectedCount = state.selectedPlayerPickerCount,
                    isAdding = state.isAddingServerPlayers,
                    onDismiss = { onAction(RaidFormAction.OnDismissSearch) },
                    onAdd = {
                        when (state.playerPickerMode) {
                            RaidPlayerPickerMode.SERVER -> {
                                onAction(RaidFormAction.OnAddServerPlayers)
                            }

                            RaidPlayerPickerMode.MANUAL -> {
                                onAction(RaidFormAction.OnAddFoundUsers)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PlayerPickerHeader() {
    Text(
        text = stringResource(SharedRes.strings.add_players),
        style = MaterialTheme.typography.titleLargeEmphasized,
        modifier = Modifier
            .padding(horizontal = spacing.medium, vertical = spacing.small)
            .semantics { heading() },
    )
}

@Composable
private fun PlayerPickerModeSelector(
    selected: RaidPlayerPickerMode,
    enabled: Boolean,
    onSelected: (RaidPlayerPickerMode) -> Unit,
) {
    val options = listOf(
        RaidPlayerPickerMode.SERVER to
            stringResource(SharedRes.strings.raid_picker_from_server),
        RaidPlayerPickerMode.MANUAL to
            stringResource(SharedRes.strings.raid_picker_manual),
    )
    val selectedIndex = when (selected) {
        RaidPlayerPickerMode.SERVER -> 0
        RaidPlayerPickerMode.MANUAL -> 1
    }
    PrimaryTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { (mode, label) ->
            Tab(
                selected = selected == mode,
                onClick = { onSelected(mode) },
                enabled = enabled,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun ServerPickerContent(
    state: RaidFormState,
    onServerQueryChange: (String) -> Unit,
    onSearchServers: () -> Unit,
    onServerSelected: (Long) -> Unit,
    onChangeServer: () -> Unit,
    onPlayerFilterChange: (String) -> Unit,
    onTogglePlayer: (String) -> Unit,
    onManualFallback: () -> Unit,
    onRetryRoster: () -> Unit,
) {
    if (state.selectedServer == null) {
        ServerSearchContent(
            state = state,
            onQueryChange = onServerQueryChange,
            onSearch = onSearchServers,
            onServerSelected = onServerSelected,
        )
    } else {
        ServerPlayerSelectionContent(
            state = state,
            onChangeServer = onChangeServer,
            onPlayerFilterChange = onPlayerFilterChange,
            onTogglePlayer = onTogglePlayer,
            onManualFallback = onManualFallback,
            onRetryRoster = onRetryRoster,
        )
    }
}

@Composable
private fun ServerSearchContent(
    state: RaidFormState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onServerSelected: (Long) -> Unit,
) {
    val queryState = rememberPickerTextFieldState(state.serverSearchQuery, onQueryChange)

    Column(modifier = Modifier.fillMaxSize()) {
        AppTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.medium, vertical = spacing.small),
            textFieldState = queryState,
            labelText = stringResource(SharedRes.strings.raid_search_server),
            placeholderText = stringResource(
                SharedRes.strings.raid_search_server_hint
            ),
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Search,
            onSubmit = onSearch,
            requestFocus = true,
            maxLength = ServerQueryMaxLength,
            lineLimits = TextFieldLineLimits.SingleLine,
            // Always present so the field keeps a constant height while typing.
            supportingText = stringResource(SharedRes.strings.raid_search_minimum),
        )

        when {
            state.serverSearchLoading -> PickerList {
                items(
                    count = ServerShimmerCount,
                    key = { index -> "server-shimmer-$index" },
                    contentType = { "shimmer" },
                ) {
                    ServerListItemShimmer(modifier = Modifier.fillMaxWidth())
                }
            }

            state.serverSearchError -> PickerMessage(
                message = stringResource(SharedRes.strings.error_oops),
                actionLabel = stringResource(SharedRes.strings.search),
                onAction = onSearch,
            )

            state.serverSearchNotFound -> PickerMessage(
                message = stringResource(SharedRes.strings.raid_no_servers_found),
            )

            state.serverSearchResults.isNotEmpty() -> PickerList {
                items(
                    items = state.serverSearchResults,
                    key = { server -> server.id ?: server.name },
                    contentType = { "server" },
                ) { server ->
                    ServerListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
                        serverName = server.name,
                        isOnline = server.isOnline,
                        flag = server.flag,
                        labels = server.labels,
                        isVerified = server.isVerified,
                        details = server.details,
                        isFavourite = server.isFavourite,
                        onClick = { server.id?.let(onServerSelected) },
                    )
                }
            }

            else -> PickerMessage(
                message = stringResource(SharedRes.strings.raid_search_server_info),
            )
        }
    }
}

@Composable
private fun ServerPlayerSelectionContent(
    state: RaidFormState,
    onChangeServer: () -> Unit,
    onPlayerFilterChange: (String) -> Unit,
    onTogglePlayer: (String) -> Unit,
    onManualFallback: () -> Unit,
    onRetryRoster: () -> Unit,
) {
    val server = state.selectedServer ?: return
    val filterState = rememberPickerTextFieldState(state.serverPlayerFilter, onPlayerFilterChange)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.medium, end = spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(SharedRes.strings.raid_select_players),
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            AppTextButton(
                onClick = onChangeServer,
                enabled = !state.isAddingServerPlayers,
            ) {
                Text(stringResource(SharedRes.strings.raid_change_server))
            }
        }
        Text(
            text = server.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = spacing.medium),
        )
        if (state.serverPlayers.isNotEmpty()) {
            AppTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium, vertical = spacing.small),
                textFieldState = filterState,
                labelText = stringResource(SharedRes.strings.raid_filter_players),
                placeholderText = stringResource(SharedRes.strings.search),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                lineLimits = TextFieldLineLimits.SingleLine,
                maxLength = ServerPlayerFilterMaxLength,
            )
        }

        when {
            state.serverPlayersLoading -> PickerList {
                items(
                    count = RosterShimmerCount,
                    key = { index -> "roster-shimmer-$index" },
                    contentType = { "shimmer" },
                ) { PlayerRowShimmer() }
            }

            state.serverRosterAvailability == ServerPlayerRosterAvailability.PRIVATE -> {
                RosterFallback(
                    message = stringResource(
                        SharedRes.strings.raid_server_roster_private
                    ),
                    onManualFallback = onManualFallback,
                )
            }

            state.serverRosterAvailability == ServerPlayerRosterAvailability.UNAVAILABLE -> {
                // One UNAVAILABLE used to cover everything from "this server has no
                // query port and never will" to "the request timed out", and told
                // every one of them "unavailable right now" with no way to retry.
                when (state.serverRosterReason) {
                    ServerPlayerRosterReason.NOT_QUERYABLE -> RosterFallback(
                        message = stringResource(
                            SharedRes.strings.raid_server_roster_not_queryable
                        ),
                        onManualFallback = onManualFallback,
                        // Permanent: a retry cannot change the answer.
                        onRetry = null,
                    )
                    ServerPlayerRosterReason.SERVER_SILENT -> RosterFallback(
                        message = stringResource(
                            SharedRes.strings.raid_server_roster_silent
                        ),
                        onManualFallback = onManualFallback,
                        onRetry = onRetryRoster,
                    )
                    // null == a server predating `reason`, or a rolled-back one.
                    ServerPlayerRosterReason.TEMPORARILY_UNAVAILABLE, null -> RosterFallback(
                        message = stringResource(
                            SharedRes.strings.raid_server_roster_unavailable
                        ),
                        onManualFallback = onManualFallback,
                        onRetry = onRetryRoster,
                    )
                }
            }

            state.serverPlayers.isEmpty() -> {
                RosterFallback(
                    message = stringResource(SharedRes.strings.raid_no_current_players),
                    onManualFallback = onManualFallback,
                )
            }

            else -> PickerList {
                // The native roster (A2S) never carries Steam IDs — matching by name is the
                // normal path now, not an anomaly worth a permanent banner. PARTIAL without
                // truncation only occurs on the legacy fallback this message describes.
                if (
                    state.serverRosterAvailability == ServerPlayerRosterAvailability.PARTIAL &&
                    !state.serverRosterTruncated
                ) {
                    item(contentType = "banner") {
                        PickerInfoBanner(
                            text = stringResource(
                                SharedRes.strings.raid_server_roster_partial
                            )
                        )
                    }
                }
                if (state.serverRosterTruncated) {
                    item(contentType = "banner") {
                        PickerInfoBanner(
                            text = stringResource(
                                SharedRes.strings.raid_server_roster_truncated,
                                state.serverPlayers.size,
                            )
                        )
                    }
                }
                if (state.visibleServerPlayers.isEmpty()) {
                    item(contentType = "banner") {
                        PickerInfoBanner(
                            text = stringResource(
                                SharedRes.strings.raid_no_players_found
                            )
                        )
                    }
                }
                items(
                    items = state.visibleServerPlayers,
                    key = { player -> player.sourcePlayerId },
                    contentType = { "player" },
                ) { player ->
                    ServerPlayerListItem(
                        player = player,
                        selected = player.sourcePlayerId in state.selectedServerPlayerIds,
                        alreadyAdded = player.steamId?.let { it in state.steamIds } == true,
                        enabled = !state.isAddingServerPlayers,
                        onClick = { onTogglePlayer(player.sourcePlayerId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RosterFallback(
    message: String,
    onManualFallback: () -> Unit,
    /** Null when retrying provably cannot help, so no dead affordance is offered. */
    onRetry: (() -> Unit)? = null,
) {
    PickerMessage(
        message = message,
        // Sends the user to the tab that can still find the player, so the label names it.
        // Stays the PRIMARY action on every branch: the manual escape always works,
        // whereas a retry only sometimes does.
        actionLabel = stringResource(SharedRes.strings.raid_picker_manual),
        onAction = onManualFallback,
        secondaryActionLabel = onRetry?.let {
            stringResource(SharedRes.strings.raid_server_roster_retry)
        },
        onSecondaryAction = onRetry,
    )
}

@Composable
private fun ServerPlayerListItem(
    player: ServerPlayerCandidate,
    selected: Boolean,
    alreadyAdded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val checked = selected || alreadyAdded
    val rowEnabled = enabled && !alreadyAdded
    val stateDescription = stringResource(
        if (checked) SharedRes.strings.enabled
        else SharedRes.strings.disabled
    )
    AppListItem(
        onClick = onClick,
        enabled = rowEnabled,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
                this.stateDescription = stateDescription
            },
        colors = playerRowColors(checked = checked, alreadyAdded = alreadyAdded),
        leadingContent = {
            // Avatar arrives as a cache-only enrichment from the backend — most entries
            // fall back to the placeholder icon, matching the manual-search rows' look.
            Box(
                modifier = Modifier
                    .size(PlayerAvatarSize)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (player.avatar.isNullOrBlank()) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(PlayerIconSize),
                    )
                } else {
                    SubcomposeAsyncImage(
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        model = rememberImageRequest(player.avatar),
                        contentDescription = null,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .shimmer(),
                            )
                        },
                    )
                }
            }
        },
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = rowEnabled,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                Text(
                    text = player.steamId ?: stringResource(
                        SharedRes.strings.raid_match_by_name
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (alreadyAdded) {
                    Text(
                        text = stringResource(SharedRes.strings.raid_already_added),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
    ) {
        Text(
            text = player.displayName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ManualPlayerPickerContent(
    state: RaidFormState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleUser: (String) -> Unit,
) {
    val queryState = rememberPickerTextFieldState(state.searchQuery, onQueryChange)

    Column(modifier = Modifier.fillMaxSize()) {
        AppTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.medium, vertical = spacing.small),
            textFieldState = queryState,
            labelText = stringResource(SharedRes.strings.raid_players),
            placeholderText = stringResource(
                SharedRes.strings.enter_steam_id_or_name
            ),
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Search,
            onSubmit = onSearch,
            requestFocus = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            maxLength = ManualQueryMaxLength,
            supportingText = stringResource(
                SharedRes.strings.search_players_info
            ),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (queryState.text.isNotEmpty()) {
                        IconButton(
                            onClick = { queryState.setTextAndPlaceCursorAtEnd("") },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(
                                    SharedRes.strings.clear
                                ),
                            )
                        }
                    }
                    IconButton(
                        onClick = onSearch,
                        enabled = queryState.text.isNotBlank() && !state.searchLoading,
                    ) {
                        if (state.searchLoading) {
                            LoadingIndicator(modifier = Modifier.size(PlayerIconSize))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(
                                    SharedRes.strings.search
                                ),
                            )
                        }
                    }
                }
            },
        )

        when {
            state.searchLoading -> PickerList {
                items(
                    count = ManualShimmerCount,
                    key = { index -> "manual-shimmer-$index" },
                    contentType = { "shimmer" },
                ) { PlayerRowShimmer() }
            }

            state.visibleFoundUsers.isNotEmpty() -> {
                // Resolved here: the LazyListScope lambda below is not a composable scope.
                val banner = manualStatusBanner(state)
                PickerList {
                    if (banner != null) {
                        item(contentType = "banner") { PickerInfoBanner(text = banner) }
                    }
                    items(
                        items = state.visibleFoundUsers,
                        key = { user -> user.steamId },
                        contentType = { "user" },
                    ) { user ->
                        SteamUserListItem(
                            user = user,
                            selected = user.steamId in state.selectedFoundIds,
                            alreadyAdded = user.steamId in state.steamIds,
                            onClick = { onToggleUser(user.steamId) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }

            state.searchNotFound -> PickerMessage(
                message = stringResource(SharedRes.strings.raid_no_players_found),
            )

            state.searchUnavailable -> PickerMessage(
                message = stringResource(SharedRes.strings.error_service_unavailable),
                actionLabel = stringResource(SharedRes.strings.search),
                onAction = onSearch,
            )

            state.searchError -> PickerMessage(
                message = stringResource(SharedRes.strings.error_oops),
                actionLabel = stringResource(SharedRes.strings.search),
                onAction = onSearch,
            )

            else -> PickerMessage(
                message = stringResource(SharedRes.strings.search_players_info),
            )
        }
    }
}

@Composable
private fun manualStatusBanner(state: RaidFormState): String? = when {
    state.searchNotFound -> stringResource(SharedRes.strings.raid_no_players_found)
    state.searchUnavailable ->
        stringResource(SharedRes.strings.error_service_unavailable)

    state.searchError -> stringResource(SharedRes.strings.error_oops)
    state.searchAmbiguous ->
        stringResource(SharedRes.strings.raid_select_matching_profile)

    else -> null
}

/**
 * Rosters run to 100 rows, so the list recycles. [key] and [contentType] are set on every
 * `items` call to keep reuse working across the mixed banner/row content.
 */
@Composable
private fun PickerList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        // No imePadding here: the footer below sits in the same Column and
        // already lifts above the keyboard. Nothing between them consumes the
        // IME inset, so applying it in both places cost the list a full
        // keyboard height on top of the footer's - with the search field
        // auto-focused, typing a name left roughly one visible result.
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = spacing.medium,
            vertical = spacing.small,
        ),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        content = content,
    )
}

@Composable
private fun SteamUserListItem(
    user: SteamUser,
    selected: Boolean,
    alreadyAdded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val checked = selected || alreadyAdded
    val rowEnabled = !alreadyAdded
    val stateDescription = stringResource(
        if (checked) SharedRes.strings.enabled
        else SharedRes.strings.disabled
    )
    AppListItem(
        onClick = onClick,
        enabled = rowEnabled,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
                this.stateDescription = stateDescription
            },
        colors = playerRowColors(checked = checked, alreadyAdded = alreadyAdded),
        leadingContent = { SteamUserAvatar(user = user) },
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = rowEnabled,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                Text(
                    text = user.steamId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (alreadyAdded) {
                    Text(
                        text = stringResource(SharedRes.strings.raid_already_added),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = personaStateLabel(user.personaState),
                        style = MaterialTheme.typography.bodySmall,
                        color = playerStateColor(
                            state = user.personaState,
                            picked = selected,
                            scheme = MaterialTheme.colorScheme,
                            palette = personaColors(),
                        ),
                    )
                }
            }
        },
    ) {
        Text(
            text = user.personaName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SteamUserAvatar(user: SteamUser) {
    Box(
        modifier = Modifier
            .size(PlayerAvatarSize)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (user.avatar.isBlank()) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                modifier = Modifier.size(PlayerIconSize),
            )
        } else {
            SubcomposeAsyncImage(
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                model = rememberImageRequest(user.avatar),
                contentDescription = null,
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmer(),
                    )
                },
            )
        }
    }
}

/**
 * A player's row. One already on the raid is disabled only because there is nothing left to pick,
 * so it is not dimmed: its name is what the user came to check.
 */
@Composable
internal fun playerRowColors(checked: Boolean, alreadyAdded: Boolean): ListItemColors {
    val colors = AppListItemDefaults.colors(
        containerColor = if (checked) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
    )
    return if (alreadyAdded) {
        with(AppListItemDefaults) { colors.withoutDisabledDimming() }
    } else {
        colors
    }
}

/**
 * What a Steam state is written in on a player's row. The state's own colour reads on the plain
 * row only; on the tint of a picked one the label is written like the line above it.
 */
internal fun playerStateColor(
    state: Int,
    picked: Boolean,
    scheme: ColorScheme,
    palette: PersonaColors,
): Color = if (picked) {
    scheme.onSurfaceVariant
} else {
    personaStateColor(state, palette, unknownColor = scheme.onSurfaceVariant)
}

@Composable
private fun PlayerRowShimmer() {
    AppListItem(
        onClick = { },
        enabled = false,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        // The colour of the rows it stands in for.
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(PlayerAvatarSize)
                    .clip(MaterialTheme.shapes.small)
                    .shimmer(),
            )
        },
        supportingContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(ShimmerLineHeight)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer(),
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .height(ShimmerTitleHeight)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer(),
        )
    }
}

@Composable
private fun personaStateLabel(state: Int): String = when (state) {
    0 -> stringResource(SharedRes.strings.offline)
    1 -> stringResource(SharedRes.strings.online)
    2 -> stringResource(SharedRes.strings.busy)
    3 -> stringResource(SharedRes.strings.away)
    4 -> stringResource(SharedRes.strings.snooze)
    5 -> stringResource(SharedRes.strings.looking_to_trade)
    6 -> stringResource(SharedRes.strings.looking_to_play)
    else -> stringResource(SharedRes.strings.unknown)
}

@Composable
private fun PickerMessage(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.large),
        verticalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            // Every status this sheet reports - no players found, service
            // unavailable, search failed - swaps in here while focus is still in
            // the search field, so it is spoken rather than only drawn.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (actionLabel != null && onAction != null) {
            AppFilledButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            AppTextButton(onClick = onSecondaryAction) {
                Text(secondaryActionLabel)
            }
        }
    }
}

@Composable
private fun PickerInfoBanner(text: String) {
    // Deliberately not secondaryContainer: that colour means "selected row" in this sheet.
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(spacing.medium),
        )
    }
}

@Composable
private fun PlayerPickerFooter(
    selectedCount: Int,
    isAdding: Boolean,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // union, not both: the IME inset already includes the navigation
                // bar when the keyboard is up, so chaining the two lifted the
                // buttons a nav-bar height above the keyboard.
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = spacing.large, vertical = spacing.small),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppOutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            ) {
                Text(stringResource(SharedRes.strings.cancel))
            }
            AppFilledButton(
                modifier = Modifier.weight(1f),
                onClick = onAdd,
                enabled = selectedCount > 0,
                isLoading = isAdding,
            ) {
                Text(
                    text = stringResource(
                        SharedRes.strings.raid_add_selected_players,
                        selectedCount,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Two-way bridge between a [TextFieldState] and the ViewModel. Only adopts an incoming value
 * that the field did not itself produce — echoing every round trip back into the field drops
 * characters when the user types faster than state propagates.
 */
@Composable
private fun rememberPickerTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val lastEmitted = remember { mutableStateOf(value) }
    // The effect is keyed on the never-changing state instance, so without this the collector
    // would call the onValueChange captured on first composition forever.
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { text ->
                lastEmitted.value = text
                currentOnValueChange(text)
            }
    }
    LaunchedEffect(value) {
        if (value != lastEmitted.value) {
            lastEmitted.value = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}

private const val ServerQueryMaxLength = 100
private const val ServerPlayerFilterMaxLength = 100
private const val ManualQueryMaxLength = 200
private const val ServerShimmerCount = 5
private const val RosterShimmerCount = 6
private const val ManualShimmerCount = 3
private val PlayerAvatarSize = 48.dp
private val PlayerIconSize = 24.dp
private val ShimmerLineHeight = 12.dp
private val ShimmerTitleHeight = 16.dp
