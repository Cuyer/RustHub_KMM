package pl.cuyer.rusthub.ui.feature.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.application_logo
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.onboarding_audience
import pl.cuyer.rusthub.onboarding_consent
import pl.cuyer.rusthub.onboarding_consent_privacy
import pl.cuyer.rusthub.onboarding_consent_terms
import pl.cuyer.rusthub.onboarding_enter
import pl.cuyer.rusthub.onboarding_enter_note
import pl.cuyer.rusthub.onboarding_have_account
import pl.cuyer.rusthub.onboarding_retry_note
import pl.cuyer.rusthub.onboarding_waiting_note
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingAction
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingError
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingState
import pl.cuyer.rusthub.retry_action
import pl.cuyer.rusthub.rusthub_logo
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.painterResource
import pl.cuyer.rusthub.verifying_device

/**
 * The first screen: what the app does, a page at a time, over the one button that opens it.
 * That button stays on screen whatever the window, the type size or the language; the pages
 * above it give way.
 */
@Composable
fun OnboardingScreen(
    state: State<OnboardingState>,
    onAction: (OnboardingAction) -> Unit,
) {
    val pagerState = rememberPagerState { OnboardingPage.entries.size }
    BoxWithConstraints(
        modifier = Modifier
            // No page colour of its own: RustHubBackground's gradient shows through, as on
            // every other screen.
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            // Anchor used by baseline-profile generation to detect that the
            // onboarding screen is visible (waitForAppReady() polls for
            // either this tag or SERVER_LIST).
            .testTag(TestTags.ONBOARDING_ROOT),
        contentAlignment = Alignment.Center,
    ) {
        val isShort = maxHeight < 480.dp
        // Side by side on a tablet, and on a phone on its side, where the button and what
        // belongs to it would leave the pages no height.
        if (maxWidth >= 840.dp || (isShort && maxWidth >= 600.dp)) {
            WideOnboarding(pagerState, state, isShort, onAction)
        } else {
            NarrowOnboarding(pagerState, state, maxHeight, onAction)
        }
    }
    SignInSheet(state = state, onAction = onAction)
}

