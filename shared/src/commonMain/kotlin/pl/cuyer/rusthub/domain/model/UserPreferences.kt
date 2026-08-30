package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class UserPreferences(
    val themeConfig: Theme = Theme.SYSTEM,
    val useDynamicColor: Boolean = false,
    val useSystemColors: Boolean = true,
    /** Opt-in; broadcasts are only sent to subscribers of the FCM topics. */
    val forceWipeReminders: Boolean = false,
    /** Server-reported free-plan ceilings; defaults until first fetch. */
    val limits: AppLimits = AppLimits(),
)
