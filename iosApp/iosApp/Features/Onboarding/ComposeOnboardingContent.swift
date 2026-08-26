import SwiftUI
import UIKit
import shared

/// Hosts the shared Compose Multiplatform onboarding screen inside SwiftUI.
///
/// The surrounding `OnboardingView` keeps ownership of navigation and UiEvent
/// handling; only the visual content comes from Compose. The same
/// `OnboardingViewModel` instance drives both, so no state is duplicated.
struct ComposeOnboardingContent: UIViewControllerRepresentable {

    let viewModel: OnboardingViewModel

    func makeUIViewController(context: Context) -> UIViewController {
        OnboardingUIViewControllerKt.OnboardingUIViewController(viewModel: viewModel)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
        // Compose observes the shared StateFlow itself; nothing to push here.
    }
}
