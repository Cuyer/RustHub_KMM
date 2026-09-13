package pl.cuyer.rusthub.util

/**
 * Pins the force-wipe countdown widget to the launcher's home screen.
 *
 * Android launchers accept a pin request and show their own confirmation;
 * iOS has no widget target, so it reports unsupported and every offer that
 * depends on this stays hidden there.
 */
interface WidgetPinRequester {
    /** Whether this device and launcher can take a pin request at all. */
    val isSupported: Boolean

    /** Asks the launcher to pin the widget. True when the launcher took the request. */
    fun requestPin(): Boolean
}

object NoOpWidgetPinRequester : WidgetPinRequester {
    override val isSupported: Boolean = false
    override fun requestPin(): Boolean = false
}
