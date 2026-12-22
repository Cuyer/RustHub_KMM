package pl.cuyer.rusthub.ui.feature.raid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.isInputValid
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.flow.drop
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.add_players
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.description
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.edit_raid
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.new_raid
import pl.cuyer.rusthub.no_players_added
import pl.cuyer.rusthub.ok
import pl.cuyer.rusthub.pro
import pl.cuyer.rusthub.raid_date_in_past
import pl.cuyer.rusthub.raid_date_time
import pl.cuyer.rusthub.raid_details
import pl.cuyer.rusthub.raid_name
import pl.cuyer.rusthub.raid_notifications_label
import pl.cuyer.rusthub.raid_notifications_pro_only
import pl.cuyer.rusthub.raid_players
import pl.cuyer.rusthub.raid_presence_monitoring_hint
import pl.cuyer.rusthub.raid_presence_offline_label
import pl.cuyer.rusthub.raid_presence_offline_support
import pl.cuyer.rusthub.raid_presence_online_label
import pl.cuyer.rusthub.raid_presence_online_support
import pl.cuyer.rusthub.raid_start_reminder_label
import pl.cuyer.rusthub.raid_start_reminder_support
import pl.cuyer.rusthub.raid_target_hint
import pl.cuyer.rusthub.remove_player
import pl.cuyer.rusthub.required
import pl.cuyer.rusthub.save
import pl.cuyer.rusthub.select_time
import pl.cuyer.rusthub.update
import pl.cuyer.rusthub.upgrade
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPill
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.theme.labelAccentColor
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.util.rememberIsWideWindow
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidDateTimeError
import pl.cuyer.rusthub.presentation.features.raid.RaidFormAction
import pl.cuyer.rusthub.presentation.features.raid.RaidFormState
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.util.platformUses24HourClock
import pl.cuyer.rusthub.ui.util.rememberScreenHeightDp

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalTime::class,
)
@Composable
fun RaidFormScreen(
    onNavigateUp: () -> Unit,
    state: State<RaidFormState>,
    onAction: (RaidFormAction) -> Unit,
) {
    LifecycleEventEffect(
        Lifecycle.Event.ON_RESUME,
    ) {
        onAction(RaidFormAction.OnResume)
    }

    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    val nameState = rememberSyncedTextFieldState(state.value.name) {
        onAction(RaidFormAction.OnNameChange(it))
    }
    val descriptionState = rememberSyncedTextFieldState(state.value.description) {
        onAction(RaidFormAction.OnDescriptionChange(it))
    }

    val focusManager = LocalFocusManager.current

    Scaffold(
        // Transparent container lets RustHubBackground's gradient show through; the default
        // `background` color would paint an opaque slab over it like every other screen avoids.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    val title = if (state.value.id == null) {
                        stringResource(SharedRes.strings.new_raid)
                    } else {
                        stringResource(SharedRes.strings.edit_raid)
                    }
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.back),
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                }
        ) {
            val currentState = state.value
            RaidPlayerPickerBottomSheet(
                state = currentState,
                onAction = onAction,
            )

            RaidDateTimePickers(state = currentState, onAction = onAction)

            // Each section is a block the two layouts arrange differently; the
            // blocks themselves do not know which layout they are in.
            val detailsBlock: @Composable () -> Unit = {
                RaidDetailsSection(
                    nameState = nameState,
                    descriptionState = descriptionState,
                    formattedDateTime = currentState.formattedDateTime,
                    nameError = currentState.nameError,
                    dateTimeError = currentState.dateTimeError,
                    onDateTimeClick = {
                        focusManager.clearFocus()
                        onAction(RaidFormAction.OnDateTimeFieldClick)
                    },
                )
            }
            val playersBlock: @Composable () -> Unit = {
                PlayersSection(
                    steamIds = state.value.steamIds,
                    knownUsers = state.value.knownUsers,
                    isPrefetchingUsers = state.value.isPrefetchingUsers,
                    onAdd = { onAction(RaidFormAction.OnAddPlayersClick) },
                    onRemove = { id -> onAction(RaidFormAction.OnRemoveSteamId(id)) }
                )
            }
            val notificationsBlock: @Composable () -> Unit = {
                NotificationsSection(
                    raidStartReminderEnabled = state.value.raidStartReminderEnabled,
                    presenceOfflineToOnlineEnabled = state.value.presenceOfflineToOnlineEnabled,
                    presenceOnlineToOfflineEnabled = state.value.presenceOnlineToOfflineEnabled,
                    isPro = state.value.isPro,
                    subscriptionKnown = state.value.subscriptionKnown,
                    onToggleRaidStartReminder = {
                        onAction(RaidFormAction.OnToggleRaidStartReminder(it))
                    },
                    onTogglePresenceOfflineToOnline = {
                        onAction(RaidFormAction.OnTogglePresenceOfflineToOnline(it))
                    },
                    onTogglePresenceOnlineToOffline = {
                        onAction(RaidFormAction.OnTogglePresenceOnlineToOffline(it))
                    },
                    onUpgradeClick = { onAction(RaidFormAction.OnUpgradeClick) },
                )
            }
            val saveBlock: @Composable () -> Unit = {
                AppFilledButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onAction(RaidFormAction.OnSave) },
                    // Mirrors the ViewModel's own guard instead of re-deriving it here.
                    enabled = currentState.canSave,
                    isLoading = currentState.isSaving,
                ) {
                    val textRes = if (state.value.id == null) {
                        SharedRes.strings.save
                    } else {
                        SharedRes.strings.update
                    }
                    Text(stringResource(textRes))
                }
            }
            if (rememberIsWideWindow()) {
                // Two columns at expanded width: the details on the left, the
                // players, the alerts and the save button on the right. One
                // 720 dp column on a phone on its side left half the width
                // empty and put every field but the first under the ad.
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .widthIn(max = RaidFormWideMaxWidth)
                        .padding(spacing.medium)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.large),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.medium),
                    ) {
                        detailsBlock()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.medium),
                    ) {
                        playersBlock()
                        notificationsBlock()
                        saveBlock()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .widthIn(max = RaidFormMaxWidth)
                        .padding(spacing.medium)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.medium)
                ) {
                    detailsBlock()
                    playersBlock()
                    notificationsBlock()
                    saveBlock()
                }
            }
        }
    }
}

