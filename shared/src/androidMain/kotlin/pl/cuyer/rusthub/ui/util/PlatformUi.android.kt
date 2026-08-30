package pl.cuyer.rusthub.ui.util

import android.app.Activity
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import java.util.Locale
import pl.cuyer.rusthub.domain.model.Language

@Composable
actual fun prefersReducedMotion(): Boolean {
    val context = LocalContext.current
    val animatorScale = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    return animatorScale == 0f
}

@Composable
actual fun rememberCurrentLanguage(): State<Language> {
    val configuration = LocalConfiguration.current // recomposes on locale changes
    val language = remember(configuration) {
        val locale = runCatching {
            AppCompatDelegate.getApplicationLocales().takeIf { !it.isEmpty }?.get(0)
        }.getOrNull()
        (locale ?: Locale.getDefault()).language.toLanguage()
    }
    return rememberUpdatedState(language)
}

@Composable
actual fun PermissionsBindEffect(controller: PermissionsController) {
    BindEffect(controller)
}

@Composable
actual fun rememberPlatformActivity(): Any = LocalActivity.current as Activity
