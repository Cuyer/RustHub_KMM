package pl.cuyer.rusthub.android.feature.server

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.NotificationInfoDialog
import pl.cuyer.rusthub.android.designsystem.ServerWebsite
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RichTextHighlight
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.StatusOffline
import pl.cuyer.rusthub.android.theme.StatusOnline
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.toDrawable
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
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val serverName by remember(state) { derivedStateOf { state.value.serverName.orEmpty() } }
    val hasDetails by remember(state) { derivedStateOf { state.value.details != null } }
    val mapImage by remember(state) { derivedStateOf { state.value.details?.mapImage } }
    val isFavorite by remember(state) {
        derivedStateOf { state.value.details?.isFavorite == true }
    }
    val isSubscribed by remember(state) {
        derivedStateOf { state.value.details?.isSubscribed == true }
    }
    val sections by remember(state) { derivedStateOf { state.value.sections } }
    val isLoading by remember(state) { derivedStateOf { state.value.isLoading } }
    val showNotificationInfo by remember(state) {
        derivedStateOf { state.value.showNotificationInfo }
    }
    val showMap by remember(state) { derivedStateOf { state.value.showMap } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }

    val permissionsController = koinInject<PermissionsController>()
    BindEffect(permissionsController)

    if (showNotificationInfo) {
        NotificationInfoDialog(
            showDialog = true,
            onConfirm = { onAction(ServerDetailsAction.OnSubscribe) },
            onDismiss = { onAction(ServerDetailsAction.OnDismissNotificationInfo) }
        )
    }

    mapImage?.let { mapUrl ->
        if (showMap) {
            MapDialog(
                imageUrl = mapUrl,
                contentDescription = stringResource(SharedRes.strings.rust_map_image.resourceId),
            ) {
                onAction(ServerDetailsAction.OnDismissMap)
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag(TestTags.SERVER_DETAILS_ROOT),
        topBar = {
            ServerDetailsTopBar(
                serverName = serverName,
                isFavorite = isFavorite,
                isSubscribed = isSubscribed,
                onNavigateUp = onNavigateUp,
                onToggleFavourite = { onAction(ServerDetailsAction.OnToggleFavourite) },
                onSubscribe = { onAction(ServerDetailsAction.OnSubscribe) },
                onShare = { onAction(ServerDetailsAction.OnShare) },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        ServerDetailsContent(
            innerPadding = innerPadding,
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
    isFavorite: Boolean,
    isSubscribed: Boolean,
    onNavigateUp: () -> Unit,
    onToggleFavourite: () -> Unit,
    onSubscribe: () -> Unit,
    onShare: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior
) {
    MediumFlexibleTopAppBar(
        colors = appTopAppBarColors(),
        title = {
            Text(
                text = serverName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onNavigateUp,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.back.resourceId)
                )
            }
        },
        actions = {
            ServerDetailsMoreActions(
                isFavorite = isFavorite,
                isSubscribed = isSubscribed,
                onToggleFavourite = onToggleFavourite,
                onSubscribe = onSubscribe,
                onShare = onShare
            )
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun ServerDetailsMoreActions(
    isFavorite: Boolean,
    isSubscribed: Boolean,
    onToggleFavourite: () -> Unit,
    onSubscribe: () -> Unit,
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
            tint = contentColorFor(SearchBarDefaults.colors().containerColor),
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(SharedRes.strings.other_options.resourceId),
            modifier = Modifier.graphicsLayer { rotationZ = rotation }
        )
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = {
                Text(
                    if (isFavorite) {
                        stringResource(SharedRes.strings.remove_from_favourites.resourceId)
                    } else {
                        stringResource(SharedRes.strings.add_to_favourites.resourceId)
                    }
                )
            },
            onClick = {
                expanded = false
                onToggleFavourite()
            },
            leadingIcon = {
                val icon = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
                val cd = if (isFavorite) {
                    stringResource(SharedRes.strings.remove_from_favourites.resourceId)
                } else {
                    stringResource(SharedRes.strings.add_to_favourites.resourceId)
                }
                Icon(imageVector = icon, contentDescription = cd)
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (isSubscribed) {
                        stringResource(SharedRes.strings.turn_off_notifications.resourceId)
                    } else {
                        stringResource(SharedRes.strings.turn_on_notifications.resourceId)
                    }
                )
            },
            onClick = {
                expanded = false
                onSubscribe()
            },
            leadingIcon = {
                val icon = if (isSubscribed) {
                    Icons.Filled.Notifications
                } else {
                    Icons.Outlined.NotificationsNone
                }
                val cd = if (isSubscribed) {
                    stringResource(SharedRes.strings.turn_off_notifications.resourceId)
                } else {
                    stringResource(SharedRes.strings.turn_on_notifications.resourceId)
                }
                Icon(imageVector = icon, contentDescription = cd)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(SharedRes.strings.share.resourceId)) },
            onClick = {
                expanded = false
                onShare()
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = stringResource(SharedRes.strings.share.resourceId)
                )
            }
        )
    }
}

@Composable
private fun ServerDetailsContent(
    innerPadding: PaddingValues,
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
        when {
            hasDetails -> ServerDetailsListContent(
                sections = sections,
                onSaveToClipboard = onSaveToClipboard,
                onShowMap = onShowMap,
            )
            isLoading -> ServerDetailsLoading()
            // Reachable since notification deep links can open a server that
            // was never cached and whose fetch failed. This branch used to
            // render nothing at all, leaving a blank screen.
            else -> ServerDetailsUnavailable(onRefresh = onRefresh)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerDetailsLoading() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator()
    }
}

