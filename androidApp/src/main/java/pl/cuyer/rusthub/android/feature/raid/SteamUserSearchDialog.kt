@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SteamUserSearchDialog(
    visible: Boolean,
    searchQuery: String,
    searchLoading: Boolean,
    foundUsers: ImmutableList<SteamUser>,
    selectedFoundIds: ImmutableSet<String>,
    searchNotFound: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleUser: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddUsers: () -> Unit,
) {
    if (!visible) return

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = SteamSearchDialogMaxWidth),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = spacing.small,
        ) {
            Column(
                modifier = Modifier
                    .padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                val queryState = rememberTextFieldState()
                LaunchedEffect(Unit) {
                    queryState.setTextAndPlaceCursorAtEnd(searchQuery)
                }
                LaunchedEffect(queryState) {
                    snapshotFlow { queryState.text.toString() }
                        .collect { onQueryChange(it) }
                }
                Text(
                    text = stringResource(SharedRes.strings.search.resourceId),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Text(stringResource(SharedRes.strings.search_players_info.resourceId))
                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = queryState,
                    labelText = stringResource(SharedRes.strings.steam_id.resourceId),
                    placeholderText = stringResource(SharedRes.strings.enter_steam_id_or_name.resourceId),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                    onSubmit = onSearch,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    maxLength = 200,
                    showCharacterCounter = true,
                    requestFocus = true
                )
                when {
                    searchLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            LoadingIndicator()
                        }
                    }
                    foundUsers.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap)
                        ) {
                            foundUsers.forEach { user ->
                                val selected = user.steamId in selectedFoundIds
                                SteamUserCard(user = user, selected = selected) {
                                    onToggleUser(user.steamId)
                                }
                            }
                        }
                    }
                    searchNotFound -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(stringResource(SharedRes.strings.no_user_found.resourceId))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.End)
                ) {
                    AppTextButton(
                        modifier = Modifier.wrapContentWidth(),
                        onClick = onDismiss,
                    ) {
                        Text(stringResource(SharedRes.strings.cancel.resourceId))
                    }
                    if (foundUsers.isNotEmpty()) {
                        AppFilledButton(
                            modifier = Modifier.wrapContentWidth(),
                            onClick = onAddUsers,
                        ) {
                            Text(stringResource(SharedRes.strings.add.resourceId))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SteamUserCard(user: SteamUser, selected: Boolean, onClick: () -> Unit) {
    val offline = stringResource(SharedRes.strings.offline.resourceId)
    val online = stringResource(SharedRes.strings.online.resourceId)
    val busy = stringResource(SharedRes.strings.busy.resourceId)
    val away = stringResource(SharedRes.strings.away.resourceId)
    val snooze = stringResource(SharedRes.strings.snooze.resourceId)
    val lookingToTrade = stringResource(SharedRes.strings.looking_to_trade.resourceId)
    val lookingToPlay = stringResource(SharedRes.strings.looking_to_play.resourceId)
    val unknown = stringResource(SharedRes.strings.unknown.resourceId)
    val stateText = when (user.personaState) {
        0 -> offline
        1 -> online
        2 -> busy
        3 -> away
        4 -> snooze
        5 -> lookingToTrade
        6 -> lookingToPlay
        else -> unknown
    }

    AppListItem(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            },
        colors = AppListItemDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        ),
        leadingContent = {
            SubcomposeAsyncImage(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small),
                model = ImageRequest.Builder(LocalContext.current)
                    .data(user.avatar)
                    .crossfade(true)
                    .build(),
                // Decorative; the persona name next to it is announced instead.
                contentDescription = null,
                loading = {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer()
                    )
                }
            )
        },
        trailingContent = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        } else {
            null
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                Text(
                    text = user.steamId,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stateText,
                    color = personaStateColor(
                        state = user.personaState,
                        unknownColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                user.lastLogoff?.let {
                    val formatted = formatLocalDateTime(
                        Instant.fromEpochSeconds(it).toLocalDateTime(TimeZone.currentSystemDefault())
                    )
                    Text(
                        stringResource(SharedRes.strings.last_logoff.resourceId, formatted),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                user.gameId?.let {
                    Text(
                        stringResource(SharedRes.strings.game.resourceId, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    ) {
        Text(
            text = user.personaName,
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

private val SteamSearchDialogMaxWidth = 560.dp
