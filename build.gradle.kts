plugins {
    //trick: for the same plugin versions in all sub-modules
    alias(libs.plugins.androidApplication).apply(false)
    alias(libs.plugins.androidKotlinMultiplatformLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.composeCompiler).apply(false)
    alias(libs.plugins.composeMultiplatform).apply(false)
    alias(libs.plugins.ossLicenses).apply(false)
    alias(libs.plugins.compose.stability.analyzer).apply(false)
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
}

// The VK ID manifest-placeholders plugin used to be applied here. Its whole job
// was setting the four placeholders the VK ID library's own manifest declares,
// so :androidApp sets them directly instead - see its defaultConfig.
//
// It had to go: `vkid.manifest.placeholders:1.1.0` is not published anywhere
// reachable (404 on the Gradle Plugin Portal, Maven Central and all three VK
// artifactory repos), so it only ever resolved from an already-warm Gradle
// cache. Being in the root plugins block, every invocation resolved it -
// including the iOS-only :shared:embedAndSignAppleFrameworkForXcode that Xcode
// runs, which is how Xcode Cloud found it.
