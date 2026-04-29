package pl.cuyer.rusthub.android.feature.server

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.NotificationInfoDialog
import pl.cuyer.rusthub.android.designsystem.ServerDetail
import pl.cuyer.rusthub.android.designsystem.ServerWebsite
import pl.cuyer.rusthub.android.ads.NativeAdDetailCard
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.SharedRes
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.toDrawable
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsAction
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsState
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerDetailsScreen(
    onNavigate: (NavKey) -> Unit,
    onNavigateUp: () -> Unit,
    state: State<ServerDetailsState>,
    onAction: (ServerDetailsAction) -> Unit,
    uiEvent: Flow<UiEvent>,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val uiState = state.value
    val adSlotState = adState.value.adSlotState
    ObserveAsEvents(uiEvent) { event ->
        if (event is UiEvent.Navigate) onNavigate(event.destination)
    }

    LaunchedEffect(Unit) {
        onAdAction(AdAction.WarmUp(AdPlacement.SERVER_DETAILS))
        onAdAction(AdAction.Acquire(AdPlacement.SERVER_DETAILS))
    }

    DisposableEffect(adSlotState?.activeAdId) {
        onDispose {
            adSlotState?.activeAdId?.let { adId ->
                onAdAction(
                    AdAction.Release(
                        placement = AdPlacement.SERVER_DETAILS,
                        adInstanceId = adId,
                        destroy = true,
                    )
                )
            }
        }
    }

    val permissionsController = koinInject<PermissionsController>()
    BindEffect(permissionsController)

    if (uiState.showNotificationInfo) {
        NotificationInfoDialog(
            showDialog = true,
            onConfirm = { onAction(ServerDetailsAction.OnSubscribe) },
            onDismiss = { onAction(ServerDetailsAction.OnDismissNotificationInfo) }
        )
    }

    uiState.details?.mapImage?.let { mapUrl ->
        if (uiState.showMap) {
            MapDialog(
                imageModel = mapUrl,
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
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ServerDetailsTopBar(
                serverName = uiState.serverName.orEmpty(),
                details = uiState.details,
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
            details = uiState.details,
            isConnected = uiState.isConnected,
            adSlotState = adSlotState,
            onSaveToClipboard = {
                onAction(ServerDetailsAction.OnSaveToClipboard(it))
            },
            onShowMap = { onAction(ServerDetailsAction.OnShowMap) }
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private fun ServerDetailsTopBar(
    serverName: String,
    details: ServerInfoUi?,
    onNavigateUp: () -> Unit,
    onToggleFavourite: () -> Unit,
    onSubscribe: () -> Unit,
    onShare: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior
) {
    TopAppBar(
        title = {
            Text(
                text = serverName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateUp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.back.resourceId)
                )
            }
        },
        actions = {
            ServerDetailsMoreActions(
                isFavorite = details?.isFavorite == true,
                isSubscribed = details?.isSubscribed == true,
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
    val rotation by animateFloatAsState(if (expanded) 90f else 0f)
    IconButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            tint = contentColorFor(SearchBarDefaults.colors().containerColor),
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(SharedRes.strings.other_options.resourceId),
            modifier = Modifier.rotate(rotation)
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
    details: ServerInfoUi?,
    isConnected: Boolean,
    adSlotState: NativeAdSlotState?,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        ServerDetailsOfflineBanner(isVisible = !isConnected)
        details?.let {
            ServerDetailsListContent(
                details = it,
                adSlotState = adSlotState,
                onSaveToClipboard = onSaveToClipboard,
                onShowMap = onShowMap
            )
        }
    }
}

@Composable
private fun ServerDetailsOfflineBanner(isVisible: Boolean) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            animationSpec = spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioLowBouncy
            )
        ),
        exit = slideOutVertically(
            animationSpec = spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioLowBouncy
            )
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
    details: ServerInfoUi,
    adSlotState: NativeAdSlotState?,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit
) {
    // NOTE: We deliberately use Column + verticalScroll here instead of
    // LazyColumn. The native ad with a MediaView (NativeAdDetailCard) cannot
    // tolerate having its NativeAdView/MediaView destroyed and re-created
    // when scrolled out of the viewport — many mediation networks bind their
    // video player to the original MediaView and won't re-bind to a fresh
    // one on `registerNativeAd`, so the video disappears for the rest of the
    // screen's lifetime. With Column + verticalScroll, all sections stay
    // composed and the AndroidView hierarchy is retained across scroll.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        ServerGeneralInfoSection(
            details = details,
            onSaveToClipboard = onSaveToClipboard
        )
        if (adSlotState != null && (adSlotState.activeAd != null || adSlotState.isLoading)) {
            NativeAdDetailCard(
                modifier = Modifier.padding(horizontal = spacing.medium),
                ad = adSlotState.activeAd,
                adId = adSlotState.activeAdId,
                isLoading = adSlotState.isLoading,
            )
        }
        ServerSettingsSection(details = details)
        ServerDescriptionSection(details = details)
        ServerMapInfoSection(details = details, onShowMap = onShowMap)
    }
}