/** Swipe down to retry, matching the item details error/empty states. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerDetailsUnavailable(onRefresh: () -> Unit) {
    val pullToRefreshState = rememberPullToRefreshState()
    AppPullToRefreshBox(
        isRefreshing = false,
        onRefresh = onRefresh,
        state = pullToRefreshState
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
                    text = "(×_×)",
                    style = MaterialTheme.typography.displayLargeEmphasized,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(SharedRes.strings.error_fetching_server_data.resourceId),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                AppFilledButton(onClick = onRefresh) {
                    Text(stringResource(SharedRes.strings.refresh.resourceId))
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
            text = stringResource(SharedRes.strings.no_connection.resourceId),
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.xmedium, vertical = spacing.xxmedium),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)
    ) {
        sections.generalInfo?.let {
            ServerGeneralInfoSection(
                section = it,
                onSaveToClipboard = onSaveToClipboard
            )
        }
        sections.settings?.let { ServerSettingsSection(section = it) }
        sections.description?.let { ServerDescriptionSection(section = it) }
        sections.mapInfo?.let {
            ServerMapInfoSection(section = it, onShowMap = onShowMap)
        }
    }
}

@Composable
private fun ServerGeneralInfoSection(
    section: ServerGeneralInfoSectionUi,
    onSaveToClipboard: (String) -> Unit
) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        section.headerImage?.let {
            ServerImage(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                model = it,
                contentDescription = stringResource(
                    SharedRes.strings.server_header_image.resourceId
                )
            )
        }

        ServerDetailGrid(items = section.cells)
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
private fun ServerSettingsSection(section: ServerDetailSectionUi) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        ServerDetailGrid(items = section.cells)
    }
}

@Composable
private fun ServerDescriptionSection(section: ServerDescriptionSectionUi) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        HtmlStyledText(
            modifier = Modifier.padding(spacing.xmedium),
            html = section.html
        )
    }
}

@Composable
private fun ServerMapInfoSection(
    section: ServerMapInfoSectionUi,
    onShowMap: () -> Unit
) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier.fillMaxWidth()
    ) {
        ServerDetailGrid(items = section.cells)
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
                    .height(220.dp)
                    .padding(
                        start = spacing.xmedium,
                        end = spacing.xmedium,
                        bottom = spacing.xmedium
                    )
                    .clickable { onShowMap() },
                model = it,
                contentDescription = stringResource(SharedRes.strings.rust_map_image.resourceId)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Column {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() }
                    .padding(
                        start = spacing.xmedium,
                        end = spacing.xmedium,
                        top = spacing.xmedium,
                        bottom = spacing.xxmedium,
                    ),
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = spacing.xmedium),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ServerDetailGrid(
    items: ImmutableList<ServerDetailCellUi>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.xmedium)
    ) {
        val gap = spacing.xmedium
        val minCellWidth = 176.dp
        val columnCount = ((maxWidth + gap) / (minCellWidth + gap))
            .toInt()
            .coerceIn(1, 3)
        val rows = remember(items, columnCount) { items.chunked(columnCount) }

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    rowItems.forEach { item ->
                        ServerDetailCell(
                            item = item,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columnCount - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerDetailCell(
    item: ServerDetailCellUi,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item.flag?.let { flag ->
                Image(
                    painter = painterResource(flag.toDrawable()),
                    contentDescription = flag.displayName,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = item.value,
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = item.tone.toColor(),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ServerDetailValueTone.toColor(): Color {
    return when (this) {
        ServerDetailValueTone.DEFAULT -> MaterialTheme.colorScheme.onSurface
        ServerDetailValueTone.SUCCESS -> StatusOnline
        ServerDetailValueTone.ERROR -> StatusOffline
    }
}

@Composable
private fun ServerLink(
    link: ServerLinkUi,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        modifier = modifier,
        colors = AppListItemDefaults.colors(containerColor = Color.Transparent),
        content = {
            ServerWebsite(
                modifier = Modifier.fillMaxWidth(),
                label = link.label,
                website = link.website,
                alias = link.alias,
                urlColor = MaterialTheme.colorScheme.primary,
            )
        },
    )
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
            Text(stringResource(SharedRes.strings.ip.resourceId))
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
                        SharedRes.strings.icon_to_copy_ip_address.resourceId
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
                    text = stringResource(SharedRes.strings.error_image_emote.resourceId),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
    )
}

@Composable
fun HtmlStyledText(html: String, modifier: Modifier = Modifier) {
    Text(
        style = MaterialTheme.typography.bodyMedium,
        text = parseHtmlToAnnotatedString(html),
        modifier = modifier
    )
}

fun parseHtmlToAnnotatedString(html: String): AnnotatedString {
    val builder = AnnotatedString.Builder()

    // Replace escaped \t or literal tab marker with actual space or tab
    val normalizedHtml = html.replace("\\t", "    ").replace("\t", "    ")

    val tagRegex = Regex("<(/?)([biut])>")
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
                        SpanStyle(color = RichTextHighlight),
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
                    SpanStyle(color = RichTextHighlight),
                    startIndex,
                    builder.length
                )
            }
        }
    }

    return builder.toAnnotatedString()
}


@Preview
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
