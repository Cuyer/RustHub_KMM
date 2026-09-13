package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/**
 * Marks the first-follow "Get the wipe alert" sheet as answered, so it is
 * shown exactly once per install whichever way it was answered.
 */
class SetWipeAlertPromptShownUseCase(
    private val repository: UserPreferencesRepository,
) {
    suspend operator fun invoke() {
        repository.setWipeAlertPromptShown()
    }
}
