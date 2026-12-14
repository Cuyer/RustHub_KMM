package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/** The Base segment the tab opens on: Electricity until the player picks Farming. */
class ObserveBaseSegmentUseCase(private val repository: UserPreferencesRepository) {
    operator fun invoke(): Flow<BaseSegment> =
        repository.userPreferences.map { it.baseSegment }.distinctUntilChanged()
}
