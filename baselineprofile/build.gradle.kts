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

// Alternative bypass path that avoids Firebase App Check / Play Integrity
// entirely: when `RUSTHUB_APPCHECK_BYPASS_TOKEN` is set, the shared module's
// AppCheckPlugin sends an `X-AppCheck-Bypass` header (read from
// `SharedBuildConfig.APP_CHECK_BYPASS_TOKEN` populated in
// `shared/build.gradle.kts`). The backend (`thedome`) skips App Check
// verification for any request whose header matches its
// `APP_CHECK_BYPASS_TOKEN` env var. The value is consumed at app-compile
// time by buildkonfig — invoking benchmarks with the property propagates it
// into the same Gradle invocation that builds the test/target APKs, so no
// runtime plumbing is needed here. Treat as credential-grade.
val appCheckBypassToken = providers.gradleProperty("RUSTHUB_APPCHECK_BYPASS_TOKEN")
    .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_BYPASS_TOKEN"))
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
        // Mirrored to instrumentationRunnerArguments mostly so it's visible
        // in test output — the value is also baked into the app APK via
        // SharedBuildConfig at build time (see shared/build.gradle.kts).
        v.instrumentationRunnerArguments.put(
            "appCheckBypassToken",
            providers.provider { appCheckBypassToken },
        )
    }
}