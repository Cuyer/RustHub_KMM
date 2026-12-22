package pl.cuyer.rusthub.ui.feature.raid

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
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
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.away
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.busy
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.delete
import pl.cuyer.rusthub.edit
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.looking_to_play
import pl.cuyer.rusthub.looking_to_trade
import pl.cuyer.rusthub.no_players_added
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.offline_cached_raid_details_info
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.presence_legend_title
import pl.cuyer.rusthub.presence_tracking_disclaimer
import pl.cuyer.rusthub.presence_window_chip
import pl.cuyer.rusthub.raid_delete_confirmation_message
import pl.cuyer.rusthub.raid_delete_confirmation_title
import pl.cuyer.rusthub.raid_details
import pl.cuyer.rusthub.raid_players
import pl.cuyer.rusthub.snooze
import pl.cuyer.rusthub.unknown
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.util.rememberIsWideWindow
import pl.cuyer.rusthub.ui.theme.noPresenceData
import pl.cuyer.rusthub.ui.theme.personaColors
import pl.cuyer.rusthub.ui.theme.spacing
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
        stringResource(SharedRes.strings.raid_details)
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
                        SharedRes.strings.raid_delete_confirmation_title,
                        raidName,
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(
                        SharedRes.strings.raid_delete_confirmation_message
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
                    Text(text = stringResource(SharedRes.strings.delete))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showDeleteConfirmation = false }) {
                    Text(text = stringResource(SharedRes.strings.cancel))
                }
            },
        )
    }

    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The bar's connection rides on the content INSIDE the pull box, never on
    // this Scaffold — see [AppPullToRefreshBox] for the consumption-order
    // argument. Remembered so the pull box stays skippable across recompositions.
    val appBarNestedScroll = remember(scrollBehavior) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    }
    Scaffold(
        // Transparent like every other screen, so RustHubBackground's gradient shows through
        // instead of being covered by an opaque `surface` slab.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            Column {
                AppAdaptiveTopAppBar(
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
                                    SharedRes.strings.back
                                ),
                            )
                        }
                    },
                    actions = {
                        val editDesc = stringResource(SharedRes.strings.edit)
                        val deleteDesc = stringResource(SharedRes.strings.delete)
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
                        SharedRes.strings.offline_cached_raid_details_info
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
            appBarNestedScroll = appBarNestedScroll,
        ) {
            val infoCard: @Composable () -> Unit = {
                RaidInfoCard(
                    formattedRaidDateTime = current.formattedRaidDateTime,
                    timeToRaidText = current.timeToRaidText,
                    description = raid.description,
                )
            }
            // Everything under the info card, as list items, so the one-column
            // and the two-column layouts share it.
            val playersItems: LazyListScope.() -> Unit = {
                // Once, at screen level: a per-player banner would repeat the same sentence for
                // every row. Only while online — an offline device already shows its own banner.
                if (current.hasPresenceError && current.isConnected) {
                    item("presenceError") {
                        Text(
                            text = stringResource(SharedRes.strings.error_oops),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            // Assertive: the timelines below it are now stale, and a
                            // user who does not hear that reads them as current.
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                    }
                }
                item("playersHeader") {
                    Text(
                        modifier = Modifier.semantics { heading() },
                        text = stringResource(SharedRes.strings.raid_players),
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
                            text = stringResource(SharedRes.strings.no_players_added),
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
                                    presence = current.presence[id] ?: persistentListOf(),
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
                                SharedRes.strings.presence_tracking_disclaimer
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (rememberIsWideWindow()) {
                // Two columns at expanded width: the raid's own card on the
                // left, the players and their presence on the right. One
                // column left the lower third of a portrait screen empty and,
                // on a phone on its side, put the players under the ad.
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .widthIn(max = RaidDetailWideMaxWidth)
                        .padding(horizontal = spacing.medium),
                    horizontalArrangement = Arrangement.spacedBy(spacing.large),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(2f)
                            .padding(vertical = spacing.medium),
                    ) {
                        infoCard()
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(3f)
                            .fillMaxHeight(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            vertical = spacing.medium,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
                        content = playersItems,
                    )
                }
            } else {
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
                    item("info") { infoCard() }
                    playersItems()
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
        // The group is what makes each button "1 of 3" rather than a lone radio
        // button of unknown provenance; `selected` below is what makes it say
        // "selected" instead of the checkbox "checked" the ToggleButton implies.
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        PresenceWindowOptions.forEachIndexed { index, hours ->
            val isSelected = selectedHours == hours
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { onSelectedChange(hours) },
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    PresenceWindowOptions.lastIndex ->
                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(stringResource(SharedRes.strings.presence_window_chip, hours))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresenceLegend() {
    val unknownColor = MaterialTheme.colorScheme.noPresenceData
    val entries = listOf(
        1 to stringResource(SharedRes.strings.online),
        0 to stringResource(SharedRes.strings.offline),
        2 to stringResource(SharedRes.strings.busy),
        3 to stringResource(SharedRes.strings.away),
        4 to stringResource(SharedRes.strings.snooze),
        5 to stringResource(SharedRes.strings.looking_to_trade),
        6 to stringResource(SharedRes.strings.looking_to_play),
        -1 to stringResource(SharedRes.strings.unknown),
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        Text(
            text = stringResource(SharedRes.strings.presence_legend_title),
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
                            .background(personaStateColor(state, personaColors(), unknownColor)),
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
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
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
                        model = rememberImageRequest(user.avatar),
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
                val offline = stringResource(SharedRes.strings.offline)
                val online = stringResource(SharedRes.strings.online)
                val busy = stringResource(SharedRes.strings.busy)
                val away = stringResource(SharedRes.strings.away)
                val snooze = stringResource(SharedRes.strings.snooze)
                val lookingToTrade = stringResource(SharedRes.strings.looking_to_trade)
                val lookingToPlay = stringResource(SharedRes.strings.looking_to_play)
                val unknown = stringResource(SharedRes.strings.unknown)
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
                        personaColors(),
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
            style = MaterialTheme.typography.titleSmall,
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
private val RaidDetailWideMaxWidth = 1100.dp
private val AvatarSize = 48.dp
private val PresenceWindowOptions = listOf(24, 48, 72)
