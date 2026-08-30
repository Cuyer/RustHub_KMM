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
