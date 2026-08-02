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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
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
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailAction
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailState
import pl.cuyer.rusthub.presentation.features.raid.SteamUserLookup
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
        // Transparent like every other screen, so RustHubBackground's gradient shows through
        // instead of being covered by an opaque `surface` slab.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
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
                // Once, at screen level: a per-player banner would repeat the same sentence for
                // every row. Only while online — an offline device already shows its own banner.
                if (current.hasPresenceError && current.isConnected) {
                    item("presenceError") {
                        Text(
                            text = stringResource(SharedRes.strings.error_oops.resourceId),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth(),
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
                // Above the timelines it explains: the backend's own coverage signal, so an empty
                // bar reads as "not collected yet" rather than "this player was never online".
                current.presenceCoverageLabel?.let { coverage ->
                    item("presenceCoverage") {
                        Text(
                            text = coverage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                                    lookup = current.users[id] ?: SteamUserLookup.Loading,
                                    presence = current.presence[id].orEmpty().toImmutableList(),
                                    fromEpochSeconds = current.presenceFromEpochSeconds,
                                    toEpochSeconds = current.presenceToEpochSeconds,
                                )
                            }
                        }
                    }
                    item("presenceWindowChips") {
                        PresenceWindowSelector(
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

@Composable
private fun PresenceWindowSelector(
    selectedHours: Int,
    onSelectedChange: (Int) -> Unit,
) {
    // Connected button group — the Expressive successor of the segmented button, as used by
    // FilterBottomSheet's server-type selector. The raw FilterChips it replaces pinned their own
    // shape and so opted out of press morphing.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        PresenceWindowOptions.forEachIndexed { index, hours ->
            ToggleButton(
                checked = selectedHours == hours,
                onCheckedChange = { onSelectedChange(hours) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    PresenceWindowOptions.lastIndex ->
                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(stringResource(SharedRes.strings.presence_window_chip.resourceId, hours))
            }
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
    lookup: SteamUserLookup,
    presence: ImmutableList<SteamPresenceEntry>,
    fromEpochSeconds: Long,
    toEpochSeconds: Long,
) {
    val user = lookup.user
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(AvatarSize)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    // Shimmer means "in flight" and nothing else — a finished lookup that found
                    // no profile settles on the static placeholder below.
                    lookup is SteamUserLookup.Loading -> Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer(),
                    )

                    user != null && user.avatar.isNotBlank() -> SubcomposeAsyncImage(
                        modifier = Modifier
                            .size(AvatarSize)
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

                    else -> Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        .size(AvatarSize)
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
private val AvatarSize = 48.dp
private val PresenceWindowOptions = listOf(24, 48, 72)
