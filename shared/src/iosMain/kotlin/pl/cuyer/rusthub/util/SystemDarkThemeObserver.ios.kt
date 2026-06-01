package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import platform.UIKit.UIScreen
import platform.UIKit.UIUserInterfaceStyle

actual class SystemDarkThemeObserver {
    actual val isSystemDarkTheme: Flow<Boolean> =
        flowOf(
            UIScreen.mainScreen.traitCollection.userInterfaceStyle ==
                UIUserInterfaceStyle.UIUserInterfaceStyleDark
        )
}
