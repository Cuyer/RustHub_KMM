package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.blueprint_wipe
import pl.cuyer.rusthub.collapse
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.community
import pl.cuyer.rusthub.console_join_hint
import pl.cuyer.rusthub.console_no_longer_listed
import pl.cuyer.rusthub.console_source_note
import pl.cuyer.rusthub.copy_name
import pl.cuyer.rusthub.difficulty
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.expand
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.gather_rate
import pl.cuyer.rusthub.general_info
import pl.cuyer.rusthub.last_wipe
import pl.cuyer.rusthub.next_wipe
import pl.cuyer.rusthub.loot_rate
import pl.cuyer.rusthub.map
import pl.cuyer.rusthub.map_size
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.platform
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerDetailsAction
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerDetailsState
import pl.cuyer.rusthub.presentation.features.console.ConsoleMonumentRowUi
import pl.cuyer.rusthub.presentation.features.console.consoleMonumentRows
import pl.cuyer.rusthub.presentation.features.server.ServerDetailCellUi
import pl.cuyer.rusthub.presentation.features.server.ServerWipeHeroUi
import pl.cuyer.rusthub.presentation.model.formatConsoleLastWipe
import pl.cuyer.rusthub.presentation.model.formatWipeCountdown
import pl.cuyer.rusthub.presentation.model.isConsoleServerNoLongerListed
import pl.cuyer.rusthub.pve
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.region
import pl.cuyer.rusthub.seed
import pl.cuyer.rusthub.server_type
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.share
import pl.cuyer.rusthub.slots
import pl.cuyer.rusthub.stack_rate
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppGroupedRow
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.DetailsOfflineBanner
import pl.cuyer.rusthub.ui.designsystem.LabelRow
import pl.cuyer.rusthub.ui.designsystem.ListStateMessage
import pl.cuyer.rusthub.ui.designsystem.SettingsGroupDefaults
import pl.cuyer.rusthub.ui.designsystem.SettingsRowPosition
import pl.cuyer.rusthub.ui.designsystem.ServerDetailsShimmer
import pl.cuyer.rusthub.ui.designsystem.ServerFollowToggle
import pl.cuyer.rusthub.ui.designsystem.ServerMetricGrid
import pl.cuyer.rusthub.ui.designsystem.ServerSectionCard
import pl.cuyer.rusthub.ui.designsystem.ServerWipeHero
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.riseIn
import pl.cuyer.rusthub.ui.designsystem.serverMetricColumnCount
import pl.cuyer.rusthub.ui.designsystem.settingsRowPosition
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.formatLocalDateTime
import pl.cuyer.rusthub.wipe_schedule
import kotlin.time.Clock

