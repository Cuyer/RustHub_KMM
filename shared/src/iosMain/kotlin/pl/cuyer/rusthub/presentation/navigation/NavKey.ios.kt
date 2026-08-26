package pl.cuyer.rusthub.presentation.navigation

// Same typealias as Android, resolved from the JetBrains multiplatform build of
// Navigation 3 rather than the androidx one. Previously a bare marker interface,
// which was enough while iOS navigated with SwiftUI's NavigationStack but does
// not let AppDestination be used as a real Nav3 key.
actual typealias NavKey = androidx.navigation3.runtime.NavKey
