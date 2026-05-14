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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import kotlinx.collections.immutable.ImmutableList
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdDetailCard
import pl.cuyer.rusthub.android.ads.RemoveAdsOfferDialog
import pl.cuyer.rusthub.android.ads.bannerAdUnitId
import pl.cuyer.rusthub.android.designsystem.MapDialog
import pl.cuyer.rusthub.android.designsystem.NotificationInfoDialog
import pl.cuyer.rusthub.android.designsystem.ServerWebsite
import pl.cuyer.rusthub.android.designsystem.rememberImageRequest
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.toDrawable
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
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
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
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
    val showNotificationInfo by remember(state) {
        derivedStateOf { state.value.showNotificationInfo }
    }
    val showMap by remember(state) { derivedStateOf { state.value.showMap } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val adSlotState by remember(adState) { derivedStateOf { adState.value.adSlotState } }
    val showRemoveAdsOffer by remember(adState) { derivedStateOf { adState.value.showRemoveAdsOffer } }
    val isRewardedAdReady by remember(adState) { derivedStateOf { adState.value.isRewardedAdReady } }
    if (showRemoveAdsOffer) {
        RemoveAdsOfferDialog(isAdReady = isRewardedAdReady, onAction = onAdAction)
    }

    // Trigger warm-up and acquire when the screen lifecycle reaches START
    // using the native LifecycleEventEffect.
    LifecycleEventEffect(
        Lifecycle.Event.ON_START,
    ) {
        onAdAction(AdAction.WarmUp(AdPlacement.SERVER_DETAILS))
        onAdAction(AdAction.Acquire(AdPlacement.SERVER_DETAILS))
    }

    DisposableEffect(adSlotState?.activeAdId) {
        // Capture the currently active ad id so disposal releases the
        // correct instance. Referencing adSlotState inside onDispose
        // can lead to releasing a newer id when recomposition occurs.
        val capturedAdId = adSlotState?.activeAdId
        onDispose {
            capturedAdId?.let { adId ->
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
            sections = sections,
            isConnected = isConnected,
            adSlotState = adSlotState,
            onSaveToClipboard = {
                onAction(ServerDetailsAction.OnSaveToClipboard(it))
            },
            onShowMap = { onAction(ServerDetailsAction.OnShowMap) },
            onDismissAdClick = { onAdAction(AdAction.RequestRemoveAds) },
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
    val rotation by animateFloatAsState(if (expanded) 90f else 0f)
    IconButton(
        onClick = { expanded = !expanded },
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
    sections: ServerDetailsSectionsUi,
    isConnected: Boolean,
    adSlotState: NativeAdSlotState?,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit,
    onDismissAdClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        ServerDetailsOfflineBanner(isVisible = !isConnected)
        if (hasDetails) {
            ServerDetailsListContent(
                sections = sections,
                adSlotState = adSlotState,
                onSaveToClipboard = onSaveToClipboard,
                onShowMap = onShowMap,
                onDismissAdClick = onDismissAdClick,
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
    sections: ServerDetailsSectionsUi,
    adSlotState: NativeAdSlotState?,
    onSaveToClipboard: (String) -> Unit,
    onShowMap: () -> Unit,
    onDismissAdClick: () -> Unit,
) {
    // NOTE: We deliberately use Column + verticalScroll here instead of
    // LazyColumn. The native ad with a MediaView (NativeAdDetailCard) cannot
    // tolerate having its NativeAdView/MediaView destroyed and re-created
    // when scrolled out of the viewport — many mediation networks bind their
    // video player to the original MediaView and won't re-bind to a fresh
    // one on `setNativeAd`, so the video disappears for the rest of the
    // screen's lifetime. With Column + verticalScroll, all sections stay
    // composed and the AndroidView hierarchy is retained across scroll.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        sections.generalInfo?.let {
            ServerGeneralInfoSection(
                section = it,
                onSaveToClipboard = onSaveToClipboard
            )
        }
        if (adSlotState != null &&
            (adSlotState.activeAd != null || adSlotState.isLoading || adSlotState.hasFailed)
        ) {
            NativeAdDetailCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium),
                nativeAd = adSlotState.activeAd?.nativeAd,
                adId = adSlotState.activeAdId,
                isLoading = adSlotState.isLoading,
                hasFailed = adSlotState.hasFailed,
                bannerAdUnitId = AdPlacement.SERVER_DETAILS.bannerAdUnitId(),
                onDismissClick = onDismissAdClick,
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(spacing.medium)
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
                link = it, modifier = Modifier
                    .padding(spacing.xmedium)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ServerSettingsSection(section: ServerDetailSectionUi) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.medium, vertical = spacing.small)
    ) {
        ServerDetailGrid(items = section.cells)
    }
}

@Composable
private fun ServerDescriptionSection(section: ServerDescriptionSectionUi) {
    ServerSectionCard(
        title = section.title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.medium, vertical = spacing.small)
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.medium, vertical = spacing.small)
    ) {
        ServerDetailGrid(items = section.cells)
        section.mapUrl?.let {
            ServerLink(
                link = it, modifier = Modifier
                    .padding(spacing.xmedium)
                    .fillMaxWidth()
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
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        colors = appElevatedCardColors(),
        modifier = modifier
    ) {
        Column {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialTheme.shapes.extraSmall
                    )
                    .padding(vertical = spacing.medium),
                textAlign = TextAlign.Center,
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                fontWeight = FontWeight.SemiBold
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.small)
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
    val rows = remember(items) { items.chunked(2) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.xmedium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                rowItems.forEach { item ->
                    ServerDetailCell(
                        item = item,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ServerDetailCell(
    item: ServerDetailCellUi,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)
    ) {
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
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
                style = MaterialTheme.typography.bodyLarge,
                color = item.tone.toColor(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ServerDetailValueTone.toColor(): Color {
    return when (this) {
        ServerDetailValueTone.DEFAULT -> MaterialTheme.colorScheme.primary
        ServerDetailValueTone.SUCCESS -> Color(0xFF008939)
        ServerDetailValueTone.ERROR -> Color(0xFFEA1B0C)
    }
}

@Composable
private fun ServerLink(
    link: ServerLinkUi,
    modifier: Modifier = Modifier,
) {
    ServerWebsite(
        modifier = modifier,
        label = link.label,
        website = link.website,
        alias = link.alias,
        urlColor = Color(0xFF1779CE)
    )
}

@Composable
private fun ServerIpRow(
    ip: String,
    onSaveToClipboard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = spacing.xmedium),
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
            text = ip,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(spacing.small))
        IconButton(
            onClick = { onSaveToClipboard(ip) },
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                imageVector = Icons.Default.ContentCopy,
                contentDescription = stringResource(
                    SharedRes.strings.icon_to_copy_ip_address.resourceId
                )
            )
        }
    }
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
                onNavigateUp = {},
                state = remember { mutableStateOf(ServerDetailsState()) },
                onAction = {},
                adState = remember { mutableStateOf(NativeAdState()) },
                onAdAction = {},
            )
        }
    }
}
