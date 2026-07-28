package pl.cuyer.rusthub.android.feature.raid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppButton
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppPill
import pl.cuyer.rusthub.android.designsystem.AppSwitch
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidFormAction
import pl.cuyer.rusthub.presentation.features.raid.RaidFormState
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalTime::class,
    ExperimentalLayoutApi::class,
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
    BindEffect(permissionsController)

    val nameState = rememberSyncedTextFieldState(state.value.name)
    val descriptionState = rememberSyncedTextFieldState(state.value.description)

    LaunchedEffect(nameState) {
        snapshotFlow { nameState.text.toString() }.collect { onAction(RaidFormAction.OnNameChange(it)) }
    }
    LaunchedEffect(descriptionState) {
        snapshotFlow { descriptionState.text.toString() }
            .collect { onAction(RaidFormAction.OnDescriptionChange(it)) }
    }

    val now = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()) }
    var selectedDate by remember { mutableStateOf(state.value.dateTime.substringBefore(' ')) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val todayUtc = remember {
        Clock.System.now()
            .toLocalDateTime(TimeZone.UTC).date
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    }
    val datePickerState = rememberDatePickerState(
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtc
        }
    )
    val timePickerState = rememberTimePickerState(
        initialHour = now.hour,
        initialMinute = now.minute,
        is24Hour = true
    )

    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    val title = if (state.value.id == null) {
                        stringResource(SharedRes.strings.new_raid.resourceId)
                    } else {
                        stringResource(SharedRes.strings.edit_raid.resourceId)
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
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.back.resourceId),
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
                .clickable(interactionSource = interactionSource, indication = null) {
                    focusManager.clearFocus()
                }
        ) {
            val currentState = state.value
            SteamUserSearchDialog(
                visible = currentState.searchDialogVisible,
                searchQuery = currentState.searchQuery,
                searchLoading = currentState.searchLoading,
                foundUsers = currentState.foundUsers,
                selectedFoundIds = currentState.selectedFoundIds,
                searchNotFound = currentState.searchNotFound,
                onQueryChange = { onAction(RaidFormAction.OnSearchQueryChange(it)) },
                onSearch = { onAction(RaidFormAction.OnSearchUser) },
                onToggleUser = { onAction(RaidFormAction.OnToggleFoundUser(it)) },
                onDismiss = { onAction(RaidFormAction.OnDismissSearch) },
                onAddUsers = { onAction(RaidFormAction.OnAddFoundUsers) },
            )

            if (showDatePicker) {
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        AppTextButton(onClick = {
                            val millis = datePickerState.selectedDateMillis
                            if (millis != null) {
                                val picked = Instant.fromEpochMilliseconds(millis)
                                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                selectedDate = "%04d-%02d-%02d".format(
                                    picked.year,
                                    picked.month.number,
                                    picked.day
                                )
                                showTimePicker = true
                            }
                            showDatePicker = false
                        }) { Text(stringResource(SharedRes.strings.ok.resourceId)) }
                    },
                    dismissButton = {
                        AppTextButton(onClick = { showDatePicker = false }) {
                            Text(stringResource(SharedRes.strings.cancel.resourceId))
                        }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }

            if (showTimePicker) {
                TimePickerDialog(
                    onDismissRequest = { showTimePicker = false },
                    confirmButton = {
                        AppTextButton(onClick = {
                            showTimePicker = false
                            onAction(
                                RaidFormAction.OnDateTimeChange(
                                    "$selectedDate %02d:%02d".format(
                                        timePickerState.hour,
                                        timePickerState.minute
                                    )
                                )
                            )
                        }) { Text(stringResource(SharedRes.strings.ok.resourceId)) }
                    },
                    title = { Text(stringResource(SharedRes.strings.select_time.resourceId)) },
                    dismissButton = {
                        AppTextButton(onClick = { showTimePicker = false }) {
                            Text(stringResource(SharedRes.strings.cancel.resourceId))
                        }
                    }
                ) {
                    TimePicker(state = timePickerState)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxHeight()
                    .widthIn(max = RaidFormMaxWidth)
                    .padding(spacing.medium)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.medium)
            ) {
                Text(
                    text = stringResource(SharedRes.strings.raid_form_info.resourceId),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (state.value.subscriptionKnown && !state.value.isPro) {
                    FreeTierBanner(
                        raidLimit = state.value.raidLimit,
                        onClick = { onAction(RaidFormAction.OnUpgradeClick) },
                    )
                }
                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = nameState,
                    labelText = stringResource(SharedRes.strings.raid_name.resourceId),
                    placeholderText = "",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    isError = state.value.nameError,
                    errorText = stringResource(SharedRes.strings.required.resourceId),
                    maxLength = 50,
                    showCharacterCounter = true,
                )
                val formattedDate = remember(state.value.dateTime) {
                    try {
                        formatLocalDateTime(
                            LocalDateTime.parse(state.value.dateTime.replace(' ', 'T'))
                        )
                    } catch (e: Exception) {
                        state.value.dateTime
                    }
                }
                val dateTimeState = rememberSyncedTextFieldState(formattedDate)
                AppTextField(
                    textFieldState = dateTimeState,
                    labelText = stringResource(SharedRes.strings.raid_date_time.resourceId),
                    placeholderText = "",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    readOnly = true,
                    trailingIcon = {
                        Icon(Icons.Default.CalendarToday, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusEvent {
                            if (it.isFocused) {
                                showDatePicker = true
                                focusManager.clearFocus()
                            }
                        }
                )

                PlayersSection(
                    steamIds = state.value.steamIds,
                    knownUsers = state.value.knownUsers,
                    isPrefetchingUsers = state.value.isPrefetchingUsers,
                    onAdd = { onAction(RaidFormAction.OnAddPlayersClick) },
                    onRemove = { id -> onAction(RaidFormAction.OnRemoveSteamId(id)) }
                )

                AppTextField(
                    modifier = Modifier.fillMaxWidth(),
                    textFieldState = descriptionState,
                    labelText = stringResource(SharedRes.strings.description.resourceId),
                    placeholderText = "",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    maxLength = 200,
                    lineLimits = TextFieldLineLimits.MultiLine(),
                    showCharacterCounter = true
                )

                NotificationsSection(
                    raidStartReminderEnabled = state.value.raidStartReminderEnabled,
                    presenceOfflineToOnlineEnabled = state.value.presenceOfflineToOnlineEnabled,
                    presenceOnlineToOfflineEnabled = state.value.presenceOnlineToOfflineEnabled,
                    isPro = state.value.isPro,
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

                AppFilledButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onAction(RaidFormAction.OnSave) },
                    isLoading = state.value.isSaving,
                ) {
                    val textRes = if (state.value.id == null) {
                        SharedRes.strings.save
                    } else {
                        SharedRes.strings.update
                    }
                    Text(stringResource(textRes.resourceId))
                }
            }
        }
    }
}

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
private fun PlayersSection(
    steamIds: ImmutableList<String>,
    knownUsers: ImmutableMap<String, SteamUser>,
    isPrefetchingUsers: Boolean,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            Text(
                text = stringResource(SharedRes.strings.raid_players.resourceId),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
                text = stringResource(SharedRes.strings.raid_target_hint.resourceId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(SharedRes.strings.presence_tracking_disclaimer.resourceId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (steamIds.isEmpty()) {
                Text(
                    text = stringResource(SharedRes.strings.no_players_added.resourceId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (isPrefetchingUsers && steamIds.none { knownUsers[it] != null }) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.small),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    steamIds.forEach { _ ->
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .width(140.dp)
                                .clip(MaterialTheme.shapes.small)
                                .shimmer()
                        )
                    }
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.small),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    steamIds.forEach { id ->
                        val user = knownUsers[id]
                        val label = user?.personaName ?: id
                        val removeDesc = stringResource(SharedRes.strings.remove_player.resourceId)
                        InputChip(
                            selected = false,
                            onClick = { onRemove(id) },
                            shape = MaterialTheme.shapes.extraSmall,
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = user?.avatar?.let { avatar ->
                                {
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(avatar)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(InputChipDefaults.AvatarSize),
                                        loading = {
                                            Box(
                                                modifier = Modifier
                                                    .size(InputChipDefaults.AvatarSize)
                                                    .shimmer()
                                            )
                                        }
                                    )
                                }
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = removeDesc,
                                    modifier = Modifier.size(InputChipDefaults.IconSize),
                                )
                            },
                        )
                    }
                }
            }
            AppButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onAdd,
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(InputChipDefaults.IconSize),
                )
                Text(
                    text = stringResource(SharedRes.strings.add_players.resourceId),
                    modifier = Modifier.padding(start = spacing.small),
                )
            }
        }
    }
}

