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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.OnLifecycleEvent
import pl.cuyer.rusthub.android.util.composeUtil.stringResource
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailAction
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailState
import pl.cuyer.rusthub.presentation.features.settings.SettingsAction
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalTime::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun RaidDetailScreen(
    state: State<RaidDetailState>,
    uiEvent: Flow<UiEvent>,
    onAction: (RaidDetailAction) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onNavigateUp: () -> Unit,
) {
    ObserveAsEvents(uiEvent) { event ->
        when (event) {
            is UiEvent.Navigate -> onNavigate(event.destination)
            is UiEvent.NavigateUp -> onNavigateUp()
            else -> Unit
        }
    }

    OnLifecycleEvent { event ->
        if (event == Lifecycle.Event.ON_RESUME) {
            onAction(RaidDetailAction.OnRefresh(true))
        }
    }

    val current = state.value
    val raid = current.raid

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = raid.name.ifBlank { stringResource(SharedRes.strings.raid_details) },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    val editDesc = stringResource(SharedRes.strings.edit)
                    val deleteDesc = stringResource(SharedRes.strings.delete)
                    IconButton(onClick = { onAction(RaidDetailAction.OnEdit) }) {
                        Icon(Icons.Default.Edit, contentDescription = editDesc)
                    }
                    IconButton(
                        onClick = { onAction(RaidDetailAction.OnDelete) },
                        enabled = !current.isDeleting,
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = deleteDesc)
                    }
                },
            )
        }
    ) { innerPadding ->
        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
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
                    RaidInfoCard(raid = raid)
                }
                item("playersHeader") {
                    Text(
                        text = stringResource(SharedRes.strings.raid_players),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (raid.steamIds.isEmpty()) {
                    item("empty") {
                        Text(
                            text = stringResource(SharedRes.strings.no_players_added),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (current.isInitialLoading && current.users.values.all { it == null }) {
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
                            text = stringResource(
                                SharedRes.strings.presence_last_hours,
                                current.presenceWindowHours
                            ),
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresenceWindowChips(
    selectedHours: Int,
    onSelectedChange: (Int) -> Unit,
) {
    val options = remember { listOf(24, 48, 72) }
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
                    Text(stringResource(SharedRes.strings.presence_window_chip, hours))
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresenceLegend() {
    val unknownColor = MaterialTheme.colorScheme.surfaceContainerHigh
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
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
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

@OptIn(ExperimentalTime::class)
@Composable
private fun RaidInfoCard(raid: pl.cuyer.rusthub.domain.model.Raid) {
    val daysShort = stringResource(SharedRes.strings.days_short)
    val hoursShort = stringResource(SharedRes.strings.hours_short)
    val minutesShort = stringResource(SharedRes.strings.minutes_short)
    val timeLeft = remember(raid.dateTime, daysShort, hoursShort, minutesShort) {
        val diff = raid.dateTime.toInstant(TimeZone.currentSystemDefault()) - Clock.System.now()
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Text(
                text = formatLocalDateTime(raid.dateTime),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = timeLeft?.let {
                    stringResource(SharedRes.strings.time_to_raid, it)
                } ?: stringResource(SharedRes.strings.its_time_to_raid),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            raid.description?.takeIf { it.isNotBlank() }?.let { desc ->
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
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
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
                        style = MaterialTheme.typography.titleSmall,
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
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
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