/**
 * The console counterpart of PC server details: the same top bar, wipe hero and section cards,
 * filled with what Double Eleven publishes. No map image (nobody renders console seeds), no
 * address (D11 publishes none), so share and copy carry the name players search for.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleServerDetailsScreen(
    state: State<ConsoleServerDetailsState>,
    onAction: (ConsoleServerDetailsAction) -> Unit,
    onNavigateUp: () -> Unit,
) {
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The bar's connection rides on the content inside the pull box, never on the
    // Scaffold: see AppPullToRefreshBox for why the order decides which gesture wins.
    val appBarNestedScroll = remember(scrollBehavior) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    }
    val serverName by remember(state) { derivedStateOf { state.value.server?.name ?: state.value.serverName } }
    val isFollowing by remember(state) { derivedStateOf { state.value.isFollowing } }
    val hasServer by remember(state) { derivedStateOf { state.value.server != null } }
    val wipeAlertPrompt by remember(state) { derivedStateOf { state.value.wipeAlertPrompt } }

    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    val automatedRun = isAutomatedRun()
    LaunchedEffect(wipeAlertPrompt, automatedRun) {
        if (automatedRun && wipeAlertPrompt != null) {
            onAction(ConsoleServerDetailsAction.OnDismissWipeAlertPrompt)
        }
    }
    if (!automatedRun) {
        wipeAlertPrompt?.let { prompt ->
            WipeAlertPromptSheet(
                serverName = prompt.serverName,
                onAllow = { onAction(ConsoleServerDetailsAction.OnAcceptWipeAlertPrompt) },
                onNotNow = { onAction(ConsoleServerDetailsAction.OnDismissWipeAlertPrompt) },
            )
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            ConsoleServerDetailsTopBar(
                serverName = serverName,
                showActions = hasServer,
                isFollowing = isFollowing,
                onNavigateUp = onNavigateUp,
                onToggleFollow = { onAction(ConsoleServerDetailsAction.OnToggleFollow) },
                onShare = { onAction(ConsoleServerDetailsAction.OnShare) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        ConsoleServerDetailsBody(
            state = state,
            onAction = onAction,
            innerPadding = innerPadding,
            appBarNestedScroll = appBarNestedScroll,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConsoleServerDetailsTopBar(
    serverName: String,
    showActions: Boolean,
    isFollowing: Boolean,
    onNavigateUp: () -> Unit,
    onToggleFollow: () -> Unit,
    onShare: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    AppAdaptiveTopAppBar(
        colors = appTopAppBarColors(),
        title = { Text(text = serverName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onNavigateUp, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.back),
                )
            }
        },
        actions = {
            // Hidden until the server loads: following or sharing a 404 has nothing to act on.
            if (showActions) {
                ServerFollowToggle(isFollowing = isFollowing, onToggleFollow = onToggleFollow)
                IconButton(onClick = onShare, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(SharedRes.strings.share),
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

private enum class ConsoleDetailsContentState { Content, Loading, Unavailable, Error }

@Composable
private fun ConsoleServerDetailsBody(
    state: State<ConsoleServerDetailsState>,
    onAction: (ConsoleServerDetailsAction) -> Unit,
    innerPadding: PaddingValues,
    appBarNestedScroll: Modifier,
) {
    val server by remember(state) { derivedStateOf { state.value.server } }
    val monumentNames by remember(state) { derivedStateOf { state.value.monumentNames } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val contentState by remember(state) {
        derivedStateOf {
            val value = state.value
            when {
                value.server != null -> ConsoleDetailsContentState.Content
                value.isLoading -> ConsoleDetailsContentState.Loading
                value.isUnavailable -> ConsoleDetailsContentState.Unavailable
                else -> ConsoleDetailsContentState.Error
            }
        }
    }
    Column(
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize(),
    ) {
        // Offline, the page is the cached row: the strip says why it may be stale.
        DetailsOfflineBanner(isVisible = !isConnected)
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ConsoleServerDetailsContentTransition",
        ) { target ->
            when (target) {
                ConsoleDetailsContentState.Content -> AppPullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { onAction(ConsoleServerDetailsAction.OnRefresh) },
                    modifier = Modifier.fillMaxSize(),
                    appBarNestedScroll = appBarNestedScroll,
                ) {
                    server?.let { shown ->
                        ConsoleServerDetailsContent(
                            server = shown,
                            monumentNames = monumentNames,
                            onAction = onAction,
                        )
                    }
                }
                ConsoleDetailsContentState.Loading -> ServerDetailsShimmer(modifier = Modifier.fillMaxSize())
                // D11 can list a dropped server again, so the way back is the same retry.
                ConsoleDetailsContentState.Unavailable -> ConsoleDetailsMessage(
                    message = stringResource(SharedRes.strings.console_no_longer_listed),
                    onRetry = { onAction(ConsoleServerDetailsAction.OnRetry) },
                )
                ConsoleDetailsContentState.Error -> ConsoleDetailsMessage(
                    message = stringResource(SharedRes.strings.error_oops),
                    onRetry = { onAction(ConsoleServerDetailsAction.OnRetry) },
                )
            }
        }
    }
}

@Composable
private fun ConsoleDetailsMessage(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = spacing.xmedium),
        contentAlignment = Alignment.Center,
    ) {
        ListStateMessage(
            icon = "(×_×)",
            message = message,
            actionLabel = stringResource(SharedRes.strings.refresh),
            onAction = onRetry,
        )
    }
}

@Composable
private fun ConsoleServerDetailsContent(
    server: ConsoleServer,
    monumentNames: Map<String, String>,
    onAction: (ConsoleServerDetailsAction) -> Unit,
) {
    val strings = koinInject<StringProvider>()
    val now = remember(server) { Clock.System.now() }
    val hero = consoleWipeHero(server, strings, now)
    val generalCells = consoleGeneralCells(server, strings, now)
    val settingsCells = consoleSettingsCells(server)
    val mapCells = consoleMapCells(server)
    val monumentRows = remember(server.monuments, monumentNames) {
        consoleMonumentRows(server.monuments, monumentNames).toImmutableList()
    }
    // The listing's own tags are codes already turned into the cells above; whatever is
    // left was set by the server's owner.
    val ownerTags = remember(server.tags) {
        server.tags
            .filterNot { it.startsWith("d11_") || it.startsWith("server.tag.") || it == "Official" }
            .toImmutableList()
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = serverMetricColumnCount(availableWidth = maxWidth)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .riseIn()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
        ) {
            // A followed server stays stored after D11 drops it, so its page outlives the
            // listing; the banner says why its facts stopped changing.
            if (isConsoleServerNoLongerListed(server.lastSeenAt, now)) {
                Text(
                    text = stringResource(SharedRes.strings.console_no_longer_listed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.medium)
                        .padding(spacing.medium),
                )
            }
            ServerWipeHero(hero = hero)
            ServerSectionCard(title = stringResource(SharedRes.strings.general_info), modifier = Modifier.fillMaxWidth()) {
                ServerMetricGrid(
                    cells = generalCells,
                    columnCount = columnCount,
                    modifier = Modifier.padding(horizontal = spacing.xmedium),
                )
                if (ownerTags.isNotEmpty()) {
                    LabelRow(labels = ownerTags, modifier = Modifier.padding(horizontal = spacing.xmedium))
                }
            }
            if (settingsCells.isNotEmpty()) {
                ServerSectionCard(title = stringResource(SharedRes.strings.settings), modifier = Modifier.fillMaxWidth()) {
                    ServerMetricGrid(
                        cells = settingsCells,
                        columnCount = columnCount,
                        modifier = Modifier.padding(horizontal = spacing.xmedium),
                    )
                }
            }
            if (mapCells.isNotEmpty()) {
                ServerSectionCard(title = stringResource(SharedRes.strings.map), modifier = Modifier.fillMaxWidth()) {
                    ServerMetricGrid(
                        cells = mapCells,
                        columnCount = columnCount,
                        modifier = Modifier.padding(horizontal = spacing.xmedium),
                    )
                }
            }
            if (monumentRows.isNotEmpty()) {
                ConsoleMonumentsGroup(
                    hashId = server.hashId,
                    rows = monumentRows,
                    onMonumentClick = { slug -> onAction(ConsoleServerDetailsAction.OnMonumentClick(slug)) },
                )
            }
            AppFilledButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(ConsoleServerDetailsAction.OnCopyName) },
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(SharedRes.strings.copy_name))
            }
            ConsoleFootnote(stringResource(SharedRes.strings.console_join_hint))
            ConsoleFootnote(stringResource(SharedRes.strings.console_source_note))
        }
    }
}

/**
 * The monuments as one grouped container built from Settings' rows: a header that folds the
 * list away, then one row per monument, A to Z. Not a [pl.cuyer.rusthub.ui.designsystem.SettingsGroup]:
 * its heading would repeat the header row.
 */
