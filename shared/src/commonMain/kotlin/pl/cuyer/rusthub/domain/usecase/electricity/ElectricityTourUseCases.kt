package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/** The guided tours this install has already shown. */
class ObserveElectricityToursSeenUseCase(private val repository: UserPreferencesRepository) {
    operator fun invoke(): Flow<Set<ElectricityTour>> =
        repository.userPreferences.map { it.electricityToursSeen }.distinctUntilChanged()
}

/** Remembers that a guided tour was shown, so it does not start on its own again. */
class SetElectricityTourSeenUseCase(private val repository: UserPreferencesRepository) {
    suspend operator fun invoke(tour: ElectricityTour) {
        repository.setElectricityTourSeen(tour)
    }
}
