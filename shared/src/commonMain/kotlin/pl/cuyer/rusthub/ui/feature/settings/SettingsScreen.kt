package pl.cuyer.rusthub.ui.feature.settings

// OnLifecycleEvent (deprecated) removed — use androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import kotlin.time.Clock
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.about
import pl.cuyer.rusthub.account
import pl.cuyer.rusthub.ad_inspector
import pl.cuyer.rusthub.ad_suppression_active
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.change_password
import pl.cuyer.rusthub.dark
import pl.cuyer.rusthub.delete_account
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.force_wipe_reminders_label
import pl.cuyer.rusthub.force_wipe_reminders_support
import pl.cuyer.rusthub.free
import pl.cuyer.rusthub.language
import pl.cuyer.rusthub.light
import pl.cuyer.rusthub.logout_button
import pl.cuyer.rusthub.logout_confirm_action
import pl.cuyer.rusthub.logout_confirm_message
import pl.cuyer.rusthub.logout_confirm_title
import pl.cuyer.rusthub.manage_privacy
import pl.cuyer.rusthub.manage_subscription
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.no_email_app
import pl.cuyer.rusthub.notifications
import pl.cuyer.rusthub.other
import pl.cuyer.rusthub.preferences
import pl.cuyer.rusthub.privacy_policy
import pl.cuyer.rusthub.pro
import pl.cuyer.rusthub.rate_application
import pl.cuyer.rusthub.remove_ads_finding
import pl.cuyer.rusthub.remove_ads_for_duration
import pl.cuyer.rusthub.report_ad
import pl.cuyer.rusthub.report_ad_prompt
import pl.cuyer.rusthub.report_ad_subject
import pl.cuyer.rusthub.report_ad_subtitle
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.subscription
import pl.cuyer.rusthub.subscription_expiration
import pl.cuyer.rusthub.system
import pl.cuyer.rusthub.temporary_account_expiration
import pl.cuyer.rusthub.temporary_account_saved
import pl.cuyer.rusthub.terms_conditions
import pl.cuyer.rusthub.theme
import pl.cuyer.rusthub.upgrade_account
import pl.cuyer.rusthub.widget_row_support
import pl.cuyer.rusthub.widget_row_title
import pl.cuyer.rusthub.getPlatform
import pl.cuyer.rusthub.ui.designsystem.AppBlockingLoadingOverlay
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPill
import pl.cuyer.rusthub.ui.designsystem.AppSwitch
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.SettingsGroup
import pl.cuyer.rusthub.ui.designsystem.SettingsGroupDefaults
import pl.cuyer.rusthub.ui.designsystem.SettingsRowPosition
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.settingsRowPosition
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.rememberCurrentLanguage
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.model.toLanguageTag
import pl.cuyer.rusthub.domain.model.ads.AdReportContext
import pl.cuyer.rusthub.domain.model.ads.AdReportLabels
import pl.cuyer.rusthub.domain.model.ads.adReportBody
import pl.cuyer.rusthub.presentation.features.settings.SettingsAction
import pl.cuyer.rusthub.presentation.features.settings.SettingsState
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.presentation.model.AnonymousAccountStatus
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.util.StoreNavigator
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass
import pl.cuyer.rusthub.util.AppInfo
import pl.cuyer.rusthub.util.BuildType
import pl.cuyer.rusthub.util.EmailSender
import pl.cuyer.rusthub.ui.util.adInspectorAvailable
import pl.cuyer.rusthub.ui.util.openAdInspector
import pl.cuyer.rusthub.ui.util.platformVersionCode

// Same inbox the About screen's bug report and feature suggestion reach.
private const val SupportEmail = "rusthubapp@gmail.com"

private val SettingsCompactMaxWidth = 640.dp
private val SettingsExpandedMaxWidth = 1200.dp

