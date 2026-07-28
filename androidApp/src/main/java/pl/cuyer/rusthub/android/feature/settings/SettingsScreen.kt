package pl.cuyer.rusthub.android.feature.settings

// OnLifecycleEvent (deprecated) removed — use androidx.lifecycle.compose.LifecycleEventEffect
import android.app.Activity
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.BuildConfig
import pl.cuyer.rusthub.android.designsystem.AppBlockingLoadingOverlay
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.SwitchWithTextHorizontal
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.rememberCurrentLanguage
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.presentation.features.settings.SettingsAction
import pl.cuyer.rusthub.presentation.features.settings.SettingsState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.util.StoreNavigator

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SettingsScreen(
    state: State<SettingsState>,
    onAction: (SettingsAction) -> Unit
) {
    LifecycleEventEffect(
        Lifecycle.Event.ON_RESUME,
    ) {
        onAction(SettingsAction.OnResume)
    }
    val activity = LocalActivity.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium

    val themeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val languageSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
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
                title = { Text(text = stringResource(SharedRes.strings.settings.resourceId)) },
                actions = {
                    IconButton(
                        onClick = { onAction(SettingsAction.OnLogout) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        val icon = Icons.AutoMirrored.Default.Logout
                        Icon(
                            tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                            imageVector = icon,
                            contentDescription = stringResource(SharedRes.strings.logout_button.resourceId)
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
                .fillMaxSize()
        ) {
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = showInitialShimmer,
                transitionSpec = { fadeTransition },
                label = "settings-first-paint",
            ) { isFirstPaintLoading ->
                if (isFirstPaintLoading) {
                    SettingsShimmer(isTablet = isTabletMode)
                } else if (isTabletMode) {
                    SettingsScreenExpanded(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(spacing.medium),
                        username = state.value.username,
                        provider = state.value.provider,
                        subscribed = state.value.subscribed,
                        anonymousExpiration = state.value.anonymousExpiration,
                        plan = state.value.currentPlan,
                        planExpiration = state.value.subscriptionExpiration,
                        status = state.value.subscriptionStatus,
                        loading = false,
                        isPrivacyOptionsRequired = state.value.isPrivacyOptionsRequired,
                        isRewardedAdReady = state.value.isRewardedAdReady,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
                        forceWipeReminders = state.value.forceWipeReminders,
                    )
                } else {
                    SettingsScreenCompact(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(spacing.medium),
                        username = state.value.username,
                        provider = state.value.provider,
                        subscribed = state.value.subscribed,
                        anonymousExpiration = state.value.anonymousExpiration,
                        plan = state.value.currentPlan,
                        planExpiration = state.value.subscriptionExpiration,
                        status = state.value.subscriptionStatus,
                        loading = false,
                        isPrivacyOptionsRequired = state.value.isPrivacyOptionsRequired,
                        isRewardedAdReady = state.value.isRewardedAdReady,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        isAdSuppressed = state.value.isAdSuppressed,
                        suppressionRemainingSeconds = state.value.suppressionRemainingSeconds,
                        onAction = onAction,
                        onThemeClick = { showThemeSheet = true },
                        onLanguageClick = { showLanguageSheet = true },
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
                val currentLanguage by rememberCurrentLanguage()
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
    anonymousExpiration: String?,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    isPrivacyOptionsRequired: Boolean,
    isRewardedAdReady: Boolean,
    canWatchRewardedAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit
,
    forceWipeReminders: Boolean,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        GreetingSection(username)
        PreferencesSection(onAction, onThemeClick, onLanguageClick, forceWipeReminders)
        HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
        AccountSection(
            provider = provider,
            subscribed = subscribed,
            anonymousExpiration = anonymousExpiration,
            plan = plan,
            planExpiration = planExpiration,
            status = status,
            loading = loading,
            onAction = onAction
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
        OtherSection(
            onAction = onAction,
            isPrivacyOptionsRequired = isPrivacyOptionsRequired,
            subscribed = subscribed,
            isRewardedAdReady = isRewardedAdReady,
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
    anonymousExpiration: String?,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    isPrivacyOptionsRequired: Boolean,
    isRewardedAdReady: Boolean,
    canWatchRewardedAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit
,
    forceWipeReminders: Boolean,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.large)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            GreetingSection(username)
            PreferencesSection(onAction, onThemeClick, onLanguageClick, forceWipeReminders)
            HorizontalDivider(modifier = Modifier.padding(vertical = spacing.medium))
            AccountSection(
                provider = provider,
                subscribed = subscribed,
                anonymousExpiration = anonymousExpiration,
                plan = plan,
                planExpiration = planExpiration,
                status = status,
                loading = loading,
                onAction = onAction
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            OtherSection(
                onAction = onAction,
                isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                subscribed = subscribed,
                isRewardedAdReady = isRewardedAdReady,
                canWatchRewardedAd = canWatchRewardedAd,
                isAdSuppressed = isAdSuppressed,
                suppressionRemainingSeconds = suppressionRemainingSeconds,
            )
        }
    }
}

@Composable
private fun PreferencesSection(
    onAction: (SettingsAction) -> Unit,
    onThemeClick: () -> Unit,
    onLanguageClick: () -> Unit,
    forceWipeReminders: Boolean,
) {
    Text(
        text = stringResource(SharedRes.strings.preferences.resourceId),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(bottom = spacing.small)
            .semantics { heading() }
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.theme.resourceId),
        icon = Icons.Default.Palette,
        onClick = onThemeClick,
        modifier = Modifier.testTag(TestTags.SETTINGS_THEME),
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.language.resourceId),
        icon = Icons.Default.Language,
        onClick = onLanguageClick
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.notifications.resourceId),
        icon = Icons.Default.Notifications,
        contentDescription = stringResource(SharedRes.strings.notifications_toggle.resourceId),
        onClick = { onAction(SettingsAction.OnNotificationsClick) }
    )

    // Opt-in rather than on by default: this subscribes the install to an FCM
    // topic, and the app's other alerts are opt-in per server too.
    Column(modifier = Modifier.padding(vertical = spacing.small)) {
        SwitchWithTextHorizontal(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(SharedRes.strings.force_wipe_reminders_label.resourceId),
            isChecked = { forceWipeReminders },
            onCheckedChange = { onAction(SettingsAction.OnForceWipeRemindersChange(it)) },
        )
        Text(
            text = stringResource(SharedRes.strings.force_wipe_reminders_support.resourceId),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


@Composable
private fun AccountSection(
    provider: AuthProvider?,
    subscribed: Boolean,
    anonymousExpiration: String?,
    plan: SubscriptionPlan?,
    planExpiration: String?,
    status: String?,
    loading: Boolean,
    onAction: (SettingsAction) -> Unit
) {
    Text(
        text = stringResource(SharedRes.strings.account.resourceId),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(bottom = spacing.small)
            .semantics { heading() }
    )

    val storeNavigator = koinInject<StoreNavigator>()

    val fadeTransition = defaultFadeTransition()
    AnimatedContent(
        targetState = loading,
        transitionSpec = { fadeTransition }
    ) { isLoading ->
        if (isLoading) {
            AccountSectionShimmer()
        } else if (subscribed) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
                Text(
                    text = stringResource(
                        SharedRes.strings.you_are_subscribed.resourceId,
                        stringResource((plan?.label ?: SharedRes.strings.pro).resourceId)
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                planExpiration?.let {
                    Text(
                        text = stringResource(SharedRes.strings.subscription_expiration.resourceId, it),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                status?.let {
                    Text(
                        text = stringResource(SharedRes.strings.status.resourceId) + ": " + it,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (plan != SubscriptionPlan.LIFETIME) {
                    SettingsButton(
                        text = stringResource(SharedRes.strings.manage_subscription.resourceId),
                        icon = Icons.Default.CreditCard,
                        onClick = {
                            storeNavigator.openSubscriptionManagement(SubscriptionPlan.SUBSCRIPTION_ID)
                        }
                    )
                }
            }
        }
    }

    if (provider?.isPasswordBased == true) {
        SettingsButton(
            text = stringResource(SharedRes.strings.change_password.resourceId),
            icon = Icons.Default.Lock,
            contentDescription = stringResource(SharedRes.strings.change_password_button.resourceId),
            onClick = { onAction(SettingsAction.OnChangePasswordClick) }
        )
    }

    if (provider?.isAnonymous != true) {
        SettingsButton(
            text = stringResource(SharedRes.strings.subscription.resourceId),
            icon = Icons.Default.CreditCard,
            contentDescription = stringResource(SharedRes.strings.subscription_button.resourceId),
            onClick = { onAction(SettingsAction.OnSubscriptionClick) }
        )
    }

    if (provider?.isAnonymous == true) {
        anonymousExpiration?.let {
            Text(
                text = stringResource(SharedRes.strings.temporary_account_expiration.resourceId, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = spacing.small)
            )
        }
        SettingsButton(
            text = stringResource(SharedRes.strings.upgrade_account.resourceId),
            icon = Icons.Default.ArrowUpward,
            contentDescription = stringResource(SharedRes.strings.upgrade_account_button.resourceId),
            onClick = { onAction(SettingsAction.OnUpgradeAccount) },
            modifier = Modifier.testTag(TestTags.SETTINGS_UPGRADE),
        )
    } else {
        SettingsButton(
            text = stringResource(SharedRes.strings.delete_account.resourceId),
            icon = Icons.Default.Delete,
            contentDescription = stringResource(SharedRes.strings.delete_account_button.resourceId),
            onClick = { onAction(SettingsAction.OnDeleteAccount) },
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun OtherSection(
    onAction: (SettingsAction) -> Unit,
    isPrivacyOptionsRequired: Boolean,
    subscribed: Boolean,
    isRewardedAdReady: Boolean,
    canWatchRewardedAd: Boolean,
    isAdSuppressed: Boolean,
    suppressionRemainingSeconds: Int,
) {
    val storeNavigator = koinInject<StoreNavigator>()
    val activity = LocalActivity.current as Activity
    Text(
        text = stringResource(SharedRes.strings.other.resourceId),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(bottom = spacing.small)
            .semantics { heading() }
    )

    if (!subscribed) {
        val buttonText = when {
            isAdSuppressed -> stringResource(
                SharedRes.strings.ad_suppression_active.resourceId,
                (suppressionRemainingSeconds / 3_600).coerceAtLeast(1),
            )
            else -> stringResource(SharedRes.strings.remove_ads_for_duration.resourceId)
        }
        SettingsButton(
            text = buttonText,
            icon = Icons.Default.SmartDisplay,
            contentDescription = stringResource(
                SharedRes.strings.remove_ads_for_duration_button.resourceId
            ),
            enabled = canWatchRewardedAd && isRewardedAdReady,
            onClick = {
                if (canWatchRewardedAd && !isAdSuppressed) {
                    onAction(SettingsAction.OnWatchRewardedAd(activity))
                }
            },
        )
    }

    if (isPrivacyOptionsRequired) {
        SettingsButton(
            text = stringResource(SharedRes.strings.manage_privacy.resourceId),
            icon = Icons.Default.PrivacyTip,
            contentDescription = stringResource(SharedRes.strings.manage_privacy_button.resourceId),
            onClick = {
                onAction(SettingsAction.OnManagePrivacy(activity))
            }
        )
    }

    SettingsButton(
        text = stringResource(SharedRes.strings.privacy_policy.resourceId),
        icon = Icons.Default.Description,
        contentDescription = stringResource(SharedRes.strings.privacy_policy_button.resourceId),
        onClick = { onAction(SettingsAction.OnPrivacyPolicy) }
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.terms_conditions.resourceId),
        icon = Icons.Default.Gavel,
        contentDescription = stringResource(SharedRes.strings.terms_conditions_button.resourceId),
        onClick = { onAction(SettingsAction.OnTerms) }
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.rate_application.resourceId),
        icon = Icons.Default.Star,
        contentDescription = stringResource(SharedRes.strings.rate_application_button.resourceId),
        onClick = { storeNavigator.openStore() }
    )

    SettingsButton(
        text = stringResource(SharedRes.strings.about.resourceId),
        icon = Icons.Default.Info,
        contentDescription = stringResource(SharedRes.strings.about_button.resourceId),
        onClick = { onAction(SettingsAction.OnAbout) }
    )

    if (BuildConfig.DEBUG) {
        SettingsButton(
            text = stringResource(SharedRes.strings.ad_inspector.resourceId),
            icon = Icons.Default.BugReport,
            contentDescription = stringResource(SharedRes.strings.ad_inspector_button.resourceId),
            onClick = {
                MobileAds.openAdInspector { error ->
                    if (error != null) {
                        Log.d("SettingsScreen", "Failed to open Ad Inspector: $error")
                    }
                }
            }
        )
    }

}

@Composable
private fun SettingsButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String = text,
    color: Color = MaterialTheme.colorScheme.onBackground,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    AppTextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    tint = color
                )
                Text(
                    text = text,
                    modifier = Modifier.padding(start = spacing.small),
                    color = color
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Default.ArrowRight,
                contentDescription = contentDescription,
                tint = color
            )
        }
    }
}

@Composable
private fun GreetingSection(username: String?) {
    val fadeTransition = defaultFadeTransition()
    AnimatedContent(
        targetState = username,
        transitionSpec = { fadeTransition }
    ) { name ->
        if (name != null) {
            Text(
                text = stringResource(SharedRes.strings.hello_username.resourceId, name),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = spacing.medium)
            )
        }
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
private fun SettingsShimmer(isTablet: Boolean) {
    if (isTablet) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.large)
        ) {
            SettingsColumnShimmer(Modifier.weight(1f))
            SettingsColumnShimmer(Modifier.weight(1f))
        }
    } else {
        SettingsColumnShimmer(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.medium)
        )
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

@Preview
@Composable
private fun SettingsPreview() {
    val state = remember { mutableStateOf(SettingsState(isLoading = false)) }
    RustHubTheme {
        SettingsScreen(
            state = state,
            onAction = {}
        )
    }
}
