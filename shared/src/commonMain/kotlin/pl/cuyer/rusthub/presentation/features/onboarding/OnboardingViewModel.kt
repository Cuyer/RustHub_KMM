package pl.cuyer.rusthub.presentation.features.onboarding

import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.apple_sign_in_failed
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.UserExistsInfo
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.isSocial
import pl.cuyer.rusthub.domain.usecase.AuthAnonymouslyUseCase
import pl.cuyer.rusthub.domain.usecase.CheckUserExistsUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithVkUseCase
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.google_sign_in_failed
import pl.cuyer.rusthub.onboarding_error_device_title
import pl.cuyer.rusthub.onboarding_error_device_unreachable
import pl.cuyer.rusthub.onboarding_error_offline_text
import pl.cuyer.rusthub.onboarding_error_offline_title
import pl.cuyer.rusthub.presentation.features.auth.DeviceIntegrityFix
import pl.cuyer.rusthub.presentation.features.auth.withDeviceVerificationHint
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.AppleSignInResult
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.GoogleSignInResult
import pl.cuyer.rusthub.util.IntegrityRemediator
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.VkSignInResult
import pl.cuyer.rusthub.util.recordIfWorthReporting
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.socialAuthProviders
import pl.cuyer.rusthub.util.toAnalyticsReason
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.EmailValidator
import pl.cuyer.rusthub.vk_sign_in_failed

