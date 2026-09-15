import Foundation
import SwiftUI
import shared
import FirebaseCore
import FirebaseAppCheck
import GoogleSignIn

protocol AppModule {}

final class AppModuleImpl: AppModule {}

/// `NSLog` for Debug builds only: Release builds write nothing of ours to the device log, and
/// the message is not even built. The shared Kotlin side is quiet there too, since Napier gets
/// no antilog outside debug.
func debugLog(_ message: @autoclosure () -> String) {
    #if DEBUG
    NSLog("%@", message())
    #endif
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        // App Check provider factory MUST be installed before
        // `FirebaseApp.configure()` — otherwise Firebase falls back to its
        // default factory and the explicit choice (DebugProvider on
        // simulator, AppAttest in release) is ignored.
        configureAppCheckProviderFactory()

        #if !DEBUG
        // Release builds keep the device log quiet: Firebase's default level
        // prints notices on every launch. Errors still come through.
        FirebaseConfiguration.shared.setLoggerLevel(.min)
        #endif
        FirebaseApp.configure()
        AnalyticsBridge.applyCollectionPolicy()

        // Once Firebase is configured, wire the shared `AppCheckTokenProvider`
        // bridge to FirebaseAppCheck so any shared HTTP request can attach an
        // X-Firebase-AppCheck header.
        IosAppCheckBridge.shared.configure { forceRefresh, completion in
            AppCheck.appCheck().token(forcingRefresh: forceRefresh.boolValue) { token, error in
                completion(token?.token, error?.localizedDescription)
            }
        }

        // Remote Config: Firebase behind the shared `RemoteConfig`. In-app defaults
        // and the iOS-only pins live in RemoteConfig.ios.kt.
        RemoteConfigBridge.register()

        // Banner ads: give the shared Compose slot a factory for classic GMA
        // banners. Must precede doInitKoin like the other bridges.
        AdsBridge.register()

        // Push: installation-id fetch + FCM topics for the shared messaging
        // stack; APNs token plumbing lives in AppDelegate.
        MessagingBridge.register()

        // Ratings: StoreKit's requestReview for the shared review coordinator.
        // Guideline 5.6.1 disallows the app-owned rating dialog on iOS.
        ReviewBridge.register()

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
        IosPurchaseAnalyticsBridge.shared.configure(logTransaction: PurchaseAnalyticsBridge.log)

        // Sign in with Apple. ASAuthorizationController needs a delegate and a
        // presentation anchor, so the flow lives in Swift and only its result
        // crosses into `:shared`.
        IosAppleAuthBridge.shared.configure { completion in
            AppleSignInBridge.shared.signIn { token, displayName, error in
                completion(token, displayName, error)
            }
        }

        KoinInitializerKt.doInitKoin(passphrase: "") { _ in }

        // Background work: follow and alert sync, user refresh, push
        // registration, monument refresh. iOS only launches the app for a
        // background task whose handler exists before launch finishes, so this
        // stays in init, after the Koin graph the work runs on.
        IosBackgroundTasks.shared.register()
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
                .onOpenURL(perform: open)
        }
    }

    /// Every URL the system hands this app, including the one that launched it
    /// — SwiftUI delivers a cold-start URL through `onOpenURL` too, which is the
    /// case that matters here: tapping the link is what starts the app.
    ///
    /// The app had no URL handler of any kind before this, and `Info.plist`
    /// registered no `rusthub` scheme, so a deep link that Android has routed
    /// since the notification work could not even be delivered on iOS.
    ///
    /// Ours first, then Google's. `GIDSignIn.handle` is offered anything we do
    /// not claim rather than being unconditional: it is the documented fallback
    /// for the reversed-client-id scheme in `CFBundleURLTypes` above, and
    /// adding a handler must not be the thing that breaks sign-in.
    private func open(url: URL) {
        if IosDeepLinkBridge.shared.handle(urlString: url.absoluteString) { return }
        _ = GIDSignIn.sharedInstance.handle(url)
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
