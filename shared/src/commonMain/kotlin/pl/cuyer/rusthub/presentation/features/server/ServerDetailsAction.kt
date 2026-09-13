package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ServerDetailsAction {
    @Immutable
    data class OnSaveToClipboard(val ipAddress: String) : ServerDetailsAction
    @Immutable
    data object OnToggleFavourite : ServerDetailsAction

    /**
     * The merged bookmark-and-alert control.
     *
     * Favouriting used to notify nobody and the wipe alert was a second,
     * separate opt-in; of everyone who ever favourited a server only a
     * fourteenth also armed the alert, and always for the same servers. One
     * control now means both.
     */
    @Immutable
    data object OnToggleFollow : ServerDetailsAction
    @Immutable
    data object OnDismissSubscriptionDialog : ServerDetailsAction

    /** "Allow notifications" on the first-follow sheet. */
    @Immutable
    data object OnAcceptWipeAlertPrompt : ServerDetailsAction

    /** "Not now" on the first-follow sheet, or the sheet swiped away. */
    @Immutable
    data object OnDismissWipeAlertPrompt : ServerDetailsAction
    @Immutable
    data object OnShare : ServerDetailsAction
    @Immutable
    data object OnShowMap : ServerDetailsAction
    @Immutable
    data object OnDismissMap : ServerDetailsAction

    /** Retry after the details could not be loaded. */
    @Immutable
    data object OnRefresh : ServerDetailsAction
}