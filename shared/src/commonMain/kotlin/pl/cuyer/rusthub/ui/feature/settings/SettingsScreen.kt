package pl.cuyer.rusthub.ui.feature.settings

// OnLifecycleEvent (deprecated) removed — use androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.icerock.moko.permissions.PermissionsController
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.designsystem.AppBlockingLoadingOverlay
import pl.cuyer.rusthub.ui.designsystem.AppLabel
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.labelAccentColor
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.rememberCurrentLanguage
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.presentation.features.settings.SettingsAction
import pl.cuyer.rusthub.presentation.features.settings.SettingsState
import pl.cuyer.rusthub.presentation.model.AnonymousAccountStatus
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.util.StoreNavigator
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass
import pl.cuyer.rusthub.util.BuildType
import pl.cuyer.rusthub.ui.util.adInspectorAvailable
import pl.cuyer.rusthub.ui.util.openAdInspector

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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.SETTINGS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            MediumFlexibleTopAppBar(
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
                            onClick = { onAction(SettingsAction.OnLogout) },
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
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
                        themeLabel = currentThemeLabel,
                        languageLabel = currentLanguage.displayName,
                        forceWipeReminders = state.value.forceWipeReminders,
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
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
                        themeLabel = currentThemeLabel,
                        languageLabel = currentLanguage.displayName,
                        forceWipeReminders = state.value.forceWipeReminders,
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
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    themeLabel: String,
    languageLabel: String,
    forceWipeReminders: Boolean,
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
            isAdSuppressed = isAdSuppressed,
            suppressionRemainingSeconds = suppressionRemainingSeconds,
        )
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
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    themeLabel: String,
    languageLabel: String,
    forceWipeReminders: Boolean,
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
                    isAdSuppressed = isAdSuppressed,
                    suppressionRemainingSeconds = suppressionRemainingSeconds,
                )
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
) {
    SettingsSection(title = stringResource(SharedRes.strings.preferences)) {
        SettingsButton(
            text = stringResource(SharedRes.strings.theme),
            supportingText = themeLabel,
            icon = Icons.Default.Palette,
            onClick = onThemeClick,
            modifier = Modifier.testTag(TestTags.SETTINGS_THEME),
        )

        SettingsButton(
            text = stringResource(SharedRes.strings.language),
            supportingText = languageLabel,
            icon = Icons.Default.Language,
            onClick = onLanguageClick
        )

        SettingsButton(
            text = stringResource(SharedRes.strings.notifications),
            icon = Icons.Default.Notifications,
            onClick = { onAction(SettingsAction.OnNotificationsClick) }
        )

        // Opt-in rather than on by default: this subscribes the install to an FCM
        // topic, and the app's other alerts are opt-in per server too.
        SettingsSwitchRow(
            text = stringResource(SharedRes.strings.force_wipe_reminders_label),
            supportingText = stringResource(
                SharedRes.strings.force_wipe_reminders_support
            ),
            checked = forceWipeReminders,
            onCheckedChange = { onAction(SettingsAction.OnForceWipeRemindersChange(it)) },
        )
    }
}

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

    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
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
            AppLabel(
                text = stringResource(
                    if (subscribed) SharedRes.strings.pro
                    else SharedRes.strings.free
                )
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
    SettingsSection(title = stringResource(SharedRes.strings.account)) {
        if (loading) {
            AccountSectionShimmer()
        } else {
            if (subscribed && plan != SubscriptionPlan.LIFETIME) {
                SettingsButton(
                    text = stringResource(SharedRes.strings.manage_subscription),
                    icon = Icons.Default.CreditCard,
                    onClick = {
                        storeNavigator.openSubscriptionManagement(SubscriptionPlan.SUBSCRIPTION_ID)
                    }
                )
            }

            if (provider?.isPasswordBased == true) {
                SettingsButton(
                    text = stringResource(SharedRes.strings.change_password),
                    icon = Icons.Default.Lock,
                    onClick = { onAction(SettingsAction.OnChangePasswordClick) }
                )
            }

            if (provider?.isAnonymous != true) {
                // One row, not two. A subscriber used to get a non-interactive
                // status row ("You are subscribed: Plan Lifetime" as a headline,
                // so it wrapped) immediately above an identically-iconed
                // "Subscription" link - saying the same thing twice, a third
                // time in the pill beside it, and a fourth in the account card
                // at the top of the screen. The status belongs on the row that
                // takes you somewhere to act on it.
                SettingsButton(
                    text = stringResource(SharedRes.strings.subscription),
                    icon = Icons.Default.CreditCard,
                    supportingText = if (subscribed) {
                        listOfNotNull(
                            status,
                            planExpiration?.let {
                                stringResource(SharedRes.strings.subscription_expiration, it)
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
                    onClick = { onAction(SettingsAction.OnSubscriptionClick) }
                )
            }

            if (provider?.isAnonymous == true) {
                SettingsButton(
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
            // Shown to guests too, and deliberately not in an `else`. A guest used to
            // get Logout but no Delete - the exact inverse of what is safe. Delete is
            // the only path that releases Play purchases and the RevenueCat identity
            // before the account goes away; it is also where the logout control now
            // redirects them.
            SettingsButton(
                text = stringResource(SharedRes.strings.delete_account),
                icon = Icons.Default.Delete,
                onClick = { onAction(SettingsAction.OnDeleteAccount) },
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun OtherSection(
    onAction: (SettingsAction) -> Unit,
    isPrivacyOptionsRequired: Boolean,
    subscribed: Boolean,
    canWatchRewardedAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
) {
    val storeNavigator = koinInject<StoreNavigator>()
    val activity = rememberPlatformActivity()
    SettingsSection(title = stringResource(SharedRes.strings.other)) {
        if (!subscribed) {
            val buttonText = when {
                isAdSuppressed -> stringResource(
                    SharedRes.strings.ad_suppression_active,
                    (suppressionRemainingSeconds / 3_600).coerceAtLeast(1),
                )
                else -> stringResource(SharedRes.strings.remove_ads_for_duration)
            }
            SettingsButton(
                text = buttonText,
                icon = Icons.Default.SmartDisplay,
                enabled = canWatchRewardedAd,
                onClick = {
                    if (canWatchRewardedAd && !isAdSuppressed) {
                        onAction(SettingsAction.OnWatchRewardedAd(activity))
                    }
                },
            )
        }

        if (isPrivacyOptionsRequired) {
            SettingsButton(
                text = stringResource(SharedRes.strings.manage_privacy),
                icon = Icons.Default.PrivacyTip,
                onClick = { onAction(SettingsAction.OnManagePrivacy(activity)) }
            )
        }

        SettingsButton(
            text = stringResource(SharedRes.strings.privacy_policy),
            icon = Icons.Default.Description,
            onClick = { onAction(SettingsAction.OnPrivacyPolicy) }
        )

        SettingsButton(
            text = stringResource(SharedRes.strings.terms_conditions),
            icon = Icons.Default.Gavel,
            onClick = { onAction(SettingsAction.OnTerms) }
        )

        SettingsButton(
            text = stringResource(SharedRes.strings.rate_application),
            icon = Icons.Default.Star,
            onClick = { storeNavigator.openStore() }
        )

        SettingsButton(
            text = stringResource(SharedRes.strings.about),
            icon = Icons.Default.Info,
            onClick = { onAction(SettingsAction.OnAbout) }
        )

        if (BuildType.isDebug && adInspectorAvailable) {
            SettingsButton(
                text = stringResource(SharedRes.strings.ad_inspector),
                icon = Icons.Default.BugReport,
                onClick = {
                    openAdInspector()
                }
            )
        }
    }
}

@Composable
private fun SettingsButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    supportingText: String? = null,
    /** Optional pill shown before the chevron, e.g. the active plan. */
    label: String? = null,
    color: Color? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    AppListItem(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color ?: LocalContentColor.current,
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
            ) {
                label?.let { AppLabel(text = it) }
                Icon(
                    imageVector = Icons.AutoMirrored.Default.ArrowRight,
                    contentDescription = null,
                    tint = color ?: LocalContentColor.current,
                )
            }
        },
        supportingContent = supportingText?.let { support ->
            {
                Text(
                    text = support,
                    color = color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = text,
            color = color ?: Color.Unspecified,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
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
    AppListItem(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                stateDescription = checkedStateDescription
            },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        supportingContent = {
            Text(
                text = supportingText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(text = text)
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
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
                    .background(labelAccentColor())
            )
            Text(
                text = title,
                // On the Text, not the Row: the Row is a separate, unlabelled
                // node, so heading navigation used to land on "Preferences",
                // "Account" and "Other" and announce nothing. Matches the rest
                // of the app (AboutScreen, LanguageBottomSheet).
                modifier = Modifier
                    .padding(start = spacing.xmedium)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            content = content,
        )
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

@Composable
private fun SettingsColumnShimmer(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(28.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
        repeat(8) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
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
