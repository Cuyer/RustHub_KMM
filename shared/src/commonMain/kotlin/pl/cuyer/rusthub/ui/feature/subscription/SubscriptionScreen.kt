package pl.cuyer.rusthub.ui.feature.subscription

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CardColors
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.ImageResource
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.flowWithLifecycle
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ad_suppression_active
import pl.cuyer.rusthub.any_questions
import pl.cuyer.rusthub.benefit_presence_alerts_desc
import pl.cuyer.rusthub.benefit_presence_alerts_icon
import pl.cuyer.rusthub.benefit_presence_alerts_title
import pl.cuyer.rusthub.benefit_raid_alarms_desc
import pl.cuyer.rusthub.benefit_raid_alarms_icon
import pl.cuyer.rusthub.benefit_raid_alarms_title
import pl.cuyer.rusthub.benefit_raid_planner_desc
import pl.cuyer.rusthub.benefit_raid_planner_icon
import pl.cuyer.rusthub.benefit_raid_planner_title
import pl.cuyer.rusthub.billing_unavailable_explainer
import pl.cuyer.rusthub.change_plan
import pl.cuyer.rusthub.collapsed
import pl.cuyer.rusthub.comparison_ads
import pl.cuyer.rusthub.comparison_ads_free
import pl.cuyer.rusthub.comparison_ads_pro
import pl.cuyer.rusthub.comparison_raid_alarms
import pl.cuyer.rusthub.comparison_scheduled_raids
import pl.cuyer.rusthub.comparison_wipe_alerts
import pl.cuyer.rusthub.error_fetching_subscription_plans
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.expanded
import pl.cuyer.rusthub.faq_cancel_answer
import pl.cuyer.rusthub.faq_cancel_question
import pl.cuyer.rusthub.faq_devices_answer
import pl.cuyer.rusthub.faq_devices_question
import pl.cuyer.rusthub.faq_include_answer
import pl.cuyer.rusthub.faq_include_question
import pl.cuyer.rusthub.faq_lifetime_answer
import pl.cuyer.rusthub.faq_lifetime_question
import pl.cuyer.rusthub.faq_renew_answer
import pl.cuyer.rusthub.faq_renew_question
import pl.cuyer.rusthub.faq_switch_plan_answer
import pl.cuyer.rusthub.faq_switch_plan_question
import pl.cuyer.rusthub.free
import pl.cuyer.rusthub.free_trial
import pl.cuyer.rusthub.help_us_keep_improving_rust_hub
import pl.cuyer.rusthub.il_no_ads
import pl.cuyer.rusthub.il_support_development
import pl.cuyer.rusthub.il_unlimited_alarm
import pl.cuyer.rusthub.il_unlimited_notifications
import pl.cuyer.rusthub.il_unlimited_raid_planner
import pl.cuyer.rusthub.lifetime_plan_active
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.need_to_compare
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.no_ads_desc
import pl.cuyer.rusthub.no_ads_icon_desc
import pl.cuyer.rusthub.no_ads_title
import pl.cuyer.rusthub.no_connection
import pl.cuyer.rusthub.not_now
import pl.cuyer.rusthub.plan_best_value
import pl.cuyer.rusthub.plan_current
import pl.cuyer.rusthub.plan_not_selected
import pl.cuyer.rusthub.plan_selected
import pl.cuyer.rusthub.privacy_policy
import pl.cuyer.rusthub.pro
import pl.cuyer.rusthub.pro_title
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.remove_ads_for_duration
import pl.cuyer.rusthub.restore_purchases
import pl.cuyer.rusthub.subscribe_free_trial
import pl.cuyer.rusthub.subscribe_to_plan
import pl.cuyer.rusthub.subscribed
import pl.cuyer.rusthub.subscription_disclaimer
import pl.cuyer.rusthub.subscription_disclaimer_ios
import pl.cuyer.rusthub.subscription_free_note
import pl.cuyer.rusthub.support_development
import pl.cuyer.rusthub.support_development_icon
import pl.cuyer.rusthub.terms_conditions
import pl.cuyer.rusthub.unlimited
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.ui.designsystem.AppBlockingLoadingOverlay
import pl.cuyer.rusthub.ui.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppPill
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.PlanSelectorShimmer
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.subscriptionGoldColor
import pl.cuyer.rusthub.ui.theme.appElevatedCardColors
import pl.cuyer.rusthub.ui.theme.appElevatedCardElevation
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionAction
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionPitch
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.util.usesAppleBilling
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