@Composable
private fun rememberSyncedTextFieldState(value: String): TextFieldState {
    val state = rememberTextFieldState(value)
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}

@Composable
private fun FreeTierBanner(raidLimit: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Notifications, contentDescription = null)
            Text(
                text = stringResource(SharedRes.strings.raids_pro_banner.resourceId, raidLimit),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = spacing.small),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationsSection(
    raidStartReminderEnabled: Boolean,
    presenceOfflineToOnlineEnabled: Boolean,
    presenceOnlineToOfflineEnabled: Boolean,
    isPro: Boolean,
    onToggleRaidStartReminder: (Boolean) -> Unit,
    onTogglePresenceOfflineToOnline: (Boolean) -> Unit,
    onTogglePresenceOnlineToOffline: (Boolean) -> Unit,
    onUpgradeClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.small),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
                    ) {
                        Text(
                            text = stringResource(
                                SharedRes.strings.raid_notifications_label.resourceId
                            ),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        if (!isPro) {
                            AppPill(
                                text = stringResource(SharedRes.strings.pro_badge.resourceId),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                textStyle = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            SharedRes.strings.raid_notifications_support.resourceId
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            NotificationToggleRow(
                label = stringResource(SharedRes.strings.raid_start_reminder_label.resourceId),
                description = stringResource(
                    SharedRes.strings.raid_start_reminder_support.resourceId
                ),
                checked = raidStartReminderEnabled,
                isPro = isPro,
                onUpgradeClick = onUpgradeClick,
                onToggle = onToggleRaidStartReminder,
            )
            NotificationToggleRow(
                label = stringResource(SharedRes.strings.raid_presence_online_label.resourceId),
                description = stringResource(
                    SharedRes.strings.raid_presence_online_support.resourceId
                ),
                checked = presenceOfflineToOnlineEnabled,
                isPro = isPro,
                onUpgradeClick = onUpgradeClick,
                onToggle = onTogglePresenceOfflineToOnline,
            )
            NotificationToggleRow(
                label = stringResource(SharedRes.strings.raid_presence_offline_label.resourceId),
                description = stringResource(
                    SharedRes.strings.raid_presence_offline_support.resourceId
                ),
                checked = presenceOnlineToOfflineEnabled,
                isPro = isPro,
                onUpgradeClick = onUpgradeClick,
                onToggle = onTogglePresenceOnlineToOffline,
            )
            Text(
                text = stringResource(SharedRes.strings.raid_presence_monitoring_hint.resourceId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.xsmall),
            )
        }
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    isPro: Boolean,
    onUpgradeClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xsmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMediumEmphasized,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppSwitch(
            isChecked = { checked },
            onCheckedChange = { value ->
                if (!isPro && value) {
                    onUpgradeClick()
                } else {
                    onToggle(value)
                }
            },
        )
    }
}

private val RaidFormMaxWidth = 720.dp
