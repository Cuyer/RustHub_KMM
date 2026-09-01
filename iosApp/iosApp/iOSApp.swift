import Foundation
import SwiftUI
import shared
import FirebaseCore
import FirebaseAppCheck

protocol AppModule {}

final class AppModuleImpl: AppModule {}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        // App Check provider factory MUST be installed before
        // `FirebaseApp.configure()` — otherwise Firebase falls back to its
        // default factory and the explicit choice (DebugProvider on
        // simulator, AppAttest in release) is ignored.
        configureAppCheckProviderFactory()

        FirebaseApp.configure()

        // Once Firebase is configured, wire the shared `AppCheckTokenProvider`
        // bridge to FirebaseAppCheck so any shared HTTP request can attach an
        // X-Firebase-AppCheck header.
        IosAppCheckBridge.shared.configure { forceRefresh, completion in
            AppCheck.appCheck().token(forcingRefresh: forceRefresh.boolValue) { token, error in
                completion(token?.token, error?.localizedDescription)
            }
        }

        // Banner ads: give the shared Compose slot a factory for classic GMA
        // banners. Must precede doInitKoin like the other bridges.
        AdsBridge.register()

        // Push: installation-id fetch + FCM topics for the shared messaging
        // stack; APNs token plumbing lives in AppDelegate.
        MessagingBridge.register()

        // Google sign-in: GIDClientID comes from Info.plist; the shared
        // GoogleAuthClient drives the flow through this bridge.
        GoogleSignInBridge.register()

        CrashReporter.shared.configure(
            log: { message in
                CrashReporterBridge.log(message)
            },
            recordException: { message, details in
                var userInfo: [String: Any] = [
                    NSLocalizedDescriptionKey: message
                ]
                if let details {
                    userInfo["KotlinException"] = details
                }
                CrashReporterBridge.record(
                    error: NSError(
                        domain: "pl.cuyer.rusthub.shared",
                        code: 0,
                        userInfo: userInfo
                    )
                )
            },
            setUserId: { userId in
                CrashReporterBridge.setUserId(userId)
            }
        )

        // Product analytics. `:shared` has no Firebase dependency of its own,
        // so the shared `AppAnalytics` forwards events through this closure.
        // Must run before `doInitKoin` so no event emitted during startup is
        // dropped.
        AppAnalytics.companion.configure { name, parameters in
            AnalyticsBridge.logEvent(name, parameters: parameters)
        }

        // Sign in with Apple. ASAuthorizationController needs a delegate and a
        // presentation anchor, so the flow lives in Swift and only its result
        // crosses into `:shared`.
        IosAppleAuthBridge.shared.configure { completion in
            AppleSignInBridge.shared.signIn { token, displayName, error in
                completion(token, displayName, error)
            }
        }

        // Restore the stored UI language before anything reads a string.
        // moko-resources keeps the active locale in process state, so a cold
        // start otherwise falls back to the bundle's default and the app draws
        // in English no matter what the user picked.
        LanguageUtil_iosKt.applyStoredAppLanguage()

        KoinInitializerKt.doInitKoin(passphrase: "") { _ in }
    }

    private func configureAppCheckProviderFactory() {
        #if DEBUG
        // Debug builds (and the simulator, where AppAttest is unavailable)
        // emit a debug token to stderr on first launch. Add it under the
        // Firebase console → App Check → Debug tokens for the iOS app.
        AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        #else
        AppCheck.setAppCheckProviderFactory(AppAttestAppCheckProviderFactory())
        #endif
    }

    private var appModule: any AppModule = AppModuleImpl()

    var body: some Scene {
        WindowGroup {
            // Entire UI is Kotlin/Compose Multiplatform. Swift is only the host:
            // Firebase/AppCheck/Crashlytics/Analytics/AppleSignIn bridges above,
            // one Compose view controller below.
            ComposeRootView()
                .ignoresSafeArea(.all)
                .onOpenURL { url in
                    // The confirm-email and reset-password pages on rusthub.me
                    // end with an "Open app" button pointing at rusthub://open.
                    // Android has had an intent filter for it since launch; iOS
                    // registered no scheme at all, so the button did nothing and
                    // a user who confirmed their address was left in Safari.
                    //
                    // Bare rusthub://open carries no path and simply means
                    // "come back to the app", which the system does by
                    // launching us. Anything after the host is a real
                    // destination and goes through the shared parser, so iOS
                    // and Android agree on what a link means.
                    guard url.scheme == NotificationDeepLinkCompanion.shared.SCHEME,
                          url.host == NotificationDeepLinkCompanion.shared.HOST else { return }
                    let segments = url.pathComponents.filter { $0 != "/" }
                    let name = URLComponents(url: url, resolvingAgainstBaseURL: false)?
                        .queryItems?
                        .first(where: { $0.name == NotificationDeepLinkCompanion.shared.QUERY_NAME })?
                        .value
                    if let link = NotificationDeepLinkCompanion.shared.fromPathSegments(
                        segments: segments, name: name) {
                        IosDeepLinkBridge.shared.deliver(link: link)
                    }
                }
        }
    }
}

#if !DEBUG
/// AppAttest-backed provider factory for release builds.
///
/// FirebaseAppCheck ships `AppAttestProvider` but no factory wrapper for it
/// (only `AppCheckDebugProviderFactory` and `DeviceCheckProviderFactory` are
/// public). On iOS 14+ AppAttest is the recommended attestation backend; we
/// fall back to DeviceCheck on devices/OS versions where AppAttest is not
/// available so token requests still succeed.
private final class AppAttestAppCheckProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        if #available(iOS 14.0, *) {
            if let provider = AppAttestProvider(app: app) {
                return provider
            }
        }
        return DeviceCheckProvider(app: app)
    }
}
#endif
