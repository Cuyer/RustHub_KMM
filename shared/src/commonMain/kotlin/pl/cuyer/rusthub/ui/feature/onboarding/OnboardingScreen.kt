package pl.cuyer.rusthub.ui.feature.onboarding

import dev.icerock.moko.resources.StringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButton
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButtonsShimmer
import pl.cuyer.rusthub.ui.designsystem.OrDivider
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingAction
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingState
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

private val OnboardingCompactMaxWidth = 560.dp
private val OnboardingExpandedMaxWidth = 1200.dp

@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun OnboardingScreen(
    state: State<OnboardingState>,
    onAction: (OnboardingAction) -> Unit,
) {

    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    val isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            // Anchor used by baseline-profile generation to detect that the
            // onboarding screen is visible (waitForAppReady() polls for
            // either this tag or SERVER_LIST).
            .testTag(TestTags.ONBOARDING_ROOT),
        contentAlignment = Alignment.Center
    ) {
        if (isExpanded) {
            OnboardingContentExpanded(
                onAction = onAction,
                email = { state.value.email },
                emailError = { state.value.emailError },
                isLoading = { state.value.isLoading },
                loadingAuthProvider = { state.value.loadingAuthProvider },
                isSocialAuthConfigResolved = { state.value.isSocialAuthConfigResolved },
                availableSocialAuthProviders = { state.value.availableSocialAuthProviders },
                continueAsGuestLoading = { state.value.continueAsGuestLoading }
            )
        } else {
            OnboardingContent(
                onAction = onAction,
                email = { state.value.email },
                emailError = { state.value.emailError },
                isLoading = { state.value.isLoading },
                loadingAuthProvider = { state.value.loadingAuthProvider },
                isSocialAuthConfigResolved = { state.value.isSocialAuthConfigResolved },
                availableSocialAuthProviders = { state.value.availableSocialAuthProviders },
                continueAsGuestLoading = { state.value.continueAsGuestLoading }
            )
        }
    }
}

@Immutable
private data class Feature(
    val icon: ImageVector,
    val title: StringResource,
    val description: StringResource
)

private enum class SocialAuthSectionState {
    Loading,
    Visible,
    Hidden,
}

// One slot per feature the shell actually ships (the five bottom-nav tabs, plus the two
// server capabilities with their own value: wipe notifications and favourites). Icons for the
// tab features mirror BottomNavItem so onboarding and the bar read as the same product.
private val features = listOf(
    Feature(
        Icons.Default.Search,
        SharedRes.strings.find_servers,
        SharedRes.strings.search_and_explore_rust_servers_by_name_type_last_wipe_or_more
    ),
    Feature(
        Icons.Default.Favorite,
        SharedRes.strings.favourites,
        SharedRes.strings.add_servers_to_your_favourites_to_easily_access_them
    ),
    Feature(
        Icons.Default.Notifications,
        SharedRes.strings.notifications,
        SharedRes.strings.receive_notifications_about_wipes
    ),
    Feature(
        Icons.Default.Inventory,
        SharedRes.strings.items,
        SharedRes.strings.search_items_check_details_how_to_craft_drop_and_raid_costs
    ),
    Feature(
        Icons.Default.AccountBalance,
        SharedRes.strings.monuments,
        SharedRes.strings
            .explore_monuments_with_maps_loot_spawns_puzzles_npcs_and_vending_machines
    ),
    Feature(
        Icons.Default.Alarm,
        SharedRes.strings.raids,
        SharedRes.strings.schedule_raids_get_notified_and_track_targets_online_status
    ),
    Feature(
        Icons.Default.Grass,
        SharedRes.strings.farming_calculator,
        SharedRes.strings.plan_crossbreeding_with_the_gene_calculator_and_grow_perfect_clones
    )
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun OnboardingContent(
    onAction: (OnboardingAction) -> Unit,
    email: () -> String,
    emailError: () -> String?,
    isLoading: () -> Boolean,
    loadingAuthProvider: () -> AuthProvider?,
    isSocialAuthConfigResolved: () -> Boolean,
    availableSocialAuthProviders: () -> ImmutableList<AuthProvider>,
    continueAsGuestLoading: () -> Boolean
) {
    val focusManager = LocalFocusManager.current
    val pagerState = rememberPagerState(pageCount = { features.size })

    Column(
        modifier = Modifier
            // Tap-anywhere-to-dismiss-keyboard. Implemented via `pointerInput`
            // rather than `clickable + hideFromAccessibility()` because
            // `hideFromAccessibility()` prunes the entire subtree from the
            // accessibility tree — which both hurts real screen-reader users
            // and makes UIAutomator unable to find the test-tagged buttons
            // beneath this Column. `pointerInput` doesn't add semantics, so
            // TalkBack ignores it and our automation can still see the
            // children.
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .widthIn(max = OnboardingCompactMaxWidth)
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.medium, vertical = spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.large, Alignment.CenterVertically)
    ) {
        HeroReveal(order = 0) { HeaderSection(expanded = false, beat = pagerState.currentPage) }
        HeroReveal(order = 1) { FeatureCarousel(pagerState = pagerState) }
        HeroReveal(order = 2) {
            AuthSection(
                email = email,
                emailError = emailError,
                isLoading = isLoading,
                loadingAuthProvider = loadingAuthProvider,
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                continueAsGuestLoading = continueAsGuestLoading,
                onAction = onAction
            )
        }
    }
}