/** [SubscriptionPlan] is an enum, which the default Saver cannot store; persist the name. */
private val SubscriptionPlanSaver = Saver<MutableState<SubscriptionPlan>, String>(
    save = { it.value.name },
    restore = { mutableStateOf(SubscriptionPlan.valueOf(it)) },
)

@Immutable
private data class SubscriptionBenefit(
    val image: ImageResource,
    val title: StringResource,
    val desc: StringResource,
    val iconDesc: StringResource
)

/**
 * What Pro actually delivers, in the order it is pitched.
 *
 * Following servers, wipe alerts and the force wipe countdown are free, so they
 * are deliberately absent here - the free-tier note above the carousel says so
 * instead. Nothing in this list may promise a cap that the free tier no longer
 * hits.
 */
private val benefits = listOf(
    SubscriptionBenefit(
        SharedRes.images.il_no_ads,
        SharedRes.strings.no_ads_title,
        SharedRes.strings.no_ads_desc,
        SharedRes.strings.no_ads_icon_desc
    ),
    SubscriptionBenefit(
        SharedRes.images.il_unlimited_alarm,
        SharedRes.strings.benefit_raid_alarms_title,
        SharedRes.strings.benefit_raid_alarms_desc,
        SharedRes.strings.benefit_raid_alarms_icon
    ),
    SubscriptionBenefit(
        SharedRes.images.il_unlimited_notifications,
        SharedRes.strings.benefit_presence_alerts_title,
        SharedRes.strings.benefit_presence_alerts_desc,
        SharedRes.strings.benefit_presence_alerts_icon
    ),
    SubscriptionBenefit(
        SharedRes.images.il_unlimited_raid_planner,
        SharedRes.strings.benefit_raid_planner_title,
        SharedRes.strings.benefit_raid_planner_desc,
        SharedRes.strings.benefit_raid_planner_icon
    ),
    SubscriptionBenefit(
        SharedRes.images.il_support_development,
        SharedRes.strings.support_development,
        SharedRes.strings.help_us_keep_improving_rust_hub,
        SharedRes.strings.support_development_icon
    )
)



