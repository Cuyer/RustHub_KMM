package pl.cuyer.rusthub.presentation.features.onboarding

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.apple_sign_in_disabled
import pl.cuyer.rusthub.apple_sign_in_failed
import pl.cuyer.rusthub.correct_errors_try_again
import pl.cuyer.rusthub.error_creating_guest_account
import pl.cuyer.rusthub.error_google_sign_in
import pl.cuyer.rusthub.error_vk_sign_in
import pl.cuyer.rusthub.google_sign_in_disabled
import pl.cuyer.rusthub.google_sign_in_failed
import pl.cuyer.rusthub.vk_sign_in_disabled
import pl.cuyer.rusthub.vk_sign_in_failed
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.usecase.AuthAnonymouslyUseCase
import pl.cuyer.rusthub.domain.usecase.CheckUserExistsUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithVkUseCase
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.GoogleSignInResult
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.AppleCredential
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getEnabledSocialAuthProviders
import pl.cuyer.rusthub.util.isSocialAuthProviderEnabled
import pl.cuyer.rusthub.util.toAnalyticsReason
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.EmailValidator

class OnboardingViewModel(
    private val analytics: AppAnalytics,
    private val authAnonymouslyUseCase: AuthAnonymouslyUseCase,
    private val checkUserExistsUseCase: CheckUserExistsUseCase,
    private val loginWithGoogleUseCase: LoginWithGoogleUseCase,
    private val loginWithAppleUseCase: LoginWithAppleUseCase,
    private val loginWithVkUseCase: LoginWithVkUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val appleAuthClient: AppleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val snackbarController: SnackbarController,
    private val emailValidator: EmailValidator,
    private val stringProvider: StringProvider,
    private val remoteConfig: RemoteConfig,
    private val connectivityObserver: ConnectivityObserver,
) : BaseViewModel() {
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(OnboardingState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    var authAnonymouslyJob: Job? = null
    var checkEmailJob: Job? = null
    var socialAuthJob: Job? = null
    private var connectivityJob: Job? = null
    private var socialAuthConfigJob: Job? = null
    private var isConnected: Boolean = true

    init {
        observeConnectivity()
    }
    private fun observeConnectivity() {
        connectivityJob?.cancel()
        connectivityJob = coroutineScope.launch {
            connectivityObserver.isConnected.collectLatest { connected ->
                val wasDisconnected = !isConnected && connected
                isConnected = connected
                val shouldRefresh = connected && (wasDisconnected || !_state.value.isSocialAuthConfigResolved)
                if (shouldRefresh) {
                    refreshAvailableSocialAuthProviders()
                }
            }
        }
    }


    fun onAction(action: OnboardingAction) {
        when (action) {
            OnboardingAction.OnContinueAsGuest -> continueAsGuest()
            is OnboardingAction.OnEmailChange -> updateEmail(action.email)
            OnboardingAction.OnContinueWithEmail -> continueWithEmail()
            is OnboardingAction.OnSocialLogin -> startSocialLogin(action.provider)
            OnboardingAction.OnPrivacyPolicy -> openPrivacyPolicy()
            OnboardingAction.OnTerms -> openTerms()
        }
    }

    private fun continueAsGuest() {
        authAnonymouslyJob?.cancel()
        authAnonymouslyJob = coroutineScope.launch {
            updateContinueAsGuestLoading(true)
            analytics.log(AnalyticsEvent.AuthStarted(AUTH_METHOD_GUEST))
            authAnonymouslyUseCase()
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            analytics.log(
                                AnalyticsEvent.AuthCompleted(
                                    method = AUTH_METHOD_GUEST,
                                    // POST /auth/anonymous inserts a new account
                                    // on every call, so a backend that predates
                                    // `created` still means true here.
                                    isNewUser = result.data.created ?: true,
                                )
                            )
                            navigate(ServerList)
                        }
                        is Result.Error -> {
                            analytics.log(
                                AnalyticsEvent.AuthFailed(
                                    method = AUTH_METHOD_GUEST,
                                    reason = result.exception.toAnalyticsReason(),
                                )
                            )
                            showErrorSnackbar(
                                stringProvider.get(SharedRes.strings.error_creating_guest_account)
                            )
                        }
                    }
                }
            updateContinueAsGuestLoading(false)
        }
    }

    private fun updateEmail(email: String) {
        _state.update { it.copy(email = email, emailError = null) }
    }

    private fun continueWithEmail() {
        checkEmailJob?.cancel()
        checkEmailJob = coroutineScope.launch {
            // Trim once at submit so the user isn't punished for a stray
            // leading/trailing space (paste-in, soft-keyboard autocorrect).
            // Update state too so the field reflects what we actually
            // validated and what gets forwarded to the Credentials screen.
            val email = _state.value.email.trim()
            if (email != _state.value.email) {
                _state.update { it.copy(email = email) }
            }
            val emailResult = emailValidator.validate(email)
            _state.update {
                it.copy(
                    emailError = emailResult.errorMessage
                )
            }

            if (!emailResult.isValid) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.correct_errors_try_again),
                        action = null
                    )
                )
                return@launch
            }

            updateLoading(true)
            checkUserExistsUseCase(email)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> navigate(
                            Credentials(email, result.data.exists, result.data.provider)
                        )
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
                    }
                }
            updateLoading(false)
        }
    }

    private fun startSocialLogin(provider: AuthProvider) {
        // Ignore re-entry instead of cancel-and-restart, like the Credentials
        // screen. The button stays tappable until the loading state lands after
        // the Remote Config fetch below, and every re-tap used to restart the
        // flow and log another auth_started.
        if (socialAuthJob?.isActive == true) return
        socialAuthJob = coroutineScope.launch {
            remoteConfig.fetchAndActivate()
            updateAvailableSocialAuthProviders()
            if (!remoteConfig.isSocialAuthProviderEnabled(provider)) return@launch
            // Counted only once the provider is known to be on: a tap on a button
            // the fetch has just switched off never started a sign-in.
            analytics.log(AnalyticsEvent.AuthStarted(provider.authMethod()))
            when (provider) {
                AuthProvider.GOOGLE -> startGoogleLogin()
                AuthProvider.APPLE -> startAppleLogin()
                AuthProvider.VK -> startVkLogin()
                AuthProvider.LOCAL,
                AuthProvider.ANONYMOUS -> Unit
            }
        }
    }

    private suspend fun startGoogleLogin() {
        if (!remoteConfig.getBoolean(RemoteConfigKeys.GOOGLE_AUTH_ENABLED)) {
            showErrorSnackbar(
                stringProvider.get(SharedRes.strings.google_sign_in_disabled)
            )
            return
        }

        updateLoadingAuthProvider(AuthProvider.GOOGLE)
        try {
            when (val result = googleAuthClient.signIn()) {
                is GoogleSignInResult.Success -> loginWithGoogleToken(result.idToken)
                // The user dismissed the sheet; that is not a failure.
                GoogleSignInResult.Cancelled -> Unit
                GoogleSignInResult.Failed -> showErrorSnackbar(
                    stringProvider.get(SharedRes.strings.google_sign_in_failed)
                )
            }
        } finally {
            updateLoadingAuthProvider(null)
        }
    }

    private suspend fun startAppleLogin() {
        if (!remoteConfig.getBoolean(RemoteConfigKeys.APPLE_AUTH_ENABLED)) {
            showErrorSnackbar(
                stringProvider.get(SharedRes.strings.apple_sign_in_disabled)
            )
            return
        }

        updateLoadingAuthProvider(AuthProvider.APPLE)
        try {
            val credential = appleAuthClient.signIn()
            if (credential != null) {
                loginWithAppleCredential(credential)
            } else {
                showErrorSnackbar(
                    stringProvider.get(SharedRes.strings.apple_sign_in_failed)
                )
            }
        } finally {
            updateLoadingAuthProvider(null)
        }
    }

    private suspend fun loginWithAppleCredential(credential: AppleCredential) {
        loginWithAppleUseCase(credential.identityToken, credential.displayName)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> {
                        analytics.log(
                            AnalyticsEvent.AuthCompleted(
                                method = AUTH_METHOD_APPLE,
                                isNewUser = result.data.created,
                            )
                        )
                        navigate(ServerList)
                    }
                    is Result.Error -> {
                        analytics.log(
                            AnalyticsEvent.AuthFailed(
                                method = AUTH_METHOD_APPLE,
                                reason = result.exception.toAnalyticsReason(),
                            )
                        )
                        showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.apple_sign_in_failed)
                        )
                    }
                }
            }
    }

    private suspend fun startVkLogin() {
        if (!remoteConfig.getBoolean(RemoteConfigKeys.VK_AUTH_ENABLED)) {
            showErrorSnackbar(
                stringProvider.get(SharedRes.strings.vk_sign_in_disabled)
            )
            return
        }

        updateLoadingAuthProvider(AuthProvider.VK)
        try {
            val authCode = vkAuthClient.getAuthCode()
            if (authCode != null) {
                loginWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> {
                                analytics.log(
                                    AnalyticsEvent.AuthCompleted(
                                        method = AUTH_METHOD_VK,
                                        isNewUser = result.data.created,
                                    )
                                )
                                navigate(ServerList)
                            }
                            is Result.Error -> {
                                analytics.log(
                                    AnalyticsEvent.AuthFailed(
                                        method = AUTH_METHOD_VK,
                                        reason = result.exception.toAnalyticsReason(),
                                    )
                                )
                                showErrorSnackbar(
                                    result.exception.toUserMessage(stringProvider)
                                        ?: stringProvider.get(SharedRes.strings.error_vk_sign_in)
                                )
                            }
                        }
                    }
            } else {
                showErrorSnackbar(stringProvider.get(SharedRes.strings.vk_sign_in_failed))
            }
        } finally {
            updateLoadingAuthProvider(null)
        }
    }

    private suspend fun loginWithGoogleToken(token: String) {
        loginWithGoogleUseCase(token)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> {
                        analytics.log(
                            AnalyticsEvent.AuthCompleted(
                                method = AUTH_METHOD_GOOGLE,
                                isNewUser = result.data.created,
                            )
                        )
                        navigate(ServerList)
                    }
                    is Result.Error -> {
                        analytics.log(
                            AnalyticsEvent.AuthFailed(
                                method = AUTH_METHOD_GOOGLE,
                                reason = result.exception.toAnalyticsReason(),
                            )
                        )
                        showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.error_google_sign_in)
                        )
                    }
                }
            }
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(SnackbarEvent(message = message))
    }

    private fun updateLoading(isLoading: Boolean) {
        _state.update { it.copy(isLoading = isLoading) }
    }

    private fun updateLoadingAuthProvider(provider: AuthProvider?) {
        _state.update { it.copy(loadingAuthProvider = provider) }
    }

    private fun refreshAvailableSocialAuthProviders() {
        socialAuthConfigJob?.cancel()
        socialAuthConfigJob = coroutineScope.launch {
            if (!_state.value.isSocialAuthConfigResolved) {
                _state.update { it.copy(isSocialAuthConfigResolved = false) }
            }
            if (!isConnected) return@launch
            remoteConfig.fetchAndActivate()
            updateAvailableSocialAuthProviders()
        }
    }

    private fun updateAvailableSocialAuthProviders() {
        _state.update {
            it.copy(
                isSocialAuthConfigResolved = true,
                availableSocialAuthProviders = remoteConfig.getEnabledSocialAuthProviders(),
            )
        }
    }

    private fun updateContinueAsGuestLoading(isLoading: Boolean) {
        _state.update { it.copy(continueAsGuestLoading = isLoading) }
    }

    private fun openPrivacyPolicy() {
        navigate(PrivacyPolicy)
    }

    private fun openTerms() {
        navigate(Terms)
    }

    private fun navigate(destination: NavKey) {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(destination))
        }
    }

    /** Analytics' `method` for a provider; the Credentials screen sends the same values. */
    private fun AuthProvider.authMethod(): String = when (this) {
        AuthProvider.GOOGLE -> AUTH_METHOD_GOOGLE
        AuthProvider.APPLE -> AUTH_METHOD_APPLE
        AuthProvider.VK -> AUTH_METHOD_VK
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> name.lowercase()
    }

    private companion object {
        const val AUTH_METHOD_GUEST = "guest"
        const val AUTH_METHOD_GOOGLE = "google"
        const val AUTH_METHOD_VK = "vk"
        const val AUTH_METHOD_APPLE = "apple"
    }
}