@Composable
private fun RaidDetailsSection(
    nameState: TextFieldState,
    descriptionState: TextFieldState,
    formattedDateTime: String,
    nameError: Boolean,
    dateTimeError: RaidDateTimeError?,
    onDateTimeClick: () -> Unit,
) {
    val dateTimeState = rememberSyncedTextFieldState(formattedDateTime) { }
    RaidFormSection(
        title = stringResource(SharedRes.strings.raid_details),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = nameState,
                    labelText = stringResource(SharedRes.strings.raid_name),
                    placeholderText = "",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    isError = nameError,
                    errorText = stringResource(SharedRes.strings.required),
                    maxLength = 50,
                    showCharacterCounter = true,
                )
                val openPickerLabel = stringResource(SharedRes.strings.select_time)
                val dateTimeLabel = stringResource(SharedRes.strings.raid_date_time)
                val dateTimeErrorText = when (dateTimeError) {
                    RaidDateTimeError.IN_PAST ->
                        stringResource(SharedRes.strings.raid_date_in_past)

                    RaidDateTimeError.UNPARSEABLE ->
                        stringResource(SharedRes.strings.error_oops)

                    null -> null
                }
                // The overlay below is the only node a screen reader sees here, so it
                // carries the whole control's name rather than leaving the date on one
                // node and an anonymous "Button" on the next.
                val dateTimeDescription = "$dateTimeLabel: ${dateTimeState.text}"
                Box(modifier = Modifier.fillMaxWidth()) {
                    AppTextField(
                        textFieldState = dateTimeState,
                        labelText = dateTimeLabel,
                        placeholderText = "",
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                        readOnly = true,
                        isError = dateTimeError != null,
                        errorText = dateTimeErrorText,
                        trailingIcon = {
                            Icon(Icons.Default.CalendarToday, contentDescription = null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            // The field must never take focus: opening the picker from a focus
                            // event fires on IME "Next" and on keyboard/TalkBack traversal too.
                            .focusProperties { canFocus = false }
                            // ...and it must not be a stop of its own either: the label and
                            // the value are re-announced by the overlay, which is the node
                            // that can actually be activated.
                            .clearAndSetSemantics { },
                    )
                    // Declared last so it sits above the field and wins the tap.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .semantics {
                                contentDescription = dateTimeDescription
                                // Cleared off the field above with everything else, so
                                // the overlay re-states it or nothing does.
                                dateTimeErrorText?.let { error(it) }
                            }
                            .clickable(
                                onClickLabel = openPickerLabel,
                                role = Role.Button,
                                onClick = onDateTimeClick,
                            )
                    )
                }
                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = descriptionState,
                    labelText = stringResource(SharedRes.strings.description),
                    placeholderText = "",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    maxLength = 200,
                    lineLimits = TextFieldLineLimits.MultiLine(),
                    showCharacterCounter = true,
                )
            }
        }
    }
}