@Composable
private fun ServerGeneralInfoSection(
    details: ServerInfoUi,
    onSaveToClipboard: (String) -> Unit
) {
    Text(
        modifier = Modifier.padding(spacing.medium),
        style = MaterialTheme.typography.titleLarge,
        text = stringResource(SharedRes.strings.general_info.resourceId)
    )

    details.headerImage?.let {
        SubcomposeAsyncImage(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.medium),
            model = it,
            contentDescription = stringResource(SharedRes.strings.server_header_image.resourceId),
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .shimmer()
                )
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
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

    details.ranking?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.ranking.resourceId),
            value = it.toInt()
        )
    }
    details.serverStatus?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.status.resourceId),
            value = it.name,
            valueColor = if (it == ServerStatus.ONLINE) Color(0xFF008939) else Color(0xFFEA1B0C)
        )
    }
    details.serverIp?.let { ip ->
        Row(
            modifier = Modifier.padding(horizontal = spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                style = MaterialTheme.typography.bodyLarge,
                text = stringResource(SharedRes.strings.ip.resourceId) + ": "
            )
            Text(
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.primary
                ),
                text = ip
            )
            Spacer(modifier = Modifier.width(spacing.small))
            IconButton(
                onClick = { onSaveToClipboard(ip) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(SharedRes.strings.icon_to_copy_ip_address.resourceId)
                )
            }
        }
    }
    details.serverFlag?.let {
        Row(
            modifier = Modifier.padding(spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            Text(
                style = MaterialTheme.typography.bodyLarge,
                text = stringResource(SharedRes.strings.country.resourceId) + ":"
            )
            Flag.fromDisplayName(it.displayName)?.let { flag ->
                Image(
                    painter = painterResource(flag.toDrawable()),
                    contentDescription = flag.displayName,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }

    details.averageFps?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.average_fps.resourceId),
            value = it.toString()
        )
    }

    details.lastWipe?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.last_wipe.resourceId),
            value = it
        )
    }

    details.nextWipe?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.next_wipe.resourceId),
            value = it
        )
    }

    details.nextMapWipe?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.next_map_wipe.resourceId),
            value = it
        )
    }

    details.pve?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.pve.resourceId),
            value = if (it) stringResource(SharedRes.strings.true_str.resourceId)
            else stringResource(SharedRes.strings.no.resourceId)
        )
    }

    details.website?.let { url ->
        ServerWebsite(
            website = url,
            spacing = spacing,
            urlColor = Color(0xFF1779CE)
        )
    }

    details.isOfficial?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.official.resourceId),
            value = if (it) stringResource(SharedRes.strings.true_str.resourceId)
            else stringResource(SharedRes.strings.false_str.resourceId)
        )
    }

    details.isPremium?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.premium.resourceId),
            value = if (it) stringResource(SharedRes.strings.true_str.resourceId)
            else stringResource(SharedRes.strings.false_str.resourceId)
        )
    }
}

@Composable
private fun ServerSettingsSection(details: ServerInfoUi) {
    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
    Text(
        modifier = Modifier.padding(spacing.medium),
        style = MaterialTheme.typography.titleLarge,
        text = stringResource(SharedRes.strings.settings.resourceId)
    )

    details.maxGroup?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.group_limit.resourceId),
            value = if (it == 999999L) stringResource(SharedRes.strings.none.resourceId) else it.toString()
        )
    }

    details.blueprints?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.blueprints.resourceId),
            value = if (it) stringResource(SharedRes.strings.enabled.resourceId)
            else stringResource(SharedRes.strings.disabled.resourceId)
        )
    }

    details.kits?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.kits.resourceId),
            value = if (it) stringResource(SharedRes.strings.yes.resourceId)
            else stringResource(SharedRes.strings.no_kits.resourceId)
        )
    }

    details.decay?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.decay.resourceId),
            value = it * 100L
        )
    }

    details.upkeep?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.upkeep.resourceId),
            value = it * 100L
        )
    }

    details.rates?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.rates.resourceId),
            value = it
        )
    }
}

@Composable
private fun ServerDescriptionSection(details: ServerInfoUi) {
    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
    Text(
        modifier = Modifier.padding(spacing.medium),
        style = MaterialTheme.typography.titleLarge,
        text = stringResource(SharedRes.strings.description.resourceId)
    )
    HtmlStyledText(
        modifier = Modifier.padding(spacing.medium),
        html = details.description.orEmpty()
    )
}

@Composable
private fun ServerMapInfoSection(
    details: ServerInfoUi,
    onShowMap: () -> Unit
) {
    HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
    Text(
        modifier = Modifier.padding(spacing.medium),
        style = MaterialTheme.typography.titleLarge,
        text = stringResource(SharedRes.strings.map_information.resourceId)
    )
    details.seed?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.seed.resourceId),
            value = it.toString()
        )
    }
    details.mapSize?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.map_size.resourceId),
            value = it
        )
    }
    details.mapName?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.map_name.resourceId),
            value = it.displayName
        )
    }
    details.monuments?.let {
        ServerDetail(
            modifier = Modifier.padding(spacing.medium),
            label = stringResource(SharedRes.strings.monuments.resourceId),
            value = it
        )
    }
    details.mapUrl?.let {
        ServerWebsite(
            label = stringResource(SharedRes.strings.additional_information_available_at.resourceId),
            website = it,
            alias = stringResource(SharedRes.strings.rustmaps.resourceId),
            spacing = spacing,
            urlColor = Color(0xFF1779CE)
        )
    }

    details.mapImage?.let {
        SubcomposeAsyncImage(
            modifier = Modifier
                .padding(
                    start = spacing.medium,
                    end = spacing.medium,
                    bottom = spacing.medium
                )
                .clickable { onShowMap() },
            model = it,
            contentDescription = stringResource(SharedRes.strings.rust_map_image.resourceId),
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .shimmer()
                )
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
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
                        SpanStyle(color = Color(0xFF008578)),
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
                    SpanStyle(color = Color(0xFF008578)),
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
                onNavigate = {},
                onNavigateUp = {},
                state = remember { mutableStateOf(ServerDetailsState()) },
                onAction = {},
                adState = remember { mutableStateOf(NativeAdState()) },
                onAdAction = {},
                uiEvent = MutableStateFlow(
                    UiEvent.Navigate(
                        ServerDetails(
                            id = 1,
                            name = "Repulsion"
                        )
                    )
                )
            )
        }
    }
}
