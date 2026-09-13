package pl.cuyer.rusthub.util

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Immutable
import androidx.appcompat.app.AppCompatDelegate
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import androidx.core.os.LocaleListCompat
import java.util.Locale

@Immutable
actual class StringProvider(private val context: Context) {
    actual fun get(res: StringResource, vararg args: Any): String {
        val localizedContext = localizedContext()
        return if (args.isEmpty()) {
            res.getString(localizedContext)
        } else {
            localizedContext.getString(res.resourceId, *args)
        }
    }

    actual fun getPlural(res: PluralsResource, quantity: Int, vararg args: Any): String =
        localizedContext().resources.getQuantityString(res.resourceId, quantity, *args)

    private fun localizedContext(): Context {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (appLocales.isEmpty) {
            return context
        }
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(appLocales.toLocaleList())
        return context.createConfigurationContext(configuration)
    }
}

private fun LocaleListCompat.toLocaleList(): android.os.LocaleList {
    val locales = (0 until size())
        .mapNotNull(::get)
        .ifEmpty { listOf(Locale.getDefault()) }
        .toTypedArray()
    return android.os.LocaleList(*locales)
}
