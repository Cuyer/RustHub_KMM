package pl.cuyer.rusthub.presentation.features.auth.delete

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.account_deleted_successfully
import pl.cuyer.rusthub.correct_errors_try_again
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.model.requiresPasswordToDelete
import pl.cuyer.rusthub.domain.usecase.DeleteAccountUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.validator.PasswordValidator

class DeleteAccountViewModel(
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val snackbarController: SnackbarController,
    private val passwordValidator: PasswordValidator,
    private val getUserUseCase: GetUserUseCase,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
    private val stringProvider: StringProvider,
    private val userEventController: UserEventController,
) : BaseViewModel() {
    private val _state = MutableStateFlow(DeleteAccountState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    var deleteJob: Job? = null
    private var observeUserJob: Job? = null

    init {
        observeUser()
        observeSubscription()
    }

    fun onAction(action: DeleteAccountAction) {
        when (action) {
            DeleteAccountAction.OnDelete -> onDeletePressed()
            DeleteAccountAction.OnConfirmDelete -> delete()
            DeleteAccountAction.OnDismissDialog -> _state.update { it.copy(showSubscriptionDialog = false) }
            is DeleteAccountAction.OnPasswordChange -> updatePassword(action.password)
        }
    }

    private fun updatePassword(password: String) {
        _state.update { it.copy(password = password, passwordError = null) }
    }

    private fun onDeletePressed() {
        if (_state.value.hasSubscription) {
            _state.update { it.copy(showSubscriptionDialog = true) }
        } else {
            delete()
        }
    }

    private fun observeUser() {
        observeUserJob?.cancel()
        observeUserJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { user ->
                if (_state.value.isLoading) return@onEach
                _state.update { it.copy(provider = user?.provider) }
            }
            .launchIn(coroutineScope)
    }

    private fun observeSubscription() {
        getActiveSubscriptionUseCase()
            .onEach { result ->
                val plan = (result as? Result.Success)?.data?.plan
                _state.update {
                    it.copy(
                        hasSubscription = plan != null,
                        hasAutoRenewingPlan = plan != null && plan != SubscriptionPlan.LIFETIME,
                    )
                }
            }
            .launchIn(coroutineScope)
    }

    private fun delete() {
        deleteJob?.cancel()
        deleteJob = coroutineScope.launch {
            // Anonymous accounts have an empty password hash they never chose, so
            // they take the same no-password path as social ones.
            val password = if (_state.value.provider?.requiresPasswordToDelete != true) {
                ""
            } else {
                val password = _state.value.password
                val passwordResult = passwordValidator.validate(password)
                _state.update {
                    it.copy(
                        passwordError = passwordResult.errorMessage
                    )
                }
                if (!passwordResult.isValid) {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = stringProvider.get(SharedRes.strings.correct_errors_try_again)
                        )
                    )
                    return@launch
                }
                password
            }
            updateLoading(true)
            deleteAccountUseCase(password)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = stringProvider.get(SharedRes.strings.account_deleted_successfully)
                                )
                            )
                            userEventController.sendEvent(UserEvent.LoggedOut)
                        }
                        is Result.Error -> showErrorSnackbar(
                            result.exception.toUserMessage(stringProvider)
                        )
                    }
                }
            updateLoading(false)
        }
    }

    private fun updateLoading(isLoading: Boolean) {
        _state.update { it.copy(isLoading = isLoading) }
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(SnackbarEvent(message = message))
    }
}