@Composable
private fun ConsoleMonumentsGroup(
    hashId: String,
    rows: ImmutableList<ConsoleMonumentRowUi>,
    onMonumentClick: (String) -> Unit,
) {
    // Collapsed by default: dozens of names pushed Copy name and the join hint below the
    // fold. Saveable per server, so it survives rotation and a return from a monument.
    var expanded by rememberSaveable(hashId) { mutableStateOf(false) }
    // The listing counts a monument once per copy on the map, as the ×N labels do.
    val total = remember(rows) { rows.sumOf { it.count } }
    val stateText = stringResource(if (expanded) SharedRes.strings.expanded else SharedRes.strings.collapsed)
    val toggleLabel = stringResource(if (expanded) SharedRes.strings.collapse else SharedRes.strings.expand)
    val toggle = { expanded = !expanded }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SettingsGroupDefaults.containerShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SettingsGroupDefaults.RowGap)) {
            AppGroupedRow(
                position = if (expanded) SettingsRowPosition.FIRST else SettingsRowPosition.ONLY,
                text = stringResource(SharedRes.strings.monuments),
                label = total.toString(),
                onClick = toggle,
                trailingIcon = { AppExpandCollapseChevron(expanded = expanded, contentDescription = null) },
                modifier = Modifier.semantics {
                    role = Role.Button
                    stateDescription = stateText
                    onClick(label = toggleLabel) {
                        toggle()
                        true
                    }
                },
            )
            AppExpandableContent(expanded = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(SettingsGroupDefaults.RowGap)) {
                    rows.forEachIndexed { index, row ->
                        key(row.slug) {
                            AppGroupedRow(
                                // The header is the group's first row, so the last monument
                                // closes the container.
                                position = settingsRowPosition(index + 1, rows.size + 1),
                                text = row.name,
                                label = if (row.count > 1) "×${row.count}" else null,
                                onClick = { onMonumentClick(row.slug) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleFootnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun consoleWipeHero(server: ConsoleServer, strings: StringProvider, now: kotlin.time.Instant): ServerWipeHeroUi {
    val lastWipeLabel = stringResource(SharedRes.strings.last_wipe)
    val nextWipeLabel = stringResource(SharedRes.strings.next_wipe)
    val scheduleLabel = stringResource(SharedRes.strings.wipe_schedule)
    val blueprintLabel = stringResource(SharedRes.strings.blueprint_wipe)
    val schedule = server.wipeSchedule?.label()
    val blueprint = server.blueprintWipeSchedule?.label()
    // A live forecast leads, as PC's hero does; the last wipe then moves to the general cells.
    val nextWipeAt = server.nextWipeAt
    return ServerWipeHeroUi(
        wipeLabel = if (nextWipeAt != null) nextWipeLabel else lastWipeLabel,
        wipeValue = if (nextWipeAt != null) {
            formatWipeCountdown(nextWipeAt, strings)
        } else {
            formatConsoleLastWipe(server.lastWipeAt, now, strings)
        },
        wipeDate = (nextWipeAt ?: server.lastWipeAt)
            ?.let { formatLocalDateTime(it.toLocalDateTime(TimeZone.currentSystemDefault())) },
        // The right half carries the cadence. Only officials publish one; a server with
        // just a blueprint cadence still shows it rather than an empty half.
        playersLabel = if (schedule != null || blueprint == null) scheduleLabel else blueprintLabel,
        playersValue = schedule ?: blueprint,
        statusLabel = if (schedule != null && blueprint != null) "$blueprintLabel: $blueprint" else null,
        cycleLabel = scheduleLabel,
    )
}

@Composable
private fun consoleGeneralCells(
    server: ConsoleServer,
    strings: StringProvider,
    now: kotlin.time.Instant,
): ImmutableList<ServerDetailCellUi> {
    val type = buildList {
        add(stringResource(if (server.official) SharedRes.strings.official else SharedRes.strings.community))
        if (server.pve) add(stringResource(SharedRes.strings.pve))
    }.joinToString(" · ")
    return buildList {
        server.region?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.region), it.label())) }
        add(ServerDetailCellUi(stringResource(SharedRes.strings.platform), server.platform.label()))
        add(ServerDetailCellUi(stringResource(SharedRes.strings.server_type), type))
        server.maxPlayers?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.slots), it.toString())) }
        server.teamLimit?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.team_limit), teamLimitLabel(it))) }
        server.difficulty?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.difficulty), it.name)) }
        // The hero shows the forecast then, so the last wipe is kept here.
        if (server.nextWipeAt != null && server.lastWipeAt != null) {
            add(
                ServerDetailCellUi(
                    stringResource(SharedRes.strings.last_wipe),
                    formatConsoleLastWipe(server.lastWipeAt, now, strings),
                ),
            )
        }
    }.toImmutableList()
}

@Composable
private fun consoleSettingsCells(server: ConsoleServer): ImmutableList<ServerDetailCellUi> = buildList {
    server.gatherRate?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.gather_rate), it.rateLabel())) }
    server.lootRate?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.loot_rate), it.rateLabel())) }
    server.stackRate?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.stack_rate), it.rateLabel())) }
}.toImmutableList()

@Composable
private fun consoleMapCells(server: ConsoleServer): ImmutableList<ServerDetailCellUi> = buildList {
    server.worldSize?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.map_size), it.toString())) }
    server.seed?.let { add(ServerDetailCellUi(stringResource(SharedRes.strings.seed), it.toString())) }
    // No monument count here: the monuments group's header carries it.
}.toImmutableList()
