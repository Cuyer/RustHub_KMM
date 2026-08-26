import SwiftUI
import UIKit
import shared

/// Hosts the shared Compose Multiplatform navigation display inside SwiftUI.
///
/// ViewModels are resolved by Koin on the Kotlin side, so nothing needs to be
/// handed across the boundary. The surrounding SwiftUI view still owns the
/// navigation bar; navigation *between* ported destinations now happens inside
/// Compose.
struct ComposeOnboardingContent: UIViewControllerRepresentable {

    func makeUIViewController(context: Context) -> UIViewController {
        OnboardingUIViewControllerKt.OnboardingUIViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
        // Compose observes the shared StateFlows itself; nothing to push here.
    }
}
