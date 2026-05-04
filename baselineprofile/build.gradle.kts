import com.android.build.api.dsl.ManagedVirtualDevice

plugins {
    alias(libs.plugins.androidTest)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "pl.cuyer.rusthub.baselineprofile"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = 0
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Mirror :androidApp's flavor dimension so the macrobenchmark variants
    // resolve cleanly. We only generate profiles for the `production` flavor
    // (see docs/baseline-profile.md); `development` exists here just so AGP's
    // variant matching has a 1:1 shape with the target project.
    flavorDimensions += "mode"
    productFlavors {
        create("production") {
            dimension = "mode"
        }
        create("development") {
            dimension = "mode"
        }
    }

    targetProjectPath = ":androidApp"

    // Gradle Managed Device used by `…UsingPixel6Api35` tasks. Local runs use
    // the currently-connected device by default.
    @Suppress("UnstableApiUsage")
    testOptions.managedDevices.allDevices {
        create<ManagedVirtualDevice>("pixel6Api35") {
            device = "Pixel 6"
            apiLevel = 35
            systemImageSource = "aosp-atd"
        }
    }

    // The macrobenchmark test process needs to be self-instrumenting so the
    // harness can read system traces. This does not modify the target app.
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

baselineProfile {
    // Local generation drives a connected device; CI flips this to false to
    // route through the `pixel6Api35` GMD instead.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