@Composable
private fun PlayersSection(
    steamIds: ImmutableList<String>,
    knownUsers: ImmutableMap<String, SteamUser>,
    isPrefetchingUsers: Boolean,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    RaidFormSection(
        title = stringResource(SharedRes.strings.raid_players),
    ) {
        Text(
            text = stringResource(SharedRes.strings.raid_target_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = spacing.xsmall),
        )
        if (isPrefetchingUsers && steamIds.isNotEmpty() && steamIds.none(knownUsers::containsKey)) {
            steamIds.forEach { PlayerRowShimmer() }
        } else {
            steamIds.forEach { steamId ->
                RaidPlayerRow(
                    steamId = steamId,
                    user = knownUsers[steamId],
                    onRemove = { onRemove(steamId) },
                )
            }
        }
        AppListItem(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth(),
            leadingContent = {
                Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null)
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Default.ArrowRight,
                    contentDescription = null,
                )
            },
            supportingContent = if (steamIds.isEmpty()) {
                {
                    Text(
                        text = stringResource(SharedRes.strings.no_players_added),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                null
            },
        ) {
            Text(stringResource(SharedRes.strings.add_players))
        }
    }
}

@Composable
private fun RaidPlayerRow(
    steamId: String,
    user: SteamUser?,
    onRemove: () -> Unit,
) {
    val playerName = user?.personaName ?: steamId
    val removeDescription = stringResource(SharedRes.strings.remove_player)
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        leadingContent = { RaidPlayerAvatar(user) },
        trailingContent = {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "$removeDescription: $playerName",
                )
            }
        },
        supportingContent = {
            Text(
                text = steamId,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            text = playerName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RaidPlayerAvatar(user: SteamUser?) {
    val avatar = user?.avatar.orEmpty()
    Box(
        modifier = Modifier
            .size(PlayerAvatarSize)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar.isBlank()) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                modifier = Modifier.size(PlayerIconSize),
            )
        } else {
            SubcomposeAsyncImage(
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                model = rememberImageRequest(avatar),
                contentDescription = null,
                loading = {
                    Box(modifier = Modifier.fillMaxSize().shimmer())
                },
                error = {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(PlayerIconSize),
                    )
                },
            )
        }
    }
}

@Composable
private fun PlayerRowShimmer() {
    AppListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(PlayerAvatarSize)
                    .clip(MaterialTheme.shapes.small)
                    .shimmer(),
            )
        },
        supportingContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(12.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer(),
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .height(16.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer(),
        )
    }
}

/**
 * Date first, then time. Both dialogs are driven purely by [RaidFormState]; the screen keeps no
 * date state of its own, so a rotation mid-pick resumes where the user left off. The only local
 * state is the time picker's dial/keyboard mode, which is a view concern the ViewModel never sees.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class)
@Composable
private fun RaidDateTimePickers(
    state: RaidFormState,
    onAction: (RaidFormAction) -> Unit,
) {
    if (state.datePickerVisible) {
        val minDate = state.minSelectableDateUtcMillis
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.datePickerInitialUtcMillis,
            yearRange = remember(minDate) {
                val firstYear = Instant.fromEpochMilliseconds(minDate)
                    .toLocalDateTime(TimeZone.UTC).year
                firstYear..(firstYear + SelectableYearSpan)
            },
            selectableDates = remember(minDate) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= minDate
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { onAction(RaidFormAction.OnDismissDateTimePicker) },
            confirmButton = {
                AppTextButton(
                    enabled = datePickerState.selectedDateMillis != null,
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            onAction(RaidFormAction.OnDatePicked(it))
                        }
                    },
                ) { Text(stringResource(SharedRes.strings.ok)) }
            },
            dismissButton = {
                AppTextButton(onClick = { onAction(RaidFormAction.OnDismissDateTimePicker) }) {
                    Text(stringResource(SharedRes.strings.cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (state.timePickerVisible) {
        val timePickerState = rememberTimePickerState(
            initialHour = state.timePickerInitialHour,
            initialMinute = state.timePickerInitialMinute,
            is24Hour = platformUses24HourClock(),
        )
        // TimePickerDisplayMode is a value class and not Saveable, so the flag behind it is what
        // survives rotation.
        val keyboardEntry = rememberSaveable { mutableStateOf(false) }
        // Below this height Material renders text entry only, so offering the toggle there would
        // advertise a dial mode that never shows up.
        val dialFits = rememberScreenHeightDp() >
            TimePickerDialogDefaults.MinHeightForTimePicker
        val displayMode = if (keyboardEntry.value || !dialFits) {
            TimePickerDisplayMode.Input
        } else {
            TimePickerDisplayMode.Picker
        }
        TimePickerDialog(
            onDismissRequest = { onAction(RaidFormAction.OnDismissDateTimePicker) },
            title = { Text(stringResource(SharedRes.strings.select_time)) },
            modeToggleButton = {
                if (dialFits) {
                    TimePickerDialogDefaults.DisplayModeToggle(
                        displayMode = displayMode,
                        onDisplayModeChange = { keyboardEntry.value = !keyboardEntry.value },
                    )
                }
            },
            confirmButton = {
                AppTextButton(
                    // Typed entry can hold an out-of-range value (e.g. "99" minutes); committing
                    // it would schedule the raid at a time the picker never actually showed.
                    enabled = timePickerState.isInputValid,
                    onClick = {
                        onAction(
                            RaidFormAction.OnTimePicked(
                                hour = timePickerState.hour,
                                minute = timePickerState.minute,
                            )
                        )
                    },
                ) { Text(stringResource(SharedRes.strings.ok)) }
            },
            dismissButton = {
                AppTextButton(onClick = { onAction(RaidFormAction.OnDismissDateTimePicker) }) {
                    Text(stringResource(SharedRes.strings.cancel))
                }
            },
        ) {
            if (displayMode == TimePickerDisplayMode.Picker) {
                TimePicker(state = timePickerState)
            } else {
                TimeInput(state = timePickerState)
            }
        }
    }
}

/**
 * Bridges a [TextFieldState] to the ViewModel. Only adopts an incoming value the field did not
 * produce itself — echoing every round trip back drops characters when typing outpaces state.
 */
