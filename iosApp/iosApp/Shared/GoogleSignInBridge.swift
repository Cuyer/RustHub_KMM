import Foundation
import GoogleSignIn
import UIKit
import shared

/// Swift half of `IosGoogleAuthBridge`: runs the GoogleSignIn flow from the
/// key window's root view controller and hands the ID token to `:shared`.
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
                            completion(nil, error.localizedDescription)
                            return
                        }
                        guard let user = result?.user else {
                            completion(nil, "Google sign-in returned no user")
                            return
                        }
                        // The ID token can be stale-nil right after sign-in;
                        // refresh guarantees one for the backend exchange.
                        user.refreshTokensIfNeeded { refreshed, refreshError in
                            let token = (refreshed ?? user).idToken?.tokenString
                            completion(token, refreshError?.localizedDescription)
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
