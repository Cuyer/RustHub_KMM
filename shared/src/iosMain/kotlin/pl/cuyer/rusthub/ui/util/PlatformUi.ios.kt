package pl.cuyer.rusthub.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import dev.icerock.moko.permissions.PermissionsController
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.util.getCurrentAppLanguage

@Composable
actual fun prefersReducedMotion(): Boolean =
    remember { UIAccessibilityIsReduceMotionEnabled() }

@Composable
actual fun rememberCurrentLanguage(): State<Language> =
    rememberUpdatedState(getCurrentAppLanguage())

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

@Composable
actual fun rememberOssLicensesOpener(): (String) -> Boolean = { false }

@Composable
actual fun isAutomatedRun(): Boolean = false

actual fun androidx.compose.ui.Modifier.exposeTestTagsAsResourceIds(): androidx.compose.ui.Modifier = this
