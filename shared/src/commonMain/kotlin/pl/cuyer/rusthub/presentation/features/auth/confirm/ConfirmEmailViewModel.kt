package pl.cuyer.rusthub.presentation.features.auth.confirm

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.confirmation_email_sent
import pl.cuyer.rusthub.email_not_confirmed_yet
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.usecase.CheckEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ResendConfirmationUseCase
import pl.cuyer.rusthub.domain.usecase.SetEmailConfirmedUseCase
import pl.cuyer.rusthub.presentation.navigation.AppDestination
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.toUserMessage

class ConfirmEmailViewModel(
    private val checkEmailConfirmedUseCase: CheckEmailConfirmedUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val resendConfirmationUseCase: ResendConfirmationUseCase,
    private val snackbarController: SnackbarController,
    private val setEmailConfirmedUseCase: SetEmailConfirmedUseCase,
    private val stringProvider: StringProvider,
    private val source: AppDestination? = null,
) : BaseViewModel() {
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ConfirmEmailState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var confirmJob: Job? = null
    private var resendJob: Job? = null
    private var cooldownJob: Job? = null

    init {
        observeUser()
    }

    private companion object {
        /**
         * Must match the backend's `AuthService.RESEND_TIMEOUT`, which is the only
         * thing actually enforcing this.
         *
         * It used to be 60s "so the UX feels responsive", on the reasoning that the
         * server would surface an error for anyone who beat the limit. That made the
         * failure the normal case rather than an edge case: the button re-enabled
         * four minutes early, so every tap in that window drew an error snackbar on
         * a control the app had just presented as ready.
         *
         * The server now also sends `Retry-After` on its 429, so this number is a
         * fallback rather than the only source of truth - but until the error path
         * reads that header, keep the two in sync.
         */
        const val RESEND_COOLDOWN_SECONDS = 300
    }

    fun onAction(action: ConfirmEmailAction) {
        when (action) {
            ConfirmEmailAction.OnConfirm -> confirm()
            ConfirmEmailAction.OnResend -> resend()
            ConfirmEmailAction.OnBack -> navigateBack()
        }
    }

    private fun observeUser() {
        getUserUseCase()
            .distinctUntilChanged()
            .onEach { user ->
                _state.update { it.copy(email = user?.email ?: "", provider = user?.provider) }
            }
            .launchIn(coroutineScope)
    }

    private fun confirm() {
        confirmJob?.cancel()
        confirmJob = coroutineScope.launch {
            updateConfirmLoading(true)
            checkEmailConfirmedUseCase()
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            if (result.data.emailConfirmed) {
                                setEmailConfirmedUseCase(true)
                                if (source != null) {
                                    _uiEvent.send(UiEvent.NavigateUp)
                                } else {
                                    _uiEvent.send(UiEvent.Navigate(ServerList))
                                }
                            } else {
                                showErrorSnackbar(
                                    stringProvider.get(SharedRes.strings.email_not_confirmed_yet)
                                )
                            }
                        }
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
                    }
                }
            updateConfirmLoading(false)
        }
    }

    private fun resend() {
        // Ignore taps while a request is in flight or the cooldown is active.
        // The state guard is the single source of truth — the UI also disables
        // the button, but this prevents races (e.g. action dispatched right
        // before the disabled flag propagates).
        if (!_state.value.canResend) return
        resendJob?.cancel()
        resendJob = coroutineScope.launch {
            updateResendLoading(true)
            resendConfirmationUseCase()
                .catchAndLog { e -> showErrorSnackbar(e.toUserMessage(stringProvider)) }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    stringProvider.get(SharedRes.strings.confirmation_email_sent)
                                )
                            )
                            startResendCooldown()
                        }
                        is Result.Error -> showErrorSnackbar(result.exception.toUserMessage(stringProvider))
                    }
                }
            updateResendLoading(false)
        }
    }

    /**
     * Starts a 1-second-tick countdown from [RESEND_COOLDOWN_SECONDS] down to 0.
     * Lives on the ViewModel's `coroutineScope` (viewModelScope on Android), so
     * it survives configuration changes and continues ticking through them.
     */
    private fun startResendCooldown() {
        cooldownJob?.cancel()
        cooldownJob = coroutineScope.launch {
            _state.update { it.copy(resendCooldownSeconds = RESEND_COOLDOWN_SECONDS) }
            while (_state.value.resendCooldownSeconds > 0) {
                delay(1_000L)
                _state.update { it.copy(resendCooldownSeconds = (it.resendCooldownSeconds - 1).coerceAtLeast(0)) }
            }
        }
    }


    private fun handleError(throwable: Throwable): String? {
        return throwable.toUserMessage(stringProvider)
    }

    private fun updateConfirmLoading(isLoading: Boolean) {
        _state.update { it.copy(isLoading = isLoading) }
    }

    private fun updateResendLoading(isLoading: Boolean) {
        _state.update { it.copy(resendLoading = isLoading) }
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(SnackbarEvent(message = message))
    }

    private fun navigateBack() {
        coroutineScope.launch {
            if (source == null) {
                _uiEvent.send(UiEvent.Navigate(Onboarding))
            } else {
                _uiEvent.send(UiEvent.NavigateUp)
            }
        }
    }
}
