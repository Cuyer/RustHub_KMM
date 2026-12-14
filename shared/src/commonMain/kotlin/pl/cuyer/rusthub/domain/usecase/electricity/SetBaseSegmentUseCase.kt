package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/** Remembers the Base segment the player switched to. */
class SetBaseSegmentUseCase(private val repository: UserPreferencesRepository) {
    suspend operator fun invoke(segment: BaseSegment) {
        repository.setBaseSegment(segment)
    }
}
