@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.collect
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.designsystem.shimmer

import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidFormAction
import pl.cuyer.rusthub.presentation.features.raid.RaidFormState
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SteamUserSearchDialog(state: RaidFormState, onAction: (RaidFormAction) -> Unit) {
    if (!state.searchDialogVisible) return

    BasicAlertDialog(
        onDismissRequest = { onAction(RaidFormAction.OnDismissSearch) },
        properties = DialogProperties()
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                val queryState = rememberTextFieldState()
                LaunchedEffect(Unit) {
                    queryState.setTextAndPlaceCursorAtEnd(state.searchQuery)
                }
                LaunchedEffect(queryState) {
                    snapshotFlow { queryState.text.toString() }
                        .collect { onAction(RaidFormAction.OnSearchQueryChange(it)) }
                }
                Text(
                    text = stringResource(SharedRes.strings.search.resourceId),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    fontWeight = FontWeight.SemiBold
                )
                Text(stringResource(SharedRes.strings.search_players_info.resourceId))
                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = queryState,
                    labelText = stringResource(SharedRes.strings.steam_id.resourceId),
                    placeholderText = stringResource(SharedRes.strings.enter_steam_id_or_name.resourceId),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                    onSubmit = { onAction(RaidFormAction.OnSearchUser) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    maxLength = 200,
                    showCharacterCounter = true,
                    requestFocus = true
                )
                when {
                    state.searchLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.foundUsers.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(spacing.small)
                        ) {
                            state.foundUsers.forEach { user ->
                                val selected = user.steamId in state.selectedFoundIds
                                SteamUserCard(user = user, selected = selected) {
                                    onAction(RaidFormAction.OnToggleFoundUser(user.steamId))
                                }
                            }
                        }
                    }
                    state.searchNotFound -> {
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
                    TextButton(
                        modifier = Modifier
                            .height(48.dp)
                            .wrapContentWidth(),
                        shape = MaterialTheme.shapes.extraSmall,
                        onClick = {
                            onAction(RaidFormAction.OnDismissSearch)
                        }
                    ) {
                        Text(stringResource(SharedRes.strings.cancel.resourceId))
                    }
                    if (state.foundUsers.isNotEmpty()) {
                        Button(
                            modifier = Modifier
                                .wrapContentWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.extraSmall,
                            colors = ButtonDefaults.elevatedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceContainer)
                            ),
                            onClick = { onAction(RaidFormAction.OnAddFoundUsers) }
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
    ElevatedCard(
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = MaterialTheme.shapes.extraSmall
            ),
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            SubcomposeAsyncImage(
                modifier = Modifier.size(48.dp),
                model = ImageRequest.Builder(LocalContext.current)
                    .data(user.avatar)
                    .crossfade(true)
                    .build(),
                contentDescription = "User avatar",
                loading = {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .shimmer()
                    )
                }
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                val offline = stringResource(SharedRes.strings.offline.resourceId)
                val online = stringResource(SharedRes.strings.online.resourceId)
                val busy = stringResource(SharedRes.strings.busy.resourceId)
                val away = stringResource(SharedRes.strings.away.resourceId)
                val snooze = stringResource(SharedRes.strings.snooze.resourceId)
                val lookingToTrade = stringResource(SharedRes.strings.looking_to_trade.resourceId)
                val lookingToPlay = stringResource(SharedRes.strings.looking_to_play.resourceId)
                val unknown = stringResource(SharedRes.strings.unknown.resourceId)
                Text(user.personaName, style = MaterialTheme.typography.titleMedium)
                Text(user.steamId, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = when(user.personaState) {
                        0 -> offline
                        1 -> online
                        2 -> busy
                        3 -> away
                        4 -> snooze
                        5 -> lookingToTrade
                        6 -> lookingToPlay
                        else -> unknown
                    },
                    color = personaStateColor(user.personaState),
                    style = MaterialTheme.typography.bodyMedium
                )
                user.lastLogoff?.let {
                    val formatted = formatLocalDateTime(
                        Instant.fromEpochSeconds(it).toLocalDateTime(TimeZone.currentSystemDefault())
                    )
                    Text(
                        stringResource(SharedRes.strings.last_logoff.resourceId, formatted),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                user.gameId?.let {
                    Text(
                        stringResource(SharedRes.strings.game.resourceId, it),
                        style = MaterialTheme.typography.bodySmall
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
