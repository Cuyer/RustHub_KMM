package pl.cuyer.rusthub.android.feature.onboarding

import android.app.Activity
import android.util.Base64
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import pl.cuyer.rusthub.android.testing.TestTags
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.navigation3.runtime.NavKey
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.android.util.prefersReducedMotion
import pl.cuyer.rusthub.android.designsystem.AppButton
import pl.cuyer.rusthub.android.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.designsystem.AuthProviderButtonsShimmer
import pl.cuyer.rusthub.android.designsystem.AuthProviderButton
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.keyboardAsState
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.VkAuthCode
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingAction
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingState
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import com.vk.id.AccessToken
import com.vk.id.VKIDAuthFail
import com.vk.id.auth.AuthCodeData
import com.vk.id.auth.VKIDAuthUiParams
import com.vk.id.onetap.common.OneTapOAuth
import com.vk.id.onetap.common.OneTapStyle
import com.vk.id.onetap.common.button.style.OneTapButtonCornersStyle
import com.vk.id.onetap.common.button.style.OneTapButtonSizeStyle
import com.vk.id.onetap.compose.onetap.OneTap
import pl.cuyer.rusthub.util.CrashReporter.recordException
import java.security.SecureRandom

@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun OnboardingScreen(
    onNavigate: (NavKey) -> Unit,
    onResetTo: (NavKey) -> Unit,
    state: State<OnboardingState>,
    onAction: (OnboardingAction) -> Unit,
    uiEvent: Flow<UiEvent>
) {
    ObserveAsEvents(uiEvent) { event ->
        if (event is UiEvent.Navigate) {
            if (event.destination == ServerList) {
                onResetTo(event.destination)
            } else {
                onNavigate(event.destination)
            }
        }
    }

    val activity = LocalActivity.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Anchor used by baseline-profile generation to detect that the
            // onboarding screen is visible (waitForAppReady() polls for
            // either this tag or SERVER_LIST).
            .testTag(TestTags.ONBOARDING_ROOT),
        contentAlignment = Alignment.Center
    ) {
        if (isTabletMode) {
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

private val features = listOf(
    Feature(
        Icons.Default.Search,
        SharedRes.strings.find_servers,
        SharedRes.strings.search_and_explore_rust_servers_by_name_type_last_wipe_or_more
    ),
    Feature(
        Icons.Default.ContentCopy,
        SharedRes.strings.copy_ips,
        SharedRes.strings.quickly_copy_server_ip_addresses_to_send_them_to_your_friends
    ),
    Feature(
        Icons.Default.Info,
        SharedRes.strings.view_details,
        SharedRes.strings.see_server_info_like_time_of_last_wipe_map_ranking_and_more
    ),
    Feature(
        Icons.Default.FilterList,
        SharedRes.strings.smart_filters,
        SharedRes.strings.narrow_your_search_using_advanced_filtering_options
    ),
    Feature(
        Icons.Default.Notifications,
        SharedRes.strings.notifications,
        SharedRes.strings.receive_notifications_about_map_and_full_wipes
    ),
    Feature(
        Icons.Default.Favorite,
        SharedRes.strings.favourites,
        SharedRes.strings.add_servers_to_your_favourites_to_easily_access_them
    ),
    Feature(
        Icons.Default.Inventory,
        SharedRes.strings.items,
        SharedRes.strings.search_items_check_details_how_to_craft_drop_and_raid_costs
    ),
    Feature(
        Icons.Default.Alarm,
        SharedRes.strings.raids,
        SharedRes.strings.schedule_raids_get_notified_and_track_targets_online_status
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
            .statusBarsPadding()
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
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium, Alignment.CenterVertically)
    ) {
        HeaderSection()
        Spacer(modifier = Modifier.height(spacing.medium))
        FeatureCarousel(pagerState = pagerState)
        Spacer(modifier = Modifier.height(spacing.medium))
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
            .fillMaxSize()
            .padding(spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                spacing.medium,
                Alignment.CenterVertically
            )
        ) {
            HeaderSection()
            Spacer(modifier = Modifier.height(spacing.medium))
            FeatureCarousel(pagerState = pagerState)
        }

        Column(
            modifier = Modifier
                .weight(1f)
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

@Composable
private fun FeatureCarousel(pagerState: PagerState) {
    SubcomposeLayout { constraints ->
        val itemHeights = features.map { feature ->
            val placeable = subcompose("featureItem_${feature.hashCode()}") {
                FeatureItem(feature.icon, feature.title, feature.description)
            }.map { it.measure(constraints) }
            placeable.maxOf { it.height }
        }
        val maxHeight = itemHeights.maxOrNull() ?: 0

        val content = subcompose("carousel") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(LocalDensity.current) { maxHeight.toDp() })
                ) { page ->
                    val feature = features[page]
                    FeatureItem(feature.icon, feature.title, feature.description)
                }

                CarouselAutoPlayHandler(pagerState, features.size)

                Spacer(modifier = Modifier.height(spacing.xmedium))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(features.size) { index ->
                        val cd = stringResource(
                            SharedRes.strings.page_indicator.resourceId,
                            index + 1,
                            features.size
                        )
                        val selected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(if (selected) 8.dp else 6.dp)
                                .background(
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shape = CircleShape
                                )
                                .semantics { contentDescription = cd }
                        )
                    }
                }
            }
        }.map { it.measure(constraints) }

        layout(content.maxOf { it.width }, content.maxOf { it.height }) {
            content.forEach { it.place(0, 0) }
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

    Column(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        val focusManager = LocalFocusManager.current
        EmailIntroText()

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

        AnimatedContent(
            targetState = when {
                !isSocialAuthConfigResolved() -> SocialAuthSectionState.Loading
                availableSocialAuthProviders().isNotEmpty() -> SocialAuthSectionState.Visible
                else -> SocialAuthSectionState.Hidden
            },
            transitionSpec = { defaultFadeTransition() },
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
                            onVkAuthCode = { authCode ->
                                onAction(OnboardingAction.OnVkAuthCode(authCode))
                            },
                        )
                    }
                }

                SocialAuthSectionState.Hidden -> Unit
            }
        }

        OtherOptionsToggle(
            continueAsGuestLoading = continueAsGuestLoading,
            onAction = onAction,
            onClick = {
                focusManager.clearFocus()
            }
        )

        PoliciesDisclaimer(
            onPrivacyPolicy = { onAction(OnboardingAction.OnPrivacyPolicy) },
            onTerms = { onAction(OnboardingAction.OnTerms) },
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
private fun EmailIntroText() {
    Text(
        text = stringResource(SharedRes.strings.let_s_start_with_your_email.resourceId),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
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

    LaunchedEffect(emailState) {
        snapshotFlow { emailState.text }
            .collect { typed ->
                onAction(OnboardingAction.OnEmailChange(typed.toString()))
            }
    }

    AppTextField(
        textFieldState = emailState,
        labelText = stringResource(SharedRes.strings.e_mail.resourceId),
        placeholderText = stringResource(SharedRes.strings.enter_your_e_mail.resourceId),
        keyboardType = KeyboardType.Email,
        imeAction = if (emailState.text.isNotBlank()) ImeAction.Send else ImeAction.Done,
        isError = emailError() != null,
        errorText = emailError(),
        onSubmit = {
            onAction(OnboardingAction.OnContinueWithEmail)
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
    AppButton(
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
        Text(stringResource(SharedRes.strings.continue_with_e_mail.resourceId))
    }
}

@Composable
private fun OrDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(stringResource(SharedRes.strings.or_str.resourceId))
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun OtherOptionsToggle(
    onClick: () -> Unit,
    onAction: (OnboardingAction) -> Unit,
    continueAsGuestLoading: () -> Boolean
) {
    var showOtherOptions by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (showOtherOptions) 180f else 0f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        AppTextButton(
            onClick = {
                onClick()
                showOtherOptions = !showOtherOptions
            },
            modifier = Modifier.testTag(TestTags.ONBOARDING_OTHER_OPTIONS),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.small)
            ) {
                Text(stringResource(SharedRes.strings.other_options.resourceId))
                Icon(
                    modifier = Modifier.graphicsLayer { rotationZ = rotation },
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(SharedRes.strings.arrow_down.resourceId)
                )
            }
        }

        AnimatedVisibility(
            visible = showOtherOptions,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = tween(durationMillis = 160)
            ) + fadeIn(
                animationSpec = tween(durationMillis = 100)
            ),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = tween(durationMillis = 120)
            ) + fadeOut(
                animationSpec = tween(durationMillis = 90)
            )
        ) {
            ActionButtons(
                onAction,
                continueAsGuestLoading
            )
        }
    }
}


