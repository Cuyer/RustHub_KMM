package pl.cuyer.rusthub.data.network.util

import pl.cuyer.rusthub.SharedBuildConfig

/**
 * iOS had no environment switch at all: it hardcoded production, while Android
 * picks its base URL per product flavor through `AndroidEnvironmentConfigHolder`
 * (`development` -> api.dev.rusthub.me, `production` -> api.rusthub.me).
 *
 * The value now comes from BuildKonfig and still defaults to production, so
 * nothing changes unless someone opts in:
 *
 *     ./gradlew ... -PRUSTHUB_BASE_URL=https://api.dev.rusthub.me/
 *
 * Deliberately not keyed on `Platform.isDebugBinary`: a debug build silently
 * talking to a different backend than the one the developer expects is a nasty
 * surprise, and iOS splits on configuration rather than flavor, so the mapping
 * to Android's flavors would not be honest anyway.
 */
actual object NetworkConstants {
    actual val BASE_URL: String
        get() = SharedBuildConfig.BASE_URL
}
