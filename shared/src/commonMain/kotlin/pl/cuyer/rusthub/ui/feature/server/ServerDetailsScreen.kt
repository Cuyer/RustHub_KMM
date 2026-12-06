package pl.cuyer.rusthub.ui.feature.server

import pl.cuyer.rusthub.ui.designsystem.serverMetricColumnCount
import pl.cuyer.rusthub.ui.designsystem.ServerWipeHero
import pl.cuyer.rusthub.ui.designsystem.ServerSectionCard
import pl.cuyer.rusthub.ui.designsystem.ServerSectionHeader
import pl.cuyer.rusthub.ui.designsystem.ServerMetricGrid
import pl.cuyer.rusthub.ui.designsystem.ServerLink
import pl.cuyer.rusthub.domain.model.ServerStatus
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import androidx.compose.runtime.LaunchedEffect
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.error_fetching_server_data
import pl.cuyer.rusthub.error_image_emote
import pl.cuyer.rusthub.icon_to_copy_ip_address
import pl.cuyer.rusthub.ip
import pl.cuyer.rusthub.no_connection
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.other_options
import pl.cuyer.rusthub.players
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.rust_map_image
import pl.cuyer.rusthub.server_header_image
import pl.cuyer.rusthub.share
import pl.cuyer.rusthub.ui.designsystem.AppFigure
import pl.cuyer.rusthub.ui.designsystem.figureAutoSize
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppMetricCell
import pl.cuyer.rusthub.ui.designsystem.AppMetricGrid
import pl.cuyer.rusthub.ui.designsystem.AppMetricGridDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.MapDialog
import pl.cuyer.rusthub.ui.designsystem.MonumentSectionCard
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.ServerDetailsShimmer
import pl.cuyer.rusthub.ui.designsystem.ServerFollowToggle
import pl.cuyer.rusthub.ui.designsystem.ServerWebsite
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.riseIn
import pl.cuyer.rusthub.ui.designsystem.shimmer
import androidx.compose.animation.AnimatedContent
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.richTextHighlightColor
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.statusOfflineColor
import pl.cuyer.rusthub.ui.theme.statusOnlineColor
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.ui.util.rememberScreenHeightDp
import pl.cuyer.rusthub.domain.model.toImageResource
import pl.cuyer.rusthub.presentation.features.server.ServerDescriptionSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailCellUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailValueTone
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsAction
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsSectionsUi
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsState
import pl.cuyer.rusthub.presentation.features.server.ServerGeneralInfoSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerLinkUi
import pl.cuyer.rusthub.presentation.features.server.ServerMapInfoSectionUi
import pl.cuyer.rusthub.presentation.features.server.ServerWipeHeroUi

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerDetailsScreen(
    onNavigateUp: () -> Unit,
    state: State<ServerDetailsState>,
    onAction: (ServerDetailsAction) -> Unit,
) {
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The bar's connection rides on the content INSIDE the pull box, never on
    // this Scaffold — see [AppPullToRefreshBox] for the consumption-order
    // argument. Remembered so the pull box stays skippable across recompositions.
    val appBarNestedScroll = remember(scrollBehavior) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    }
    val serverName by remember(state) { derivedStateOf { state.value.serverName.orEmpty() } }
    val hasDetails by remember(state) { derivedStateOf { state.value.details != null } }
    val mapImage by remember(state) { derivedStateOf { state.value.details?.mapImage } }
    // The favourite is the source of truth for the merged follow concept; the
    // separate subscription flag is an implementation detail of the alert.
    // The flexible top bar's second row (item and monument details already
    // have one): status and players, the two facts a reader checks first.
    val onlineLabel = stringResource(SharedRes.strings.online)
    val offlineLabel = stringResource(SharedRes.strings.offline)
    val playersLabel = stringResource(SharedRes.strings.players)
    val subtitle by remember(state, onlineLabel, offlineLabel, playersLabel) {
        derivedStateOf {
            val details = state.value.details ?: return@derivedStateOf null
            val status = when (details.serverStatus) {
                ServerStatus.ONLINE -> onlineLabel
                ServerStatus.OFFLINE -> offlineLabel
                null -> null
            }
            val players = details.playerCount?.let { count ->
                val capacity = details.serverCapacity
                if (capacity != null) "$count/$capacity $playersLabel" else "$count $playersLabel"
            }
            listOfNotNull(status, players).joinToString(" \u00b7 ").ifEmpty { null }
        }
    }
    val isFollowing by remember(state) {
        derivedStateOf { state.value.details?.isFavorite == true }
    }
    val sections by remember(state) { derivedStateOf { state.value.sections } }
    val isLoading by remember(state) { derivedStateOf { state.value.isLoading } }
    val wipeAlertPrompt by remember(state) { derivedStateOf { state.value.wipeAlertPrompt } }
    val showMap by remember(state) { derivedStateOf { state.value.showMap } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }

    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    // A screenshot or profile run must never stall on a sheet: answered as
    // "Not now" the moment it would appear, which also records it as asked.
    val automatedRun = isAutomatedRun()
    LaunchedEffect(wipeAlertPrompt, automatedRun) {
        if (automatedRun && wipeAlertPrompt != null) {
            onAction(ServerDetailsAction.OnDismissWipeAlertPrompt)
        }
    }
    if (!automatedRun) {
        wipeAlertPrompt?.let { prompt ->
            WipeAlertPromptSheet(
                serverName = prompt.serverName,
                onAllow = { onAction(ServerDetailsAction.OnAcceptWipeAlertPrompt) },
                onNotNow = { onAction(ServerDetailsAction.OnDismissWipeAlertPrompt) },
            )
        }
    }

    mapImage?.let { mapUrl ->
        if (showMap) {
            MapDialog(
                imageUrl = mapUrl,
                contentDescription = stringResource(SharedRes.strings.rust_map_image),
            ) {
                onAction(ServerDetailsAction.OnDismissMap)
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.testTag(TestTags.SERVER_DETAILS_ROOT),
        topBar = {
            ServerDetailsTopBar(
                serverName = serverName,
                subtitle = subtitle,
                isFollowing = isFollowing,
                onNavigateUp = onNavigateUp,
                onToggleFollow = { onAction(ServerDetailsAction.OnToggleFollow) },
                onShare = { onAction(ServerDetailsAction.OnShare) },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        ServerDetailsContent(
            innerPadding = innerPadding,
            appBarNestedScroll = appBarNestedScroll,
            hasDetails = hasDetails,
            isLoading = isLoading,
            onRefresh = { onAction(ServerDetailsAction.OnRefresh) },
            sections = sections,
            isConnected = isConnected,
            onSaveToClipboard = {
                onAction(ServerDetailsAction.OnSaveToClipboard(it))
            },
            onShowMap = { onAction(ServerDetailsAction.OnShowMap) },
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun ServerDetailsTopBar(
    serverName: String,
    subtitle: String?,
    isFollowing: Boolean,
    onNavigateUp: () -> Unit,
    onToggleFollow: () -> Unit,
    onShare: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior
) {
    AppAdaptiveTopAppBar(
        colors = appTopAppBarColors(),
        title = {
            Text(
                text = serverName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = subtitle?.let { text ->
            {
                Text(
                    text = text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onNavigateUp,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.back)
                )
            }
        },
        actions = {
            // Out of the overflow: following is the action this screen exists to offer after
            // reading, and buried behind MoreVert it cost two taps and showed its own state
            // nowhere once the menu closed. The bar now carries the same control the list rows do.
            ServerFollowToggle(
                isFollowing = isFollowing,
                onToggleFollow = onToggleFollow
            )
            ServerDetailsMoreActions(onShare = onShare)
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun ServerDetailsMoreActions(
    onShare: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "server-more-actions-rotation",
    )
    IconButton(
        onClick = { expanded = !expanded },
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            // No explicit tint: the bar is themed with appTopAppBarColors(), so the
            // overflow icon inherits the same LocalContentColor as the back arrow
            // beside it. It used to be tinted from SearchBarDefaults, an unrelated
            // component's role, which also allocated a whole colors object per
            // recomposition to read one field.
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(SharedRes.strings.other_options),
            modifier = Modifier.graphicsLayer { rotationZ = rotation }
        )
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(SharedRes.strings.share)) },
            onClick = {
                expanded = false
                onShare()
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = stringResource(SharedRes.strings.share)
                )
            }
        )
    }
}

@Composable
private fun ServerDetailsContent(
    innerPadding: PaddingValues,
    appBarNestedScroll: Modifier,
    hasDetails: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    sections: ServerDetailsSectionsUi,
    isConnected: Boolean,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        ServerDetailsOfflineBanner(isVisible = !isConnected)
        // Crossfaded between the skeleton and the page, the way the item and
        // monument details already arrive; the swap used to happen between one
        // frame and the next, with the wipe hero appearing fully formed.
        val contentState = when {
            hasDetails -> ServerDetailsContentState.Content
            isLoading -> ServerDetailsContentState.Loading
            else -> ServerDetailsContentState.Unavailable
        }
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ServerDetailsContentTransition",
        ) { detailsState ->
            when (detailsState) {
                // Pull to refresh on the loaded page too, not only on the error state: a
                // details page is read minutes after it was cached, and OnRefresh was
                // otherwise reachable only by failing to load in the first place.
                ServerDetailsContentState.Content -> AppPullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                    appBarNestedScroll = appBarNestedScroll,
                ) {
                    ServerDetailsListContent(
                        sections = sections,
                        onSaveToClipboard = onSaveToClipboard,
                        onShowMap = onShowMap,
                    )
                }

                ServerDetailsContentState.Loading ->
                    ServerDetailsShimmer(modifier = Modifier.fillMaxSize())

                // Reachable since notification deep links can open a server that
                // was never cached and whose fetch failed. This branch used to
                // render nothing at all, leaving a blank screen.
                ServerDetailsContentState.Unavailable -> ServerDetailsUnavailable(
                    onRefresh = onRefresh,
                    appBarNestedScroll = appBarNestedScroll,
                )
            }
        }
    }
}

private enum class ServerDetailsContentState {
    Content,
    Loading,
    Unavailable,
}

/** Swipe down to retry, matching the item details error/empty states. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerDetailsUnavailable(
    onRefresh: () -> Unit,
    appBarNestedScroll: Modifier,
) {
    val pullToRefreshState = rememberPullToRefreshState()
    AppPullToRefreshBox(
        isRefreshing = false,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        appBarNestedScroll = appBarNestedScroll,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.xmedium),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                Text(
                    // Decorative kaomoji. Without this a screen reader opens the state
                    // with "left parenthesis, multiplication sign, underscore..."
                    // before reaching the message that explains what happened.
                    modifier = Modifier.clearAndSetSemantics {},
                    text = "(×_×)",
                    style = MaterialTheme.typography.displayLargeEmphasized,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(SharedRes.strings.error_fetching_server_data),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                AppFilledButton(onClick = onRefresh) {
                    Text(stringResource(SharedRes.strings.refresh))
                }
            }
        }
    }
}

@Composable
private fun ServerDetailsOfflineBanner(isVisible: Boolean) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ),
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        )
    ) {
        Text(
            textAlign = TextAlign.Center,
            text = stringResource(SharedRes.strings.no_connection),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.xsmall)
                .background(MaterialTheme.colorScheme.secondary)
        )
    }
}

@Composable
private fun ServerDetailsListContent(
    sections: ServerDetailsSectionsUi,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit,
) {
    // One subcomposition for the page instead of one per grid. The three detail
    // grids sit in the same full-width scroll column behind the same insets, so
    // their available width is identical - measuring it three times meant three
    // SubcomposeLayouts re-running content composition on every constraint
    // change, inside a verticalScroll column that is already the whole screen.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = serverMetricColumnCount(availableWidth = maxWidth)
        Column(
            modifier = Modifier
                .fillMaxSize()
                // The page settles into place once, on arrival - the wipe hero
                // is the answer the reader came for, and it lands the way the
                // force-wipe card on the list does.
                .riseIn()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)
        ) {
            sections.wipeHero?.let { ServerWipeHero(hero = it) }
            sections.generalInfo?.let {
                ServerGeneralInfoSection(
                    section = it,
                    columnCount = columnCount,
                    onSaveToClipboard = onSaveToClipboard
                )
            }
            sections.settings?.let {
                ServerSettingsSection(section = it, columnCount = columnCount)
            }
            sections.description?.let { ServerDescriptionSection(section = it) }
            sections.mapInfo?.let {
                ServerMapInfoSection(
                    section = it,
                    columnCount = columnCount,
                    onShowMap = onShowMap
                )
            }
        }
    }
}


@Composable
private fun ServerGeneralInfoSection(
    section: ServerGeneralInfoSectionUi,
    columnCount: Int,
    onSaveToClipboard: (String) -> Unit
) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        section.headerImage?.let {
            // Deliberately unpadded, unlike everything else in the card: the masthead is given
            // the card's full width and clipped by its corner radius rather than floating inside
            // an inset the way an ordinary child would.
            ServerImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewImageHeight(200.dp)),
                model = it,
                contentDescription = stringResource(
                    SharedRes.strings.server_header_image
                )
            )
        }

        ServerMetricGrid(
            cells = section.cells,
            columnCount = columnCount,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        section.ipAddress?.let { ip ->
            ServerIpRow(
                ip = ip,
                onSaveToClipboard = onSaveToClipboard,
                modifier = Modifier.fillMaxWidth()
            )
        }
        section.website?.let {
            ServerLink(
                link = it,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ServerSettingsSection(section: ServerDetailSectionUi, columnCount: Int) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        ServerMetricGrid(
            cells = section.cells,
            columnCount = columnCount,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
    }
}

@Composable
private fun ServerDescriptionSection(section: ServerDescriptionSectionUi) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        HtmlStyledText(
            modifier = Modifier.padding(horizontal = spacing.xmedium),
            html = section.html
        )
    }
}

@Composable
private fun ServerMapInfoSection(
    section: ServerMapInfoSectionUi,
    columnCount: Int,
    onShowMap: () -> Unit
) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        ServerMetricGrid(
            cells = section.cells,
            columnCount = columnCount,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        section.mapUrl?.let {
            ServerLink(
                link = it,
                modifier = Modifier.fillMaxWidth()
            )
        }

        section.mapImage?.let {
            ServerImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewImageHeight(220.dp))
                    .padding(horizontal = spacing.xmedium)
                    .clickable { onShowMap() },
                model = it,
                contentDescription = stringResource(SharedRes.strings.rust_map_image)
            )
        }
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerIpRow(
    ip: String,
    onSaveToClipboard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        modifier = modifier,
        colors = AppListItemDefaults.colors(containerColor = Color.Transparent),
        overlineContent = {
            Text(stringResource(SharedRes.strings.ip))
        },
        trailingContent = {
            IconButton(
                onClick = { onSaveToClipboard(ip) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(
                        SharedRes.strings.icon_to_copy_ip_address
                    )
                )
            }
        },
        content = {
            Text(
                text = ip,
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun ServerImage(
    model: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val imageRequest = rememberImageRequest(model)
    SubcomposeAsyncImage(
        modifier = modifier,
        model = imageRequest,
        contentDescription = contentDescription,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shimmer()
            )
        },
        error = {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(SharedRes.strings.error_image_emote),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
    )
}

// Hoisted out of [parseHtmlToAnnotatedString]: it was a local, so the pattern
// was recompiled on every parse.
private val RichTextTagRegex = Regex("<(/?)([biut])>")

/**
 * A preview image's height, capped against the window.
 *
 * The header and map images were fixed at 200dp and 220dp — tuned for a phone
 * held upright. In landscape the window is around 400dp tall, so the map alone
 * took over half of it before any detail was visible. Capping at a fraction of
 * the window keeps the portrait sizes untouched (the fraction only binds when
 * the window is short) while stopping either image from swallowing a landscape
 * viewport.
 */
@Composable
private fun previewImageHeight(preferred: Dp): Dp =
    minOf(preferred, rememberScreenHeightDp() * MaxPreviewHeightFraction)

private const val MaxPreviewHeightFraction = 0.35f

@Composable
fun HtmlStyledText(html: String, modifier: Modifier = Modifier) {
    val highlightColor = richTextHighlightColor()
    // Server descriptions are multi-kilobyte user HTML and this sits in a
    // verticalScroll column, so an unremembered call re-parsed the whole string
    // whenever anything above it invalidated.
    val text = remember(html, highlightColor) {
        parseHtmlToAnnotatedString(html, highlightColor)
    }
    Text(
        style = MaterialTheme.typography.bodyMedium,
        text = text,
        modifier = modifier
    )
}

/**
 * [highlightColor] is passed in rather than read from the theme because this is
 * not a composable - the `<t>` highlight is theme-dependent and callers resolve
 * it with [richTextHighlightColor].
 */
fun parseHtmlToAnnotatedString(html: String, highlightColor: Color): AnnotatedString {
    val builder = AnnotatedString.Builder()

    // Replace escaped \t or literal tab marker with actual space or tab
    val normalizedHtml = html.replace("\\t", "    ").replace("\t", "    ")

    val tagRegex = RichTextTagRegex
    val tagStack = ArrayDeque<String>()
    var currentIndex = 0

    val matches = tagRegex.findAll(normalizedHtml)
    for (match in matches) {
        val tag = match.groupValues[2]
        val isClosing = match.groupValues[1] == "/"
        val start = match.range.first

        if (start > currentIndex) {
            val text = normalizedHtml.substring(currentIndex, start)
            val startIndex = builder.length
            builder.append(text)
            tagStack.forEach { openTag ->
                when (openTag) {
                    "b" -> builder.addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold),
                        startIndex,
                        builder.length
                    )

                    "i" -> builder.addStyle(
                        SpanStyle(fontStyle = FontStyle.Italic),
                        startIndex,
                        builder.length
                    )

                    "u" -> builder.addStyle(
                        SpanStyle(textDecoration = TextDecoration.Underline),
                        startIndex,
                        builder.length
                    )

                    "t" -> builder.addStyle(
                        SpanStyle(color = highlightColor),
                        startIndex,
                        builder.length
                    )
                }
            }
        }

        if (!isClosing) {
            tagStack.addLast(tag)
        } else {
            tagStack.removeLastOrNull()
        }

        currentIndex = match.range.last + 1
    }

    if (currentIndex < normalizedHtml.length) {
        val text = normalizedHtml.substring(currentIndex)
        val startIndex = builder.length
        builder.append(text)
        tagStack.forEach { openTag ->
            when (openTag) {
                "b" -> builder.addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold),
                    startIndex,
                    builder.length
                )

                "i" -> builder.addStyle(
                    SpanStyle(fontStyle = FontStyle.Italic),
                    startIndex,
                    builder.length
                )

                "u" -> builder.addStyle(
                    SpanStyle(textDecoration = TextDecoration.Underline),
                    startIndex,
                    builder.length
                )

                "t" -> builder.addStyle(
                    SpanStyle(color = highlightColor),
                    startIndex,
                    builder.length
                )
            }
        }
    }

    return builder.toAnnotatedString()
}


@Composable
private fun ServerDetailsPrev() {
    RustHubTheme() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ServerDetailsScreen(
                onNavigateUp = {},
                state = remember { mutableStateOf(ServerDetailsState()) },
                onAction = {},
            )
        }
    }
}
