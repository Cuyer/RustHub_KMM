package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ConsoleServerDetailsAction {
    data object OnRetry : ConsoleServerDetailsAction
    data object OnRefresh : ConsoleServerDetailsAction
    data object OnToggleFollow : ConsoleServerDetailsAction
    data object OnAcceptWipeAlertPrompt : ConsoleServerDetailsAction
    data object OnDismissWipeAlertPrompt : ConsoleServerDetailsAction
    data object OnCopyName : ConsoleServerDetailsAction
    data object OnShare : ConsoleServerDetailsAction
    data class OnMonumentClick(val slug: String) : ConsoleServerDetailsAction
}