// The theme and language sheets are short enough that a partially expanded
// stop would look like a half-drawn sheet, so they only settle hidden/expanded.
@OptIn(ExperimentalMaterial3Api::class)
private val ModalSheetValues = setOf(SheetValue.Hidden, SheetValue.Expanded)

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SettingsScreen(
    state: State<SettingsState>,
    onAction: (SettingsAction) -> Unit,
    onNavigateUp: () -> Unit,
) {
    // Bound before the resume callback so the permission checks it kicks off
    // have an activity to work with.
    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    LifecycleEventEffect(
        Lifecycle.Event.ON_RESUME,
    ) {
        onAction(SettingsAction.OnResume)
    }
    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    val useExpandedLayout =
        windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

    val themeSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = ModalSheetValues
    )
    val languageSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = ModalSheetValues
    )
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    // Logging out is destructive and, until now, was a single unconfirmed tap on
    // an icon whose only label was a content description. Saveable so a rotation
    // or a process death mid-decision does not silently drop the dialog.
    var showLogoutConfirmation by rememberSaveable { mutableStateOf(false) }
    val currentLanguage by rememberCurrentLanguage()
    val currentThemeLabel = when {
        state.value.useSystemColors -> stringResource(SharedRes.strings.system)
        state.value.theme == Theme.DARK -> stringResource(SharedRes.strings.dark)
        else -> stringResource(SharedRes.strings.light)
    }
    var hasCompletedFirstPaint by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.value.isLoading) {
        if (!state.value.isLoading) hasCompletedFirstPaint = true
    }
    val showInitialShimmer = state.value.isLoading && !hasCompletedFirstPaint

    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.SETTINGS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = { Text(text = stringResource(SharedRes.strings.settings)) },
                // Settings is reached from the top-bar gear rather than the
                // navigation bar, so it needs the up affordance every other
                // pushed screen has.
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                SharedRes.strings.navigate_up
                            ),
                        )
                    }
                },
                actions = {
                    // Hidden for guests. This is an unconfirmed one-tap control, and
                    // for an anonymous account logging out is not "end the session" -
                    // it discards the only credential that account will ever have.
                    // canLogout defaults to false, so it stays hidden until the user
                    // is known to be a registered one.
                    if (state.value.canLogout) {
                        IconButton(
                            onClick = { showLogoutConfirmation = true },
                            shapes = IconButtonDefaults.shapes(
                                shape = MaterialTheme.shapes.extraSmall,
                                pressedShape = MaterialTheme.shapes.large,
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            val icon = Icons.AutoMirrored.Default.Logout
                            Icon(
                                tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                                imageVector = icon,
                                contentDescription = stringResource(SharedRes.strings.logout_button)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
        ) {
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = showInitialShimmer,
                transitionSpec = { fadeTransition },
                contentAlignment = Alignment.TopCenter,
                label = "settings-first-paint",
            ) { isFirstPaintLoading ->
                if (isFirstPaintLoading) {
                    SettingsShimmer(isExpanded = useExpandedLayout)
                } else if (useExpandedLayout) {
                    SettingsScreenExpanded(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.medium),
                        username = state.value.username,
                        provider = state.value.provider,
                        subscribed = state.value.subscribed,
                        anonymousAccountStatus = state.value.anonymousAccountStatus,
                        plan = state.value.currentPlan,
                        planExpiration = state.value.subscriptionExpiration,
                        status = state.value.subscriptionStatus,
                        loading = false,
                        isPrivacyOptionsRequired = state.value.isPrivacyOptionsRequired,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        isFindingAd = state.value.isFindingAd,
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
                        themeLabel = currentThemeLabel,
                        languageLabel = currentLanguage.displayName,
                        forceWipeReminders = state.value.forceWipeReminders,
                        isWidgetSupported = state.value.isWidgetSupported,
                    )
                } else {
                    SettingsScreenCompact(
                        modifier = Modifier
                            .widthIn(max = SettingsCompactMaxWidth)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(spacing.medium),
                        username = state.value.username,
                        provider = state.value.provider,
                        subscribed = state.value.subscribed,
                        anonymousAccountStatus = state.value.anonymousAccountStatus,
                        plan = state.value.currentPlan,
                        planExpiration = state.value.subscriptionExpiration,
                        status = state.value.subscriptionStatus,
                        loading = false,
                        isPrivacyOptionsRequired = state.value.isPrivacyOptionsRequired,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        isFindingAd = state.value.isFindingAd,
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
                        themeLabel = currentThemeLabel,
                        languageLabel = currentLanguage.displayName,
                        forceWipeReminders = state.value.forceWipeReminders,
                        isWidgetSupported = state.value.isWidgetSupported,
                    )
                }
            }
            if (showThemeSheet) {
                ThemeBottomSheet(
                    sheetState = themeSheetState,
                    current = state.value.theme,
                    dynamicColors = state.value.dynamicColors,
                    useSystemColors = state.value.useSystemColors,
                    onThemeChange = { onAction(SettingsAction.OnThemeChange(it)) },
                    onDynamicColorsChange = { onAction(SettingsAction.OnDynamicColorsChange(it)) },
                    onUseSystemColorsChange = { onAction(SettingsAction.OnUseSystemColorsChange(it)) },
                    onDismiss = { showThemeSheet = false }
                )
            }
            if (showLanguageSheet) {
                LanguageBottomSheet(
                    sheetState = languageSheetState,
                    current = currentLanguage,
                    onSelect = {
                        onAction(SettingsAction.OnLanguageChange(it))
                    },
                    onDismiss = { showLanguageSheet = false }
                )
            }
            if (showLogoutConfirmation) {
                LogoutConfirmationDialog(
                    onConfirm = {
                        showLogoutConfirmation = false
                        onAction(SettingsAction.OnLogout)
                    },
                    onDismiss = { showLogoutConfirmation = false },
                )
            }
            if (state.value.isLoggingOut) {
                AppBlockingLoadingOverlay(modifier = Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun SettingsScreenCompact(
    modifier: Modifier = Modifier,
    username: String?,
    provider: AuthProvider?,
    subscribed: Boolean,
    anonymousAccountStatus: AnonymousAccountStatus,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    isPrivacyOptionsRequired: Boolean,
    canWatchRewardedAd: Boolean,
    isFindingAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    themeLabel: String,
    languageLabel: String,
    forceWipeReminders: Boolean,
    isWidgetSupported: Boolean,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.large)
    ) {
        AccountSummary(
            username = username,
            provider = provider,
            subscribed = subscribed,
            anonymousAccountStatus = anonymousAccountStatus,
        )
        PreferencesSection(
            onAction = onAction,
            onThemeClick = onThemeClick,
            onLanguageClick = onLanguageClick,
            themeLabel = themeLabel,
            languageLabel = languageLabel,
            forceWipeReminders = forceWipeReminders,
            isWidgetSupported = isWidgetSupported,
        )
        AccountSection(
            provider = provider,
            subscribed = subscribed,
            anonymousAccountStatus = anonymousAccountStatus,
            plan = plan,
            planExpiration = planExpiration,
            status = status,
            loading = loading,
            onAction = onAction
        )
        OtherSection(
            onAction = onAction,
            isPrivacyOptionsRequired = isPrivacyOptionsRequired,
            subscribed = subscribed,
            canWatchRewardedAd = canWatchRewardedAd,
            isFindingAd = isFindingAd,
            isAdSuppressed = isAdSuppressed,
            suppressionRemainingSeconds = suppressionRemainingSeconds,
        )
        // Trailing and on its own: the column's spacing.large arrangement is the
        // gap that separates it from the last ordinary group.
        if (!loading) {
            DangerZone(onAction = onAction)
        }
    }
}

@Composable
private fun SettingsScreenExpanded(
    modifier: Modifier = Modifier,
    username: String?,
    provider: AuthProvider?,
    subscribed: Boolean,
    anonymousAccountStatus: AnonymousAccountStatus,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    isPrivacyOptionsRequired: Boolean,
    canWatchRewardedAd: Boolean,
    isFindingAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    themeLabel: String,
    languageLabel: String,
    forceWipeReminders: Boolean,
    isWidgetSupported: Boolean,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = SettingsExpandedMaxWidth)
                .fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(spacing.large)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.large)
            ) {
                AccountSummary(
                    username = username,
                    provider = provider,
                    subscribed = subscribed,
                    anonymousAccountStatus = anonymousAccountStatus,
                )
                PreferencesSection(
                    onAction = onAction,
                    onThemeClick = onThemeClick,
                    onLanguageClick = onLanguageClick,
                    themeLabel = themeLabel,
                    languageLabel = languageLabel,
                    forceWipeReminders = forceWipeReminders,
                    isWidgetSupported = isWidgetSupported,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.large)
            ) {
                AccountSection(
                    provider = provider,
                    subscribed = subscribed,
                    anonymousAccountStatus = anonymousAccountStatus,
                    plan = plan,
                    planExpiration = planExpiration,
                    status = status,
                    loading = loading,
                    onAction = onAction
                )
                OtherSection(
                    onAction = onAction,
                    isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                    subscribed = subscribed,
                    canWatchRewardedAd = canWatchRewardedAd,
                    isFindingAd = isFindingAd,
                    isAdSuppressed = isAdSuppressed,
                    suppressionRemainingSeconds = suppressionRemainingSeconds,
                )
                if (!loading) {
                    DangerZone(onAction = onAction)
                }
            }
        }
    }
}

