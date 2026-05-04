@file:OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    kotlin.time.ExperimentalTime::class
)

package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.android.testing.TestTags
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleEventEffect
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerAction
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerState
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Clock

@Composable
fun RaidSchedulerScreen(
    onNavigate: (NavKey) -> Unit,
    state: State<RaidSchedulerState>,
    onAction: (RaidSchedulerAction) -> Unit,
    uiEvent: Flow<UiEvent>,
) {
    ObserveAsEvents(uiEvent) { event ->
        if (event is UiEvent.Navigate) onNavigate(event.destination)
    }
    LifecycleEventEffect(
        Lifecycle.Event.ON_RESUME,
    ) {
        onAction(RaidSchedulerAction.OnResume)
    }

    val listState = rememberLazyListState()
    val raids = state.value.raids
    val selectedIds = state.value.selectedIds
    val selectionMode = selectedIds.isNotEmpty()
    val pullToRefreshState = rememberPullToRefreshState()
    val permissionsController = koinInject<PermissionsController>()
    BindEffect(permissionsController)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAction(RaidSchedulerAction.OnAddClick) },
                modifier = Modifier.testTag(TestTags.RAID_FAB),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }
        },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(stringResource(SharedRes.strings.raids.resourceId), fontWeight = FontWeight.SemiBold)
                    },
                    actions = {
                        AnimatedVisibility(
                            visible = selectionMode,
                            enter = slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessVeryLow
                                )
                            ) + scaleIn(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ),
                            exit = slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(durationMillis = 150)
                            )
                        ) {
                            Row {
                                val delete = stringResource(SharedRes.strings.delete.resourceId)
                                IconButton(
                                    onClick = { onAction(RaidSchedulerAction.OnDeleteSelected) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    enabled = selectedIds.isNotEmpty(),
                                    colors = IconButtonDefaults.iconButtonColors().copy(
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    )
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = delete)
                                }
                            }
                        }
                    }
                )
                AnimatedVisibility(
                    visible = !state.value.isConnected,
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
                        text = stringResource(SharedRes.strings.offline_cached_raids_info.resourceId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xsmall)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }
                AnimatedVisibility(visible = state.value.subscriptionKnown && !state.value.isPro) {
                    Surface(
                        onClick = { onAction(RaidSchedulerAction.OnUpgradeClick) },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(SharedRes.strings.raids_pro_banner.resourceId),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.small),
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.value.isRefreshing,
            onRefresh = { onAction(RaidSchedulerAction.OnRefresh) },
            state = pullToRefreshState,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
        ) {
            val contentState = resolveRaidListContentState(
                isInitialLoading = state.value.isInitialLoading,
                hasError = state.value.hasError,
                isEmpty = raids.isEmpty(),
            )
            AnimatedContent(
                targetState = contentState,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith
                        fadeOut(animationSpec = tween(300))
                },
                label = "RaidContentTransition"
            ) { raidState ->
                when (raidState) {
                    RaidListContentState.Loading -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding(),
                                bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
                                start = 0.dp,
                                end = 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.medium),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST),
                        ) {
                            items(8) {
                                RaidItemShimmer(
                                    modifier = Modifier
                                        .animateItem()
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                    RaidListContentState.Error -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "(×_×)",
                                        style = MaterialTheme.typography.headlineLarge,
                                        textAlign = TextAlign.Center,
                                        fontSize = 96.sp
                                    )
                                    Text(
                                        text = stringResource(SharedRes.strings.error_oops.resourceId),
                                        style = MaterialTheme.typography.bodyLarge,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    RaidListContentState.Empty -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "( •_•)?",
                                        style = MaterialTheme.typography.headlineLarge,
                                        textAlign = TextAlign.Center,
                                        fontSize = 96.sp
                                    )
                                    val message = if (!state.value.isConnected) {
                                        stringResource(SharedRes.strings.no_raids_available_offline.resourceId)
                                    } else {
                                        stringResource(SharedRes.strings.no_raids_available.resourceId)
                                    }
                                    Text(
                                        text = message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    RaidListContentState.Content -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding(),
                                bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
                                start = 0.dp,
                                end = 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.medium),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST)
                        ) {
                            itemsIndexed(raids, key = { _, raid -> raid.id }) { _, raid ->
                                RaidItem(
                                    modifier = Modifier
                                        .animateItem(),
                                    raid = raid,
                                    users = state.value.users,
                                    selected = raid.id in selectedIds,
                                    selectionMode = selectionMode,
                                    onLongClick = { onAction(RaidSchedulerAction.OnRaidLongClick(raid.id)) },
                                    onClick = {
                                        if (selectionMode) {
                                            onAction(RaidSchedulerAction.OnRaidLongClick(raid.id))
                                        } else {
                                            onAction(RaidSchedulerAction.OnNavigateToRaid(raid))
                                        }
                                    },
                                    onDismiss = { onAction(RaidSchedulerAction.OnRaidSwiped(raid.id)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class RaidListContentState {
    Loading,
    Error,
    Empty,
    Content
}

private fun resolveRaidListContentState(
    isInitialLoading: Boolean,
    hasError: Boolean,
    isEmpty: Boolean,
): RaidListContentState {
    return when {
        isInitialLoading -> RaidListContentState.Loading
        hasError -> RaidListContentState.Error
        isEmpty -> RaidListContentState.Empty
        else -> RaidListContentState.Content
    }
}

@Composable
private fun RaidItem(
    raid: Raid,
    users: ImmutableMap<String, SteamUser?>,
    selected: Boolean,
    selectionMode: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.medium + 1.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.error, shape = MaterialTheme.shapes.extraSmall),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(SharedRes.strings.delete.resourceId),
                        tint = MaterialTheme.colorScheme.onError
                    )
                    Spacer(modifier = Modifier.width(spacing.medium))
                }
            }
        },
        onDismiss = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                onDismiss()
            }
        },
        enableDismissFromStartToEnd = false,
        content = {
            val daysShort = stringResource(SharedRes.strings.days_short.resourceId)
            val hoursShort = stringResource(SharedRes.strings.hours_short.resourceId)
            val minutesShort = stringResource(SharedRes.strings.minutes_short.resourceId)
            val timeLeft = remember(raid.dateTime, daysShort, hoursShort, minutesShort) {
                val diff =
                    raid.dateTime.toInstant(TimeZone.currentSystemDefault()) - Clock.System.now()
                val minutes = diff.inWholeMinutes
                if (minutes <= 0) null else {
                    val days = minutes / (60 * 24)
                    val hours = (minutes % (60 * 24)) / 60
                    val mins = minutes % 60
                    buildString {
                        if (days > 0) append("${days}$daysShort ")
                        if (hours > 0) append("${hours}$hoursShort ")
                        append("${mins}$minutesShort")
                    }
                }
            }
            ElevatedCard(
                elevation = appElevatedCardElevation(),
                shape = MaterialTheme.shapes.extraSmall,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium)
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.medium),
                    horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = selectionMode,
                        enter = slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessVeryLow
                            )
                        ) + scaleIn(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessLow
                            )
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = tween(durationMillis = 150)
                        ),
                    ) {
                        Checkbox(checked = selected, onCheckedChange = { onLongClick() })
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            raid.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            formatLocalDateTime(raid.dateTime),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = timeLeft?.let {
                                stringResource(SharedRes.strings.time_to_raid.resourceId, it)
                            } ?: stringResource(SharedRes.strings.its_time_to_raid.resourceId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (raid.steamIds.isNotEmpty()) {
                        RaidPlayersPreview(
                            steamIds = raid.steamIds.toImmutableList(),
                            users = users,
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun RaidPlayersPreview(
    steamIds: ImmutableList<String>,
    users: ImmutableMap<String, SteamUser?>,
) {
    val preview = steamIds.take(3)
    val extra = steamIds.size - preview.size
    Row(
        horizontalArrangement = Arrangement.spacedBy(-spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        preview.forEach { id ->
            val user = users[id]
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (user != null) {
                    SubcomposeAsyncImage(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(MaterialTheme.shapes.small),
                        contentScale = ContentScale.Crop,
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(user.avatar)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .shimmer()
                            )
                        },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer()
                    )
                }
            }
        }
        if (extra > 0) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$extra",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun RaidItemShimmer(modifier: Modifier = Modifier) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = RectangleShape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(spacing.medium)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(20.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .shimmer()
                        .clearAndSetSemantics {},
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.35f)
                        .height(16.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .shimmer()
                        .clearAndSetSemantics {},
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(16.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .shimmer()
                        .clearAndSetSemantics {},
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(-spacing.small),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(MaterialTheme.shapes.small)
                            .shimmer()
                            .clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

private fun personaStateColor(state: Int): Color = when (state) {
    1 -> Color(0xFF4CAF50)
    2 -> Color(0xFFF44336)
    3 -> Color(0xFFFFC107)
    else -> Color.Gray
}
