import Foundation
import SwiftUI
import shared
import FirebaseCore

protocol AppModule {}

final class AppModuleImpl: AppModule {}

@main
struct iOSApp: App {
    init() {
        FirebaseApp.configure()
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
        KoinInitializerKt.doInitKoin(passphrase: "") { _ in }
    }
    private var appModule: any AppModule = AppModuleImpl()

	var body: some Scene {
		WindowGroup {
            RootView(appModule: appModule)
		}
	}
}
