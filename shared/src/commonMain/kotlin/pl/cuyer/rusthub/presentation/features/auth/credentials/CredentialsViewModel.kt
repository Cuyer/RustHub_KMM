package pl.cuyer.rusthub.presentation.features.auth.credentials

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.apple_sign_in_disabled
import pl.cuyer.rusthub.apple_sign_in_failed
import pl.cuyer.rusthub.correct_errors_try_again
import pl.cuyer.rusthub.error_google_sign_in
import pl.cuyer.rusthub.error_vk_sign_in
import pl.cuyer.rusthub.google_sign_in_disabled
import pl.cuyer.rusthub.google_sign_in_failed
import pl.cuyer.rusthub.unable_to_verify_email
import pl.cuyer.rusthub.vk_sign_in_disabled
import pl.cuyer.rusthub.vk_sign_in_failed
import pl.cuyer.rusthub.retry_action
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.presentation.features.auth.DeviceIntegrityFix
import pl.cuyer.rusthub.presentation.features.auth.withDeviceVerificationHint
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.usecase.CheckEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithVkUseCase
import pl.cuyer.rusthub.domain.usecase.RegisterUserUseCase
import pl.cuyer.rusthub.domain.usecase.SetEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.SetSubscribedUseCase
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.ResetPassword
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.GoogleSignInResult
import pl.cuyer.rusthub.util.IntegrityRemediator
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
import pl.cuyer.rusthub.domain.exception.UsernameTakenException
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.PasswordValidator
import pl.cuyer.rusthub.util.validator.UsernameValidator
import pl.cuyer.rusthub.util.validator.ValidationResult

