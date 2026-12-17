package pl.cuyer.rusthub.domain.repository.user

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour

interface UserPreferencesRepository {
    /**
     * Stream of [UserPreferences]
     */
    val userPreferences: Flow<UserPreferences>
    /**
     * Sets the desired theme config.
     */
    suspend fun setThemeConfig(theme: Theme)

    /**
     * Sets the preferred dynamic color config.
     */
    suspend fun setDynamicColorPreference(useDynamicColor: Boolean)

    /**
     * Sets whether the app should follow system color scheme.
     */
    suspend fun setUseSystemColors(useSystemColors: Boolean)

    /**
     * Opts in or out of the monthly force-wipe broadcasts.
     */
    suspend fun setForceWipeReminders(enabled: Boolean)

    /** Caches the limits reported by `GET /config/limits`. */
    suspend fun setLimits(limits: AppLimits)

    /** Records that the first-follow wipe-alert sheet has been answered. */
    suspend fun setWipeAlertPromptShown()

    /** Records that the one-time widget offer has been made. */
    suspend fun setWidgetPinOffered()

    /** Keeps the last `GET /console/tabs` answer for the console list offline. */
    suspend fun setConsoleWipingSoon(available: Boolean)

    /** Keeps the Recommended gate for offline and the next launch. */
    suspend fun setConsoleRecommended(available: Boolean)

    /** Remembers which Base segment the tab opens on. */
    suspend fun setBaseSegment(segment: BaseSegment)

    /** Records that the planner's [tour] has been shown. */
    suspend fun setElectricityTourSeen(tour: ElectricityTour)
}
