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
import pl.cuyer.rusthub.account_already_exists_sign_in
import pl.cuyer.rusthub.account_upgraded_successfully
import pl.cuyer.rusthub.apple_sign_in_disabled
import pl.cuyer.rusthub.apple_sign_in_failed
import pl.cuyer.rusthub.correct_errors_try_again
import pl.cuyer.rusthub.error_vk_sign_in
import pl.cuyer.rusthub.existing_account_sign_in
import pl.cuyer.rusthub.google_sign_in_disabled
import pl.cuyer.rusthub.google_sign_in_failed
import pl.cuyer.rusthub.signed_in_existing_account
import pl.cuyer.rusthub.upgrade_account_required
import pl.cuyer.rusthub.vk_sign_in_disabled
import pl.cuyer.rusthub.vk_sign_in_failed
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.AccountAlreadyExistsException
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.SocialCredential
import pl.cuyer.rusthub.domain.usecase.CheckUserExistsUseCase
import pl.cuyer.rusthub.domain.usecase.SignInToExistingAccountUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeAccountUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithVkUseCase
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.GoogleSignInResult
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.AppleCredential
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
    private val upgradeWithAppleUseCase: UpgradeWithAppleUseCase,
    private val upgradeWithVkUseCase: UpgradeWithVkUseCase,
    private val signInToExistingAccountUseCase: SignInToExistingAccountUseCase,
    private val checkUserExistsUseCase: CheckUserExistsUseCase,
    private val googleAuthClient: GoogleAuthClient,
    private val appleAuthClient: AppleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val snackbarController: SnackbarController,
    private val usernameValidator: UsernameValidator,
    private val passwordValidator: PasswordValidator,
    private val emailValidator: EmailValidator,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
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

    /**
     * The identity whose upgrade met an existing account, held until the
     * person decides. A credential, not UI state: it never enters [state].
     */
    private var pendingCredential: SocialCredential? = null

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
            UpgradeAction.OnNavigateUp -> navigateUp()
            UpgradeAction.OnSignInToExistingAccount -> signInToExistingAccount()
            UpgradeAction.OnDismissExistingAccount -> dismissExistingAccount()
            UpgradeAction.OnSignInInstead -> signInInstead()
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
            // Trim boundary whitespace from email + username at submit so
            // validators see the cleaned value and the UI reflects what we
            // forward to the upgrade endpoint. Password is left as typed.
            val trimmedEmail = _state.value.email.trim()
            val trimmedUsername = _state.value.username.trim()
            if (trimmedEmail != _state.value.email || trimmedUsername != _state.value.username) {
                _state.update {
                    it.copy(email = trimmedEmail, username = trimmedUsername)
                }
            }

            val usernameResult = usernameValidator.validate(trimmedUsername)
            val passwordResult = passwordValidator.validate(_state.value.password)
            val emailResult = emailValidator.validate(trimmedEmail)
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
            upgradeAccountUseCase(trimmedUsername, trimmedEmail, _state.value.password)
                .catchAndLog { e ->
                    onPasswordUpgradeError(e, trimmedEmail)
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            analytics.log(
                                AnalyticsEvent.AccountUpgraded(UPGRADE_METHOD_EMAIL)
                            )
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    stringProvider.get(SharedRes.strings.account_upgraded_successfully)
                                )
                            )
                            _uiEvent.send(UiEvent.NavigateUp)
                        }
                        is Result.Error -> onPasswordUpgradeError(result.exception, trimmedEmail)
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
                is GoogleSignInResult.Success -> upgradeWithGoogleToken(result.idToken)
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
                upgradeWithAppleCredential(credential)
            } else {
                showErrorSnackbar(
                    stringProvider.get(SharedRes.strings.apple_sign_in_failed)
                )
            }
        } finally {
            updateLoadingAuthProvider(null)
        }
    }

    private suspend fun upgradeWithAppleCredential(credential: AppleCredential) {
        upgradeWithAppleUseCase(credential.identityToken, credential.displayName)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> handleUpgradeSuccess(UPGRADE_METHOD_APPLE)
                    is Result.Error -> onUpgradeError(
                        result.exception,
                        SocialCredential.Apple(credential.identityToken, credential.displayName),
                    )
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
                upgradeWithVkUseCase(authCode)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> handleUpgradeSuccess(UPGRADE_METHOD_VK)
                            is Result.Error -> onUpgradeError(
                                result.exception,
                                SocialCredential.Vk(authCode),
                                fallbackMessage = stringProvider.get(SharedRes.strings.error_vk_sign_in),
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

    private suspend fun upgradeWithGoogleToken(token: String) {
        upgradeWithGoogleUseCase(token)
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { result ->
                when (result) {
                    is Result.Success -> handleUpgradeSuccess(UPGRADE_METHOD_GOOGLE)
                    is Result.Error -> onUpgradeError(result.exception, SocialCredential.Google(token))
                }
            }
    }

    /**
     * The e-mail already has an account. There is nothing to sign in *with*
     * here — the password typed was for a new account — so the offer is a
     * route: the credentials screen, pre-filled and in sign-in mode. A guest
     * cannot log out to reach it any other way. The login there clears the
     * guest's local cache on success, like every login does.
     */
    private suspend fun onPasswordUpgradeError(exception: Throwable, email: String) {
        if (exception !is AccountAlreadyExistsException) {
            showErrorSnackbar(exception.toUserMessage(stringProvider))
            return
        }
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(SharedRes.strings.account_already_exists_sign_in),
                action = SnackbarAction(
                    name = stringProvider.get(SharedRes.strings.existing_account_sign_in),
                    action = { openSignInFor(email) },
                ),
                duration = Duration.LONG,
            )
        )
    }

    /**
     * The link under the form. Needs an address to look up, so it validates
     * the e-mail field the same way submit does and leaves the error on the
     * field when it is missing — rather than sending the person through
     * onboarding, whose "continue as guest" would mint a second guest on top
     * of this one.
     */
    private fun signInInstead() {
        val email = _state.value.email.trim()
        val emailResult = emailValidator.validate(email)
        _state.update { it.copy(email = email, emailError = emailResult.errorMessage) }
        if (!emailResult.isValid) return
        openSignInFor(email)
    }

    private fun openSignInFor(email: String) {
        coroutineScope.launch {
            // Same handoff onboarding uses, so the screen knows which provider
            // the existing account uses and shows the matching sign-in.
            checkUserExistsUseCase(email)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> _uiEvent.send(
                            UiEvent.Navigate(
                                Credentials(email, result.data.exists, result.data.provider)
                            )
                        )
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
                    }
                }
        }
    }

    /**
     * The backend signs an empty guest in to an existing account by itself, so
     * reaching here with [AccountAlreadyExistsException] means this guest has
     * follows or subscriptions that would not carry over — ask first.
     */
    private fun onUpgradeError(
        exception: Throwable,
        credential: SocialCredential,
        fallbackMessage: String? = null,
    ) {
        if (exception is AccountAlreadyExistsException) {
            pendingCredential = credential
            _state.update { it.copy(existingAccountProvider = credential.provider) }
        } else {
            showErrorSnackbar(exception.toUserMessage(stringProvider) ?: fallbackMessage)
        }
    }

    private fun dismissExistingAccount() {
        pendingCredential = null
        _state.update { it.copy(existingAccountProvider = null) }
    }

    private fun signInToExistingAccount() {
        val credential = pendingCredential ?: return
        _state.update { it.copy(existingAccountProvider = null) }
        socialAuthJob?.cancel()
        socialAuthJob = coroutineScope.launch {
            updateLoadingAuthProvider(credential.provider)
            try {
                // The upgrade attempt spent the VK authorization code; the
                // sign-in needs a fresh one. Google and Apple tokens can be
                // presented again.
                val usable = when (credential) {
                    is SocialCredential.Vk -> vkAuthClient.getAuthCode()?.let { SocialCredential.Vk(it) }
                    else -> credential
                }
                if (usable == null) {
                    showErrorSnackbar(stringProvider.get(SharedRes.strings.vk_sign_in_failed))
                    return@launch
                }
                signInToExistingAccountUseCase(usable)
                    .catchAndLog { e ->
                        showErrorSnackbar(e.toUserMessage(stringProvider))
                    }
                    .collectLatest { result ->
                        when (result) {
                            is Result.Success -> {
                                analytics.log(AnalyticsEvent.ExistingAccountSignIn(credential.method))
                                snackbarController.sendEvent(
                                    SnackbarEvent(
                                        stringProvider.get(SharedRes.strings.signed_in_existing_account)
                                    )
                                )
                                navigateUp()
                            }
                            is Result.Error -> showErrorSnackbar(
                                result.exception.toUserMessage(stringProvider)
                            )
                        }
                    }
            } finally {
                pendingCredential = null
                updateLoadingAuthProvider(null)
            }
        }
    }

    private val SocialCredential.provider: AuthProvider
        get() = when (this) {
            is SocialCredential.Google -> AuthProvider.GOOGLE
            is SocialCredential.Apple -> AuthProvider.APPLE
            is SocialCredential.Vk -> AuthProvider.VK
        }

    private val SocialCredential.method: String
        get() = when (this) {
            is SocialCredential.Google -> UPGRADE_METHOD_GOOGLE
            is SocialCredential.Apple -> UPGRADE_METHOD_APPLE
            is SocialCredential.Vk -> UPGRADE_METHOD_VK
        }

    private suspend fun handleUpgradeSuccess(method: String) {
        analytics.log(AnalyticsEvent.AccountUpgraded(method))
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

    private companion object {
        const val UPGRADE_METHOD_EMAIL = "email"
        const val UPGRADE_METHOD_GOOGLE = "google"
        const val UPGRADE_METHOD_VK = "vk"
        const val UPGRADE_METHOD_APPLE = "apple"
    }

}
