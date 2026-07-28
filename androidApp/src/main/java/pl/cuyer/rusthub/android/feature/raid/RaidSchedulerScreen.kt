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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppExpandableContent
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerAction
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerState
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Clock

@Composable
fun RaidSchedulerScreen(
    state: State<RaidSchedulerState>,
    onAction: (RaidSchedulerAction) -> Unit,
) {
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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        floatingActionButton = {
            // Hide the FAB while scrolling down; bring it back on scroll-up
            // or when the list is back at the top.
            val fabVisible = !listState.lastScrolledForward || !listState.canScrollBackward
            FloatingActionButton(
                onClick = { onAction(RaidSchedulerAction.OnAddClick) },
                modifier = Modifier
                    .testTag(TestTags.RAID_FAB)
                    .animateFloatingActionButton(
                        visible = fabVisible,
                        alignment = Alignment.BottomEnd,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(SharedRes.strings.new_raid.resourceId),
                )
            }
        },
        topBar = {
            Column {
                MediumFlexibleTopAppBar(
                    scrollBehavior = scrollBehavior,
                    colors = appTopAppBarColors(),
                    title = {
                        Text(text = stringResource(SharedRes.strings.raids.resourceId))
                    },
                    actions = {
                        AnimatedVisibility(
                            visible = selectionMode,
                            enter = slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            ) + scaleIn(
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            ),
                            exit = slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            )
                        ) {
                            Row {
                                val delete = stringResource(SharedRes.strings.delete.resourceId)
                                IconButton(
                                    onClick = { onAction(RaidSchedulerAction.OnDeleteSelected) },
                                    shapes = IconButtonDefaults.shapes(),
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
                OfflineCachedBanner(
                    visible = !state.value.isConnected,
                    text = stringResource(SharedRes.strings.offline_cached_raids_info.resourceId),
                )
                AppExpandableContent(
                    expanded = state.value.subscriptionKnown && !state.value.isPro,
                ) {
                    Surface(
                        onClick = { onAction(RaidSchedulerAction.OnUpgradeClick) },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                SharedRes.strings.raids_pro_banner.resourceId,
                                state.value.raidLimit
                            ),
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
        AppPullToRefreshBox(
            isRefreshing = state.value.isRefreshing,
            onRefresh = { onAction(RaidSchedulerAction.OnRefresh) },
            state = pullToRefreshState,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                .testTag(TestTags.RAID_LIST)
        ) {
            val contentState = resolveRaidListContentState(
                isInitialLoading = state.value.isInitialLoading,
                hasError = state.value.hasError,
                isEmpty = raids.isEmpty(),
            )
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = contentState,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeTransition },
                label = "RaidContentTransition"
            ) { raidState ->
                when (raidState) {
                    RaidListContentState.Loading -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
                                start = 0.dp,
                                end = 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.medium),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST),
                        ) {
                            items(
                                count = 8,
                                key = { index -> "raid-shimmer-$index" },
                                contentType = { "shimmer" }
                            ) {
                                RaidItemShimmer(
                                    modifier = Modifier
                                        .animateItem()
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                    RaidListContentState.Error -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST),
                            contentPadding = WindowInsets.safeDrawing
                                .only(WindowInsetsSides.Bottom)
                                .asPaddingValues(),
                        ) {
                            item(key = "error", contentType = "error") {
                                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                    RaidStateMessage(
                                        icon = "(×_×)",
                                        message = stringResource(SharedRes.strings.error_oops.resourceId),
                                        onRetry = {
                                            onAction(RaidSchedulerAction.OnRefresh)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    RaidListContentState.Empty -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST),
                            contentPadding = WindowInsets.safeDrawing
                                .only(WindowInsetsSides.Bottom)
                                .asPaddingValues(),
                        ) {
                            item(key = "empty", contentType = "empty") {
                                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                    val message = if (!state.value.isConnected) {
                                        stringResource(SharedRes.strings.no_raids_available_offline.resourceId)
                                    } else {
                                        stringResource(SharedRes.strings.no_raids_available.resourceId)
                                    }
                                    RaidStateMessage(
                                        icon = "( •_•)?",
                                        message = message,
                                        onRetry = {
                                            onAction(RaidSchedulerAction.OnRefresh)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    RaidListContentState.Content -> {
                        val haptics = LocalHapticFeedback.current
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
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
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAction(RaidSchedulerAction.OnRaidLongClick(raid.id))
                                    },
                                    onClick = {
                                        if (selectionMode) {
                                            onAction(RaidSchedulerAction.OnRaidLongClick(raid.id))
                                        } else {
                                            onAction(RaidSchedulerAction.OnNavigateToRaid(raid))
                                        }
                                    },
                                    onDismiss = {
                                        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                        onAction(RaidSchedulerAction.OnRaidSwiped(raid.id))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RaidStateMessage(
    icon: String,
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            spacing.small,
            Alignment.CenterVertically,
        )
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center
        )
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh.resourceId))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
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
    val deleteLabel = stringResource(SharedRes.strings.delete.resourceId)
    SwipeToDismissBox(
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(deleteLabel) {
                    onDismiss()
                    true
                }
            )
        },
        state = dismissState,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.medium)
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
                colors = appElevatedCardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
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
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + scaleIn(
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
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
        shape = MaterialTheme.shapes.extraSmall,
        colors = appElevatedCardColors(),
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