@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SubscriptionScreen(
    onNavigateUp: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    state: State<SubscriptionState>,
    onAction: (SubscriptionAction) -> Unit,
) {
    // rememberSaveable, not remember: this survives configuration change, and it
    // has to. The LaunchedEffect below only re-syncs from `currentPlan`, which is
    // null for exactly the population this screen exists for - people who have
    // not subscribed yet. So on a plain `remember` a user could pick Lifetime,
    // rotate the phone, and have the next Subscribe tap silently buy Monthly.
    // Yearly by default: it carries the "Best value" pill, and a default that
    // contradicts the pill made the screen argue with itself.
    var selectedPlan by rememberSaveable(saver = SubscriptionPlanSaver) {
        mutableStateOf(state.value.currentPlan ?: SubscriptionPlan.YEARLY)
    }
    LaunchedEffect(state.value.currentPlan) {
        state.value.currentPlan?.let { selectedPlan = it }
    }
    // Open on the benefit the reader came for: the raid cap leads with raids,
    // the form's alert toggles lead with the alerts, everything else with quiet.
    val initialBenefit = remember { state.value.pitch.benefitPage() }
    val pagerState = rememberPagerState(
        initialPage = initialBenefit,
        pageCount = { benefits.size },
    )
        val useExpandedLayout = rememberWindowSizeClass().widthSizeClass >= WindowWidthSizeClass.Expanded

    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.SUBSCRIPTION_PLAN_LIST)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = { Text(text = stringResource(SharedRes.strings.pro_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up)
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
            OfflineCachedBanner(
                visible = !state.value.isConnected,
                text = stringResource(SharedRes.strings.no_connection),
            )
            if (state.value.hasError) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.medium),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(
                        spacing.medium,
                        Alignment.CenterVertically,
                    ),
                ) {
                    Text(
                        // Decorative kaomoji. Without this a screen reader opens the state
                        // with "left parenthesis, multiplication sign, underscore..."
                        // before reaching the message that explains what happened.
                        modifier = Modifier.clearAndSetSemantics {},
                        text = "(×_×)",
                        style = MaterialTheme.typography.displayLargeEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(SharedRes.strings.error_oops),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    AppFilledButton(onClick = { onAction(SubscriptionAction.Retry) }) {
                        Text(stringResource(SharedRes.strings.refresh))
                    }
                }
            } else {
                if (useExpandedLayout) {
                    SubscriptionScreenExpanded(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxHeight()
                            .widthIn(max = SubscriptionExpandedMaxWidth),
                        pagerState = pagerState,
                        selectedPlan = { selectedPlan },
                        onPlanSelect = { selectedPlan = it },
                        onNavigateUp = onNavigateUp,
                        onPrivacyPolicy = onPrivacyPolicy,
                        onTerms = onTerms,
                        products = state.value.products,
                        isLoading = state.value.isLoading,
                        hasProductsError = state.value.hasProductsError,
                        currentPlan = state.value.currentPlan,
                        isPro = state.value.isPro,
                        limits = state.value.limits,
                        billingUnavailable = state.value.billingUnavailable,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        adFreeHoursLeft = state.value.adFreeHoursLeft,
                        onAction = onAction
                    )
                } else {
                    SubscriptionScreenCompact(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxHeight()
                            .widthIn(max = SubscriptionCompactMaxWidth),
                        pagerState = pagerState,
                        selectedPlan = { selectedPlan },
                        onPlanSelect = { selectedPlan = it },
                        onNavigateUp = onNavigateUp,
                        onPrivacyPolicy = onPrivacyPolicy,
                        onTerms = onTerms,
                        products = state.value.products,
                        isLoading = state.value.isLoading,
                        hasProductsError = state.value.hasProductsError,
                        currentPlan = state.value.currentPlan,
                        isPro = state.value.isPro,
                        limits = state.value.limits,
                        billingUnavailable = state.value.billingUnavailable,
                        canWatchRewardedAd = state.value.canWatchRewardedAd,
                        adFreeHoursLeft = state.value.adFreeHoursLeft,
                        onAction = onAction
                    )
                }
                if (state.value.isProcessing) {
                    AppBlockingLoadingOverlay(modifier = Modifier.matchParentSize())
                }
            }
        }
    }
}

