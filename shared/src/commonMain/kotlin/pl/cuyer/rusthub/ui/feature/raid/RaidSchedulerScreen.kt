@file:OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    kotlin.time.ExperimentalTime::class
)

package pl.cuyer.rusthub.ui.feature.raid

import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.SubcomposeAsyncImage
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.delete
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.new_raid
import pl.cuyer.rusthub.not_selected
import pl.cuyer.rusthub.offline_cached_raids_info
import pl.cuyer.rusthub.raids
import pl.cuyer.rusthub.raids_empty_body
import pl.cuyer.rusthub.raids_empty_title
import pl.cuyer.rusthub.raids_pro_banner
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.select_raid
import pl.cuyer.rusthub.selected
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.rememberImageRequest
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.SettingsIconButton
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerAction
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerState
import pl.cuyer.rusthub.presentation.model.RaidTimingUi

private val SinglePaneListMaxWidth = 720.dp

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
    // Store screenshots run under the automation flag and need raids on the
    // board; the view model seeds them once and ignores repeats.
    val automatedRun = isAutomatedRun()
    LaunchedEffect(automatedRun) {
        if (automatedRun) onAction(RaidSchedulerAction.OnAutomatedRun)
    }
    val loaded = !state.value.isInitialLoading
    LaunchedEffect(automatedRun, loaded, raids.isEmpty()) {
        if (automatedRun && loaded && raids.isEmpty()) onAction(RaidSchedulerAction.OnSeedDemoRaids)
    }
    val selectionMode = selectedIds.isNotEmpty()
    // Selection mode is a transient mode, so Back should leave the mode, not the
    // screen. Without this, Back walked out of the raid list with rows still
    // selected and the delete icon still in the app bar when you came back - and
    // the predictive-back gesture previewed the whole screen sliding away rather
    // than the mode ending.
    BackHandler(enabled = selectionMode) {
        onAction(RaidSchedulerAction.OnClearSelection)
    }
    // Sliced so per-row reads below don't subscribe every row to the whole state
    // object; rows then only recompose when the map they read actually changes.
    val raidTimings by remember(state) { derivedStateOf { state.value.raidTimings } }
    val users by remember(state) { derivedStateOf { state.value.users } }
    val pullToRefreshState = rememberPullToRefreshState()
    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    // Deferred out of the FAB slot's composition: [lastScrolledForward] and
    // [canScrollBackward] change nearly every scroll frame, so reading them
    // directly there recomposes the FAB continuously during a fling. Mirrors
    // the scroll-to-top FAB pattern on the other list screens.
    var fabVisible by remember { mutableStateOf(true) }
    // Expanded (icon + label) only while the list sits at its top; a scroll
    // collapses it to the icon and the spring re-extends it on the way back.
    var fabExpanded by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { !listState.canScrollBackward }
            .collect { fabExpanded = it }
    }
    LaunchedEffect(listState) {
        snapshotFlow { !listState.lastScrolledForward || !listState.canScrollBackward }
            .distinctUntilChanged()
            .collect { fabVisible = it }
    }

    val isShortWindow = rememberIsShortWindow()
    // Room for the FAB under the last card: its height plus a margin, so the
    // card can scroll out from under it instead of ending behind it.
    val fabClearance = (if (isShortWindow) 56.dp else 80.dp) + spacing.medium
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    // The bar's connection rides on the content INSIDE the pull box, never on
    // this Scaffold — see [AppPullToRefreshBox] for the consumption-order
    // argument. Remembered so the pull box stays skippable across recompositions.
    val appBarNestedScroll = remember(scrollBehavior) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    }
    val reduceMotion = prefersReducedMotion()
    Scaffold(
        // Let RustHubBackground's gradient show through instead of the Scaffold's
        // opaque surface, matching every other top-level list screen.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            // Hide the FAB while scrolling down; bring it back on scroll-up
            // or when the list is back at the top.
            val newRaid = stringResource(SharedRes.strings.new_raid)
            val fabIcon: @Composable () -> Unit = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    // The label carries the name while expanded; collapsed,
                    // the icon has to.
                    contentDescription = if (fabExpanded) null else newRaid,
                )
            }
            val fabText: @Composable () -> Unit = { Text(newRaid) }
            val fabModifier = Modifier
                .testTag(TestTags.RAID_FAB)
                .animateFloatingActionButton(
                    visible = fabVisible,
                    alignment = Alignment.BottomEnd,
                )
            // The medium FAB is 80 dp tall. In a short window it sat over the
            // only raid on screen, so a phone on its side gets the standard
            // 56 dp one; the list pads its end so the last card scrolls clear.
            if (isShortWindow) {
                ExtendedFloatingActionButton(
                    onClick = { onAction(RaidSchedulerAction.OnAddClick) },
                    expanded = fabExpanded,
                    icon = fabIcon,
                    text = fabText,
                    modifier = fabModifier,
                )
            } else {
                MediumExtendedFloatingActionButton(
                    onClick = { onAction(RaidSchedulerAction.OnAddClick) },
                    expanded = fabExpanded,
                    icon = fabIcon,
                    text = fabText,
                    modifier = fabModifier,
                )
            }
        },
        topBar = {
            Column {
                AppAdaptiveTopAppBar(
                    scrollBehavior = scrollBehavior,
                    colors = appTopAppBarColors(),
                    title = {
                        Text(text = stringResource(SharedRes.strings.raids))
                    },
                    actions = {
                        AnimatedVisibility(
                            visible = selectionMode,
                            // The slide-and-scale is decoration on a control that
                            // appears the moment a row is selected, so it drops to a
                            // plain cross-fade when the OS asks for less motion.
                            enter = if (reduceMotion) {
                                fadeIn(
                                    animationSpec = MaterialTheme.motionScheme
                                        .defaultEffectsSpec(),
                                )
                            } else {
                                slideInHorizontally(
                                    initialOffsetX = { it },
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                ) + scaleIn(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                )
                            },
                            exit = if (reduceMotion) {
                                fadeOut(
                                    animationSpec = MaterialTheme.motionScheme
                                        .defaultEffectsSpec(),
                                )
                            } else {
                                slideOutHorizontally(
                                    targetOffsetX = { it },
                                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                )
                            }
                        ) {
                            Row {
                                val delete = stringResource(SharedRes.strings.delete)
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
                        SettingsIconButton()
                    }
                )
                OfflineCachedBanner(
                    visible = !state.value.isConnected,
                    text = stringResource(SharedRes.strings.offline_cached_raids_info),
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
                                SharedRes.strings.raids_pro_banner,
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
                .testTag(TestTags.RAID_LIST),
            appBarNestedScroll = appBarNestedScroll,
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
                                // No window inset: the Scaffold's innerPadding is
                                // already applied and consumed above, and
                                // asPaddingValues() reads the raw inset regardless,
                                // so this added the nav bar a second time and left a
                                // dead strip under the last row.
                                top = 0.dp,
                                bottom = fabClearance,
                                start = 0.dp,
                                end = 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
                            horizontalAlignment = Alignment.CenterHorizontally,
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
                                        .widthIn(max = SinglePaneListMaxWidth)
                                        .fillMaxWidth()
                                        .animateItem()
                                )
                            }
                        }
                    }
                    RaidListContentState.Error -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST),
                            contentPadding = PaddingValues(bottom = fabClearance),
                        ) {
                            item(key = "error", contentType = "error") {
                                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                    RaidStateMessage(
                                        icon = "(×_×)",
                                        message = stringResource(SharedRes.strings.error_oops),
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
                            contentPadding = PaddingValues(bottom = fabClearance),
                        ) {
                            item(key = "empty", contentType = "empty") {
                                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                    RaidFirstUseMessage()
                                }
                            }
                        }
                    }
                    RaidListContentState.Content -> {
                        val haptics = LocalHapticFeedback.current
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = fabClearance),
                            verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(TestTags.RAID_LIST)
                        ) {
                            itemsIndexed(raids, key = { _, raid -> raid.id }) { _, raid ->
                                // Only the users this row can actually show. A presence
                                // update elsewhere in the global map then produces an
                                // equal per-row map and the row skips, instead of every
                                // row recomposing on any single user's change.
                                val rowUsers = remember(users, raid.steamIds) {
                                    raid.steamIds.take(3)
                                        .associateWith { users[it] }
                                        .toImmutableMap()
                                }
                                RaidItem(
                                    modifier = Modifier
                                        .widthIn(max = SinglePaneListMaxWidth)
                                        .fillMaxWidth()
                                        .animateItem()
                                        .testTag(TestTags.RAID_LIST_ITEM),
                                    raid = raid,
                                    timing = raidTimings[raid.id],
                                    users = rowUsers,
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
        modifier = Modifier
            .widthIn(max = SinglePaneListMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            spacing.small,
            Alignment.CenterVertically,
        )
    ) {
        Text(
            // Decorative kaomoji. Without this a screen reader opens the state
            // with "left parenthesis, multiplication sign, underscore..."
            // before reaching the message that explains what happened.
            modifier = Modifier.clearAndSetSemantics {},
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh))
        }
    }
}

