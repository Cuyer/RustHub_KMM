package pl.cuyer.rusthub.presentation.features.server

import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.SetForceWipeRemindersUseCase
import pl.cuyer.rusthub.domain.usecase.SetWidgetPinOfferedUseCase
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.NotificationPermissionResult
import pl.cuyer.rusthub.util.WidgetPinRequester
import pl.cuyer.rusthub.util.resolveNotificationPermission

/**
 * The force-wipe reminder's on/off policy, and the widget that goes with it.
 *
 * The stored preference defaults to on, so "on" is really the OS notification
 * permission: without it the topic broadcast arrives and nothing is shown.
 * The bell on the countdown card and the Settings switch both go through here,
 * and [enable] / [disable] are the only places `force_wipe_reminder_changed` is
 * logged. The first-follow sheet never writes the preference - granting the
 * permission there is what arms it - and Settings' on-resume permission
 * reconcile writes it directly and unlogged, because that is the system
 * correcting the value rather than the user choosing it.
 */
class ForceWipeReminderCoordinator(
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
    private val setForceWipeRemindersUseCase: SetForceWipeRemindersUseCase,
    private val setWidgetPinOfferedUseCase: SetWidgetPinOfferedUseCase,
    private val permissionsController: PermissionsController,
    private val widgetPinRequester: WidgetPinRequester,
    private val analytics: AppAnalytics,
) {

    /** The preference as stored: whether this device wants the broadcast. */
    val preference: Flow<Boolean> = getUserPreferencesUseCase()
        .map { it.forceWipeReminders }
        .distinctUntilChanged()

    suspend fun isPermissionGranted(): Boolean =
        permissionsController.isPermissionGranted(Permission.REMOTE_NOTIFICATION)

    /** Whether a reminder would actually show: the preference AND the permission. */
    suspend fun isArmed(): Boolean =
        getUserPreferencesUseCase().first().forceWipeReminders && isPermissionGranted()

    /**
     * Turns the reminder on, asking the OS for the permission when it is still
     * undecided. A refusal is reported, never retried: the caller says what is
     * left to do and the user decides.
     */
    suspend fun enable(source: String): ForceWipeReminderOutcome {
        return when (permissionsController.resolveNotificationPermission()) {
            NotificationPermissionResult.GRANTED -> {
                setForceWipeRemindersUseCase(true)
                analytics.log(AnalyticsEvent.ForceWipeReminderChanged(enabled = true, source = source))
                ForceWipeReminderOutcome.Enabled
            }
            NotificationPermissionResult.DENIED_ALWAYS -> ForceWipeReminderOutcome.Blocked
            NotificationPermissionResult.DENIED -> ForceWipeReminderOutcome.Declined
        }
    }

    suspend fun disable(source: String) {
        setForceWipeRemindersUseCase(false)
        analytics.log(AnalyticsEvent.ForceWipeReminderChanged(enabled = false, source = source))
    }

    /** Only system settings can lift a permanent refusal; this opens them. */
    fun openSystemSettings() = permissionsController.openAppSettings()

    // ---- The home-screen widget ---------------------------------------------

    val isWidgetSupported: Boolean
        get() = widgetPinRequester.isSupported

    /**
     * Whether the one-time widget offer is still owed on this device. The
     * offer is made once, right after alerts come on, and never repeated;
     * Settings keeps a permanent row for anyone who wants it later.
     */
    suspend fun shouldOfferWidget(): Boolean =
        widgetPinRequester.isSupported && !getUserPreferencesUseCase().first().widgetPinOffered

    suspend fun markWidgetOffered() {
        setWidgetPinOfferedUseCase()
        analytics.log(AnalyticsEvent.WidgetPin(AnalyticsEvent.STEP_OFFERED))
    }

    fun requestWidgetPin() {
        if (widgetPinRequester.requestPin()) {
            analytics.log(AnalyticsEvent.WidgetPin(AnalyticsEvent.STEP_REQUESTED))
        }
    }
}

enum class ForceWipeReminderOutcome {
    Enabled,
    /** The OS prompt was refused this time. */
    Declined,
    /** Refused for good, or never askable again; only Settings can change it. */
    Blocked,
}