@Composable
private fun SocialAuthButtons(
    providers: ImmutableList<AuthProvider>,
    loadingAuthProvider: () -> AuthProvider?,
    onProviderClick: (AuthProvider) -> Unit,
    onVkAuthCode: (VkAuthCode) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        providers.forEach { provider ->
            when (provider) {
                AuthProvider.VK -> {
                    VkOneTapButton(
                        onAuthCode = onVkAuthCode,
                    )
                }
                else -> {
                    AuthProviderButton(
                        provider = provider,
                        text = when (provider) {
                            AuthProvider.GOOGLE -> stringResource(
                                SharedRes.strings.continue_with_google.resourceId
                            )
                            else -> ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        isLoading = loadingAuthProvider() == provider,
                        onClick = { onProviderClick(provider) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VkOneTapButton(
    onAuthCode: (VkAuthCode) -> Unit,
) {
    val codeVerifier = remember { generateCodeVerifier() }
    val codeChallenge = remember(codeVerifier) { generateCodeChallenge(codeVerifier) }
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val style = remember(isDark) {
        if (isDark) OneTapStyle.Dark(
            cornersStyle = OneTapButtonCornersStyle.Custom(4f),
            sizeStyle = OneTapButtonSizeStyle.LARGE_48,
        )
        else OneTapStyle.Light(
            cornersStyle = OneTapButtonCornersStyle.Custom(4f),
            sizeStyle = OneTapButtonSizeStyle.LARGE_48,
        )
    }

    OneTap(
        onAuth = { _, _ -> },
        onAuthCode = { data, _ ->
            onAuthCode(
                VkAuthCode(
                    code = data.code,
                    deviceId = data.deviceId,
                    codeVerifier = codeVerifier,
                )
            )
        },
        onFail = { _, fail ->
            recordException(
                IllegalStateException(fail.description)
            )
        },
        style = style,
        authParams = VKIDAuthUiParams {
            scopes = setOf("email")
            this.codeChallenge = codeChallenge
        },
    )
}

private fun generateCodeVerifier(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(
        bytes,
        Base64.URL_SAFE or Base64.NO_WRAP
            or Base64.NO_PADDING,
    )
}

private fun generateCodeChallenge(codeVerifier: String): String {
    val digest = java.security.MessageDigest
        .getInstance("SHA-256")
        .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(
        digest,
        Base64.URL_SAFE or Base64.NO_WRAP
            or Base64.NO_PADDING,
    )
}


@Composable
private fun HeaderSection() {
    Image(
        painter = painterResource(id = getImageByFileName("rusthub_logo").drawableResId),
        contentDescription = stringResource(SharedRes.strings.application_logo.resourceId)
    )

    Text(
        text = stringResource(SharedRes.strings.welcome_to_rusthub.resourceId),
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center
    )

    Text(
        text = stringResource(SharedRes.strings.your_gateway_to_the_rust_server_world.resourceId),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ActionButtons(
    onAction: (OnboardingAction) -> Unit,
    continueAsGuestLoading: () -> Boolean
) {
    AppOutlinedButton(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.ONBOARDING_CONTINUE_GUEST),
        onClick = { onAction(OnboardingAction.OnContinueAsGuest) },
        isLoading = continueAsGuestLoading()
    ) {
        Text(stringResource(SharedRes.strings.continue_as_guest.resourceId))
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
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(SharedRes.strings.onboarding_disclaimer.resourceId),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
            AppTextButton(onClick = onPrivacyPolicy) {
                Text(stringResource(SharedRes.strings.privacy_policy.resourceId))
            }
            AppTextButton(onClick = onTerms) {
                Text(stringResource(SharedRes.strings.terms_conditions.resourceId))
            }
        }
    }
}

@Composable
private fun FeatureItem(icon: ImageVector, title: StringResource, description: StringResource) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(title.resourceId),
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(spacing.xmedium))

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(title.resourceId), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(description.resourceId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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

@Preview
@Composable
private fun OnboardingPrev() {
    val state = remember { mutableStateOf(OnboardingState()) }
    RustHubTheme {
        OnboardingScreen(
            onNavigate = {},
            onResetTo = {},
            state = state,
            onAction = {},
            uiEvent = MutableStateFlow(UiEvent.Navigate(object : NavKey {}))
        )
    }
}
