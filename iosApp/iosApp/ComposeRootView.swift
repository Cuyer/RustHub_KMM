import SwiftUI
import UIKit
import shared

/// Hosts the Compose Multiplatform root. The whole app UI is Kotlin from here.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        RustHubRootViewControllerKt.RustHubRootViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
