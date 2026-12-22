package pl.cuyer.rusthub.presentation.features.onboarding

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.InternalServerErrorException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.UserExistsInfo
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.AuthAnonymouslyUseCase
import pl.cuyer.rusthub.domain.usecase.CheckUserExistsUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithVkUseCase
import pl.cuyer.rusthub.presentation.features.auth.DEVICE_VERIFICATION_HINT_AFTER_MILLIS
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.GoogleSignInResult
import pl.cuyer.rusthub.util.IntegrityRemediationResult
import pl.cuyer.rusthub.util.IntegrityRemediator
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.validator.EmailValidator
import java.net.SocketTimeoutException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val enterAsGuest = mockk<AuthAnonymouslyUseCase>()
    private val checkUserExists = mockk<CheckUserExistsUseCase>()
    private val loginWithGoogle = mockk<LoginWithGoogleUseCase>()
    private val getUser = mockk<GetUserUseCase>()
    private val google = mockk<GoogleAuthClient>()
    private val connectivity = mockk<ConnectivityObserver>()
    private val remediator = mockk<IntegrityRemediator>()
    private val strings = mockk<StringProvider>()
    private val storedUser = MutableStateFlow<User?>(null)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { strings.get(any(), *anyVararg()) } returns "label"
        every { connectivity.isConnected } returns flowOf(true)
        every { getUser() } returns storedUser
        every { enterAsGuest() } returns neverAnswers()
        coEvery { google.signIn() } returns GoogleSignInResult.Cancelled
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun enteringWithoutAnAccountOpensTheList() = onboarding {
        every { enterAsGuest() } returns flowOf(Result.Success(AuthOutcome(created = null)))

        act(OnboardingAction.OnContinueAsGuest)

        assertEquals(listOf(ServerList), destinations)
        assertNull(state.signingInWith)
        verify { analytics.log(AnalyticsEvent.AuthStarted("guest")) }
        verify { analytics.log(AnalyticsEvent.AuthCompleted("guest", isNewUser = true)) }
    }

    @Test
    fun aSecondSignInIsIgnoredWhileOneRuns() = onboarding {
        act(OnboardingAction.OnContinueAsGuest)
        act(OnboardingAction.OnContinueAsGuest)
        act(OnboardingAction.OnSocialLogin(AuthProvider.GOOGLE))
        act(OnboardingAction.OnOpenSignInSheet)

        assertTrue(state.isEntering)
        assertNull(state.signInSheet)
        verify(exactly = 1) { enterAsGuest() }
        coVerify(exactly = 0) { google.signIn() }
    }

    @Test
    fun cancelReturnsToTheStartAndTheNextTapWorks() = onboarding {
        act(OnboardingAction.OnContinueAsGuest)
        advanceTimeBy(DEVICE_VERIFICATION_HINT_AFTER_MILLIS + 1)
        assertTrue(state.isVerifyingDevice)

        act(OnboardingAction.OnCancelSignIn)

        assertNull(state.signingInWith)
        assertFalse(state.isVerifyingDevice)
        assertNull(state.error)
        assertEquals(emptyList(), destinations)

        act(OnboardingAction.OnContinueAsGuest)
        assertTrue(state.isEntering)
        verify(exactly = 2) { enterAsGuest() }
    }

    @Test
    fun cancelAfterTheAccountWasStoredOpensTheList() = onboarding {
        act(OnboardingAction.OnContinueAsGuest)
        storedUser.value = guest

        act(OnboardingAction.OnCancelSignIn)

        assertEquals(listOf(ServerList), destinations)
    }

    @Test
    fun offlineIsNamedEvenThoughTheDeviceCheckFailedFirst() = onboarding {
        every { connectivity.isConnected } returns flowOf(false)
        every { enterAsGuest() } returns flowOf(Result.Error(unreachable))

        act(OnboardingAction.OnContinueAsGuest)

        assertEquals(OnboardingError.Kind.OFFLINE, state.error?.kind)
        assertNotNull(state.error?.title)
        verify {
            analytics.log(
                AnalyticsEvent.AuthFailed(
                    "guest",
                    "AppCheckUnavailableException_${unreachable.reason.code}",
                )
            )
        }
    }

    @Test
    fun aFailedDeviceCheckIsNamedWhenTheNetworkIsThere() = onboarding {
        every { enterAsGuest() } returns flowOf(Result.Error(unreachable))

        act(OnboardingAction.OnContinueAsGuest)

        assertEquals(OnboardingError.Kind.DEVICE, state.error?.kind)
        assertNull(state.signingInWith)
    }

    @Test
    fun aRetryClearsTheError() = onboarding {
        every { enterAsGuest() } returnsMany listOf(
            flowOf(Result.Error(InternalServerErrorException("500"))),
            neverAnswers(),
        )
        act(OnboardingAction.OnContinueAsGuest)
        assertEquals(OnboardingError.Kind.OTHER, state.error?.kind)

        act(OnboardingAction.OnContinueAsGuest)

        assertNull(state.error)
        assertTrue(state.isEntering)
    }

    @Test
    fun aThrownFailureIsShownLikeAnyOther() = onboarding {
        every { enterAsGuest() } returns flow { throw SocketTimeoutException("slow") }

        act(OnboardingAction.OnContinueAsGuest)

        assertEquals(OnboardingError.Kind.OTHER, state.error?.kind)
        assertNull(state.signingInWith)
    }

    @Test
    fun aDeviceProblemPlayFixedIsTriedOnceMore() = onboarding {
        val fixable = AppCheckUnavailableException(
            reason = AppCheckFailureReason.PLAY_STORE_MISSING,
            message = "play_store_missing",
            isRemediable = true,
        )
        coEvery { remediator.remediate(fixable) } returns IntegrityRemediationResult.FIXED
        every { enterAsGuest() } returnsMany listOf(
            flowOf(Result.Error(fixable)),
            flowOf(Result.Success(AuthOutcome(created = true))),
        )

        act(OnboardingAction.OnContinueAsGuest)

        assertEquals(listOf(ServerList), destinations)
        assertNull(state.error)
    }

    @Test
    fun dismissingTheProvidersSheetIsNotAnError() = onboarding {
        act(OnboardingAction.OnOpenSignInSheet)

        act(OnboardingAction.OnSocialLogin(AuthProvider.GOOGLE))

        assertNull(state.error)
        assertNull(state.signingInWith)
        assertEquals(SignInSheet.Methods, state.signInSheet)
    }

    @Test
    fun aProviderThatFailedSaysSoInTheSheet() = onboarding {
        coEvery { google.signIn() } returns GoogleSignInResult.Failed
        act(OnboardingAction.OnOpenSignInSheet)

        act(OnboardingAction.OnSocialLogin(AuthProvider.GOOGLE))

        assertEquals(OnboardingError.Kind.OTHER, state.error?.kind)
        assertEquals(SignInSheet.Methods, state.signInSheet)
    }

    @Test
    fun closingTheSheetStopsItsSignIn() = onboarding {
        coEvery { google.signIn() } returns GoogleSignInResult.Success("token")
        every { loginWithGoogle("token") } returns neverAnswers()
        act(OnboardingAction.OnOpenSignInSheet)
        act(OnboardingAction.OnSocialLogin(AuthProvider.GOOGLE))
        assertEquals(AuthProvider.GOOGLE, state.signingInWith)

        act(OnboardingAction.OnCloseSignInSheet)

        assertNull(state.signInSheet)
        assertNull(state.signingInWith)
        assertEquals(emptyList(), destinations)
    }

    @Test
    fun anAddressWithoutAnAccountGoesToRegistration() = onboarding {
        every { checkUserExists("new@rusthub.me") } returns
            flowOf(Result.Success(UserExistsInfo(exists = false)))
        act(OnboardingAction.OnOpenSignInSheet)
        act(OnboardingAction.OnEmailChange(" new@rusthub.me "))

        act(OnboardingAction.OnContinueWithEmail)

        assertEquals(listOf(Credentials("new@rusthub.me", false, null)), destinations)
        assertEquals("new@rusthub.me", state.email)
        assertNull(state.signInSheet)
    }

    @Test
    fun anAppleAccountOnAndroidIsExplainedInTheSheet() = onboarding {
        every { checkUserExists("ola@rusthub.me") } returns
            flowOf(Result.Success(UserExistsInfo(exists = true, provider = AuthProvider.APPLE)))
        act(OnboardingAction.OnOpenSignInSheet)
        act(OnboardingAction.OnEmailChange("ola@rusthub.me"))

        act(OnboardingAction.OnContinueWithEmail)

        assertEquals(
            SignInSheet.OtherPlatformAccount("ola@rusthub.me", AuthProvider.APPLE),
            state.signInSheet,
        )
        assertEquals(emptyList(), destinations)

        act(OnboardingAction.OnUseAnotherEmail)
        assertEquals(SignInSheet.Methods, state.signInSheet)
        assertEquals("", state.email)
    }

    @Test
    fun enteringWithoutAnAccountFromTheSheetClosesIt() = onboarding {
        act(OnboardingAction.OnOpenSignInSheet)

        act(OnboardingAction.OnContinueAsGuest)

        assertNull(state.signInSheet)
        assertTrue(state.isEntering)
    }

    @Test
    fun aBadAddressIsMarkedAndNothingIsSent() = onboarding {
        act(OnboardingAction.OnOpenSignInSheet)
        act(OnboardingAction.OnEmailChange("ola"))

        act(OnboardingAction.OnContinueWithEmail)

        assertNotNull(state.emailError)
        assertNull(state.signingInWith)
        verify(exactly = 0) { checkUserExists(any()) }
    }

    private val guest = User(
        email = null,
        username = "guest",
        accessToken = "jwt",
        refreshToken = "refresh",
        obfuscatedId = "one",
        provider = AuthProvider.ANONYMOUS,
        subscribed = false,
        emailConfirmed = true,
    )

    private val unreachable = AppCheckUnavailableException(
        reason = AppCheckFailureReason.ATTESTATION_UNREACHABLE,
        message = "attestation_unreachable",
    )

    private fun <T> neverAnswers(): Flow<Result<T>> = flow { CompletableDeferred<Unit>().await() }

    private class Screen(
        private val scope: TestScope,
        private val viewModel: OnboardingViewModel,
        val destinations: List<Any>,
    ) {
        val state: OnboardingState get() = viewModel.state.value

        fun act(action: OnboardingAction) {
            viewModel.onAction(action)
            scope.runCurrent()
        }

        fun advanceTimeBy(millis: Long) = scope.advanceTimeBy(millis)
    }

    private fun onboarding(test: Screen.() -> Unit) = runTest {
        val viewModel = OnboardingViewModel(
            analytics = analytics,
            authAnonymouslyUseCase = enterAsGuest,
            checkUserExistsUseCase = checkUserExists,
            loginWithGoogleUseCase = loginWithGoogle,
            loginWithAppleUseCase = mockk<LoginWithAppleUseCase>(),
            loginWithVkUseCase = mockk<LoginWithVkUseCase>(),
            getUserUseCase = getUser,
            googleAuthClient = google,
            appleAuthClient = mockk<AppleAuthClient>(),
            vkAuthClient = mockk<VkAuthClient>(),
            emailValidator = EmailValidator(strings),
            connectivityObserver = connectivity,
            stringProvider = strings,
            integrityRemediator = remediator,
        )
        val destinations = mutableListOf<Any>()
        val observer = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        observer.launch { viewModel.state.collect {} }
        observer.launch {
            viewModel.uiEvent.collect { event ->
                if (event is UiEvent.Navigate) destinations += event.destination
            }
        }
        try {
            runCurrent()
            Screen(this, viewModel, destinations).test()
        } finally {
            observer.cancel()
            viewModel.coroutineScope.cancel()
        }
    }
}
