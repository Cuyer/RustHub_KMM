package pl.cuyer.rusthub.ui

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * The single UIViewController the Swift host embeds. Everything visible is
 * Kotlin/Compose from here down.
 */
fun RustHubRootViewController(): UIViewController = ComposeUIViewController {
    RustHubRoot()
}
