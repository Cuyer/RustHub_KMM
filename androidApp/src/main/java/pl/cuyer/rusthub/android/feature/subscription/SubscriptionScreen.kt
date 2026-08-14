package pl.cuyer.rusthub.android.feature.subscription

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.flowWithLifecycle
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppBlockingLoadingOverlay
import pl.cuyer.rusthub.android.designsystem.AppExpandCollapseChevron
import pl.cuyer.rusthub.android.designsystem.AppExpandableContent
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppPill
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.android.designsystem.PlanSelectorShimmer
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.SubscriptionGold
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.prefersReducedMotion
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionAction
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

@Immutable
private data class SubscriptionBenefit(
    @DrawableRes
    val image: Int,
    val title: StringResource,
    val desc: StringResource,
    val iconDesc: StringResource
)

private val benefits = listOf(
    SubscriptionBenefit(
        getImageByFileName("il_rusthub_pro").drawableResId,
        SharedRes.strings.full_access,
        SharedRes.strings.get_access_to_all_pro_features,
        SharedRes.strings.full_access_icon
    ),
    SubscriptionBenefit(
        getImageByFileName("il_unlimited_favourites").drawableResId,
        SharedRes.strings.unlimited_favourites,
        SharedRes.strings.save_as_many_servers_as_you_like,
        SharedRes.strings.unlimited_favourites_icon
    ),
    SubscriptionBenefit(
        getImageByFileName("il_unlimited_notifications").drawableResId,
        SharedRes.strings.unlimited_notifications,
        SharedRes.strings.get_notified_about_all_your_servers,
        SharedRes.strings.unlimited_notifications_icon
    ),
    SubscriptionBenefit(
        getImageByFileName("il_unlimited_raid_planner").drawableResId,
        SharedRes.strings.benefit_raid_planner_title,
        SharedRes.strings.benefit_raid_planner_desc,
        SharedRes.strings.benefit_raid_planner_icon
    ),
    SubscriptionBenefit(
        getImageByFileName("il_unlimited_alarm").drawableResId,
        SharedRes.strings.benefit_raid_alarms_title,
        SharedRes.strings.benefit_raid_alarms_desc,
        SharedRes.strings.benefit_raid_alarms_icon
    ),
    SubscriptionBenefit(
        getImageByFileName("il_no_ads").drawableResId,
        SharedRes.strings.no_ads_title,
        SharedRes.strings.no_ads_desc,
        SharedRes.strings.no_ads_icon_desc
    ),
    SubscriptionBenefit(
        getImageByFileName("il_support_development").drawableResId,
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
    var selectedPlan by remember { mutableStateOf(state.value.currentPlan ?: SubscriptionPlan.MONTHLY) }
    LaunchedEffect(state.value.currentPlan) {
        state.value.currentPlan?.let { selectedPlan = it }
    }
    val pagerState = rememberPagerState(pageCount = { benefits.size })
    val activity = LocalActivity.current
    val useExpandedLayout = activity?.let {
        calculateWindowSizeClass(it).widthSizeClass >= WindowWidthSizeClass.Expanded
    } ?: false

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.SUBSCRIPTION_PLAN_LIST)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = { Text(text = stringResource(SharedRes.strings.subscription.resourceId)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor),
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up.resourceId)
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
                text = stringResource(SharedRes.strings.no_connection.resourceId),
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
                        text = "(×_×)",
                        style = MaterialTheme.typography.displayLargeEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(SharedRes.strings.error_oops.resourceId),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    AppFilledButton(onClick = { onAction(SubscriptionAction.Retry) }) {
                        Text(stringResource(SharedRes.strings.refresh.resourceId))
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
                        limits = state.value.limits,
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
                        limits = state.value.limits,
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
    limits: AppLimits,
    onAction: (SubscriptionAction) -> Unit
) {
    val activity = LocalActivity.current
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
        SubscribeActions(
            selectedPlan = selectedPlan,
            onNavigateUp = onNavigateUp,
            onPrivacyPolicy = onPrivacyPolicy,
            onTerms = onTerms,
            onRestore = { onAction(SubscriptionAction.RestorePurchases) },
            showRestore = currentPlan == null,
            currentPlan = currentPlan,
            hasFreeTrial = products[selectedPlan()]?.hasFreeTrial == true,
            isLoading = isLoading,
            enabled = !hasProductsError,
        ) {
            activity?.let { onAction(SubscriptionAction.Subscribe(selectedPlan(), it)) }
        }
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
    limits: AppLimits,
    onAction: (SubscriptionAction) -> Unit
) {
    val activity = LocalActivity.current
    Row(
        modifier = modifier.padding(spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
            SubscribeActions(
                selectedPlan = selectedPlan,
                onNavigateUp = onNavigateUp,
                onPrivacyPolicy = onPrivacyPolicy,
                onTerms = onTerms,
                onRestore = { onAction(SubscriptionAction.RestorePurchases) },
                showRestore = currentPlan == null,
                currentPlan = currentPlan,
                hasFreeTrial = products[selectedPlan()]?.hasFreeTrial == true,
                isLoading = isLoading,
                enabled = !hasProductsError,
            ) {
                activity?.let { onAction(SubscriptionAction.Subscribe(selectedPlan(), it)) }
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
                SharedRes.strings.error_fetching_subscription_plans.resourceId
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh.resourceId))
        }
    }
}

