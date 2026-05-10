package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import platform.UIKit.UIScreen
import platform.UIKit.UIUserInterfaceStyleDark

actual class SystemDarkThemeObserver {
    actual val isSystemDarkTheme: Flow<Boolean> =
        flowOf(UIScreen.mainScreen.traitCollection.userInterfaceStyle == UIUserInterfaceStyleDark)
}
