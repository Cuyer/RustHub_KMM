import com.android.build.api.dsl.ManagedVirtualDevice

plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

/**
 * Where to run generation and benchmarks.
 *
 * Default is whatever device is attached, because that is the fast local loop
 * and it is the only way to run against a device you can watch. Pass
 * `-Pbaselineprofile.gmd=true` (CI does) to run on the Gradle Managed Device
 * instead, which trades wall-clock for a reproducible image.
 */
val useGmd = providers.gradleProperty("baselineprofile.gmd")
    .map { it.toBoolean() }
    .getOrElse(false)

/**
 * Fixed Firebase App Check debug-token UUID, forwarded to the test process as
 * an instrumentation argument and from there written to
 * `Settings.System.rusthub_appcheck_debug_token` before the app is launched.
 *
 * Without it the debug App Check provider mints a fresh UUID on every install,
 * the token exchange fails, and every backend call inside a journey is refused
 * — which leaves the recorded profile covering little more than the splash
 * screen. See `docs/baseline-profiles-runbook.md` §3.
 *
 * Credential-grade: keep it in `local.properties` or the environment, never in
 * VCS.
 */
val appCheckDebugToken = providers.gradleProperty("RUSTHUB_APPCHECK_DEBUG_TOKEN")
    .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_DEBUG_TOKEN"))
    .getOrElse("")

android {
    namespace = "pl.cuyer.rusthub.baselineprofile"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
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

    // Must mirror the app's flavor dimension so the test variants can resolve a
    // tested APK. Only `production` is mirrored: `development` points at
    // api.dev.rusthub.me and is not what we ship, so profiling it would record
    // the wrong code paths.
    flavorDimensions += listOf("mode")
    productFlavors {
        create("production") { dimension = "mode" }
    }

    // No custom build types here. The `androidx.baselineprofile` plugin derives
    // `nonMinifiedRelease` (R8 off, so recorded signatures resolve) and
    // `benchmarkRelease` (release-equivalent, `profileable shell=true`) from the
    // app's `release` type and negotiates the matching consumer types through
    // `targetProjectPath`. It also swaps in the debug signing config for both,
    // which is why generation works without the production keystore passwords.
    // https://developer.android.com/topic/performance/baselineprofiles/configure-baselineprofiles
    testOptions.managedDevices.allDevices {
        create<ManagedVirtualDevice>("pixel6Api34") {
            device = "Pixel 6"
            apiLevel = 34
            // Profile generation needs either root or API 33+. API 34 clears
            // that bar, so a Play-less `google` image is enough and we avoid
            // the `aosp` image's missing Play services (App Check needs them).
            systemImageSource = "google"
        }
    }
}

baselineProfile {
    if (useGmd) {
        managedDevices += "pixel6Api34"
    }
    useConnectedDevices = !useGmd
}

dependencies {
    constraints {
        implementation("com.squareup.wire:wire-runtime:6.4.5") {
            because("Fix the benchmark tooling's Wire parsing vulnerability")
        }
        implementation("com.squareup.wire:wire-runtime-jvm:6.4.5")
    }
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.espresso.core)
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
}

androidComponents {
    onVariants { v ->
        val artifactsLoader = v.artifacts.getBuiltArtifactsLoader()
        v.instrumentationRunnerArguments.put(
            "targetAppId",
            v.testedApks.map { artifactsLoader.load(it)?.applicationId },
        )
        v.instrumentationRunnerArguments.put(
            "appCheckDebugToken",
            provider { appCheckDebugToken },
        )
    }
}
