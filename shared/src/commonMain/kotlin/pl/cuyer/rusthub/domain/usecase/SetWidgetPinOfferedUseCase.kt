package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/**
 * Marks the one-time force-wipe widget offer as made. Taken or declined, the
 * offer is not repeated; Settings keeps a permanent way to add the widget.
 */
class SetWidgetPinOfferedUseCase(
    private val repository: UserPreferencesRepository,
) {
    suspend operator fun invoke() {
        repository.setWidgetPinOffered()
    }
}