@Composable
private fun BenefitCarousel(pagerState: PagerState) {
    HorizontalPager(state = pagerState) { page ->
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
                    contentDescription = stringResource(benefit.iconDesc.resourceId)
                )
            }
            Text(
                text = stringResource(benefit.title.resourceId),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Text(
                modifier = Modifier
                    .fillMaxWidth(),
                textAlign = TextAlign.Center,
                text = stringResource(benefit.desc.resourceId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    CarouselAutoPlayHandler(pagerState, benefits.size)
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
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            spacing.small,
            Alignment.CenterHorizontally
        )
    ) {
        val lifetimeOwned = currentPlan == SubscriptionPlan.LIFETIME
        SubscriptionPlan.entries.forEach { plan ->
            val isSelected = plan == selectedPlan()
            val sd = if (isSelected) {
                stringResource(SharedRes.strings.plan_selected.resourceId)
            } else {
                stringResource(SharedRes.strings.plan_not_selected.resourceId)
            }
            val product = products[plan]

            ElevatedCard(
                onClick = { onPlanSelect(plan) },
                enabled = !lifetimeOwned && plan != currentPlan,
                shape = MaterialTheme.shapes.extraSmall,
                colors = appElevatedCardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                ),
                elevation = appElevatedCardElevation(),
                modifier = Modifier
                    .semantics {
                        role = Role.RadioButton
                        stateDescription = sd
                    }
                    .then(
                        if (isSelected) Modifier
                            .fillMaxHeight()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = MaterialTheme.shapes.extraSmall,
                            ) else Modifier.fillMaxHeight()
                    )
            ) {
                if (product?.hasFreeTrial == true) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AppPill(
                            text = stringResource(SharedRes.strings.free_trial.resourceId),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = spacing.xsmall),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .padding(spacing.medium)
                        .widthIn(min = 60.dp, max = 90.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(SharedRes.strings.pro.resourceId),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = SubscriptionGold
                    )
                    Text(
                        stringResource(plan.label.resourceId),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxSize(),
                        text = product?.price ?: stringResource(plan.billed.resourceId),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscribeActions(
    selectedPlan: () -> SubscriptionPlan,
    onNavigateUp: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    onRestore: () -> Unit,
    showRestore: Boolean,
    currentPlan: SubscriptionPlan?,
    hasFreeTrial: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    onSubscribe: () -> Unit
) {
    val plan = selectedPlan()
    val samePlan = plan == currentPlan
    val sameProduct = plan.productId == currentPlan?.productId && !samePlan
    val lifetimeOwned = currentPlan == SubscriptionPlan.LIFETIME
    val text = when {
        lifetimeOwned -> stringResource(SharedRes.strings.lifetime_plan_active.resourceId)
        samePlan -> stringResource(SharedRes.strings.subscribed.resourceId)
        sameProduct -> stringResource(SharedRes.strings.change_plan.resourceId)
        hasFreeTrial -> stringResource(SharedRes.strings.subscribe_free_trial.resourceId)
        else -> stringResource(
            SharedRes.strings.subscribe_to_plan.resourceId,
            stringResource(plan.label.resourceId)
        )
    }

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
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
    AppTextButton(onClick = onNavigateUp) {
        Text(stringResource(SharedRes.strings.not_now.resourceId))
    }
    Text(
        textAlign = TextAlign.Center,
        text = stringResource(SharedRes.strings.subscription_disclaimer.resourceId),
        style = MaterialTheme.typography.bodySmall
    )
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
        AppTextButton(onClick = onPrivacyPolicy) {
            Text(stringResource(SharedRes.strings.privacy_policy.resourceId))
        }
        AppTextButton(onClick = onTerms) {
            Text(stringResource(SharedRes.strings.terms_conditions.resourceId))
        }
    }
    if (showRestore) {
        AppTextButton(onClick = onRestore) {
            Text(stringResource(SharedRes.strings.restore_purchases.resourceId))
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
            stringResource(SharedRes.strings.need_to_compare.resourceId),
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
                    stringResource(SharedRes.strings.free.resourceId),
                    modifier = Modifier.weight(0.25f),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(SharedRes.strings.pro.resourceId),
                    modifier = Modifier.weight(0.25f),
                    style = MaterialTheme.typography.titleSmall,
                    color = SubscriptionGold,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(SharedRes.strings.add_notifications.resourceId), modifier = Modifier.weight(0.5f))
                Text(limits.subscriptions.toString(), modifier = Modifier.weight(0.25f), textAlign = TextAlign.Center)
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(SharedRes.strings.yes.resourceId),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.25f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(SharedRes.strings.add_to_favourites.resourceId), modifier = Modifier.weight(0.5f))
                Text(limits.favourites.toString(), modifier = Modifier.weight(0.25f), textAlign = TextAlign.Center)
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(SharedRes.strings.yes.resourceId),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.25f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(SharedRes.strings.no_ads_title.resourceId), modifier = Modifier.weight(0.5f))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(SharedRes.strings.no.resourceId),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(0.25f)
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(SharedRes.strings.yes.resourceId),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.25f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(SharedRes.strings.raids_pro_feature.resourceId), modifier = Modifier.weight(0.5f))
                Text(
                    limits.raids.toString(),
                    modifier = Modifier.weight(0.25f),
                    textAlign = TextAlign.Center,
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(SharedRes.strings.yes.resourceId),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.25f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(SharedRes.strings.raid_notifications_label.resourceId), modifier = Modifier.weight(0.5f))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(SharedRes.strings.no.resourceId),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(0.25f)
                )
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(SharedRes.strings.yes.resourceId),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.25f)
                )
            }
        }
    }
}


