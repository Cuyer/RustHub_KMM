// W7 spike. Deliberately iOS-only and dependency-light: the question this
// module exists to answer is whether Compose Multiplatform's material3 carries
// the four Expressive components the Android UI actually uses. Keeping it out
// of :shared and :androidApp means the spike cannot destabilise either.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
}

kotlin {
    jvmToolchain(17)

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            // Not `compose.material3` — the stable line has no Expressive APIs.
            implementation(libs.compose.multiplatform.material3)
        }
    }
}
