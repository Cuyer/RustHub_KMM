package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.text.style.TextAlign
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
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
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
        onAction(RaidDetailAction.OnRefresh(true))
    }

    val current = state.value
    val raid = current.raid

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = raid.name.ifBlank { stringResource(SharedRes.strings.raid_details.resourceId) },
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
                            contentDescription = stringResource(SharedRes.strings.back.resourceId),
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
                        onClick = { onAction(RaidDetailAction.OnDelete) },
                        shapes = IconButtonDefaults.shapes(),
                        enabled = !current.isDeleting,
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = deleteDesc)
                    }
                },
            )
        }
    ) { innerPadding ->
        val pullToRefreshState = rememberPullToRefreshState()
        AppPullToRefreshBox(
            isRefreshing = current.isRefreshing,
            onRefresh = { onAction(RaidDetailAction.OnRefresh(false)) },
            state = pullToRefreshState,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = spacing.medium,
                    vertical = spacing.medium,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                item("info") {
                    RaidInfoCard(
                        formattedRaidDateTime = current.formattedRaidDateTime,
                        timeToRaidText = current.timeToRaidText,
                        description = raid.description,
                    )
                }
                if (!current.isConnected) {
                    item("offlineInfo") {
                        Text(
                            textAlign = TextAlign.Center,
                            text = stringResource(SharedRes.strings.offline_cached_raid_details_info.resourceId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(spacing.xsmall),
                        )
                    }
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
                } else if (current.isInitialLoading) {
                    items(count = raid.steamIds.size, key = { "shimmer-$it" }) {
                        PlayerRowShimmer()
                    }
                } else {
                    items(
                        items = raid.steamIds,
                        key = { it },
                    ) { id ->
                        val user = current.users[id]
                        val presence = current.presence[id].orEmpty().toImmutableList()
                        PlayerRow(
                            steamId = id,
                            user = user,
                            presence = presence,
                            fromEpochSeconds = current.presenceFromEpochSeconds,
                            toEpochSeconds = current.presenceToEpochSeconds,
                        )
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
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        colors = appElevatedCardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Text(
                text = formattedRaidDateTime,
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
                text = timeToRaidText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            description?.takeIf { it.isNotBlank() }?.let { desc ->
                Spacer(Modifier.height(spacing.xsmall))
                Text(desc, style = MaterialTheme.typography.bodyMedium)
            }
        }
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
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        colors = appElevatedCardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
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
                        .background(MaterialTheme.colorScheme.surfaceContainer),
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
                                Box(modifier = Modifier
                                    .matchParentSize()
                                    .shimmer())
                            },
                        )
                    } else {
                        Box(modifier = Modifier
                            .matchParentSize()
                            .shimmer())
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.personaName ?: steamId,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                }
            }
            PresenceTimelineBar(
                entries = presence,
                fromEpochSeconds = fromEpochSeconds,
                toEpochSeconds = toEpochSeconds,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PlayerRowShimmer() {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        colors = appElevatedCardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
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
