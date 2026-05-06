package pl.cuyer.rusthub.presentation.features.auth.upgrade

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
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.VkAuthCode
import pl.cuyer.rusthub.domain.usecase.GetGoogleClientIdUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeAccountUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithVkUseCase
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getEnabledSocialAuthProviders
import pl.cuyer.rusthub.util.isSocialAuthProviderEnabled
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.EmailValidator
import pl.cuyer.rusthub.util.validator.PasswordValidator
import pl.cuyer.rusthub.util.validator.UsernameValidator

class UpgradeViewModel(
    private val upgradeAccountUseCase: UpgradeAccountUseCase,
    private val upgradeWithGoogleUseCase: UpgradeWithGoogleUseCase,
    private val upgradeWithVkUseCase: UpgradeWithVkUseCase,
    private val getGoogleClientIdUseCase: GetGoogleClientIdUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val snackbarController: SnackbarController,
    private val usernameValidator: UsernameValidator,
    private val passwordValidator: PasswordValidator,
    private val emailValidator: EmailValidator,
    private val stringProvider: StringProvider,
    private val remoteConfig: RemoteConfig,
    private val connectivityObserver: ConnectivityObserver,
    source: NavKey? = null,
) : BaseViewModel() {
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(UpgradeState())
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
        if (source is Subscription) {
            coroutineScope.launch {
                snackbarController.sendEvent(
                    SnackbarEvent(stringProvider.get(SharedRes.strings.upgrade_account_required))
                )
            }
        }
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()
        connectivityJob = coroutineScope.launch {
            connectivityObserver.isConnected.collectLatest { connected ->
                val wasDisconnected = !isConnected && connected
                isConnected = connected
                val shouldRefresh =
                    connected && (wasDisconnected || !_state.value.isSocialAuthConfigResolved)
                if (shouldRefresh) {
                    refreshAvailableSocialAuthProviders()
                }
            }
        }
    }

    fun onAction(action: UpgradeAction) {
        when (action) {
            UpgradeAction.OnSubmit -> submit()
            is UpgradeAction.OnUsernameChange -> updateUsername(action.username)
            is UpgradeAction.OnPasswordChange -> updatePassword(action.password)
            is UpgradeAction.OnEmailChange -> updateEmail(action.email)
            is UpgradeAction.OnSocialLogin -> startSocialLogin(action.provider)
            is UpgradeAction.OnVkAuthCode -> handleVkAuthCode(action.authCode)
            UpgradeAction.OnVkLoginFailed -> showErrorSnackbar(stringProvider.get(SharedRes.strings.error_vk_sign_in))
            UpgradeAction.OnNavigateUp -> navigateUp()
        }
    }

    private fun navigateUp() {
        coroutineScope.launch { _uiEvent.send(UiEvent.NavigateUp) }
    }

    private fun updateUsername(username: String) {
        _state.update { it.copy(username = username, usernameError = null) }
    }

    private fun updatePassword(password: String) {
        _state.update { it.copy(password = password, passwordError = null) }
    }

    private fun updateEmail(email: String) {
        _state.update { it.copy(email = email, emailError = null) }
    }

    private fun submit() {
        submitJob?.cancel()
        submitJob = coroutineScope.launch {
            val usernameResult = usernameValidator.validate(_state.value.username)
            val passwordResult = passwordValidator.validate(_state.value.password)
            val emailResult = emailValidator.validate(_state.value.email)
            _state.update {
                it.copy(
                    usernameError = usernameResult.errorMessage,
                    passwordError = passwordResult.errorMessage,
                    emailError = emailResult.errorMessage,
                )
            }
            if (!usernameResult.isValid || !passwordResult.isValid || !emailResult.isValid) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        stringProvider.get(SharedRes.strings.correct_errors_try_again)
                    )
                )
                return@launch
            }
            updateLoading(true)
            upgradeAccountUseCase(_state.value.username, _state.value.email, _state.value.password)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    stringProvider.get(SharedRes.strings.account_upgraded_successfully)
                                )
                            )
                            _uiEvent.send(UiEvent.NavigateUp)
                        }
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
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
                                upgradeWithGoogleToken(token)
                            } else {
                                showErrorSnackbar(
                                    stringProvider.get(SharedRes.strings.google_sign_in_failed)
                                )
                            }
                        }
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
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
                upgradeWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> handleUpgradeSuccess()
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
                upgradeWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> handleUpgradeSuccess()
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

    private suspend fun upgradeWithGoogleToken(token: String) {
        upgradeWithGoogleUseCase(token)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> handleUpgradeSuccess()
                    is Result.Error -> showErrorSnackbar(
                        result.exception.toUserMessage(stringProvider)
                    )
                }
            }
    }

    private suspend fun handleUpgradeSuccess() {
        snackbarController.sendEvent(
            SnackbarEvent(
                stringProvider.get(SharedRes.strings.account_upgraded_successfully)
            )
        )
        navigateUp()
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

    private fun showErrorSnackbar(message: String?) {
        message ?: return
        coroutineScope.launch { snackbarController.sendEvent(SnackbarEvent(message)) }
    }
}
