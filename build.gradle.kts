plugins {
    //trick: for the same plugin versions in all sub-modules
    alias(libs.plugins.androidApplication).apply(false)
    alias(libs.plugins.androidKotlinMultiplatformLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.kotlinCocoapods).apply(false)
    alias(libs.plugins.composeCompiler).apply(false)
    alias(libs.plugins.ossLicenses).apply(false)
    alias(libs.plugins.compose.stability.analyzer).apply(false)
    alias(libs.plugins.vkidManifestPlaceholders)
    // Declared `apply false` here so the plugin classpath resolves once at the
    // root and the :baselineprofile and :androidApp modules can apply them.
    alias(libs.plugins.androidTest).apply(false)
    alias(libs.plugins.baselineprofile).apply(false)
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
