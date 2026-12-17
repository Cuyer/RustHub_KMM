package pl.cuyer.rusthub.data.local.user

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.ThemeProto
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour

class RustHubPreferencesDataSource(
    private val userPreferences: DataStore<UserPreferencesProto>
) {
    val preferences: Flow<UserPreferences> = userPreferences.data.map {
        UserPreferences(
            themeConfig = when (it.themeConfig) {
                ThemeProto.THEME_LIGHT -> Theme.LIGHT
                ThemeProto.THEME_DARK -> Theme.DARK
                else -> Theme.SYSTEM
            },
            useDynamicColor = it.useDynamicColor,
            useSystemColors = it.useSystemColors,
            forceWipeReminders = it.forceWipeReminders,
            limits = AppLimits(
                // 0 means never fetched; fall back to the compiled defaults.
                favourites = it.freeFavouritesLimit.takeIf { v -> v > 0 }
                    ?: FreeTierLimits.FAVOURITES,
                subscriptions = it.freeSubscriptionsLimit.takeIf { v -> v > 0 }
                    ?: FreeTierLimits.NOTIFICATIONS,
                raids = it.freeRaidsLimit.takeIf { v -> v > 0 } ?: FreeTierLimits.RAIDS,
            ),
            wipeAlertPromptShown = it.wipeAlertPromptShown,
            widgetPinOffered = it.widgetPinOffered,
            consoleWipingSoon = it.consoleWipingSoon,
            consoleRecommended = it.consoleRecommended,
            baseSegment = if (it.baseSegmentFarming) {
                BaseSegment.FARMING
            } else {
                BaseSegment.ELECTRICITY
            },
            electricityToursSeen = buildSet {
                if (it.electricityEditorTourSeen) add(ElectricityTour.EDITOR)
                if (it.electricitySimulationTourSeen) add(ElectricityTour.SIMULATION)
            },
        )
    }

    suspend fun setDynamicColorPreference(useDynamicColor: Boolean) {
        userPreferences.updateData {
            it.copy(useDynamicColor = useDynamicColor)
        }
    }

    suspend fun setTheme(theme: Theme) {
        userPreferences.updateData {
            it.copy(
                themeConfig = when (theme) {
                    Theme.SYSTEM -> ThemeProto.THEME_SYSTEM
                    Theme.LIGHT -> ThemeProto.THEME_LIGHT
                    Theme.DARK -> ThemeProto.THEME_DARK
                }
            )
        }
    }

    suspend fun setUseSystemColors(useSystemColors: Boolean) {
        userPreferences.updateData {
            it.copy(useSystemColors = useSystemColors)
        }
    }

    suspend fun setForceWipeReminders(enabled: Boolean) {
        userPreferences.updateData {
            it.copy(forceWipeReminders = enabled)
        }
    }

    suspend fun setWipeAlertPromptShown() {
        userPreferences.updateData {
            it.copy(wipeAlertPromptShown = true)
        }
    }

    suspend fun setWidgetPinOffered() {
        userPreferences.updateData {
            it.copy(widgetPinOffered = true)
        }
    }

    suspend fun setConsoleWipingSoon(available: Boolean) {
        userPreferences.updateData {
            it.copy(consoleWipingSoon = available)
        }
    }

    suspend fun setConsoleRecommended(available: Boolean) {
        userPreferences.updateData {
            it.copy(consoleRecommended = available)
        }
    }

    suspend fun setBaseSegment(segment: BaseSegment) {
        userPreferences.updateData {
            it.copy(baseSegmentFarming = segment == BaseSegment.FARMING)
        }
    }

    suspend fun setElectricityTourSeen(tour: ElectricityTour) {
        userPreferences.updateData {
            when (tour) {
                ElectricityTour.EDITOR -> it.copy(electricityEditorTourSeen = true)
                ElectricityTour.SIMULATION -> it.copy(electricitySimulationTourSeen = true)
            }
        }
    }

    suspend fun setLimits(limits: AppLimits) {
        userPreferences.updateData {
            it.copy(
                freeFavouritesLimit = limits.favourites,
                freeSubscriptionsLimit = limits.subscriptions,
                freeRaidsLimit = limits.raids,
            )
        }
    }
}
