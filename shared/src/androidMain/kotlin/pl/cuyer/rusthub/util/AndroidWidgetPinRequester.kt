package pl.cuyer.rusthub.util

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * Pin request for the app's Glance widget.
 *
 * The provider is looked up by package rather than named, because the
 * receiver class lives in the Android host module and this module must not
 * depend on it. The app ships exactly one widget provider, so the first
 * installed provider for the package is the countdown.
 */
class AndroidWidgetPinRequester(private val context: Context) : WidgetPinRequester {

    private val manager: AppWidgetManager?
        get() = AppWidgetManager.getInstance(context)

    override val isSupported: Boolean
        get() = manager?.isRequestPinAppWidgetSupported == true && provider() != null

    override fun requestPin(): Boolean {
        val provider = provider() ?: return false
        return runCatching { manager?.requestPinAppWidget(provider, null, null) == true }
            .getOrDefault(false)
    }

    private fun provider(): ComponentName? = manager
        ?.getInstalledProvidersForPackage(context.packageName, null)
        ?.firstOrNull()
        ?.provider
}
