package pl.cuyer.rusthub.ui.feature.onboarding

import dev.icerock.moko.resources.StringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.feature.auth.DeviceVerificationNote
import pl.cuyer.rusthub.application_logo
import pl.cuyer.rusthub.continue_with_apple
import pl.cuyer.rusthub.continue_with_e_mail
import pl.cuyer.rusthub.continue_with_google
import pl.cuyer.rusthub.continue_with_vk
import pl.cuyer.rusthub.e_mail
import pl.cuyer.rusthub.enter_your_e_mail
import pl.cuyer.rusthub.onboarding_account_header
import pl.cuyer.rusthub.onboarding_disclaimer
import pl.cuyer.rusthub.onboarding_get_started
import pl.cuyer.rusthub.onboarding_job_find_desc
import pl.cuyer.rusthub.onboarding_job_find_title
import pl.cuyer.rusthub.onboarding_job_follow_desc
import pl.cuyer.rusthub.onboarding_job_follow_title
import pl.cuyer.rusthub.onboarding_job_plan_desc
import pl.cuyer.rusthub.onboarding_job_plan_title
import pl.cuyer.rusthub.onboarding_tagline
import pl.cuyer.rusthub.privacy_policy
import pl.cuyer.rusthub.rusthub_logo
import pl.cuyer.rusthub.start_browsing
import pl.cuyer.rusthub.start_browsing_support
import pl.cuyer.rusthub.terms_conditions
import pl.cuyer.rusthub.welcome_to_rusthub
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
                continueAsGuestLoading = { state.value.continueAsGuestLoading },
                isVerifyingDevice = { state.value.isVerifyingDevice }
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
                continueAsGuestLoading = { state.value.continueAsGuestLoading },
                isVerifyingDevice = { state.value.isVerifyingDevice }
            )
        }
    }
}

@Immutable
private data class Job(
    val icon: ImageVector,
    val title: StringResource,
    val description: StringResource
)

private enum class SocialAuthSectionState {
    Loading,
    Visible,
    Hidden,
}

/**
 * The three things a first-timer came here to do, in the order the product is
 * used: pick a server for the next wipe, follow it (which is the alert), and
 * everything else. This replaced a seven-page auto-playing carousel, one page
 * per tab, that took 35 seconds to say all of it and never said which part
 * mattered. Three rows, all visible at once, no autoplay: the heart in row two
 * is the control the first screen after this one asks for, so the promise and
 * the affordance use the same icon. The plan row's icon mirrors the Raids tab.
 */
private val jobs = listOf(
    Job(
        Icons.Default.Search,
        SharedRes.strings.onboarding_job_find_title,
        SharedRes.strings.onboarding_job_find_desc,
    ),
    Job(
        Icons.Default.Favorite,
        SharedRes.strings.onboarding_job_follow_title,
        SharedRes.strings.onboarding_job_follow_desc,
    ),
    Job(
        Icons.Default.Event,
        SharedRes.strings.onboarding_job_plan_title,
        SharedRes.strings.onboarding_job_plan_desc,
    ),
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
    continueAsGuestLoading: () -> Boolean,
    isVerifyingDevice: () -> Boolean,
) {
    val focusManager = LocalFocusManager.current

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
        HeroReveal(order = 0) { HeaderSection(expanded = false) }
        JobsSection(revealFrom = 1)
        HeroReveal(order = jobs.size + 1) {
            AuthSection(
                email = email,
                emailError = emailError,
                isLoading = isLoading,
                loadingAuthProvider = loadingAuthProvider,
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                continueAsGuestLoading = continueAsGuestLoading,
                isVerifyingDevice = isVerifyingDevice,
                onAction = onAction
            )
        }
    }
}

/**
 * The hero's entrance: header, the three jobs and the actions arrive one after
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
    continueAsGuestLoading: () -> Boolean,
    isVerifyingDevice: () -> Boolean,
) {
    val focusManager = LocalFocusManager.current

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
            HeaderSection(expanded = true)
            JobsSection(revealFrom = null)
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
                continueAsGuestLoading = continueAsGuestLoading,
                isVerifyingDevice = isVerifyingDevice
            )
        }
    }
}

/**
 * The three jobs as a stack. On the compact layout each row takes its own
 * beat of the staggered reveal, starting at [revealFrom]; the expanded layout
 * passes null and shows all three at once beside the sign-in column.
 */
@Composable
private fun JobsSection(revealFrom: Int?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
    ) {
        jobs.forEachIndexed { index, job ->
            if (revealFrom != null) {
                HeroReveal(order = revealFrom + index) { JobItem(job) }
            } else {
                JobItem(job)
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
    isVerifyingDevice: () -> Boolean,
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
            DeviceVerificationNote(visible = { isVerifyingDevice() && continueAsGuestLoading() })
            AccountSectionHeader()
            // Social before email (2026-09-02): a provider button is the
            // one-tap way to sync, the email form is the long way, so it comes
            // last; the divider sits between them only while there is
            // something above it.
            val socialState = when {
                !isSocialAuthConfigResolved() -> SocialAuthSectionState.Loading
                availableSocialAuthProviders().isNotEmpty() -> SocialAuthSectionState.Visible
                else -> SocialAuthSectionState.Hidden
            }
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = socialState,
                transitionSpec = { fadeTransition },
                label = "onboarding-social-auth-section",
            ) { sectionState ->
                when (sectionState) {
                    SocialAuthSectionState.Loading -> AuthProviderButtonsShimmer()
                    SocialAuthSectionState.Visible -> SocialAuthButtons(
                        providers = availableSocialAuthProviders(),
                        loadingAuthProvider = loadingAuthProvider,
                        onProviderClick = { provider ->
                            focusManager.clearFocus()
                            onAction(OnboardingAction.OnSocialLogin(provider))
                        },
                    )
                    SocialAuthSectionState.Hidden -> Unit
                }
            }
            DeviceVerificationNote(visible = { isVerifyingDevice() && loadingAuthProvider() != null })
            if (socialState != SocialAuthSectionState.Hidden) OrDivider()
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
            DeviceVerificationNote(visible = { isVerifyingDevice() && isLoading() })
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
 * never softer corners): display-scale emphasized type over the store's own
 * one-line positioning, so the first sentence a player reads is the one the
 * listing already sold them on.
 */
@Composable
private fun HeaderSection(expanded: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(SharedRes.images.rusthub_logo),
            contentDescription = stringResource(
                SharedRes.strings.application_logo
            ),
            modifier = Modifier.size(if (expanded) 88.dp else 72.dp),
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
                text = stringResource(SharedRes.strings.onboarding_tagline),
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

/**
 * One job. The icon tile is the same tile the first-follow sheet uses, and for
 * the follow row it is the heart the server list asks for, so the promise on
 * this screen and the control on the next one share an image.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun JobItem(job: Job, modifier: Modifier = Modifier) {
    AppListItem(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(JobIconTileSize)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = job.icon,
                    contentDescription = null,
                    modifier = Modifier.size(JobIconSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
        supportingContent = {
            Text(
                text = stringResource(job.description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(
            text = stringResource(job.title),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}

private val JobIconTileSize = 56.dp
private val JobIconSize = 28.dp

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
