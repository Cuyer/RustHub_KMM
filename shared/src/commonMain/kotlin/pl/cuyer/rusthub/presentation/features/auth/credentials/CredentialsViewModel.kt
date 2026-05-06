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
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.VkAuthCode
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.usecase.CheckEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.GetGoogleClientIdUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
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
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getEnabledSocialAuthProviders
import pl.cuyer.rusthub.util.isSocialAuthProviderEnabled
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.PasswordValidator
import pl.cuyer.rusthub.util.validator.UsernameValidator
import pl.cuyer.rusthub.util.validator.ValidationResult

class CredentialsViewModel(
    email: String,
    private val userExists: Boolean,
    private val provider: AuthProvider?,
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
    private val loginWithVkUseCase: LoginWithVkUseCase,
    private val getGoogleClientIdUseCase: GetGoogleClientIdUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val remoteConfig: RemoteConfig,
    private val stringProvider: StringProvider,
    private val connectivityObserver: ConnectivityObserver,
) : BaseViewModel() {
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
            is CredentialsAction.OnVkAuthCode -> handleVkAuthCode(action.authCode)
            CredentialsAction.OnVkLoginFailed -> showErrorSnackbar(stringProvider.get(SharedRes.strings.error_vk_sign_in))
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
        submitJob?.cancel()
        submitJob = coroutineScope.launch {
            val password = _state.value.password
            val passwordResult = passwordValidator.validate(password)
            var usernameResult = ValidationResult(true)
            if (!userExists) {
                usernameResult = usernameValidator.validate(_state.value.username)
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
            val currentEmail = _state.value.email
            val authFlow = if (userExists) {
                loginUserUseCase(currentEmail, password)
            } else {
                registerUserUseCase(currentEmail, password, _state.value.username)
            }
            updateLoading(true)
            authFlow
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> handlePostAuth()
                        is Result.Error -> showErrorSnackbar(result.exception.toUserMessage(stringProvider))
                    }
                }
            updateLoading(false)
        }
    }

    private fun startSocialLogin(provider: AuthProvider) {
        socialAuthJob?.cancel()
        socialAuthJob = coroutineScope.launch {
            remoteConfig.fetchAndActivate()
            updateAvailableSocialAuthProviders()
            if (!remoteConfig.isSocialAuthProviderEnabled(provider)) return@launch
            when (provider) {
                AuthProvider.GOOGLE -> startGoogleLogin()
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
            getGoogleClientIdUseCase()
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            val token = googleAuthClient.getIdToken(result.data)
                            if (token != null) {
                                loginWithGoogleToken(token)
                            } else {
                                showErrorSnackbar(
                                    stringProvider.get(SharedRes.strings.google_sign_in_failed)
                                )
                            }
                        }
                        is Result.Error -> showErrorSnackbar(result.exception.toUserMessage(stringProvider))
                    }
                }
        } finally {
            updateLoadingAuthProvider(null)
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
                            is Result.Success -> navigate(ServerList)
                            is Result.Error -> showErrorSnackbar(
                                result.exception.toUserMessage(stringProvider)
                                    ?: stringProvider.get(SharedRes.strings.error_vk_sign_in)
                            )
                        }
                    }
            } else {
                showErrorSnackbar(stringProvider.get(SharedRes.strings.vk_sign_in_failed))
            }
        } finally {
            updateLoadingAuthProvider(null)
        }
    }

    private fun handleVkAuthCode(authCode: VkAuthCode) {
        socialAuthJob?.cancel()
        socialAuthJob = coroutineScope.launch {
            updateLoadingAuthProvider(AuthProvider.VK)
            try {
                loginWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> navigate(ServerList)
                            is Result.Error -> showErrorSnackbar(
                                result.exception.toUserMessage(stringProvider)
                                    ?: stringProvider.get(SharedRes.strings.error_vk_sign_in)
                            )
                        }
                    }
            } finally {
                updateLoadingAuthProvider(null)
            }
        }
    }

    private suspend fun loginWithGoogleToken(token: String) {
        loginWithGoogleUseCase(token)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> navigate(ServerList)
                    is Result.Error -> showErrorSnackbar(
                        stringProvider.get(SharedRes.strings.error_google_sign_in)
                    )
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
}
