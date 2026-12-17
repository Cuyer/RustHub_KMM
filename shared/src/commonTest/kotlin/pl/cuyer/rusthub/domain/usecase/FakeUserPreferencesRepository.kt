package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository

/** Preferences held in memory, as the DataStore-backed repository would store them. */
internal class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {
    val state = MutableStateFlow(initial)
    override val userPreferences: Flow<UserPreferences> = state

    override suspend fun setThemeConfig(theme: Theme) = state.update { it.copy(themeConfig = theme) }
    override suspend fun setDynamicColorPreference(useDynamicColor: Boolean) =
        state.update { it.copy(useDynamicColor = useDynamicColor) }
    override suspend fun setUseSystemColors(useSystemColors: Boolean) =
        state.update { it.copy(useSystemColors = useSystemColors) }
    override suspend fun setForceWipeReminders(enabled: Boolean) =
        state.update { it.copy(forceWipeReminders = enabled) }
    override suspend fun setLimits(limits: AppLimits) = state.update { it.copy(limits = limits) }
    override suspend fun setWipeAlertPromptShown() = state.update { it.copy(wipeAlertPromptShown = true) }
    override suspend fun setWidgetPinOffered() = state.update { it.copy(widgetPinOffered = true) }
    override suspend fun setConsoleWipingSoon(available: Boolean) =
        state.update { it.copy(consoleWipingSoon = available) }
    override suspend fun setConsoleRecommended(available: Boolean) =
        state.update { it.copy(consoleRecommended = available) }
    override suspend fun setBaseSegment(segment: BaseSegment) =
        state.update { it.copy(baseSegment = segment) }
    override suspend fun setElectricityTourSeen(tour: ElectricityTour) =
        state.update { it.copy(electricityToursSeen = it.electricityToursSeen + tour) }
}