@Composable
private fun SubscriptionScreenCompact(
    modifier: Modifier = Modifier,
    pagerState: PagerState,
    selectedPlan: () -> SubscriptionPlan,
    onPlanSelect: (SubscriptionPlan) -> Unit,
    onNavigateUp: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    products: ImmutableMap<SubscriptionPlan, BillingProduct>,
    isLoading: Boolean,
    hasProductsError: Boolean,
    currentPlan: SubscriptionPlan?,
    isPro: Boolean,
    limits: AppLimits,
    billingUnavailable: Boolean,
    canWatchRewardedAd: Boolean,
    adFreeHoursLeft: Int?,
    onAction: (SubscriptionAction) -> Unit
) {
    val activity = rememberPlatformActivity()
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FreeTierNote()
        BenefitCarousel(pagerState = pagerState)
        if (!hasProductsError) {
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = isLoading,
                transitionSpec = { fadeTransition }
            ) { loading ->
                if (loading) {
                    PlanSelectorShimmer(Modifier.fillMaxWidth())
                } else {
                    PlanSelector(
                        selectedPlan = selectedPlan,
                        onPlanSelect = onPlanSelect,
                        products = products,
                        currentPlan = currentPlan
                    )
                }
            }
        } else {
            SubscriptionProductsError(
                onRetry = { onAction(SubscriptionAction.Retry) },
            )
        }
        SubscribeCta(
            selectedPlan = selectedPlan,
            onNavigateUp = onNavigateUp,
            currentPlan = currentPlan,
            hasFreeTrial = products[selectedPlan()]?.hasFreeTrial == true,
            isLoading = isLoading,
            enabled = !hasProductsError,
            billingUnavailable = billingUnavailable,
            canWatchRewardedAd = canWatchRewardedAd,
            adFreeHoursLeft = adFreeHoursLeft,
            onWatchRewardedAd = {
                activity?.let { onAction(SubscriptionAction.WatchRewardedAd(it)) }
            },
        ) {
            activity?.let { onAction(SubscriptionAction.Subscribe(selectedPlan(), it)) }
        }
        SubscribeFooter(
            onPrivacyPolicy = onPrivacyPolicy,
            onTerms = onTerms,
            onRestore = { onAction(SubscriptionAction.RestorePurchases) },
            showRestore = !isPro && currentPlan == null,
        )
        Spacer(modifier = Modifier.height(spacing.medium))
        ComparisonSection(limits = limits)
        Spacer(modifier = Modifier.height(spacing.medium))
        FaqSection()
    }
}

@Composable
private fun SubscriptionScreenExpanded(
    modifier: Modifier = Modifier,
    pagerState: PagerState,
    selectedPlan: () -> SubscriptionPlan,
    onPlanSelect: (SubscriptionPlan) -> Unit,
    onNavigateUp: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    products: ImmutableMap<SubscriptionPlan, BillingProduct>,
    isLoading: Boolean,
    hasProductsError: Boolean,
    currentPlan: SubscriptionPlan?,
    isPro: Boolean,
    limits: AppLimits,
    billingUnavailable: Boolean,
    canWatchRewardedAd: Boolean,
    adFreeHoursLeft: Int?,
    onAction: (SubscriptionAction) -> Unit
) {
    val activity = rememberPlatformActivity()
    Row(
        modifier = modifier.padding(spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large)
    ) {
        // The left column scrolls; the button that buys stays pinned under it.
        // In a short window the whole pitch is taller than the screen, and a
        // CTA that scrolled with it sat below the fold every time.
        Column(modifier = Modifier.weight(1f)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FreeTierNote()
            BenefitCarousel(pagerState = pagerState)
            if (!hasProductsError) {
                val fadeTransition = defaultFadeTransition()
                AnimatedContent(
                    targetState = isLoading,
                    transitionSpec = { fadeTransition }
                ) { loading ->
                    if (loading) {
                        PlanSelectorShimmer(Modifier.fillMaxWidth())
                    } else {
                        PlanSelector(
                            selectedPlan = selectedPlan,
                            onPlanSelect = onPlanSelect,
                            products = products,
                            currentPlan = currentPlan
                        )
                    }
                }
            } else {
                SubscriptionProductsError(
                    onRetry = { onAction(SubscriptionAction.Retry) },
                )
            }
            SubscribeFooter(
                onPrivacyPolicy = onPrivacyPolicy,
                onTerms = onTerms,
                onRestore = { onAction(SubscriptionAction.RestorePurchases) },
                showRestore = !isPro && currentPlan == null,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The pitch scrolls away under the pinned button; the rule is what
            // makes a half-visible illustration read as "more above" rather
            // than as a cut image.
            HorizontalDivider(modifier = Modifier.padding(bottom = spacing.small))
            SubscribeCta(
                selectedPlan = selectedPlan,
                onNavigateUp = onNavigateUp,
                currentPlan = currentPlan,
                hasFreeTrial = products[selectedPlan()]?.hasFreeTrial == true,
                isLoading = isLoading,
                enabled = !hasProductsError,
                billingUnavailable = billingUnavailable,
                canWatchRewardedAd = canWatchRewardedAd,
                adFreeHoursLeft = adFreeHoursLeft,
                onWatchRewardedAd = {
                    activity?.let { onAction(SubscriptionAction.WatchRewardedAd(it)) }
                },
            ) {
                activity?.let { onAction(SubscriptionAction.Subscribe(selectedPlan(), it)) }
            }
        }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ComparisonSection(limits = limits)
            Spacer(modifier = Modifier.height(spacing.medium))
            FaqSection()
        }
    }
}

