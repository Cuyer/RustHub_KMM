plugins {
    //trick: for the same plugin versions in all sub-modules
    alias(libs.plugins.androidApplication).apply(false)
    alias(libs.plugins.androidKotlinMultiplatformLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.kotlinCocoapods).apply(false)
    alias(libs.plugins.composeCompiler).apply(false)
    alias(libs.plugins.composeMultiplatform).apply(false)
    alias(libs.plugins.ossLicenses).apply(false)
    alias(libs.plugins.compose.stability.analyzer).apply(false)
    alias(libs.plugins.vkidManifestPlaceholders)
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
}

vkidManifestPlaceholders {
    init(
        clientId = providers.gradleProperty("VKID_CLIENT_ID")
            .orElse(providers.environmentVariable("VKID_CLIENT_ID"))
            .orNull ?: "",
        clientSecret = providers.gradleProperty("VKID_CLIENT_SECRET")
            .orElse(providers.environmentVariable("VKID_CLIENT_SECRET"))
            .orNull ?: "",
    )
}