@OptIn(ExperimentalAnimationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun FaqSection() {
    val faqs = listOf(
        stringResource(SharedRes.strings.faq_include_question.resourceId) to stringResource(SharedRes.strings.faq_include_answer.resourceId),
        stringResource(SharedRes.strings.faq_renew_question.resourceId) to stringResource(SharedRes.strings.faq_renew_answer.resourceId),
        stringResource(SharedRes.strings.faq_cancel_question.resourceId) to stringResource(SharedRes.strings.faq_cancel_answer.resourceId),
        stringResource(SharedRes.strings.faq_switch_plan_question.resourceId) to stringResource(SharedRes.strings.faq_switch_plan_answer.resourceId),
        stringResource(SharedRes.strings.faq_devices_question.resourceId) to stringResource(SharedRes.strings.faq_devices_answer.resourceId),
        stringResource(SharedRes.strings.faq_lifetime_question.resourceId) to stringResource(SharedRes.strings.faq_lifetime_answer.resourceId)
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        Text(
            stringResource(SharedRes.strings.any_questions.resourceId),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        Spacer(modifier = Modifier.height(spacing.medium))
        faqs.forEach { (q, a) ->
            var expanded by remember { mutableStateOf(false) }
            val sd = if (expanded) {
                stringResource(SharedRes.strings.expanded.resourceId)
            } else {
                stringResource(SharedRes.strings.collapsed.resourceId)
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
private fun CarouselAutoPlayHandler(pagerState: PagerState, carouselSize: Int, delayMillis: Long = 5000L) {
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

    LaunchedEffect(pagerState.currentPage, cooldownKey, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        delay(delayMillis)
        val nextPage = (pagerState.currentPage + 1) % carouselSize
        scope.launch { pagerState.animateScrollToPage(nextPage) }
    }
}

private val SubscriptionCompactMaxWidth = 720.dp
private val SubscriptionExpandedMaxWidth = 1200.dp

@Preview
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

@Preview
@Composable
private fun FaqSectionPreview() {
    RustHubTheme {
        FaqSection()
    }
}

@Preview
@Composable
private fun ComparisonSectionPreview() {
    RustHubTheme {
        ComparisonSection(limits = AppLimits())
    }}
