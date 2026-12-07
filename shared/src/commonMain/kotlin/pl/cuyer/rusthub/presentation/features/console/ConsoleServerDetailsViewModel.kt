package pl.cuyer.rusthub.presentation.features.console

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.copy_name
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.usecase.GetConsoleServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetMonumentDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.RecordConsoleJoinIntentUseCase
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.saved_to_clipboard
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.util.toUserMessage

/**
 * One console server, loaded by D11 hashId: the cached row first, then the network's answer,
 * as PC details are. Follow follows the console list's policy (optimistic heart, one request
 * in flight, the one-time alert prompt) through the same [ConsoleFollowCoordinator]. Share
 * and copy carry the name: D11 publishes no address.
 */
class ConsoleServerDetailsViewModel(
    private val hashId: String,
    serverName: String,
    private val getConsoleServerDetailsUseCase: GetConsoleServerDetailsUseCase,
    private val getMonumentDetailsUseCase: GetMonumentDetailsUseCase,
    private val recordConsoleJoinIntentUseCase: RecordConsoleJoinIntentUseCase,
    private val consoleFollowCoordinator: ConsoleFollowCoordinator,
    private val clipboardHandler: ClipboardHandler,
    private val shareHandler: ShareHandler,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val connectivityObserver: ConnectivityObserver,
) : BaseViewModel() {
    private val _state = MutableStateFlow(ConsoleServerDetailsState(hashId = hashId, serverName = serverName))
    val state: StateFlow<ConsoleServerDetailsState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        observeConnectivity()
        load(refresh = false)
    }

    fun onAction(action: ConsoleServerDetailsAction) {
        when (action) {
            ConsoleServerDetailsAction.OnRetry -> load(refresh = false)
            ConsoleServerDetailsAction.OnRefresh -> refresh()
            ConsoleServerDetailsAction.OnToggleFollow -> toggleFollow()
            ConsoleServerDetailsAction.OnAcceptWipeAlertPrompt -> acceptWipeAlertPrompt()
            ConsoleServerDetailsAction.OnDismissWipeAlertPrompt -> dismissWipeAlertPrompt()
            ConsoleServerDetailsAction.OnCopyName -> copyName()
            ConsoleServerDetailsAction.OnShare -> shareHandler.share(displayName())
            is ConsoleServerDetailsAction.OnMonumentClick ->
                coroutineScope.launch { _uiEvent.send(UiEvent.Navigate(MonumentDetails(action.slug))) }
        }
    }

    private fun observeConnectivity() {
        coroutineScope.launch {
            connectivityObserver.isConnected.collect { connected ->
                _state.update { it.copy(isConnected = connected) }
            }
        }
    }

    /** A pull over a page on screen; with nothing on screen it is the same as a retry. */
    private fun refresh() {
        if (_state.value.isRefreshing) return
        load(refresh = _state.value.server != null)
    }

    private fun load(refresh: Boolean) {
        loadJob?.cancel()
        _state.update {
            if (refresh) {
                it.copy(isRefreshing = true)
            } else {
                it.copy(isLoading = true, hasError = false, isUnavailable = false, isRefreshing = false)
            }
        }
        loadJob = coroutineScope.launch {
            try {
                getConsoleServerDetailsUseCase(hashId).collect { result ->
                    when (result) {
                        is Result.Success -> {
                            _state.update {
                                it.copy(
                                    server = result.data,
                                    serverName = result.data.name,
                                    isLoading = false,
                                    hasError = false,
                                    isUnavailable = false,
                                )
                            }
                            resolveMonumentNames(result.data)
                        }
                        is Result.Error -> onLoadError(result.exception, refresh)
                    }
                }
            } finally {
                if (refresh) _state.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun onLoadError(exception: Throwable, refresh: Boolean) {
        when {
            // A 404 means D11 dropped the server and nobody kept it: it is gone, not
            // failing, so even a page already on screen gives way to the unavailable state.
            exception is NotFoundException -> _state.update {
                it.copy(server = null, isLoading = false, isUnavailable = true, hasError = false)
            }
            // Anything else may pass. A page on screen (the cached row) stays up; only a
            // pull the reader asked for says it failed.
            _state.value.server != null -> {
                _state.update { it.copy(isLoading = false) }
                if (refresh) {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = exception.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.error_oops),
                            duration = Duration.SHORT,
                        ),
                    )
                }
            }
            else -> _state.update { it.copy(isLoading = false, hasError = true) }
        }
    }

    /**
     * D11 sends slugs only. The app's monument cache holds the translated names; a slug the
     * cache lacks (cache not synced yet, or a monument the app has no page for) still reads
     * as a name rather than as an id.
     */
    private suspend fun resolveMonumentNames(server: ConsoleServer) {
        val language = getCurrentAppLanguage()
        val names = server.monuments.associate { monument ->
            val cached = runCatching { getMonumentDetailsUseCase(monument.slug, language).first()?.name }
                .getOrNull()
            monument.slug to (cached?.takeIf { it.isNotBlank() } ?: slugToName(monument.slug))
        }
        _state.update { it.copy(monumentNames = names) }
    }

    private fun toggleFollow() {
        val current = _state.value
        if (current.isFollowInProgress || current.server == null) return
        val previousOverride = current.followOverride
        val isFollowing = current.isFollowing
        _state.update { it.copy(followOverride = !isFollowing, isFollowInProgress = true) }
        coroutineScope.launch {
            val outcome = consoleFollowCoordinator.toggleFollow(
                ConsoleFollowRequest(hashId = hashId, serverName = displayName(), isFollowing = isFollowing),
            )
            _state.update {
                it.copy(
                    followOverride = if (outcome.changed) !isFollowing else previousOverride,
                    isFollowInProgress = false,
                    wipeAlertPrompt = outcome.wipeAlertPrompt,
                )
            }
            if (outcome.limitReached) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.favourite_limit_reached),
                        duration = Duration.SHORT,
                    ),
                )
            }
        }
    }

    private fun acceptWipeAlertPrompt() {
        val prompt = _state.value.wipeAlertPrompt ?: return
        _state.update { it.copy(wipeAlertPrompt = null) }
        coroutineScope.launch { consoleFollowCoordinator.acceptWipeAlertPrompt(prompt) }
    }

    private fun dismissWipeAlertPrompt() {
        _state.update { it.copy(wipeAlertPrompt = null) }
        coroutineScope.launch { consoleFollowCoordinator.dismissWipeAlertPrompt() }
    }

    private fun copyName() {
        val name = displayName()
        clipboardHandler.copyToClipboard(stringProvider.get(SharedRes.strings.copy_name), name)
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(SharedRes.strings.saved_to_clipboard, name),
                    duration = Duration.SHORT,
                ),
            )
        }
        if (_state.value.isConnected) {
            coroutineScope.launch { recordConsoleJoinIntentUseCase(hashId).collect { } }
        }
    }

    private fun displayName(): String = _state.value.server?.name ?: _state.value.serverName
}

internal fun slugToName(slug: String): String =
    slug.split('-', '_').filter { it.isNotBlank() }.joinToString(" ") { part ->
        part.replaceFirstChar { it.uppercaseChar() }
    }