/**
 * The hero's entrance: header, feature card and the actions arrive one after
 * another on the slow spatial spring, from slightly below and transparent, so
 * the first screen SETTLES rather than appears. Read in the draw layer, never
 * composed against, and skipped outright for a reader who asked the OS for
 * less motion.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroReveal(order: Int, content: @Composable () -> Unit) {
    val reduceMotion = prefersReducedMotion()
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        delay(order * REVEAL_STAGGER_MILLIS)
        progress.animateTo(1f, spatial)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = progress.value
                alpha = p
                translationY = (1f - p) * 24.dp.toPx()
            }
    ) {
        content()
    }
}

private const val REVEAL_STAGGER_MILLIS = 90L

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun OnboardingContentExpanded(
    onAction: (OnboardingAction) -> Unit,
    email: () -> String,
    emailError: () -> String?,
    isLoading: () -> Boolean,
    loadingAuthProvider: () -> AuthProvider?,
    isSocialAuthConfigResolved: () -> Boolean,
    availableSocialAuthProviders: () -> ImmutableList<AuthProvider>,
    continueAsGuestLoading: () -> Boolean
) {
    val focusManager = LocalFocusManager.current
    val pagerState = rememberPagerState(pageCount = { features.size })

    Row(
        modifier = Modifier
            // See OnboardingContent for why this is `pointerInput` rather
            // than `clickable + hideFromAccessibility()`.
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .widthIn(max = OnboardingExpandedMaxWidth)
            .fillMaxSize()
            .padding(horizontal = spacing.large, vertical = spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                spacing.large,
                Alignment.CenterVertically
            )
        ) {
            HeaderSection(expanded = true, beat = pagerState.currentPage)
            FeatureCarousel(pagerState = pagerState)
        }

        VerticalDivider(
            modifier = Modifier.fillMaxHeight(0.72f),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        Column(
            modifier = Modifier
                .weight(0.9f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterVertically
            )
        ) {
            AuthSection(
                email = email,
                emailError = emailError,
                isLoading = isLoading,
                loadingAuthProvider = loadingAuthProvider,
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                onAction = onAction,
                continueAsGuestLoading = continueAsGuestLoading
            )
        }
    }
}

/**
 * Every page has to be the same height or the carousel resizes as it advances.
 *
 * That used to be found by subcomposing all seven features to take their max —
 * eight subcompositions, and because a SubcomposeLayout composes its slots in
 * the *measure* phase, all of it re-ran on every new Constraints: rotation, the
 * IME opening against the root's `imePadding`, a font-scale change. On the
 * screen the baseline profile targets, at cold start.
 *
 * One invisible copy of the longest description sets the height instead. It is
 * composed once, in the composition phase, and only re-measured afterwards —
 * the same thing any layout does. Longest by character count is a heuristic,
 * but these are seven sentences of the same shape in the same style, so the
 * one with the most characters is the one that wraps to the most lines.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeatureCarousel(pagerState: PagerState) {
    val descriptions = features.map { stringResource(it.description) }
    val tallest = remember(descriptions) {
        features[descriptions.indices.maxBy { descriptions[it].length }]
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Height sizer: never drawn, never announced, never placed in front
            // of the pager. It exists only so the Box is as tall as the tallest
            // page.
            FeatureItem(
                icon = tallest.icon,
                titleResId = tallest.title,
                descriptionResId = tallest.description,
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent { }
                    .clearAndSetSemantics { },
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.matchParentSize()
            ) { page ->
                val feature = features[page]
                FeatureItem(
                    icon = feature.icon,
                    titleResId = feature.title,
                    descriptionResId = feature.description,
                    modifier = Modifier.fillMaxSize(),
                    // How far this page sits from the settled position, read
                    // in the draw phase only: the icon tile leans into a swipe
                    // and springs back with the pager's own fling.
                    pageOffset = {
                        (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    },
                )
            }
        }

        CarouselAutoPlayHandler(pagerState, features.size)

        Spacer(modifier = Modifier.height(spacing.xmedium))
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(features.size) { index ->
                val cd = stringResource(
                    SharedRes.strings.page_indicator,
                    index + 1,
                    features.size
                )
                val selected = pagerState.currentPage == index
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 28.dp else spacing.xxmedium,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "onboarding-indicator-width",
                )
                val indicatorColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "onboarding-indicator-color",
                )
                val indicatorShape = MaterialTheme.shapes.extraSmall
                Box(
                    modifier = Modifier
                        .height(spacing.xsmall)
                        // Width is read in the Layout phase and color in the Draw
                        // phase; the value-form width()/background() overloads
                        // recomposed this row on every animation frame instead.
                        .layout { measurable, constraints ->
                            val width = indicatorWidth.roundToPx()
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = width, maxWidth = width)
                            )
                            layout(placeable.width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                        .clip(indicatorShape)
                        .drawBehind { drawRect(indicatorColor) }
                        .semantics { contentDescription = cd }
                )
            }
        }
    }
}

@Composable
private fun AuthSection(
    email: () -> String,
    emailError: () -> String?,
    isLoading: () -> Boolean,
    loadingAuthProvider: () -> AuthProvider?,
    isSocialAuthConfigResolved: () -> Boolean,
    availableSocialAuthProviders: () -> ImmutableList<AuthProvider>,
    continueAsGuestLoading: () -> Boolean,
    onAction: (OnboardingAction) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            val focusManager = LocalFocusManager.current
            AuthSectionTitle()

            // Guest first and filled: an anonymous account already unlocks every
            // feature except cross-device sync, so the least-committing path is
            // the one we lead with. The account block below is the sync upgrade,
            // not the entry fee.
            StartBrowsingAction(
                continueAsGuestLoading = continueAsGuestLoading,
                onClick = {
                    focusManager.clearFocus()
                    onAction(OnboardingAction.OnContinueAsGuest)
                }
            )

            AccountSectionHeader()

            EmailTextField(
                email = email,
                emailError = emailError,
                onAction = onAction,
            )

            ContinueWithEmailButton(
                email = email,
                isLoading = isLoading,
                onAction = onAction
            )

            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = when {
                    !isSocialAuthConfigResolved() -> SocialAuthSectionState.Loading
                    availableSocialAuthProviders().isNotEmpty() -> SocialAuthSectionState.Visible
                    else -> SocialAuthSectionState.Hidden
                },
                transitionSpec = { fadeTransition },
                label = "onboarding-social-auth-section",
            ) { sectionState ->
                when (sectionState) {
                    SocialAuthSectionState.Loading -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.medium),
                        ) {
                            OrDivider()
                            AuthProviderButtonsShimmer()
                        }
                    }

                    SocialAuthSectionState.Visible -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.medium),
                        ) {
                            OrDivider()
                            SocialAuthButtons(
                                providers = availableSocialAuthProviders(),
                                loadingAuthProvider = loadingAuthProvider,
                                onProviderClick = { provider ->
                                    focusManager.clearFocus()
                                    onAction(OnboardingAction.OnSocialLogin(provider))
                                },
                            )
                        }
                    }

                    SocialAuthSectionState.Hidden -> Unit
                }
            }

            PoliciesDisclaimer(
                onPrivacyPolicy = { onAction(OnboardingAction.OnPrivacyPolicy) },
                onTerms = { onAction(OnboardingAction.OnTerms) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthSectionTitle() {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() },
        text = stringResource(SharedRes.strings.onboarding_get_started),
        style = MaterialTheme.typography.titleLargeEmphasized,
    )
}

/**
 * The primary way in. Browsing servers, following them, wipe alerts and every
 * reference screen work without an account, so asking for one first was a wall
 * in front of the whole product rather than a step into it. The supporting line
 * states the one thing an account does add, so choosing this is informed rather
 * than a shortcut past something.
 */
