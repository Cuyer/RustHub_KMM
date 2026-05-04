import com.android.build.api.dsl.ManagedVirtualDevice

plugins {
    alias(libs.plugins.android.test)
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
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        targetSdk {
            version = release(libs.versions.android.targetSdk.get().toInt())
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":androidApp"

    flavorDimensions += listOf("mode")
    productFlavors {
        create("production") { dimension = "mode" }
    }

    // No custom build types: the `androidx.baselineprofile` plugin
    // auto-creates `nonMinifiedRelease` and `benchmarkRelease` on the
    // application module and the matching consumer types are negotiated
    // automatically through `targetProjectPath`. See
    // https://developer.android.com/topic/performance/baselineprofiles/configure-baselineprofiles

    // This code creates the gradle managed device used to generate baseline profiles.
    // To use GMD please invoke generation through the command line:
    // ./gradlew :androidApp:generateBaselineProfile
    testOptions.managedDevices.allDevices {
        create<ManagedVirtualDevice>("pixel6Api34") {
            device = "Pixel 6"
            apiLevel = 34
            systemImageSource = "google"
        }
    }
}

// This is the configuration block for the Baseline Profile plugin.
// You can specify to run the generators on a managed devices or connected devices.
baselineProfile {
    managedDevices += "pixel6Api34"
    useConnectedDevices = false
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.espresso.core)
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
}

// Read the registered App Check debug-secret UUID from a gradle property
// or env var so the macrobenchmark / baseline-profile runs can pre-seed
// the debug provider's SharedPreferences with a token Firebase Console
// already trusts. Empty by default — without a token the runs work but
// every backend call inside the journey will 401, which slows iterations
// and pollutes traces.
val appCheckDebugToken = providers.gradleProperty("RUSTHUB_APPCHECK_DEBUG_TOKEN")
    .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_DEBUG_TOKEN"))
    .orNull ?: ""

androidComponents {
    onVariants { v ->
        val artifactsLoader = v.artifacts.getBuiltArtifactsLoader()
        v.instrumentationRunnerArguments.put(
            "targetAppId",
            v.testedApks.map { artifactsLoader.load(it)?.applicationId }
        )
        // Forwarded to Journeys.appCheckDebugTokenFromArgs() at runtime.
        v.instrumentationRunnerArguments.put(
            "appCheckDebugToken",
            providers.provider { appCheckDebugToken },
        )
    }
}