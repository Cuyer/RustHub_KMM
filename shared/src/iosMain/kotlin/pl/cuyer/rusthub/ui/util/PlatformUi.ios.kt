package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.icerock.moko.permissions.PermissionsController
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.util.IosAppLanguage

/**
 * Settings > Accessibility > Motion > Reduce Motion.
 *
 * Observed rather than sampled once: the value used to be cached in a keyless
 * `remember`, so toggling the switch left every shimmer and transition in the
 * running app animating until the next cold start.
 *
 * The observer is process-wide, not per call site. This is read from
 * `Modifier.shimmer()`, which a single loading list applies to dozens of boxes -
 * adding and removing an NSNotificationCenter observer for each would be a worse
 * regression than the staleness it fixes.
 */
@Composable
actual fun prefersReducedMotion(): Boolean = ReducedMotionMonitor.state().value

/**
 * Single process-wide watcher of the Reduce Motion setting.
 *
 * Deliberately never removes the observer: there is exactly one for the life of
 * the process, so there is nothing to leak and no last-reader bookkeeping.
 */
private object ReducedMotionMonitor {
    private val backing = mutableStateOf(false)
    private var registered = false

    fun state(): State<Boolean> {
        if (!registered) {
            registered = true
            backing.value = UIAccessibilityIsReduceMotionEnabled()
            NSNotificationCenter.defaultCenter.addObserverForName(
                name = UIAccessibilityReduceMotionStatusDidChangeNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) {
                backing.value = UIAccessibilityIsReduceMotionEnabled()
            }
        }
        return backing
    }
}

/**
 * The holder is the source of truth, not NSUserDefaults.
 *
 * This used to be `rememberUpdatedState(getCurrentAppLanguage())`, which re-reads
 * the defaults on every recomposition but can never trigger one - so a language
 * switch updated nothing on screen and `ObserveAppLanguage` never fired. Android
 * gets its trigger from `LocalConfiguration`; iOS has none, so `updateAppLanguage`
 * publishes into `IosAppLanguage` and this reads it.
 */
@Composable
actual fun rememberCurrentLanguage(): State<Language> = IosAppLanguage.state

@Composable
actual fun PermissionsBindEffect(controller: PermissionsController) {
    // IosPermissionsController talks to UNUserNotificationCenter directly;
    // nothing to bind.
}

@Composable
actual fun rememberPlatformActivity(): Any = remember {
    UIApplication.sharedApplication.keyWindow?.rootViewController
        ?: UIViewController()
}

actual val supportsDynamicColor: Boolean = false

@Composable
actual fun platformUses24HourClock(): Boolean = remember {
    val fmt = platform.Foundation.NSDateFormatter.dateFormatFromTemplate(
        "j", 0u, null
    )
    fmt?.contains("a") != true
}

@Composable
actual fun rememberScreenHeightDp(): androidx.compose.ui.unit.Dp {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val container = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    return with(density) { container.height.toDp() }
}

actual fun platformPackageName(): String = "pl.cuyer.rusthub.ios"

actual val adInspectorAvailable: Boolean = false
actual fun openAdInspector() = Unit

@Composable
actual fun ReportFirstDrawWhen(predicate: () -> Boolean) = Unit

@Composable
actual fun platformVersionCode(): Long = remember {
    (platform.Foundation.NSBundle.mainBundle
        .objectForInfoDictionaryKey("CFBundleVersion") as? String)
        ?.toLongOrNull() ?: 0L
}

actual val ossLicensesAvailable: Boolean = false

actual val usesAppleBilling: Boolean = true

@Composable
actual fun rememberOssLicensesOpener(): (String) -> Boolean = { false }

@Composable
actual fun isAutomatedRun(): Boolean = pl.cuyer.rusthub.util.AutomationFlags.isAutomatedRun()

@Composable
actual fun automationScreen(): String? = pl.cuyer.rusthub.util.AutomationFlags.screen()

actual fun androidx.compose.ui.Modifier.exposeTestTagsAsResourceIds(): androidx.compose.ui.Modifier = this
