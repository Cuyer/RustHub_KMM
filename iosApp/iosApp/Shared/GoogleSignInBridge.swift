import Foundation
import GoogleSignIn
import UIKit
import shared

/// Swift half of `IosGoogleAuthBridge`: runs the GoogleSignIn flow from the
/// key window's root view controller and hands the ID token to `:shared`.
///
/// Completion contract, matching `AppleSignInBridge`: a token means success, a
/// non-nil message means failure, and both nil means the user dismissed the
/// sheet — which the shared layer reports as a cancellation rather than an
/// error. Never answer with two nils for a real failure.
enum GoogleSignInBridge {
    static func register() {
        IosGoogleAuthBridge.shared.configure(
            signIn: { completion in
                DispatchQueue.main.async {
                    guard let root = UIApplication.shared.connectedScenes
                        .compactMap({ ($0 as? UIWindowScene)?.keyWindow })
                        .first?.rootViewController
                    else {
                        completion(nil, "No root view controller to present from")
                        return
                    }
                    GIDSignIn.sharedInstance.signIn(withPresenting: root) { result, error in
                        if let error {
                            // A dismissed sheet is a choice, not a failure.
                            let nsError = error as NSError
                            let cancelled = nsError.domain == kGIDSignInErrorDomain
                                && nsError.code == GIDSignInErrorCode.canceled.rawValue
                            completion(nil, cancelled ? nil : error.localizedDescription)
                            return
                        }
                        guard let user = result?.user else {
                            completion(nil, "Google sign-in returned no user")
                            return
                        }
                        // The ID token can be stale-nil right after sign-in;
                        // refresh guarantees one for the backend exchange.
                        user.refreshTokensIfNeeded { refreshed, refreshError in
                            guard let token = (refreshed ?? user).idToken?.tokenString else {
                                // Needs a message: a nil/nil pair would read as
                                // a cancellation and the user would see nothing.
                                completion(
                                    nil,
                                    refreshError?.localizedDescription
                                        ?? "Google sign-in returned no ID token"
                                )
                                return
                            }
                            completion(token, nil)
                        }
                    }
                }
            },
            signOut: {
                GIDSignIn.sharedInstance.signOut()
            }
        )
    }
}
