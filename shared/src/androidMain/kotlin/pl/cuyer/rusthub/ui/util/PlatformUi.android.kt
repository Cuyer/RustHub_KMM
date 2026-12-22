package pl.cuyer.rusthub.ui.util

import android.app.Activity
import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.compose.BindEffect
import java.util.Locale
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.ui.theme.darkScheme
import pl.cuyer.rusthub.ui.theme.isDark
import pl.cuyer.rusthub.ui.theme.lightScheme

/**
 * "Remove animations" in Accessibility settings, which is exactly
 * `ANIMATOR_DURATION_SCALE == 0`.
 *
 * Observed rather than sampled once: the value used to be cached in a keyless
 * `remember`, so turning the setting on left every shimmer and transition in
 * the process running until the next cold start.
 *
 * The observer is process-wide, not per call site. This is read from
 * `Modifier.shimmer()`, which a single loading list applies to dozens of boxes -
 * registering and unregistering a ContentObserver for each of those would be a
 * far worse regression than the staleness it fixes. One registration serves
 * every reader, and since the setting is a property of the device rather than
 * of any screen, it is correct to outlive them all.
 */
@Composable
actual fun prefersReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return ReducedMotionMonitor.stateFor(resolver).value
}

/**
 * Single process-wide watcher of ANIMATOR_DURATION_SCALE.
 *
 * Deliberately never unregisters: there is exactly one observer for the life of
 * the process, so there is nothing to leak and no last-reader bookkeeping to get
 * wrong.
 */
private object ReducedMotionMonitor {
    private val state = mutableStateOf(false)
    private var registered = false

    @Synchronized
    fun stateFor(resolver: ContentResolver): State<Boolean> {
        if (!registered) {
            registered = true
            state.value = resolver.animationsDisabled()
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    state.value = resolver.animationsDisabled()
                }
            }
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer,
            )
        }
        return state
    }
}

private fun ContentResolver.animationsDisabled(): Boolean =
    Settings.Global.getFloat(this, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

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

actual val usesAppleBilling: Boolean = false

@Composable
actual fun rememberOssLicensesOpener(): (String) -> Boolean {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    return remember(ctx, scheme, typography) {
        { title ->
            runCatching {
                // Left alone, Google's screen wears the wallpaper's colours. It picks light or
                // dark, bar icons included, from the system rather than from the app's own
                // setting, so each mode gets a scheme that stays legible under those icons.
                OssLicensesMenuActivity.setTheme(
                    if (scheme.isDark) lightScheme else scheme,
                    if (scheme.isDark) scheme else darkScheme,
                    typography,
                )
                val intent = android.content.Intent(ctx, OssLicensesMenuActivity::class.java)
                    .putExtra("title", title)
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

@Composable
actual fun automationScreen(): String? =
    pl.cuyer.rusthub.util.AutomationFlags.screen(LocalContext.current)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
actual fun androidx.compose.ui.Modifier.exposeTestTagsAsResourceIds(): androidx.compose.ui.Modifier =
    this.then(
        androidx.compose.ui.Modifier.semantics {
            testTagsAsResourceId = true
        }
    )