class OnboardingViewModel(
    private val analytics: AppAnalytics,
    private val authAnonymouslyUseCase: AuthAnonymouslyUseCase,
    private val checkUserExistsUseCase: CheckUserExistsUseCase,
    private val loginWithGoogleUseCase: LoginWithGoogleUseCase,
    private val loginWithAppleUseCase: LoginWithAppleUseCase,
    private val loginWithVkUseCase: LoginWithVkUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val appleAuthClient: AppleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val emailValidator: EmailValidator,
    private val connectivityObserver: ConnectivityObserver,
    private val stringProvider: StringProvider,
    integrityRemediator: IntegrityRemediator,
) : BaseViewModel() {
    private val deviceIntegrityFix = DeviceIntegrityFix(integrityRemediator::remediate)
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(
        OnboardingState(availableSocialAuthProviders = socialAuthProviders())
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var signInJob: Job? = null

    fun onAction(action: OnboardingAction) {
        when (action) {
            OnboardingAction.OnContinueAsGuest -> enterAsGuest()
            OnboardingAction.OnCancelSignIn -> signInJob?.cancel()
            OnboardingAction.OnOpenSignInSheet -> openSignInSheet()
            OnboardingAction.OnCloseSignInSheet -> closeSignInSheet()
            is OnboardingAction.OnEmailChange -> updateEmail(action.email)
            OnboardingAction.OnContinueWithEmail -> continueWithEmail()
            OnboardingAction.OnUseAnotherEmail -> useAnotherEmail()
            is OnboardingAction.OnSocialLogin -> signInWith(action.provider)
            OnboardingAction.OnPrivacyPolicy -> navigate(PrivacyPolicy)
            OnboardingAction.OnTerms -> navigate(Terms)
        }
    }

    /**
     * Runs the only sign-in the screen may have under way: a tap while one is running does
     * nothing, so two accounts cannot be created or two sessions race for the same row.
     */
    private fun signIn(provider: AuthProvider, attempt: suspend () -> Unit) {
        if (_state.value.signingInWith != null) return
        _state.update { it.copy(signingInWith = provider, error = null) }
        signInJob = coroutineScope.launch {
            try {
                attempt()
            } catch (e: CancellationException) {
                withContext(NonCancellable) { openListIfSignedIn() }
                throw e
            } finally {
                _state.update { it.copy(signingInWith = null) }
            }
        }
    }

    /**
     * A cancel can land just after the account was stored. The player is signed in then, so
     * staying here would offer them a second sign-in on top of the first.
     */
    private suspend fun openListIfSignedIn() {
        if (getUserUseCase().first() != null) navigate(ServerList)
    }

    private fun enterAsGuest() = signIn(AuthProvider.ANONYMOUS) {
        _state.update { it.copy(signInSheet = null) }
        analytics.log(AnalyticsEvent.AuthStarted(AuthProvider.ANONYMOUS.authMethod()))
        startSession(AuthProvider.ANONYMOUS) { authAnonymouslyUseCase() }
    }

    private fun signInWith(provider: AuthProvider) {
        // Counted only for a provider this platform offers.
        if (provider !in _state.value.availableSocialAuthProviders) return
        signIn(provider) {
            analytics.log(AnalyticsEvent.AuthStarted(provider.authMethod()))
            when (provider) {
                AuthProvider.GOOGLE -> when (val result = googleAuthClient.signIn()) {
                    is GoogleSignInResult.Success ->
                        startSession(provider) { loginWithGoogleUseCase(result.idToken) }
                    // The player dismissed the sheet; that is not a failure.
                    GoogleSignInResult.Cancelled -> Unit
                    GoogleSignInResult.Failed -> showError(SharedRes.strings.google_sign_in_failed)
                }
                AuthProvider.APPLE -> when (val result = appleAuthClient.signIn()) {
                    is AppleSignInResult.Success -> with(result.credential) {
                        startSession(provider) { loginWithAppleUseCase(identityToken, displayName) }
                    }
                    AppleSignInResult.Cancelled -> Unit
                    AppleSignInResult.Failed -> showError(SharedRes.strings.apple_sign_in_failed)
                }
                AuthProvider.VK -> when (val result = vkAuthClient.signIn()) {
                    is VkSignInResult.Success ->
                        startSession(provider) { loginWithVkUseCase(result.authCode) }
                    VkSignInResult.Cancelled -> Unit
                    VkSignInResult.Failed -> showError(SharedRes.strings.vk_sign_in_failed)
                }
                AuthProvider.LOCAL,
                AuthProvider.ANONYMOUS -> Unit
            }
        }
    }

    private suspend fun startSession(
        provider: AuthProvider,
        call: () -> Flow<Result<AuthOutcome>>,
    ) {
        when (val answer = ask(call)) {
            is Result.Success -> {
                analytics.log(
                    AnalyticsEvent.AuthCompleted(
                        method = provider.authMethod(),
                        // POST /auth/anonymous inserts a new account on every call, so a
                        // backend that predates `created` still means true for a guest.
                        isNewUser = answer.data.created
                            ?: true.takeIf { provider == AuthProvider.ANONYMOUS },
                    )
                )
                _state.update { it.copy(signInSheet = null) }
                navigate(ServerList)
            }
            is Result.Error -> {
                analytics.log(
                    AnalyticsEvent.AuthFailed(
                        method = provider.authMethod(),
                        reason = answer.exception.toAnalyticsReason(),
                    )
                )
                showError(answer.exception)
            }
        }
    }

    private fun continueWithEmail() {
        // Trim once at submit so the user isn't punished for a stray
        // leading/trailing space (paste-in, soft-keyboard autocorrect).
        // Update state too so the field reflects what we actually
        // validated and what gets forwarded to the Credentials screen.
        val email = _state.value.email.trim()
        val validation = emailValidator.validate(email)
        _state.update { it.copy(email = email, emailError = validation.errorMessage) }
        if (!validation.isValid) return
        signIn(AuthProvider.LOCAL) {
            when (val answer = ask { checkUserExistsUseCase(email) }) {
                is Result.Success -> openAccount(email, answer.data)
                is Result.Error -> showError(answer.exception)
            }
        }
    }

    private fun openAccount(email: String, account: UserExistsInfo) {
        val provider = account.provider
        if (account.exists && provider?.isSocial == true &&
            provider !in _state.value.availableSocialAuthProviders
        ) {
            _state.update {
                it.copy(signInSheet = SignInSheet.OtherPlatformAccount(email, provider))
            }
        } else {
            _state.update { it.copy(signInSheet = null) }
            navigate(Credentials(email, account.exists, provider))
        }
    }

    /**
     * One answer from a sign-in route. A device check that Play can repair goes to its fix-it
     * dialog first, and a fix asks once more (see [DeviceIntegrityFix]).
     */
    private suspend fun <T> ask(call: () -> Flow<Result<T>>): Result<T> {
        val answer = withDeviceVerificationHint(::updateVerifyingDevice) {
            call()
                .catch { error ->
                    error.rethrowIfCancellation()
                    error.recordIfWorthReporting()
                    emit(Result.Error(error))
                }
                .first()
        }
        val error = (answer as? Result.Error)?.exception
        return if (error is AppCheckUnavailableException && deviceIntegrityFix.fix(error)) {
            ask(call)
        } else {
            answer
        }
    }

    private suspend fun showError(error: Throwable) {
        val isOffline = !connectivityObserver.isConnected.first()
        val shown = when {
            // Without a network the device check is what fails first, and blaming the device
            // would send the player looking in the wrong place.
            isOffline -> OnboardingError(
                kind = OnboardingError.Kind.OFFLINE,
                title = stringProvider.get(SharedRes.strings.onboarding_error_offline_title),
                message = stringProvider.get(SharedRes.strings.onboarding_error_offline_text),
            )
            error is AppCheckUnavailableException &&
                error.reason == AppCheckFailureReason.ATTESTATION_UNREACHABLE -> OnboardingError(
                kind = OnboardingError.Kind.DEVICE,
                title = stringProvider.get(SharedRes.strings.onboarding_error_device_title),
                message = stringProvider.get(SharedRes.strings.onboarding_error_device_unreachable),
            )
            else -> OnboardingError(
                kind = if (error is AppCheckUnavailableException) {
                    OnboardingError.Kind.DEVICE
                } else {
                    OnboardingError.Kind.OTHER
                },
                title = null,
                message = error.toUserMessage(stringProvider)
                    ?: stringProvider.get(SharedRes.strings.error_unknown),
            )
        }
        _state.update { it.copy(error = shown) }
    }

    /** For a provider's own sheet, which reports no exception, only that it did not work. */
    private fun showError(message: StringResource) {
        _state.update {
            it.copy(
                error = OnboardingError(
                    kind = OnboardingError.Kind.OTHER,
                    title = null,
                    message = stringProvider.get(message),
                )
            )
        }
    }

    private fun openSignInSheet() {
        if (_state.value.signingInWith != null) return
        _state.update { it.copy(signInSheet = SignInSheet.Methods, error = null) }
    }

    private fun closeSignInSheet() {
        signInJob?.cancel()
        _state.update { it.copy(signInSheet = null, error = null) }
    }

    private fun useAnotherEmail() {
        _state.update { it.copy(signInSheet = SignInSheet.Methods, email = "", emailError = null) }
    }

    private fun updateEmail(email: String) {
        _state.update { it.copy(email = email, emailError = null) }
    }

    private fun updateVerifyingDevice(isVerifying: Boolean) {
        _state.update { it.copy(isVerifyingDevice = isVerifying) }
    }

    private fun navigate(destination: NavKey) {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(destination))
        }
    }

    /** Analytics' `method` for a provider; the Credentials screen sends the same values. */
    private fun AuthProvider.authMethod(): String = when (this) {
        AuthProvider.ANONYMOUS -> "guest"
        AuthProvider.GOOGLE -> "google"
        AuthProvider.APPLE -> "apple"
        AuthProvider.VK -> "vk"
        AuthProvider.LOCAL -> name.lowercase()
    }
}