/**
 * First use, not failure. An empty raid list used to say "No raids available"
 * over a Refresh button - the copy of a load that went wrong - when nothing
 * had gone wrong at all: nobody had scheduled one yet. This says what a raid
 * does and points at the one control that makes the first, the FAB, rather
 * than growing a second button for the same action. The free-plan cap stays
 * where it already is, in the banner above, so the offer is disclosed once.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RaidFirstUseMessage() {
    Column(
        modifier = Modifier
            .widthIn(max = SinglePaneListMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium, Alignment.CenterVertically),
    ) {
        Text(
            // Decorative kaomoji, same family as the other list states; a
            // screen reader goes straight to the title.
            modifier = Modifier.clearAndSetSemantics {},
            text = "(ง •_•)ง",
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        Text(
            modifier = Modifier.padding(top = spacing.xsmall),
            text = stringResource(SharedRes.strings.raids_empty_title),
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(SharedRes.strings.raids_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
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
    timing: RaidTimingUi?,
    users: ImmutableMap<String, SteamUser?>,
    selected: Boolean,
    selectionMode: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState()
    // A row that comes back — undo after a delete — returns under the same list
    // key, so the lazy list hands it the dismiss state saved before it left:
    // fully swiped. The entry really is restored, but it renders as an empty
    // strip over the red delete background, which reads as "undo did nothing".
    LaunchedEffect(raid.id) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    val deleteLabel = stringResource(SharedRes.strings.delete)
    val selectionStateDescription = stringResource(
        if (selected) SharedRes.strings.selected
        else SharedRes.strings.not_selected
    )
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    SwipeToDismissBox(
        modifier = modifier
            .padding(horizontal = spacing.medium)
            .clip(MaterialTheme.shapes.extraSmall)
            .semantics {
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
                    .background(MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(SharedRes.strings.delete),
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
            AppListItem(
                onClick = onClick,
                onLongClick = onLongClick,
                // Long-press is how selection mode is entered, and without a
                // label it was an unnamed "long press" to TalkBack and Switch
                // Access - the only route into multi-select, undiscoverable.
                onLongClickLabel = stringResource(SharedRes.strings.select_raid),
                colors = AppListItemDefaults.colors(containerColor = containerColor),
                // This opaque backing travels with the row and covers the animated pressed
                // corners. The parent supplies the stable outer clip for both swipe layers.
                modifier = Modifier
                    .fillMaxWidth()
                    .background(containerColor)
                    // In selection mode the row *is* the checkbox: it carries the
                    // toggle state so TalkBack says "selected", and the leading
                    // Checkbox is stripped of semantics so one action is not two
                    // stops. Outside selection mode the row opens the raid, so it
                    // stays a plain clickable rather than claiming a checkbox role.
                    .semantics {
                        if (selectionMode) {
                            role = Role.Checkbox
                            toggleableState = ToggleableState(selected)
                            stateDescription = selectionStateDescription
                        }
                    },
                leadingContent = if (selectionMode) {
                    {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = null,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                } else {
                    null
                },
                trailingContent = if (raid.steamIds.isNotEmpty()) {
                    {
                        RaidPlayersPreview(
                            steamIds = raid.steamIds,
                            users = users,
                        )
                    }
                } else {
                    null
                },
                supportingContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                        Text(
                            text = timing?.dateLabel.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = timing?.timeToRaidText.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            ) {
                Text(
                    raid.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (user != null) {
                    SubcomposeAsyncImage(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(MaterialTheme.shapes.small),
                        contentScale = ContentScale.Crop,
                        model = rememberImageRequest(user.avatar),
                        contentDescription = null,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .shimmer()
                            )
                        },
                        error = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    AppListItem(
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.medium),
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(-spacing.small)) {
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
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
    }
}
