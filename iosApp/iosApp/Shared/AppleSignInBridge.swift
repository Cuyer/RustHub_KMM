import AuthenticationServices
import Foundation
import UIKit
import shared

/// Swift half of `IosAppleAuthBridge`.
///
/// `ASAuthorizationController` needs both a delegate and a presentation anchor,
/// neither of which is comfortable to supply from Kotlin/Native, so the whole
/// flow lives here and only its result crosses into `:shared`.
///
/// Apple returns the user's name exactly once — on the first authorization —
/// and never again, so `fullName` is usually nil and the shared layer treats a
/// nil name as "already known to the backend".
final class AppleSignInBridge: NSObject {

    static let shared = AppleSignInBridge()

    /// Held for the duration of one request. `ASAuthorizationController` does
    /// not retain its delegate, so the singleton is what keeps this alive.
    private var pending: ((String?, String?, String?) -> Void)?

    func signIn(completion: @escaping (String?, String?, String?) -> Void) {
        // A second request while one is in flight would strand the first
        // completion, and the shared coroutine would never resume.
        if let inFlight = pending {
            inFlight(nil, nil, "Replaced by a newer Apple sign-in request")
        }
        pending = completion

        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]

        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    private func finish(token: String?, name: String?, error: String?) {
        let completion = pending
        pending = nil
        completion?(token, name, error)
    }
}

extension AppleSignInBridge: ASAuthorizationControllerDelegate {

    func authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithAuthorization authorization: ASAuthorization
    ) {
        guard
            let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
            let tokenData = credential.identityToken,
            let token = String(data: tokenData, encoding: .utf8)
        else {
            finish(token: nil, name: nil, error: "Apple returned no identity token")
            return
        }

        finish(token: token, name: Self.displayName(from: credential), error: nil)
    }

    func authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithError error: Error
    ) {
        // A user-cancelled sheet is not a failure worth surfacing as an error
        // message, but the shared layer still needs the completion to fire.
        if (error as? ASAuthorizationError)?.code == .canceled {
            finish(token: nil, name: nil, error: nil)
        } else {
            finish(token: nil, name: nil, error: error.localizedDescription)
        }
    }

    private static func displayName(from credential: ASAuthorizationAppleIDCredential) -> String? {
        guard let components = credential.fullName else { return nil }
        let formatter = PersonNameComponentsFormatter()
        formatter.style = .default
        let name = formatter.string(from: components).trimmingCharacters(in: .whitespacesAndNewlines)
        return name.isEmpty ? nil : name
    }
}

extension AppleSignInBridge: ASAuthorizationControllerPresentationContextProviding {

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        let activeWindow = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }?
            .keyWindow

        // Falling back to a detached window keeps the non-optional contract
        // rather than crashing if no scene is foregrounded.
        return activeWindow ?? ASPresentationAnchor()
    }
}