@Composable
private fun StartBrowsingAction(
    onClick: () -> Unit,
    continueAsGuestLoading: () -> Boolean,
) {
    AppFilledButton(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.ONBOARDING_CONTINUE_GUEST),
        onClick = onClick,
        isLoading = continueAsGuestLoading(),
    ) {
        Text(stringResource(SharedRes.strings.start_browsing))
    }
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(SharedRes.strings.start_browsing_support),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Heading for the account block, which is the sync upgrade rather than the gate. */
@Composable
private fun AccountSectionHeader() {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() },
        text = stringResource(SharedRes.strings.onboarding_account_header),
        style = MaterialTheme.typography.titleMediumEmphasized,
    )
}


@Composable
private fun EmailTextField(
    email: () -> String,
    emailError: () -> String?,
    onAction: (OnboardingAction) -> Unit,
) {
    val emailState = rememberTextFieldState(email())
    LaunchedEffect(email) { emailState.setTextAndPlaceCursorAtEnd(email()) }

    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(emailState) {
        snapshotFlow { emailState.text }
            .collect { typed ->
                currentOnAction(OnboardingAction.OnEmailChange(typed.toString()))
            }
    }

    AppTextField(
        textFieldState = emailState,
        labelText = stringResource(SharedRes.strings.e_mail),
        placeholderText = stringResource(SharedRes.strings.enter_your_e_mail),
        keyboardType = KeyboardType.Email,
        contentType = ContentType.EmailAddress,
        // Constant on purpose: a per-keystroke Send/Done switch restarts the IME input
        // session, which visibly dismisses and reopens the keyboard on the first typed
        // character. The blank case is handled in onSubmit instead — Send with an empty
        // field just clears focus, same as Done did.
        imeAction = ImeAction.Send,
        isError = emailError() != null,
        errorText = emailError(),
        onSubmit = {
            if (emailState.text.isNotBlank()) {
                onAction(OnboardingAction.OnContinueWithEmail)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.ONBOARDING_EMAIL_FIELD),
    )
}

@Composable
private fun ContinueWithEmailButton(
    email: () -> String,
    isLoading: () -> Boolean,
    onAction: (OnboardingAction) -> Unit
) {
    val focusManager = LocalFocusManager.current
    // Outlined, not filled: the primary emphasis on this screen belongs to
    // Start browsing. Creating an account is the sync upgrade, so it reads as
    // one option among several rather than the expected next step.
    AppOutlinedButton(
        onClick = {
            focusManager.clearFocus()
            onAction(OnboardingAction.OnContinueWithEmail)
        },
        isLoading = isLoading(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.ONBOARDING_CONTINUE_EMAIL),
        enabled = email().isNotBlank()
    ) {
        Text(stringResource(SharedRes.strings.continue_with_e_mail))
    }
}




@Composable
private fun SocialAuthButtons(
    providers: ImmutableList<AuthProvider>,
    loadingAuthProvider: () -> AuthProvider?,
    onProviderClick: (AuthProvider) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)
    ) {
        // Apple's HIG asks Sign in with Apple to be at least as prominent as
        // the alternatives — pin it to the top whenever it is offered.
        providers.sortedByDescending { it == AuthProvider.APPLE }.forEach { provider ->
            AuthProviderButton(
                provider = provider,
                text = provider.continueText(),
                modifier = Modifier.fillMaxWidth(),
                isLoading = loadingAuthProvider() == provider,
                onClick = { onProviderClick(provider) }
            )
        }
    }
}