@Composable
private fun SubscriptionProductsError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = stringResource(
                SharedRes.strings.error_fetching_subscription_plans
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh))
        }
    }
}

/**
 * States up front which features never sit behind the paywall.
 *
 * Cross-server wipe discovery is the differentiator we give away, so the screen
 * says so rather than letting the plan comparison imply it is a Pro perk.
 */
@Composable
private fun FreeTierNote() {
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(SharedRes.strings.subscription_free_note),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun BenefitCarousel(pagerState: PagerState) {
    // Autoplay only while the carousel is actually on screen: once the reader
    // has scrolled down to the cards, pages turning above the fold are motion
    // competing with the choice they are making.
    var carouselOnScreen by remember { mutableStateOf(true) }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.onGloballyPositioned { coordinates ->
            val visibleHeight = coordinates.boundsInWindow().height
            carouselOnScreen = visibleHeight >= coordinates.size.height * 0.5f
        },
    ) { page ->
        val benefit = benefits[page]
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.small)
        ) {
            Surface(
                modifier = Modifier.size(184.dp),
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Image(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.small),
                    painter = painterResource(benefit.image),
                    contentDescription = stringResource(benefit.iconDesc)
                )
            }
            Text(
                text = stringResource(benefit.title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Text(
                modifier = Modifier
                    .fillMaxWidth(),
                textAlign = TextAlign.Center,
                text = stringResource(benefit.desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    CarouselAutoPlayHandler(pagerState, benefits.size, enabled = carouselOnScreen)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            spacing.xsmall,
            Alignment.CenterHorizontally
        )
    ) {
        repeat(benefits.size) { index ->
            val selected = pagerState.currentPage == index
            Box(
                modifier = Modifier
                    .size(if (selected) spacing.xxmedium else spacing.small)
                    .background(
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun PlanSelector(
    selectedPlan: () -> SubscriptionPlan,
    onPlanSelect: (SubscriptionPlan) -> Unit,
    products: ImmutableMap<SubscriptionPlan, BillingProduct>,
    currentPlan: SubscriptionPlan?
) {
    Row(
        modifier = Modifier
            .height(IntrinsicSize.Max)
            .fillMaxWidth()
            // Without selectableGroup the three cards are unrelated radio
            // buttons, so a screen reader never says "1 of 3" or which set the
            // selection belongs to.
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(
            spacing.small,
            Alignment.CenterHorizontally
        )
    ) {
        val lifetimeOwned = currentPlan == SubscriptionPlan.LIFETIME
        SubscriptionPlan.entries.forEach { plan ->
            val isSelected = plan == selectedPlan()
            val sd = if (isSelected) {
                stringResource(SharedRes.strings.plan_selected)
            } else {
                stringResource(SharedRes.strings.plan_not_selected)
            }
            val product = products[plan]

            // The plan you already hold is not for sale, but it is also not
            // "unavailable" — it carries a Current plan pill below so a
            // subscriber reads it as where they are rather than as a dead card.
            val isCurrent = plan == currentPlan
            ElevatedCard(
                onClick = { onPlanSelect(plan) },
                enabled = !lifetimeOwned && !isCurrent,
                shape = MaterialTheme.shapes.largeIncreased,
                colors = planCardColors(selected = isSelected, current = isCurrent),
                elevation = appElevatedCardElevation(),
                modifier = Modifier
                    .semantics {
                        role = Role.RadioButton
                        // The cards declared a radio-button role and a state
                        // description but never `selected`, so assistive tech had
                        // no machine-readable selection - only prose.
                        selected = isSelected
                        stateDescription = sd
                    }
                    .weight(1f)
                    .then(
                        // A hairline on a 2dp radius was the only mark of the
                        // chosen plan, on cards capped at 90dp wide. Weight
                        // gives all three the same, larger target, and the
                        // border is now thick enough to read at a glance.
                        if (isSelected) Modifier
                            .fillMaxHeight()
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = MaterialTheme.shapes.largeIncreased,
                            ) else Modifier.fillMaxHeight()
                    )
            ) {
                // One pill per card, most useful claim first: where you
                // already are, then the offer that converts best, then the
                // steer for someone with no other signal. All three cards
                // previously said nothing but PRO, so nothing was recommended.
                val pill = when {
                    isCurrent -> stringResource(SharedRes.strings.plan_current)
                    product?.hasFreeTrial == true -> stringResource(SharedRes.strings.free_trial)
                    plan == SubscriptionPlan.YEARLY -> {
                        stringResource(SharedRes.strings.plan_best_value)
                    }
                    else -> null
                }
                // The slot is reserved on every card, pill or not, so the three
                // cards' names and prices sit on one line instead of the pilled
                // card's content dropping below its neighbours'.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlanPillSlotHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pill != null) {
                        AppPill(
                            text = pill,
                            modifier = Modifier.padding(top = spacing.xsmall),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .padding(spacing.medium)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // PRO read largest on all three cards while the price —
                    // the only thing that differs — was the smallest text on
                    // the screen. The word stays as the gold accent; the
                    // number now carries the weight.
                    Text(
                        stringResource(SharedRes.strings.pro),
                        style = MaterialTheme.typography.labelSmall,
                        color = subscriptionGoldColor()
                    )
                    Text(
                        stringResource(plan.label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        text = product?.price ?: stringResource(plan.billed),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
        }
    }
}

/**
 * A plan's card. Both the plan already held and a plan that cannot be bought are disabled, but
 * only the second is dimmed: the first is where the subscriber is, not a dead card.
 */
@Composable
internal fun planCardColors(selected: Boolean, current: Boolean): CardColors {
    val colors = appElevatedCardColors(
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
    return if (current) colors.copy(disabledContentColor = colors.contentColor) else colors
}

@Composable
private fun SubscribeCta(
    selectedPlan: () -> SubscriptionPlan,
    onNavigateUp: () -> Unit,
    currentPlan: SubscriptionPlan?,
    hasFreeTrial: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    billingUnavailable: Boolean,
    canWatchRewardedAd: Boolean,
    adFreeHoursLeft: Int?,
    onWatchRewardedAd: () -> Unit,
    onSubscribe: () -> Unit
) {
    val plan = selectedPlan()
    val samePlan = plan == currentPlan
    val sameProduct = plan.productId == currentPlan?.productId && !samePlan
    val lifetimeOwned = currentPlan == SubscriptionPlan.LIFETIME
    val text = when {
        lifetimeOwned -> stringResource(SharedRes.strings.lifetime_plan_active)
        samePlan -> stringResource(SharedRes.strings.subscribed)
        sameProduct -> stringResource(SharedRes.strings.change_plan)
        hasFreeTrial -> stringResource(SharedRes.strings.subscribe_free_trial)
        else -> stringResource(
            SharedRes.strings.subscribe_to_plan,
            stringResource(plan.label)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (billingUnavailable) {
            // The store said no. A Subscribe button that can only fail is a
            // dead end; the rewarded window is the one thing left to offer.
            Text(
                text = stringResource(SharedRes.strings.billing_unavailable_explainer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            AppFilledButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onWatchRewardedAd,
                // Settings' gate for its "Remove ads" row: a window that is
                // already running is shown, not offered a second time.
                enabled = canWatchRewardedAd,
            ) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = if (adFreeHoursLeft != null) {
                        stringResource(SharedRes.strings.ad_suppression_active, adFreeHoursLeft)
                    } else {
                        stringResource(SharedRes.strings.remove_ads_for_duration)
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = isLoading,
                transitionSpec = { fadeTransition }
            ) { loading ->
                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                    )
                } else {
                    AppFilledButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSubscribe,
                        enabled = enabled && !samePlan && !lifetimeOwned
                    ) {
                        Crossfade(targetState = text) { value ->
                            Text(
                                modifier = Modifier.fillMaxWidth(),
                                text = value,
                                // Five stacked controls sit under this one; emphasis is
                                // what separates the button that buys from the four
                                // that do not.
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        AppTextButton(onClick = onNavigateUp) {
            Text(stringResource(SharedRes.strings.not_now))
        }
    }
}

@Composable
private fun SubscribeFooter(
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    onRestore: () -> Unit,
    showRestore: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            textAlign = TextAlign.Center,
            // App Store Review Guideline 3.1.2 requires the App Store cancellation
            // path on iOS; this shared paywall told every user to cancel in Google
            // Play, which on iOS is both wrong and a review blocker.
            text = stringResource(
                if (usesAppleBilling) {
                    SharedRes.strings.subscription_disclaimer_ios
                } else {
                    SharedRes.strings.subscription_disclaimer
                }
            ),
            style = MaterialTheme.typography.bodySmall
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
            AppTextButton(onClick = onPrivacyPolicy) {
                Text(stringResource(SharedRes.strings.privacy_policy))
            }
            AppTextButton(onClick = onTerms) {
                Text(stringResource(SharedRes.strings.terms_conditions))
            }
        }
        if (showRestore) {
            AppTextButton(onClick = onRestore) {
                Text(stringResource(SharedRes.strings.restore_purchases))
            }
        }
    }
}


@Composable
private fun ComparisonSection(limits: AppLimits) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(SharedRes.strings.need_to_compare),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("", modifier = Modifier.weight(0.5f))
                Text(
                    stringResource(SharedRes.strings.free),
                    modifier = Modifier.weight(0.25f),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(SharedRes.strings.pro),
                    modifier = Modifier.weight(0.25f),
                    style = MaterialTheme.typography.titleSmall,
                    color = subscriptionGoldColor(),
                    textAlign = TextAlign.Center
                )
            }

            ComparisonRow(
                label = stringResource(SharedRes.strings.comparison_wipe_alerts),
                free = { ComparisonCheck() },
                pro = { ComparisonCheck() },
            )

            ComparisonRow(
                label = stringResource(SharedRes.strings.comparison_ads),
                free = { ComparisonValue(stringResource(SharedRes.strings.comparison_ads_free)) },
                pro = { ComparisonValue(stringResource(SharedRes.strings.comparison_ads_pro)) },
            )

            // The free ceiling is server-owned, so it is read from the fetched
            // limits rather than spelled out in copy that would go stale.
            ComparisonRow(
                label = stringResource(SharedRes.strings.comparison_scheduled_raids),
                free = { ComparisonValue(limits.raids.toString()) },
                pro = { ComparisonValue(stringResource(SharedRes.strings.unlimited)) },
            )

            ComparisonRow(
                label = stringResource(SharedRes.strings.comparison_raid_alarms),
                free = { ComparisonCross() },
                pro = { ComparisonCheck() },
            )
        }
    }
}

@Composable
private fun ComparisonRow(
    label: String,
    free: @Composable () -> Unit,
    pro: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(0.5f))
        Box(
            modifier = Modifier.weight(0.25f),
            contentAlignment = Alignment.Center
        ) { free() }
        Box(
            modifier = Modifier.weight(0.25f),
            contentAlignment = Alignment.Center
        ) { pro() }
    }
}

@Composable
private fun ComparisonCheck() {
    Icon(
        imageVector = Icons.Default.Check,
        contentDescription = stringResource(SharedRes.strings.yes),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ComparisonCross() {
    Icon(
        imageVector = Icons.Default.Close,
        contentDescription = stringResource(SharedRes.strings.no),
        tint = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun ComparisonValue(text: String) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
    )
}


@OptIn(ExperimentalAnimationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun FaqSection() {
    val faqs = listOf(
        stringResource(SharedRes.strings.faq_include_question) to stringResource(SharedRes.strings.faq_include_answer),
        stringResource(SharedRes.strings.faq_renew_question) to stringResource(SharedRes.strings.faq_renew_answer),
        stringResource(SharedRes.strings.faq_cancel_question) to stringResource(SharedRes.strings.faq_cancel_answer),
        stringResource(SharedRes.strings.faq_switch_plan_question) to stringResource(SharedRes.strings.faq_switch_plan_answer),
        stringResource(SharedRes.strings.faq_devices_question) to stringResource(SharedRes.strings.faq_devices_answer),
        stringResource(SharedRes.strings.faq_lifetime_question) to stringResource(SharedRes.strings.faq_lifetime_answer)
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        Text(
            stringResource(SharedRes.strings.any_questions),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        Spacer(modifier = Modifier.height(spacing.medium))
        faqs.forEach { (q, a) ->
            var expanded by remember { mutableStateOf(false) }
            val sd = if (expanded) {
                stringResource(SharedRes.strings.expanded)
            } else {
                stringResource(SharedRes.strings.collapsed)
            }
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraSmall,
                colors = appElevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                elevation = appElevatedCardElevation()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = expanded,
                            role = Role.Button,
                            onValueChange = { expanded = !expanded }
                        )
                        .semantics {
                            stateDescription = sd
                        }
                        .padding(spacing.medium)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            modifier = Modifier.weight(0.9f),
                            text = q,
                            style = MaterialTheme.typography.titleSmall
                        )

                        AppExpandCollapseChevron(
                            expanded = expanded,
                            contentDescription = null,
                            modifier = Modifier
                                .semantics { hideFromAccessibility() },
                        )
                    }
                    AppExpandableContent(expanded = expanded) {
                        Text(
                            a,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = spacing.small)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselAutoPlayHandler(
    pagerState: PagerState,
    carouselSize: Int,
    enabled: Boolean,
    delayMillis: Long = 5000L,
) {
    val reduceMotion = prefersReducedMotion()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val interactions = remember(pagerState.interactionSource) {
        pagerState.interactionSource.interactions
            .flowWithLifecycle(lifecycleOwner.lifecycle, androidx.lifecycle.Lifecycle.State.STARTED)
    }
    val scope = rememberCoroutineScope()
    var cooldownKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(interactions) {
        interactions.collectLatest { interaction ->
            when (interaction) {
                is DragInteraction.Start,
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> cooldownKey++
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, cooldownKey, reduceMotion, enabled) {
        if (reduceMotion || !enabled) return@LaunchedEffect
        delay(delayMillis)
        val nextPage = (pagerState.currentPage + 1) % carouselSize
        scope.launch { pagerState.animateScrollToPage(nextPage) }
    }
}

private val SubscriptionCompactMaxWidth = 720.dp
/** Room for one pill above every plan card, taken whether the card has one or not. */
private val PlanPillSlotHeight = 28.dp
private val SubscriptionExpandedMaxWidth = 1200.dp

/** Index into [benefits] of the page a pitch opens on. */
private fun SubscriptionPitch.benefitPage(): Int = when (this) {
    SubscriptionPitch.QUIET -> 0
    SubscriptionPitch.RAID_ALERTS -> 1
    SubscriptionPitch.RAIDS -> 3
}

@Composable
private fun SubscriptionScreenPreview() {
    val state = remember { mutableStateOf(SubscriptionState(isLoading = false)) }
    RustHubTheme {
        SubscriptionScreen(
            onNavigateUp = {},
            onPrivacyPolicy = {},
            onTerms = {},
            state = state,
            onAction = {},
        )
    }
}

@Composable
private fun FaqSectionPreview() {
    RustHubTheme {
        FaqSection()
    }
}

@Composable
private fun ComparisonSectionPreview() {
    RustHubTheme {
        ComparisonSection(limits = AppLimits())
    }}
