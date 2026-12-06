package pl.cuyer.rusthub.domain.model

/**
 * The details target for a console wipe push, shared by the Android service and the iOS
 * tap handler. A missing or blank D11 hashId still alerts; the tap then just opens the app.
 */
fun consoleServerDeepLink(consoleServerId: String?, name: String?): NotificationDeepLink.ConsoleServer? =
    consoleServerId?.takeIf { it.isNotBlank() }?.let { NotificationDeepLink.ConsoleServer(it, name) }

/**
 * Hours for the force-wipe plural, from the v2 broadcast's `minutes`. Only the two windows
 * the backend sends map; anything else keeps the old language-neutral body.
 */
fun forceWipeReminderHours(minutes: Int?): Int? = when (minutes) {
    1440 -> 24
    60 -> 1
    else -> null
}