@Composable
private fun AuthProvider.continueText(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.continue_with_google)
        AuthProvider.VK -> stringResource(SharedRes.strings.continue_with_vk)
        AuthProvider.APPLE -> stringResource(SharedRes.strings.continue_with_apple)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
/**
 * The hero. Expressive where RustHub allows it (Theme.kt: motion and state,
 * never softer corners): display-scale emphasized type, and a logo tile that
 * takes a small kick on every carousel [beat] and settles on the spatial
 * spring, so the header answers the carousel instead of sitting above it.
 */
@Composable
private fun HeaderSection(expanded: Boolean, beat: Int) {
    val reduceMotion = prefersReducedMotion()
    val settle = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(beat) {
        if (reduceMotion || beat == 0) return@LaunchedEffect
        settle.snapTo(1f)
        settle.animateTo(0f, spatial)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(getImageByFileName("rusthub_logo")),
            contentDescription = stringResource(
                SharedRes.strings.application_logo
            ),
            modifier = Modifier
                .size(if (expanded) 88.dp else 72.dp)
                .graphicsLayer {
                    val kick = settle.value
                    rotationZ = -6f * kick
                    scaleX = 1f + 0.06f * kick
                    scaleY = 1f + 0.06f * kick
                },
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = stringResource(SharedRes.strings.welcome_to_rusthub),
                style = if (expanded) {
                    MaterialTheme.typography.displaySmallEmphasized
                } else {
                    MaterialTheme.typography.headlineLargeEmphasized
                },
            )

            Text(
                text = stringResource(
                    SharedRes.strings.your_gateway_to_the_rust_server_world
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PoliciesDisclaimer(
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(SharedRes.strings.onboarding_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            AppTextButton(
                modifier = Modifier.weight(1f),
                onClick = onPrivacyPolicy,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.privacy_policy),
                    textAlign = TextAlign.Center,
                )
            }
            AppTextButton(
                modifier = Modifier.weight(1f),
                onClick = onTerms,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.terms_conditions),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
/**
 * One feature of the carousel. [pageOffset] is the page's distance from rest
 * (0 when settled, ±1 a page away), read only inside the draw layer: the icon
 * tile leans into the swipe and springs back with the pager's own physics, so
 * the card moves like a thing with mass rather than a slide.
 */
@Composable
private fun FeatureItem(
    icon: ImageVector,
    titleResId: StringResource,
    descriptionResId: StringResource,
    modifier: Modifier = Modifier,
    pageOffset: () -> Float = { 0f },
) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        val offset = pageOffset().coerceIn(-1f, 1f)
                        rotationZ = -10f * offset
                        translationX = -16.dp.toPx() * offset
                        val shrink = 1f - 0.12f * abs(offset)
                        scaleX = shrink
                        scaleY = shrink
                    }
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
        supportingContent = {
            Text(
                text = stringResource(descriptionResId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(
            text = stringResource(titleResId),
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
    }
}

@Composable
fun CarouselAutoPlayHandler(
    pagerState: PagerState,
    carouselSize: Int,
    delayMillis: Long = 5000L
) {
    val reduceMotion = prefersReducedMotion()
    val lifecycleOwner = LocalLifecycleOwner.current
    val interactions = remember(pagerState.interactionSource) {
        pagerState.interactionSource.interactions
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
    }
    val scope = rememberCoroutineScope()
    var cooldownKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(interactions) {
        interactions.collectLatest { interaction ->
            when (interaction) {
                is DragInteraction.Start,
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> {
                    cooldownKey++
                }
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, cooldownKey, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        delay(delayMillis)
        val nextPage = (pagerState.currentPage + 1) % carouselSize
        scope.launch {
            pagerState.animateScrollToPage(nextPage)
        }
    }
}

@Composable
private fun OnboardingPrev() {
    val state = remember { mutableStateOf(OnboardingState()) }
    RustHubTheme {
        OnboardingScreen(
            state = state,
            onAction = {},
        )
    }
}