@Composable
private fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val lastEmitted = remember { mutableStateOf(value) }
    // The effect is keyed on the never-changing state instance, so without this the collector
    // would call the onValueChange captured on first composition forever.
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { text ->
                lastEmitted.value = text
                currentOnValueChange(text)
            }
    }
    LaunchedEffect(value) {
        if (value != lastEmitted.value) {
            lastEmitted.value = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationsSection(
    raidStartReminderEnabled: Boolean,
    presenceOfflineToOnlineEnabled: Boolean,
    presenceOnlineToOfflineEnabled: Boolean,
    isPro: Boolean,
    subscriptionKnown: Boolean,
    onToggleRaidStartReminder: (Boolean) -> Unit,
    onTogglePresenceOfflineToOnline: (Boolean) -> Unit,
    onTogglePresenceOnlineToOffline: (Boolean) -> Unit,
    onUpgradeClick: () -> Unit,
) {
    RaidFormSection(
        title = stringResource(SharedRes.strings.raid_notifications_label),
        badgeText = if (subscriptionKnown && !isPro) {
            stringResource(SharedRes.strings.pro)
        } else {
            null
        },
    ) {
        if (subscriptionKnown && !isPro) {
            AppListItem(
                onClick = onUpgradeClick,
                modifier = Modifier.fillMaxWidth(),
                leadingContent = {
                    Icon(imageVector = Icons.Default.Notifications, contentDescription = null)
                },
                trailingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowRight,
                        contentDescription = null,
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(
                            SharedRes.strings.raid_notifications_pro_only
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                Text(stringResource(SharedRes.strings.upgrade))
            }
        }
        NotificationToggleRow(
            label = stringResource(SharedRes.strings.raid_start_reminder_label),
            description = stringResource(SharedRes.strings.raid_start_reminder_support),
            checked = raidStartReminderEnabled,
            enabled = isPro,
            onToggle = onToggleRaidStartReminder,
        )
        NotificationToggleRow(
            label = stringResource(SharedRes.strings.raid_presence_online_label),
            description = stringResource(SharedRes.strings.raid_presence_online_support),
            checked = presenceOfflineToOnlineEnabled,
            enabled = isPro,
            onToggle = onTogglePresenceOfflineToOnline,
        )
        NotificationToggleRow(
            label = stringResource(SharedRes.strings.raid_presence_offline_label),
            description = stringResource(SharedRes.strings.raid_presence_offline_support),
            checked = presenceOnlineToOfflineEnabled,
            enabled = isPro,
            onToggle = onTogglePresenceOnlineToOffline,
        )
        Text(
            text = stringResource(SharedRes.strings.raid_presence_monitoring_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = spacing.xsmall,
                top = spacing.xsmall,
                end = spacing.xsmall,
            ),
        )
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val stateDescription = stringResource(
        if (checked) SharedRes.strings.enabled
        else SharedRes.strings.disabled
    )
    AppListItem(
        onClick = { onToggle(!checked) },
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                this.stateDescription = stateDescription
            },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        supportingContent = {
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(text = label)
    }
}

@Composable
private fun RaidFormSection(
    title: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(labelAccentColor()),
            )
            Text(
                text = title,
                // On the title, not the Row: the Row is unmerged, so heading
                // navigation landed on a node with no text of its own.
                modifier = Modifier
                    .weight(1f)
                    .padding(start = spacing.xmedium)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            if (badgeText != null) {
                AppPill(
                    text = badgeText,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    textStyle = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
            content = content,
        )
    }
}

/** Raids are near-term, so the date picker's year menu covers today plus the next two years. */
private const val SelectableYearSpan = 2
private val RaidFormMaxWidth = 720.dp
private val RaidFormWideMaxWidth = 1100.dp
private val PlayerAvatarSize = 48.dp
private val PlayerIconSize = 24.dp
