package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailAction
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailState
import kotlin.time.ExperimentalTime

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalTime::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun RaidDetailScreen(
    state: State<RaidDetailState>,
    onAction: (RaidDetailAction) -> Unit,
    onNavigateUp: () -> Unit,
) {
    LifecycleEventEffect(
        Lifecycle.Event.ON_RESUME,
    ) {
        onAction(RaidDetailAction.OnResume)
    }

    val current = state.value
    val raid = current.raid
    val raidName = raid.name.ifBlank {
        stringResource(SharedRes.strings.raid_details.resourceId)
    }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                )
            },
            title = {
                Text(
                    text = stringResource(
                        SharedRes.strings.raid_delete_confirmation_title.resourceId,
                        raidName,
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(
                        SharedRes.strings.raid_delete_confirmation_message.resourceId
                    )
                )
            },
            confirmButton = {
                AppFilledButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onAction(RaidDetailAction.OnDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(text = stringResource(SharedRes.strings.delete.resourceId))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(text = stringResource(SharedRes.strings.cancel.resourceId))
                }
            },
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column {
                MediumFlexibleTopAppBar(
                    scrollBehavior = scrollBehavior,
                    colors = appTopAppBarColors(),
                    title = {
                        Text(
                            text = raidName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateUp,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(
                                    SharedRes.strings.back.resourceId
                                ),
                            )
                        }
                    },
                    actions = {
                        val editDesc = stringResource(SharedRes.strings.edit.resourceId)
                        val deleteDesc = stringResource(SharedRes.strings.delete.resourceId)
                        IconButton(
                            onClick = { onAction(RaidDetailAction.OnEdit) },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = editDesc)
                        }
                        IconButton(
                            onClick = { showDeleteConfirmation = true },
                            shapes = IconButtonDefaults.shapes(),
                            enabled = !current.isDeleting,
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = deleteDesc)
                        }
                    },
                )
                // Pinned and motion-driven, like every other screen in the app, instead of a
                // list item that blinks in and scrolls away with the content.
                OfflineCachedBanner(
                    visible = !current.isConnected,
                    text = stringResource(
                        SharedRes.strings.offline_cached_raid_details_info.resourceId
                    ),
                )
            }
        }
    ) { innerPadding ->
        val pullToRefreshState = rememberPullToRefreshState()
        AppPullToRefreshBox(
            isRefreshing = current.isRefreshing,
            onRefresh = { onAction(RaidDetailAction.OnRefresh) },
            state = pullToRefreshState,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxHeight()
                    .widthIn(max = RaidDetailMaxWidth),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = spacing.medium,
                    vertical = spacing.medium,
                ),
                verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
            ) {
                item("info") {
                    RaidInfoCard(
                        formattedRaidDateTime = current.formattedRaidDateTime,
                        timeToRaidText = current.timeToRaidText,
                        description = raid.description,
                    )
                }
                item("playersHeader") {
                    Text(
                        modifier = Modifier.semantics { heading() },
                        text = stringResource(SharedRes.strings.raid_players.resourceId),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                if (raid.steamIds.isEmpty()) {
                    item("empty") {
                        Text(
                            text = stringResource(SharedRes.strings.no_players_added.resourceId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    // One keyed row per player that crossfades between skeleton and content, so
                    // the swap animates instead of the whole list changing identity in one frame.
                    items(
                        items = raid.steamIds,
                        key = { it },
                        contentType = { "player" },
                    ) { id ->
                        val fade = defaultFadeTransition()
                        AnimatedContent(
                            targetState = current.isInitialLoading,
                            transitionSpec = { fade },
                            label = "PlayerRowTransition",
                            modifier = Modifier.animateItem(),
                        ) { loading ->
                            if (loading) {
                                PlayerRowShimmer()
                            } else {
                                PlayerRow(
                                    steamId = id,
                                    user = current.users[id],
                                    presence = current.presence[id].orEmpty().toImmutableList(),
                                    fromEpochSeconds = current.presenceFromEpochSeconds,
                                    toEpochSeconds = current.presenceToEpochSeconds,
                                )
                            }
                        }
                    }
                    item("presenceWindowChips") {
                        PresenceWindowChips(
                            selectedHours = current.presenceWindowHours,
                            onSelectedChange = {
                                onAction(RaidDetailAction.OnPresenceWindowSelected(it))
                            },
                        )
                    }
                    item("presenceWindow") {
                        Text(
                            text = current.presenceWindowLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item("legend") {
                        PresenceLegend()
                    }
                    item("disclaimer") {
                        Text(
                            text = stringResource(
                                SharedRes.strings.presence_tracking_disclaimer.resourceId
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresenceWindowChips(
    selectedHours: Int,
    onSelectedChange: (Int) -> Unit,
) {
    val options = listOf(24, 48, 72)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        options.forEach { hours ->
            FilterChip(
                selected = selectedHours == hours,
                onClick = { onSelectedChange(hours) },
                shape = MaterialTheme.shapes.extraSmall,
                label = {
                    Text(stringResource(SharedRes.strings.presence_window_chip.resourceId, hours))
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresenceLegend() {
    val unknownColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val entries = listOf(
        1 to stringResource(SharedRes.strings.online.resourceId),
        0 to stringResource(SharedRes.strings.offline.resourceId),
        2 to stringResource(SharedRes.strings.busy.resourceId),
        3 to stringResource(SharedRes.strings.away.resourceId),
        4 to stringResource(SharedRes.strings.snooze.resourceId),
        5 to stringResource(SharedRes.strings.looking_to_trade.resourceId),
        6 to stringResource(SharedRes.strings.looking_to_play.resourceId),
        -1 to stringResource(SharedRes.strings.unknown.resourceId),
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        Text(
            text = stringResource(SharedRes.strings.presence_legend_title.resourceId),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLargeEmphasized,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            entries.forEach { (state, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(personaStateColor(state, unknownColor)),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RaidInfoCard(
    formattedRaidDateTime: String,
    timeToRaidText: String,
    description: String?,
) {
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        supportingContent = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                Text(
                    text = timeToRaidText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(desc, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    ) {
        Text(
            text = formattedRaidDateTime,
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

@OptIn(ExperimentalTime::class)
@Composable
private fun PlayerRow(
    steamId: String,
    user: SteamUser?,
    presence: ImmutableList<SteamPresenceEntry>,
    fromEpochSeconds: Long,
    toEpochSeconds: Long,
) {
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (user != null) {
                    SubcomposeAsyncImage(
                        modifier = Modifier
                            .size(48.dp)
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
                                    .shimmer(),
                            )
                        },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer(),
                    )
                }
            }
        },
        supportingContent = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                Text(
                    text = steamId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val offline = stringResource(SharedRes.strings.offline.resourceId)
                val online = stringResource(SharedRes.strings.online.resourceId)
                val busy = stringResource(SharedRes.strings.busy.resourceId)
                val away = stringResource(SharedRes.strings.away.resourceId)
                val snooze = stringResource(SharedRes.strings.snooze.resourceId)
                val lookingToTrade = stringResource(SharedRes.strings.looking_to_trade.resourceId)
                val lookingToPlay = stringResource(SharedRes.strings.looking_to_play.resourceId)
                val unknown = stringResource(SharedRes.strings.unknown.resourceId)
                val stateText = when (user?.personaState) {
                    0 -> offline
                    1 -> online
                    2 -> busy
                    3 -> away
                    4 -> snooze
                    5 -> lookingToTrade
                    6 -> lookingToPlay
                    else -> unknown
                }
                Text(
                    text = stateText,
                    color = personaStateColor(
                        user?.personaState ?: -1,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
                PresenceTimelineBar(
                    entries = presence,
                    fromEpochSeconds = fromEpochSeconds,
                    toEpochSeconds = toEpochSeconds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.xsmall),
                )
            }
        },
    ) {
        Text(
            text = user?.personaName ?: steamId,
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerRowShimmer() {
    AppListItem(
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .shimmer()
                        .clearAndSetSemantics {},
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(16.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                            .clearAndSetSemantics {},
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(12.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                            .clearAndSetSemantics {},
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.3f)
                            .height(12.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                            .clearAndSetSemantics {},
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(MaterialTheme.shapes.small)
                    .shimmer()
                    .clearAndSetSemantics {},
            )
        }
    }
}

private val RaidDetailMaxWidth = 840.dp
