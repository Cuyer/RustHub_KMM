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
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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

actual val supportsDynamicColor: Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

@Composable
actual fun platformUses24HourClock(): Boolean =
    android.text.format.DateFormat.is24HourFormat(LocalContext.current)

@Composable
actual fun rememberScreenHeightDp(): androidx.compose.ui.unit.Dp =
    LocalConfiguration.current.screenHeightDp.dp

actual fun platformPackageName(): String = "pl.cuyer.rusthub.android"

actual val adInspectorAvailable: Boolean = true
actual fun openAdInspector() {
    com.google.android.libraries.ads.mobile.sdk.MobileAds.openAdInspector { error ->
        if (error != null) {
            android.util.Log.d("AdInspector", "Failed to open Ad Inspector: $error")
        }
    }
}

@Composable
actual fun ReportFirstDrawWhen(predicate: () -> Boolean) {
    androidx.activity.compose.ReportDrawnWhen(predicate)
}

@Composable
actual fun platformVersionCode(): Long {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
        }.getOrDefault(0L)
    }
}

actual val ossLicensesAvailable: Boolean = true

@Composable
actual fun rememberOssLicensesOpener(): (String) -> Boolean {
    val ctx = LocalContext.current
    return remember(ctx) {
        { title ->
            runCatching {
                val intent = android.content.Intent(
                    ctx,
                    com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity::class.java,
                ).putExtra("title", title)
                if (intent.resolveActivity(ctx.packageManager) == null) {
                    false
                } else {
                    ctx.startActivity(intent)
                    true
                }
            }.getOrElse {
                pl.cuyer.rusthub.util.CrashReporter.recordException(it)
                false
            }
        }
    }
}

@Composable
actual fun isAutomatedRun(): Boolean =
    pl.cuyer.rusthub.util.AutomationFlags.isAutomatedRun(LocalContext.current)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
actual fun androidx.compose.ui.Modifier.exposeTestTagsAsResourceIds(): androidx.compose.ui.Modifier =
    this.then(
        androidx.compose.ui.Modifier.semantics {
            testTagsAsResourceId = true
        }
    )
