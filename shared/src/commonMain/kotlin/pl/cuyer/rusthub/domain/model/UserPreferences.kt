package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour

@Immutable
data class UserPreferences(
    val themeConfig: Theme = Theme.SYSTEM,
    val useDynamicColor: Boolean = false,
    val useSystemColors: Boolean = true,
    /**
     * On by default in the stored proto; broadcasts are only sent to
     * subscribers of the FCM topics, and showing one still needs the OS
     * notification permission, which the app asks for at the first follow.
     */
    val forceWipeReminders: Boolean = false,
    /** Server-reported free-plan ceilings; defaults until first fetch. */
    val limits: AppLimits = AppLimits(),
    /** The first-follow "Get the wipe alert" sheet has been answered. */
    val wipeAlertPromptShown: Boolean = false,
    /** The one-time force-wipe widget offer has been made. */
    val widgetPinOffered: Boolean = false,
    /** The backend's last word on the console Wiping soon segment, kept for offline use. */
    val consoleWipingSoon: Boolean = false,
    /** The backend's last word on whether enough servers support Recommended. */
    val consoleRecommended: Boolean = false,
    /** The Base segment chosen last, which the tab opens on. */
    val baseSegment: BaseSegment = BaseSegment.ELECTRICITY,
    /** The planner's guided tours already shown on this install. */
    val electricityToursSeen: Set<ElectricityTour> = emptySet(),
)