@Composable
private fun PreferencesSection(
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    themeLabel: String,
    languageLabel: String,
    forceWipeReminders: Boolean,
    isWidgetSupported: Boolean,
) {
    SettingsGroup(title = stringResource(SharedRes.strings.preferences)) {
        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.theme),
                supportingText = themeLabel,
                icon = Icons.Default.Palette,
                onClick = onThemeClick,
                modifier = Modifier.testTag(TestTags.SETTINGS_THEME),
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.language),
                supportingText = languageLabel,
                icon = Icons.Default.Language,
                onClick = onLanguageClick
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.notifications),
                icon = Icons.Default.Notifications,
                onClick = { onAction(SettingsAction.OnNotificationsClick) }
            )
        }

        // On by default in the stored preference (UserPreferencesProto); the
        // switch is the way off, and the way back on once notifications are
        // allowed again. Same value the bell on the countdown card reads.
        row { position ->
            SettingsSwitchRow(
                position = position,
                text = stringResource(SharedRes.strings.force_wipe_reminders_label),
                supportingText = stringResource(
                    SharedRes.strings.force_wipe_reminders_support
                ),
                checked = forceWipeReminders,
                onCheckedChange = { onAction(SettingsAction.OnForceWipeRemindersChange(it)) },
            )
        }

        // The permanent home of the widget, for anyone who passed on the
        // one-time offer. Android launchers only; iOS has no widget target.
        if (isWidgetSupported) {
            row { position ->
                SettingsButton(
                    position = position,
                    text = stringResource(SharedRes.strings.widget_row_title),
                    supportingText = stringResource(SharedRes.strings.widget_row_support),
                    icon = Icons.Default.Widgets,
                    onClick = { onAction(SettingsAction.OnAddWidgetClick) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountSummary(
    username: String?,
    provider: AuthProvider?,
    subscribed: Boolean,
    anonymousAccountStatus: AnonymousAccountStatus,
) {
    val isTemporary = provider?.isAnonymous == true
    // Deliberately does not restate the plan. This card identifies the account;
    // the PRO/FREE pill beside it already gives the tier, and the Subscription
    // row below carries the plan and its status. Saying it here too was the
    // third copy of one sentence on a single screen. A temporary account's
    // expiry does belong here - it is about the account, not the subscription.
    val supportingText = when {
        !isTemporary -> null
        // Unknown renders nothing rather than guessing - the previous code inferred
        // an answer from the token and was wrong about it for permanent accounts.
        anonymousAccountStatus is AnonymousAccountStatus.ExpiresIn -> stringResource(
            SharedRes.strings.temporary_account_expiration,
            anonymousAccountStatus.formatted,
        )
        anonymousAccountStatus is AnonymousAccountStatus.Permanent ->
            stringResource(SharedRes.strings.temporary_account_saved)
        else -> null
    }

    // Material's `ListItem` rather than [AppListItem] for one reason: the shape.
    // Every group below it now rests at largeIncreased, and a 2 dp card sitting
    // on top of three 10 dp containers reads as a different design system, not a
    // different element. Otherwise this is exactly the static [AppListItem]
    // contract - `enabled = false` so TalkBack does not offer "double tap to
    // activate" on a card that does nothing, with the disabled palette pinned to
    // the enabled one so it does not also render greyed out.
    ListItem(
        onClick = {},
        enabled = false,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppListItemDefaults.MinHeight),
        shapes = SettingsGroupDefaults.rowShapes(SettingsRowPosition.ONLY),
        colors = with(AppListItemDefaults) {
            AppListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ).withoutDisabledDimming()
        },
        elevation = ListItemDefaults.elevation(),
        contentPadding = AppListItemDefaults.ContentPadding,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
        trailingContent = {
            // AppPill, not AppLabel: AppLabel is an elevated card on
            // surfaceContainerLow, i.e. the same tonal step as every other row
            // on the screen, so the tier read as one more grey chip. A pill on
            // tertiaryContainer is the only place that colour appears here,
            // which is what makes the tier legible at a glance.
            AppPill(
                text = stringResource(
                    if (subscribed) SharedRes.strings.pro
                    else SharedRes.strings.free
                ),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                textStyle = MaterialTheme.typography.labelMediumEmphasized,
            )
        },
        overlineContent = {
            Text(
                text = stringResource(SharedRes.strings.account),
                style = MaterialTheme.typography.labelSmallEmphasized,
            )
        },
        supportingContent = supportingText?.let { text ->
            {
                Text(
                    text = text,
                    color = if (isTemporary) {
                        MaterialTheme.colorScheme.error
                    } else {
                        LocalContentColor.current
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = username ?: stringResource(SharedRes.strings.account),
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountSection(
    provider: AuthProvider?,
    subscribed: Boolean,
    anonymousAccountStatus: AnonymousAccountStatus,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    onAction: (SettingsAction) -> Unit
) {
    val storeNavigator = koinInject<StoreNavigator>()
    SettingsGroup(title = stringResource(SharedRes.strings.account)) {
        if (loading) {
            row { AccountSectionShimmer() }
        } else {
            if (subscribed && plan != SubscriptionPlan.LIFETIME) {
                row { position ->
                    SettingsButton(
                        position = position,
                        text = stringResource(SharedRes.strings.manage_subscription),
                        icon = Icons.Default.CreditCard,
                        onClick = {
                            storeNavigator.openSubscriptionManagement(
                                SubscriptionPlan.SUBSCRIPTION_ID
                            )
                        }
                    )
                }
            }

            if (provider?.isPasswordBased == true) {
                row { position ->
                    SettingsButton(
                        position = position,
                        text = stringResource(SharedRes.strings.change_password),
                        icon = Icons.Default.Lock,
                        onClick = { onAction(SettingsAction.OnChangePasswordClick) }
                    )
                }
            }

            if (provider?.isAnonymous != true) {
                // One row, not two. A subscriber used to get a non-interactive
                // status row ("You are subscribed: Plan Lifetime" as a headline,
                // so it wrapped) immediately above an identically-iconed
                // "Subscription" link - saying the same thing twice, a third
                // time in the pill beside it, and a fourth in the account card
                // at the top of the screen. The status belongs on the row that
                // takes you somewhere to act on it.
                row {
                    // Ignores its position on purpose. This is the one row on the
                    // screen that earns money, and it was tonally identical to
                    // "Terms & conditions". primaryContainer plus the 14 dp
                    // extraLargeIncreased radius give it a silhouette no other row
                    // in any group has, so it reads as an offer rather than a link.
                    SettingsButton(
                        position = SettingsRowPosition.ONLY,
                        text = stringResource(SharedRes.strings.subscription),
                        icon = Icons.Default.CreditCard,
                        supportingText = if (subscribed) {
                            listOfNotNull(
                                status,
                                planExpiration?.let {
                                    stringResource(
                                        SharedRes.strings.subscription_expiration,
                                        it,
                                    )
                                },
                            ).joinToString(" · ").takeIf { it.isNotEmpty() }
                        } else {
                            null
                        },
                        label = if (subscribed) {
                            stringResource(plan?.label ?: SharedRes.strings.pro)
                        } else {
                            null
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialTheme.shapes.extraLargeIncreased,
                        headlineStyle = MaterialTheme.typography.titleMediumEmphasized,
                        onClick = { onAction(SettingsAction.OnSubscriptionClick) }
                    )
                }
            }

            if (provider?.isAnonymous == true) {
                row { position ->
                    SettingsButton(
                        position = position,
                        text = stringResource(SharedRes.strings.upgrade_account),
                        supportingText = when (anonymousAccountStatus) {
                            is AnonymousAccountStatus.ExpiresIn -> stringResource(
                                SharedRes.strings.temporary_account_expiration,
                                anonymousAccountStatus.formatted,
                            )
                            AnonymousAccountStatus.Permanent ->
                                stringResource(SharedRes.strings.temporary_account_saved)
                            AnonymousAccountStatus.Unknown -> null
                        },
                        icon = Icons.Default.ArrowUpward,
                        onClick = { onAction(SettingsAction.OnUpgradeAccount) },
                        modifier = Modifier.testTag(TestTags.SETTINGS_UPGRADE),
                    )
                }
            }
        }
    }
}

/**
 * The trailing destructive block.
 *
 * Delete used to be the last row of the Account group, rendered as red text on
 * the same `surfaceContainerHigh` as "Rate application" — identical structure,
 * a different ink colour. Colour alone is not a structural signal: it is the
 * first thing lost to a colour-vision deficiency, to a high-contrast filter,
 * and to a thumb travelling down a list of look-alike rows. Its own container
 * on `errorContainer`, held off the last group by the parent column's
 * `spacing.large`, is the structure.
 *
 * Shown to guests too, and deliberately not conditional on the provider. A guest
 * used to get Logout but no Delete - the exact inverse of what is safe. Delete is
 * the only path that releases Play purchases and the RevenueCat identity before
 * the account goes away; it is also where the logout control redirects them.
 */
@Composable
private fun DangerZone(onAction: (SettingsAction) -> Unit) {
    SettingsButton(
        position = SettingsRowPosition.ONLY,
        text = stringResource(SharedRes.strings.delete_account),
        icon = Icons.Default.Delete,
        onClick = { onAction(SettingsAction.OnDeleteAccount) },
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    )
}

/**
 * Confirms sign-out before it happens.
 *
 * The control that opens this is a bare icon in the top bar with no label and no
 * undo behind it: one mis-tap used to end the session outright. Dismissable by
 * every ordinary route (scrim, back gesture, Cancel) because the safe answer has
 * to be the easy one; only the explicit confirm button signs out.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LogoutConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(SharedRes.strings.logout_confirm_title)) },
        text = { Text(text = stringResource(SharedRes.strings.logout_confirm_message)) },
        confirmButton = {
            AppFilledButton(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(SharedRes.strings.logout_confirm_action))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                Text(stringResource(SharedRes.strings.cancel))
            }
        },
    )
}

@Composable
private fun OtherSection(
    onAction: (SettingsAction) -> Unit,
    isPrivacyOptionsRequired: Boolean,
    subscribed: Boolean,
    canWatchRewardedAd: Boolean,
    isFindingAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
) {
    val storeNavigator = koinInject<StoreNavigator>()
    val activity = rememberPlatformActivity()
    SettingsGroup(title = stringResource(SharedRes.strings.other)) {
        if (!subscribed) {
            row { position ->
                val buttonText = when {
                    isAdSuppressed -> stringResource(
                        SharedRes.strings.ad_suppression_active,
                        (suppressionRemainingSeconds / 3_600).coerceAtLeast(1),
                    )
                    else -> stringResource(SharedRes.strings.remove_ads_for_duration)
                }
                SettingsButton(
                    position = position,
                    text = buttonText,
                    // The ad loads on demand once the row is tapped, so the row
                    // says it is finding one; a greyed row with no reason reads
                    // as broken.
                    supportingText = if (isFindingAd) {
                        stringResource(SharedRes.strings.remove_ads_finding)
                    } else {
                        null
                    },
                    icon = Icons.Default.SmartDisplay,
                    enabled = canWatchRewardedAd && !isFindingAd,
                    onClick = {
                        if (canWatchRewardedAd && !isAdSuppressed && !isFindingAd) {
                            onAction(SettingsAction.OnWatchRewardedAd(activity))
                        }
                    },
                )
            }
        }

        if (isPrivacyOptionsRequired) {
            row { position ->
                SettingsButton(
                    position = position,
                    text = stringResource(SharedRes.strings.manage_privacy),
                    icon = Icons.Default.PrivacyTip,
                    onClick = { onAction(SettingsAction.OnManagePrivacy(activity)) }
                )
            }
        }

        // App Store guideline 2.5.18: an app that contains ads must let the user
        // report an inappropriate or age-inappropriate one. Deliberately NOT behind
        // the `isPrivacyOptionsRequired` gate the row above uses - that gate is about
        // which consent jurisdiction the user is in, and this requirement follows the
        // ads, so a user outside the EEA has to be able to report one too. The other
        // half of the guideline, seeing what an ad targeted on without leaving the
        // app, is already served by AdMob's own overlay.
        row { position ->
            val emailSender = koinInject<EmailSender>()
            val scope = rememberCoroutineScope()
            val noEmailApp = stringResource(SharedRes.strings.no_email_app)
            val reportSubject = stringResource(SharedRes.strings.report_ad_subject)
            val reportPrompt = stringResource(SharedRes.strings.report_ad_prompt)
            val versionCode = platformVersionCode()
            val language by rememberCurrentLanguage()
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.report_ad),
                supportingText = stringResource(SharedRes.strings.report_ad_subtitle),
                icon = Icons.Default.Report,
                onClick = {
                    val body = adReportBody(
                        context = AdReportContext(
                            versionName = AppInfo.versionName,
                            versionCode = versionCode,
                            buildType = if (BuildType.isDebug) "debug" else "release",
                            platform = getPlatform().name,
                            languageTag = language.toLanguageTag(),
                            occurredAtEpochMillis = Clock.System.now()
                                .toEpochMilliseconds(),
                        ),
                        labels = AdReportLabels(prompt = reportPrompt),
                    )
                    scope.launch {
                        val sent = emailSender.sendEmail(
                            recipient = SupportEmail,
                            subject = reportSubject,
                            body = body,
                        )
                        if (!sent) {
                            SnackbarController.sendEvent(
                                SnackbarEvent(message = noEmailApp)
                            )
                        }
                    }
                },
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.privacy_policy),
                icon = Icons.Default.Description,
                onClick = { onAction(SettingsAction.OnPrivacyPolicy) }
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.terms_conditions),
                icon = Icons.Default.Gavel,
                onClick = { onAction(SettingsAction.OnTerms) }
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.rate_application),
                icon = Icons.Default.Star,
                onClick = { storeNavigator.openStore() }
            )
        }

        row { position ->
            SettingsButton(
                position = position,
                text = stringResource(SharedRes.strings.about),
                icon = Icons.Default.Info,
                onClick = { onAction(SettingsAction.OnAbout) }
            )
        }

        if (BuildType.isDebug && adInspectorAvailable) {
            row { position ->
                SettingsButton(
                    position = position,
                    text = stringResource(SharedRes.strings.ad_inspector),
                    icon = Icons.Default.BugReport,
                    onClick = {
                        openAdInspector()
                    }
                )
            }
        }
    }
}

/**
 * One navigational row of a [SettingsGroup].
 *
 * Calls Material's `ListItem` directly rather than [AppListItem] because the
 * corner treatment has to vary with [position] — that is the whole point of a
 * grouped container — and [AppListItem] pins one shape for every row in the app.
 * The rest of the configuration mirrors [AppListItemDefaults] so a settings row
 * still measures, pads and presses like every other list row.
 *
 * @param position where this row sits in its group; picks the resting corners.
 * @param label optional pill shown before the chevron, e.g. the active plan.
 * @param shape overrides the positional silhouette for a row that must stand
 *   apart from its neighbours.
 * @param headlineStyle overrides the headline type, for rows that outrank the
 *   others in the same group.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsButton(
    position: SettingsRowPosition,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    supportingText: String? = null,
    label: String? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = Color.Unspecified,
    shape: Shape? = null,
    headlineStyle: TextStyle? = null,
    modifier: Modifier = Modifier,
) {
    ListItem(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppListItemDefaults.MinHeight),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
            ) {
                label?.let {
                    AppPill(
                        text = it,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        textStyle = MaterialTheme.typography.labelMediumEmphasized,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Default.ArrowRight,
                    contentDescription = null,
                )
            }
        },
        supportingContent = supportingText?.let { support ->
            {
                Text(
                    text = support,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        shapes = SettingsGroupDefaults.rowShapes(position = position, shape = shape),
        // A row carrying its own tonal role pins every content slot to the
        // matching "on" colour; an ordinary row keeps Material's hierarchy and
        // its disabled palette, which the rewarded-ad row genuinely uses.
        colors = if (contentColor == Color.Unspecified) {
            SettingsGroupDefaults.rowColors(containerColor = containerColor)
        } else {
            SettingsGroupDefaults.emphasisRowColors(
                containerColor = containerColor,
                contentColor = contentColor,
            )
        },
        elevation = ListItemDefaults.elevation(),
        contentPadding = AppListItemDefaults.ContentPadding,
    ) {
        Text(
            text = text,
            style = headlineStyle ?: LocalTextStyle.current,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsSwitchRow(
    position: SettingsRowPosition,
    text: String,
    supportingText: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val checkedStateDescription = stringResource(
        if (checked) SharedRes.strings.enabled
        else SharedRes.strings.disabled
    )
    ListItem(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppListItemDefaults.MinHeight)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                stateDescription = checkedStateDescription
            },
        trailingContent = {
            // AppSwitch, not a bare Switch: the wrapper carries the thumb check
            // mark, which is the only non-colour cue that the switch is on. Its
            // semantics are cleared because the row above already publishes the
            // switch role, toggle state and state description - without this the
            // one control would be announced twice.
            Box(modifier = Modifier.clearAndSetSemantics { }) {
                AppSwitch(
                    isChecked = { checked },
                    onCheckedChange = onCheckedChange,
                )
            }
        },
        supportingContent = {
            Text(
                text = supportingText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shapes = SettingsGroupDefaults.rowShapes(position),
        colors = SettingsGroupDefaults.rowColors(),
        elevation = ListItemDefaults.elevation(),
        contentPadding = AppListItemDefaults.ContentPadding,
    ) {
        Text(text = text)
    }
}

@Composable
private fun AccountSectionShimmer() {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(16.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
    }
}

@Composable
private fun SettingsShimmer(isExpanded: Boolean) {
    if (isExpanded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.medium),
            contentAlignment = Alignment.TopCenter,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = SettingsExpandedMaxWidth)
                    .fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing.large)
            ) {
                // Both panes are height-bounded here, so without a scroll the
                // trailing skeleton rows get measured into whatever is left and
                // draw over each other on shorter screens.
                SettingsColumnShimmer(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                )
                SettingsColumnShimmer(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            SettingsColumnShimmer(
                Modifier
                    .widthIn(max = SettingsCompactMaxWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.medium)
            )
        }
    }
}

/**
 * The first-paint skeleton.
 *
 * Mirrors the real silhouette - account card, three labelled groups, trailing
 * danger zone - rather than the flat column of eight identical bars it used to
 * emit. A skeleton exists to reserve the shape the content will take; one that
 * fades into a different shape reads as the screen rearranging itself, which is
 * the jump the skeleton was supposed to prevent.
 */
@Composable
private fun SettingsColumnShimmer(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.large)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(SettingsGroupDefaults.containerShape())
                .shimmer()
        )
        SettingsGroupShimmer(rowCount = 4)
        SettingsGroupShimmer(rowCount = 3)
        SettingsGroupShimmer(rowCount = 5)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(SettingsShimmerRowHeight)
                .clip(SettingsGroupDefaults.containerShape())
                .shimmer()
        )
    }
}

private val SettingsShimmerRowHeight = 56.dp

/** One placeholder group: the section label plus its grouped row container. */
@Composable
private fun SettingsGroupShimmer(rowCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)) {
        Box(
            modifier = Modifier
                .padding(horizontal = spacing.xmedium)
                .fillMaxWidth(0.35f)
                .height(16.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SettingsGroupDefaults.containerShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupDefaults.RowGap),
            ) {
                repeat(rowCount) { index ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SettingsShimmerRowHeight)
                            .clip(
                                SettingsGroupDefaults.rowShape(
                                    settingsRowPosition(index, rowCount)
                                )
                            )
                            .shimmer()
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPreview() {
    val state = remember { mutableStateOf(SettingsState(isLoading = false)) }
    RustHubTheme {
        SettingsScreen(
            state = state,
            onAction = {},
            onNavigateUp = {},
        )
    }
}
