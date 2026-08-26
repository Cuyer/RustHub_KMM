// Shared Compose Multiplatform UI (W8). iOS-only for now: androidApp keeps its
// androidx Compose stack until a screen has been proven end to end here, so a
// problem in this module cannot take the shipping Android app down with it.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
}

kotlin {
    jvmToolchain(17)

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "composeUi"
            isStatic = false
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.shared)
            api(libs.moko.resources)

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            // Not `compose.material3` — the stable line has no Expressive APIs,
            // and androidApp uses four of them.
            implementation(libs.compose.multiplatform.material3)

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)

            implementation(libs.lifecycle.runtime)
            implementation(libs.immutable.list)
            implementation(libs.moko.resources.compose)
        }
    }
}