class CredentialsViewModel(
    email: String,
    private val userExists: Boolean,
    private val provider: AuthProvider?,
    private val analytics: AppAnalytics,
    private val loginUserUseCase: LoginUserUseCase,
    private val registerUserUseCase: RegisterUserUseCase,
    private val checkEmailConfirmedUseCase: CheckEmailConfirmedUseCase,
    private val setEmailConfirmedUseCase: SetEmailConfirmedUseCase,
    private val setSubscribedUseCase: SetSubscribedUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val snackbarController: SnackbarController,
    private val passwordValidator: PasswordValidator,
    private val usernameValidator: UsernameValidator,
    private val loginWithGoogleUseCase: LoginWithGoogleUseCase,
    private val loginWithAppleUseCase: LoginWithAppleUseCase,
    private val loginWithVkUseCase: LoginWithVkUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val appleAuthClient: AppleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val remoteConfig: RemoteConfig,
    private val stringProvider: StringProvider,
    private val connectivityObserver: ConnectivityObserver,
    integrityRemediator: IntegrityRemediator,
) : BaseViewModel() {
    private val deviceIntegrityFix = DeviceIntegrityFix(integrityRemediator::remediate)
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(
        CredentialsState(
            email = email,
            userExists = userExists,
            provider = provider,
        )
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var submitJob: Job? = null
    private var socialAuthJob: Job? = null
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


    fun onAction(action: CredentialsAction) {
        when (action) {
            CredentialsAction.OnSubmit -> submit()
            is CredentialsAction.OnSocialLogin -> startSocialLogin(action.provider)
            is CredentialsAction.OnUsernameChange -> updateUsername(action.username)
            is CredentialsAction.OnPasswordChange -> updatePassword(action.password)
            CredentialsAction.OnForgotPassword -> navigateResetPassword()
            CredentialsAction.OnNavigateUp -> navigateUp()
        }
    }

    private fun navigateUp() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.NavigateUp)
        }
    }

    private fun navigateResetPassword() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(ResetPassword(_state.value.email)))
        }
    }

    private fun submit() {
        // Ignore re-entry instead of cancel-and-restart: the IME action and
        // the button can both dispatch OnSubmit, and cancelling a submit whose
        // request is already on the wire fired a second POST /auth/login
        // within the same second.
        if (submitJob?.isActive == true) return
        submitJob = coroutineScope.launch {
            // Trim email + username at submit so validators run on the cleaned
            // value and the field shows what we actually send. Password is
            // never trimmed (whitespace is a legitimate part of a password).
            val trimmedEmail = _state.value.email.trim()
            val trimmedUsername = _state.value.username.trim()
            if (trimmedEmail != _state.value.email || trimmedUsername != _state.value.username) {
                _state.update {
                    it.copy(email = trimmedEmail, username = trimmedUsername)
                }
            }

            val password = _state.value.password
            val passwordResult = passwordValidator.validate(password)
            var usernameResult = ValidationResult(true)
            if (!userExists) {
                usernameResult = usernameValidator.validate(trimmedUsername)
            }
            _state.update {
                it.copy(
                    passwordError = passwordResult.errorMessage,
                    usernameError = usernameResult.errorMessage,
                )
            }
            if (!passwordResult.isValid || !usernameResult.isValid) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        stringProvider.get(SharedRes.strings.correct_errors_try_again)
                    )
                )
                return@launch
            }
            val authFlow = if (userExists) {
                loginUserUseCase(trimmedEmail, password)
            } else {
                registerUserUseCase(trimmedEmail, password, trimmedUsername)
            }
            updateLoading(true)
            analytics.log(AnalyticsEvent.AuthStarted(AUTH_METHOD_EMAIL))
            withDeviceVerificationHint(::updateVerifyingDevice) {
                authFlow
                    .catchAndLog { e ->
                        analytics.log(
                            AnalyticsEvent.AuthFailed(AUTH_METHOD_EMAIL, e.toAnalyticsReason())
                        )
                        showEmailAuthError(e)
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> {
                                analytics.log(
                                    AnalyticsEvent.AuthCompleted(
                                        method = AUTH_METHOD_EMAIL,
                                        // The backend's word when it sends one;
                                        // otherwise what the e-mail check that
                                        // opened this screen found.
                                        isNewUser = result.data.created ?: !userExists,
                                    )
                                )
                                handlePostAuth()
                            }
                            is Result.Error -> {
                                analytics.log(
                                    AnalyticsEvent.AuthFailed(
                                        method = AUTH_METHOD_EMAIL,
                                        reason = result.exception.toAnalyticsReason(),
                                    )
                                )
                                showEmailAuthError(result.exception)
                            }
                        }
                    }
            }
            updateLoading(false)
        }
    }

    /**
     * A taken username is the one failure the person fixes in a field on this
     * screen, so it is shown on that field, like the validators' errors; the
     * e-mail was checked before they got here. Everything else stays a snackbar.
     */
    private fun showEmailAuthError(exception: Throwable) {
        if (exception is UsernameTakenException) {
            _state.update { it.copy(usernameError = exception.toUserMessage(stringProvider)) }
        } else {
            showAuthError(exception, exception.toUserMessage(stringProvider), ::submit)
        }
    }

    /**
     * The account's own provider button, shown when Onboarding's "Continue with
     * e-mail" found an existing Google, Apple or VK account. Logged exactly like
     * Onboarding's buttons, so those sign-ins are in the auth funnel too.
     */
    private fun startSocialLogin(provider: AuthProvider) {
        // Ignore re-entry, as submit does: a re-tap during the Remote Config
        // fetch below restarted the flow and would log auth_started again.
        if (socialAuthJob?.isActive == true) return
        socialAuthJob = coroutineScope.launch {
            remoteConfig.fetchAndActivate()
            updateAvailableSocialAuthProviders()
            if (!remoteConfig.isSocialAuthProviderEnabled(provider)) return@launch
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

    private suspend fun loginWithAppleCredential(credential: AppleCredential) =
        withDeviceVerificationHint(::updateVerifyingDevice) {
            loginWithAppleUseCase(credential.identityToken, credential.displayName)
                .catchAndLog { e ->
                    showAuthError(e, e.toUserMessage(stringProvider)) { startSocialLogin(AuthProvider.APPLE) }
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
                            showAuthError(
                                result.exception,
                                stringProvider.get(SharedRes.strings.apple_sign_in_failed),
                            ) { startSocialLogin(AuthProvider.APPLE) }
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
            if (authCode != null) withDeviceVerificationHint(::updateVerifyingDevice) {
                loginWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showAuthError(e, e.toUserMessage(stringProvider)) { startSocialLogin(AuthProvider.VK) }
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
                                showAuthError(
                                    result.exception,
                                    result.exception.toUserMessage(stringProvider)
                                        ?: stringProvider.get(SharedRes.strings.error_vk_sign_in),
                                ) { startSocialLogin(AuthProvider.VK) }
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

    private suspend fun loginWithGoogleToken(token: String) =
        withDeviceVerificationHint(::updateVerifyingDevice) {
            loginWithGoogleUseCase(token)
                .catchAndLog { e ->
                    showAuthError(e, e.toUserMessage(stringProvider)) { startSocialLogin(AuthProvider.GOOGLE) }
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
                            showAuthError(
                                result.exception,
                                stringProvider.get(SharedRes.strings.error_google_sign_in),
                            ) { startSocialLogin(AuthProvider.GOOGLE) }
                        }
                    }
                }
        }

    private suspend fun handlePostAuth() {
        val user = getUserUseCase().first()
        if (user?.provider?.isPasswordBased == true) {
            if (!userExists) {
                navigate(ConfirmEmail())
                return
            }

            when (val result = checkEmailConfirmedUseCase().first()) {
                is Result.Success -> {
                    setEmailConfirmedUseCase(result.data.emailConfirmed)
                    setSubscribedUseCase(result.data.subscribed)
                    if (result.data.emailConfirmed) {
                        navigate(ServerList)
                    } else {
                        navigate(ConfirmEmail())
                    }
                }

                is Result.Error -> {
                    showErrorSnackbar(
                        result.exception.toUserMessage(stringProvider)
                            ?: stringProvider.get(SharedRes.strings.unable_to_verify_email)
                    )
                }
            }
        } else {
            navigate(ServerList)
        }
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

    private fun updateUsername(username: String) {
        _state.update { it.copy(username = username, usernameError = null) }
    }

    private fun updatePassword(password: String) {
        _state.update { it.copy(password = password, passwordError = null) }
    }

    private fun updateLoading(isLoading: Boolean) {
        _state.update { it.copy(isLoading = isLoading) }
    }

    private fun navigate(destination: NavKey) {
        coroutineScope.launch { _uiEvent.send(UiEvent.Navigate(destination)) }
    }

    private fun showErrorSnackbar(message: String?) {
        message ?: return
        coroutineScope.launch { snackbarController.sendEvent(SnackbarEvent(message = message)) }
    }

    /**
     * An App Check failure keeps its own copy (it names what went wrong with the
     * verification) and offers to try again; anything else shows [message].
     *
     * One the device can repair goes to Play's fix-it dialog first, and a fix
     * retries at once (see [DeviceIntegrityFix]). The dialog waits for the failed
     * attempt to wind down, and so does the retry: [submit] and
     * [startSocialLogin] ignore a call while their job is still active.
     */
    private fun showAuthError(error: Throwable, message: String?, retry: () -> Unit) {
        if (error !is AppCheckUnavailableException) return showErrorSnackbar(message)
        coroutineScope.launch {
            if (error.isRemediable) listOfNotNull(submitJob, socialAuthJob).joinAll()
            if (deviceIntegrityFix.fix(error)) return@launch retry()
            val copy = error.toUserMessage(stringProvider) ?: message ?: return@launch
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = copy,
                    action = SnackbarAction(stringProvider.get(SharedRes.strings.retry_action)) { retry() },
                    duration = Duration.LONG,
                )
            )
        }
    }

    private fun updateVerifyingDevice(isVerifying: Boolean) {
        _state.update { it.copy(isVerifyingDevice = isVerifying) }
    }

    /** Analytics' `method` for a provider; the same values Onboarding sends. */
    private fun AuthProvider.authMethod(): String = when (this) {
        AuthProvider.GOOGLE -> AUTH_METHOD_GOOGLE
        AuthProvider.APPLE -> AUTH_METHOD_APPLE
        AuthProvider.VK -> AUTH_METHOD_VK
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> name.lowercase()
    }

    private companion object {
        const val AUTH_METHOD_EMAIL = "email"
        const val AUTH_METHOD_GOOGLE = "google"
        const val AUTH_METHOD_APPLE = "apple"
        const val AUTH_METHOD_VK = "vk"
    }
}