@Composable
private fun NarrowOnboarding(
    pagerState: PagerState,
    state: State<OnboardingState>,
    height: Dp,
    onAction: (OnboardingAction) -> Unit,
) {
    val isTight = height < 700.dp
    Column(
        modifier = Modifier.heightIn(max = 860.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // On the shortest screens the pages need the room more than the name does.
        if (height >= 600.dp) {
            BrandRow(
                modifier = Modifier
                    .widthIn(max = OnboardingContentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium)
                    .padding(
                        top = if (isTight) spacing.xsmall else spacing.medium,
                        bottom = if (isTight) spacing.xmedium else 20.dp,
                    ),
            )
        } else {
            Spacer(modifier = Modifier.height(spacing.xxmedium))
        }
        OnboardingPager(pagerState, modifier = Modifier.weight(1f).fillMaxWidth())
        PageStrip(
            pagerState,
            modifier = Modifier
                .widthIn(max = OnboardingContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = spacing.xxmedium),
        )
        OnboardingFooter(
            state = state,
            onAction = onAction,
            modifier = Modifier
                .widthIn(max = OnboardingContentMaxWidth)
                // Only the largest type fills this; it scrolls then and leaves the pages some.
                .heightIn(max = height * 0.7f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.medium)
                .padding(
                    top = spacing.xxmedium,
                    bottom = if (isTight) spacing.xxmedium else 20.dp,
                ),
        )
    }
}

@Composable
private fun WideOnboarding(
    pagerState: PagerState,
    state: State<OnboardingState>,
    isShort: Boolean,
    onAction: (OnboardingAction) -> Unit,
) {
    Row(
        modifier = Modifier.widthIn(max = 1200.dp).fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // A phone on its side has just enough width for the name in the page strip.
            modifier = Modifier.weight(if (isShort) 1f else 1.1f).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            OnboardingPager(
                pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .fillMaxHeight()
                    .padding(top = if (isShort) spacing.xxmedium else 0.dp),
            )
        }
        VerticalDivider(
            modifier = Modifier.padding(vertical = if (isShort) spacing.medium else spacing.large),
        )
        Box(
            modifier = Modifier.weight(if (isShort) 1f else 0.9f).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 448.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (isShort) spacing.medium else 24.dp,
                        vertical = if (isShort) spacing.xxmedium else 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    if (isShort) spacing.xsmall else spacing.medium,
                ),
            ) {
                BrandRow(logoSize = if (isShort) 40.dp else 44.dp)
                PageStrip(pagerState, modifier = Modifier.fillMaxWidth())
                OnboardingFooter(state = state, onAction = onAction)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrandRow(modifier: Modifier = Modifier, logoSize: Dp = 44.dp) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(SharedRes.images.rusthub_logo),
            contentDescription = stringResource(SharedRes.strings.application_logo),
            modifier = Modifier.size(logoSize),
        )
        Column {
            Text(
                text = APP_NAME,
                style = MaterialTheme.typography.titleLargeEmphasized.copy(
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(SharedRes.strings.onboarding_audience),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val APP_NAME = "RustHub"

/** The way in, why it did not work or what it waits for, and the way to an existing account. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingFooter(
    state: State<OnboardingState>,
    onAction: (OnboardingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = state.value
    // While the sheet is open it shows its own errors.
    val error = current.error.takeIf { current.signInSheet == null }
    val verifying = stringResource(SharedRes.strings.verifying_device)
    Column(modifier = modifier) {
        SignInError(error = error, modifier = Modifier.padding(bottom = spacing.xmedium))
        AppFilledButton(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag(TestTags.ONBOARDING_CONTINUE_GUEST)
                // The label makes way for the loader, and the button still has to have a name.
                .then(
                    if (current.isEntering) {
                        Modifier.semantics { contentDescription = verifying }
                    } else {
                        Modifier
                    },
                ),
            isLoading = current.isEntering,
            onClick = { onAction(OnboardingAction.OnContinueAsGuest) },
        ) {
            Text(
                text = stringResource(
                    if (error != null) {
                        SharedRes.strings.retry_action
                    } else {
                        SharedRes.strings.onboarding_enter
                    },
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
                textAlign = TextAlign.Center,
            )
        }
        // Both stay laid out and only fade, so nothing around them moves. The consent line goes
        // too: by now it has been accepted.
        val isWaiting = current.isEntering && current.isVerifyingDevice
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.fadedOutWhen(isWaiting),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(
                        if (error != null) {
                            SharedRes.strings.onboarding_retry_note
                        } else {
                            SharedRes.strings.onboarding_enter_note
                        },
                    ),
                    modifier = Modifier.padding(top = spacing.xxmedium),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                AppTextButton(
                    modifier = Modifier
                        .fadedOutWhen(current.isEntering)
                        .testTag(TestTags.ONBOARDING_HAVE_ACCOUNT),
                    enabled = !current.isEntering,
                    onClick = { onAction(OnboardingAction.OnOpenSignInSheet) },
                ) {
                    Text(
                        text = stringResource(SharedRes.strings.onboarding_have_account),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                ConsentLine(onAction = { if (!isWaiting) onAction(it) })
            }
            Column(
                modifier = Modifier.fadedOutWhen(!isWaiting),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = verifying,
                    modifier = Modifier
                        .padding(top = spacing.xxmedium)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(SharedRes.strings.onboarding_waiting_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                AppTextButton(
                    enabled = isWaiting,
                    onClick = { onAction(OnboardingAction.OnCancelSignIn) },
                ) {
                    Text(
                        text = stringResource(SharedRes.strings.cancel),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
        }
    }
}

/** Keeps its place while it is out of sight, but neither a finger nor a screen reader finds it. */
@Composable
private fun Modifier.fadedOutWhen(isGone: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (isGone) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    return this
        .zIndex(if (isGone) 0f else 1f)
        .graphicsLayer { this.alpha = alpha }
        .then(if (isGone) Modifier.clearAndSetSemantics { } else Modifier)
}

/** Why the last sign-in did not work. It fades but does not grow, so the pages resize once. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignInError(error: OnboardingError?, modifier: Modifier = Modifier) {
    Crossfade(targetState = error, label = "sign-in-error") { shown ->
        if (shown == null) return@Crossfade
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = spacing.xmedium),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            ) {
                Icon(
                    imageVector = when (shown.kind) {
                        OnboardingError.Kind.OFFLINE -> Icons.Filled.WifiOff
                        OnboardingError.Kind.DEVICE -> Icons.Filled.GppMaybe
                        OnboardingError.Kind.OTHER -> Icons.Filled.ErrorOutline
                    },
                    contentDescription = null,
                )
                Column {
                    shown.title?.let {
                        Text(text = it, style = MaterialTheme.typography.titleSmallEmphasized)
                    }
                    Text(text = shown.message, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ConsentLine(onAction: (OnboardingAction) -> Unit) {
    val currentAction by rememberUpdatedState(onAction)
    val sentence = stringResource(
        SharedRes.strings.onboarding_consent, TERMS_MARK.toString(), PRIVACY_MARK.toString(),
    )
    val terms = stringResource(SharedRes.strings.onboarding_consent_terms)
    val privacy = stringResource(SharedRes.strings.onboarding_consent_privacy)
    val linkColor = MaterialTheme.colorScheme.onBackground
    val text = remember(sentence, terms, privacy, linkColor) {
        val style = TextLinkStyles(
            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
        )
        consentText(
            sentence = sentence,
            terms = terms to LinkAnnotation.Clickable("terms", style) {
                currentAction(OnboardingAction.OnTerms)
            },
            privacy = privacy to LinkAnnotation.Clickable("privacy", style) {
                currentAction(OnboardingAction.OnPrivacyPolicy)
            },
        )
    }
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

// Stand in for the two documents' names, which come at a different place in each language.
private const val TERMS_MARK = '\u0001'
private const val PRIVACY_MARK = '\u0002'

private fun consentText(
    sentence: String,
    terms: Pair<String, LinkAnnotation>,
    privacy: Pair<String, LinkAnnotation>,
): AnnotatedString = buildAnnotatedString {
    sentence.forEach { char ->
        when (char) {
            TERMS_MARK -> withLink(terms.second) { append(terms.first) }
            PRIVACY_MARK -> withLink(privacy.second) { append(privacy.first) }
            else -> append(char)
        }
    }
}
