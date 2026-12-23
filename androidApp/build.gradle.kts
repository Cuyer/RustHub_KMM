plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.performance)
    alias(libs.plugins.ossLicenses)
    alias(libs.plugins.compose.stability.analyzer)
    alias(libs.plugins.baselineprofile)
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("stability_config.conf"))
    // Compose compiler reports (classes.txt/composables.txt) and metrics, one flag away:
    //   ./gradlew :androidApp:assembleProductionRelease -PcomposeReports
    // Output lands in androidApp/build/compose_compiler/. Read them from a release build —
    // debug builds disable the optimizations the reports are meant to diagnose.
    if (project.hasProperty("composeReports")) {
        reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
        metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
    }
}

composeStabilityAnalyzer {
    stabilityValidation {
        stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("stability_config.conf"))
        ignoreNonRegressiveChanges.set(true)
    }
}

configurations.configureEach {
    exclude(group = "com.google.android.gms", module = "play-services-ads")
    exclude(group = "com.google.android.gms", module = "play-services-ads-lite")
}

android {
    namespace = "pl.cuyer.rusthub.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
    val productionAdMobAppId = "ca-app-pub-4286204280518303~8742406086"
    // Google's demo ad units. Publicly documented under "Enable test ads"; they
    // always fill and never bill, and they are the sanctioned way to exercise
    // the ad stack without generating traffic on our own units.
    // https://developers.google.com/admob/android/test-ads
    val testBannerAdUnitId = "ca-app-pub-3940256099942544/9214589741"
    val testRewardedAdUnitId = "ca-app-pub-3940256099942544/5224354917"
    val testInterstitialAdUnitId = "ca-app-pub-3940256099942544/1033173712"
    val debugAdMobTestDeviceIds =
        providers.environmentVariable("ADMOB_TEST_DEVICE_IDS").orNull ?: ""
    val vkIdClientId = providers.gradleProperty("VKID_CLIENT_ID")
        .orElse(providers.environmentVariable("VKID_CLIENT_ID"))
        .orNull ?: ""
    val vkIdClientSecret = providers.gradleProperty("VKID_CLIENT_SECRET")
        .orElse(providers.environmentVariable("VKID_CLIENT_SECRET"))
        .orNull ?: ""
    // Set only by store/screenshots/shoot.py, e.g. http://127.0.0.1:8787/.
    val screenshotBaseUrl = providers.gradleProperty("RUSTHUB_SCREENSHOT_BASE_URL")
        .orNull?.takeIf { it.isNotBlank() }
    val googleClientId = providers.gradleProperty("GOOGLE_CLIENT_ID")
        .orElse(providers.environmentVariable("GOOGLE_CLIENT_ID"))
        .orNull ?: ""

    defaultConfig {
        applicationId = "pl.cuyer.rusthub.android"
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        targetSdk {
            version = release(libs.versions.android.targetSdk.get().toInt())
        }
        versionCode = 380
        versionName = project.property("VERSION_NAME") as String
        manifestPlaceholders["adMobAppId"] = testAdMobAppId
        // What the vkid.manifest.placeholders plugin used to inject. The VK ID
        // library's own manifest declares these four as ${...} placeholders, so
        // the merge needs every one of them present or it fails.
        manifestPlaceholders["VKIDClientID"] = vkIdClientId
        manifestPlaceholders["VKIDClientSecret"] = vkIdClientSecret
        manifestPlaceholders["VKIDRedirectHost"] = "vk.ru"
        manifestPlaceholders["VKIDRedirectScheme"] = "vk$vkIdClientId"
        buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
        buildConfigField("String", "VKID_CLIENT_ID", "\"$vkIdClientId\"")
        buildConfigField("String", "VKID_CLIENT_SECRET", "\"$vkIdClientSecret\"")
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$googleClientId\"")
        buildConfigField("String", "ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "DEBUG_ADMOB_TEST_DEVICE_IDS", "\"$debugAdMobTestDeviceIds\"")
        // Google test ad unit IDs — replaced per-flavor in production.
        buildConfigField("String", "REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
        buildConfigField("String", "INTERSTITIAL_AD_UNIT", "\"$testInterstitialAdUnitId\"")

        // The same demo units again, under names no flavor overrides, so a
        // production build can still reach them at runtime. Baseline-profile
        // runs swap onto these (see AutomationFlags.isAdsEnabledForAutomation)
        // so the ad stack is exercised for real without a single request
        // landing on a production unit.
        buildConfigField("String", "TEST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "TEST_REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
        buildConfigField("String", "TEST_INTERSTITIAL_AD_UNIT", "\"$testInterstitialAdUnitId\"")
    }

    androidResources {
        generateLocaleConfig = true
        localeFilters.addAll(listOf("pl", "en", "de", "fr", "ru", "es", "uk", "pt"))
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    signingConfigs {
        create("development") {
            storeFile = rootProject.file("androidApp/keystore-dev.jks")
            storePassword = System.getenv("DEV_STORE_PASSWORD")
            keyAlias = System.getenv("DEV_SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("DEV_SIGNING_KEY_PASSWORD")
        }
        create("production") {
            storeFile = rootProject.file("androidApp/keystore-prod.jks")
            storePassword = System.getenv("PROD_STORE_PASSWORD")
            keyAlias = System.getenv("PROD_SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("PROD_SIGNING_KEY_PASSWORD")
        }
    }

    flavorDimensions += "mode"
    productFlavors {
        create("production") {
            dimension = "mode"
            manifestPlaceholders["adMobAppId"] = productionAdMobAppId
            buildConfigField(
                "String",
                "BASE_URL",
                "\"https://api.rusthub.me/\"",
            )
            buildConfigField("String", "ADMOB_APP_ID", "\"$productionAdMobAppId\"")
            buildConfigField(
                "String",
                "PRIVACY_POLICY_URL",
                "\"https://rusthub.me/privacy\"",
            )
            buildConfigField(
                "String",
                "TERMS_URL",
                "\"https://rusthub.me/terms\"",
            )
            buildConfigField(
                "String",
                "ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/9455691951\""
            )
            buildConfigField(
                "String",
                "REWARDED_AD_UNIT_ID",
                "\"ca-app-pub-4286204280518303/4301537816\"",
            )
            buildConfigField(
                "String",
                "INTERSTITIAL_AD_UNIT",
                "\"ca-app-pub-4286204280518303/5560665007\"",
            )
            signingConfig = signingConfigs.getByName("production")
        }
        create("development") {
            dimension = "mode"
            applicationIdSuffix = ".development"
            manifestPlaceholders["adMobAppId"] = testAdMobAppId
            buildConfigField(
                "String",
                "BASE_URL",
                "\"https://api.dev.rusthub.me/\"",
            )
            buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
            buildConfigField(
                "String",
                "PRIVACY_POLICY_URL",
                "\"http://localhost:5173/privacy\"",
            )
            buildConfigField(
                "String",
                "TERMS_URL",
                "\"http://localhost:5173/terms\"",
            )
            signingConfig = signingConfigs.getByName("development")
        }
    }



    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        getByName("debug") {
            isMinifyEnabled = false
            manifestPlaceholders["adMobAppId"] = testAdMobAppId
            buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
            buildConfigField("String", "ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
            // Every format, not only the banner. Build-type fields outrank the
            // flavor's, so without these productionDebug kept the production
            // full-screen units, and mediated networks can serve live demand
            // even to an emulator.
            buildConfigField("String", "REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
            buildConfigField("String", "INTERSTITIAL_AD_UNIT", "\"$testInterstitialAdUnitId\"")
            buildConfigField(
                "String",
                "DEBUG_ADMOB_TEST_DEVICE_IDS",
                "\"$debugAdMobTestDeviceIds\""
            )
            // Store screenshot build (store/screenshots/shoot.py): points the debug
            // build at the local mock API and signs it with the stock debug key, so
            // no keystore is needed. Debug only, and only when the property is passed;
            // release builds cannot be pointed anywhere but their flavor's URL.
            screenshotBaseUrl?.let { url ->
                buildConfigField("String", "BASE_URL", "\"$url\"")
                signingConfig = signingConfigs.getByName("debug")
            }
        }

        // The `androidx.baselineprofile` plugin auto-generates two derived
        // build types from `release`:
        //   * `nonMinifiedRelease` — used to collect the profile (minify off
        //     so the recorded class/method signatures resolve cleanly).
        //   * `benchmarkRelease`   — used to run macrobenchmarks (release-
        //     equivalent + automatic <profileable android:shell="true"/>).
        // Both inherit signing, manifestPlaceholders, proguardFiles and
        // BuildConfig fields from `release`, so we don't need to declare a
        // custom build type. See:
        // https://developer.android.com/topic/performance/baselineprofiles/configure-baselineprofiles
    }
}


baselineProfile {
    automaticGenerationDuringBuild = false
    dexLayoutOptimization = true
}

androidComponents {
    // Firebase Analytics collection default, for the `firebase_analytics_collection_enabled`
    // meta-data in AndroidManifest.xml. Only `release`, the build type users install, starts
    // with collection on. `debug` and the baseline-profile plugin's `nonMinifiedRelease` /
    // `benchmarkRelease` start with it off, so a developer, emulator or benchmark install
    // never sends even `first_open` to the production stream.
    // RustHubApplication.applyAnalyticsCollectionPolicy reads the value back at runtime.
    //
    // Per variant rather than in `buildTypes`: the plugin creates its build types in
    // `finalizeDsl` as `create(name)` followed by `initWith(release)`, and `initWith` replaces
    // whatever placeholders a `buildTypes.configureEach` block set when the type was added.
    onVariants { variant ->
        variant.manifestPlaceholders.put(
            "analyticsCollectionEnabled",
            (variant.buildType == "release").toString(),
        )
    }
}

dependencies {
    constraints {
        implementation("com.google.guava:guava:33.8.0-jre") {
            because("Use the patched minimum for vulnerable Guava releases")
        }
    }

    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.immutable.list)
    implementation(projects.shared)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.material)
    // Compose Multiplatform host. These are the same JetBrains coordinates
    // :shared exports as `api`, so Android resolves exactly the androidx builds
    // they wrap instead of a second version pinned here (see the catalog).
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.ui)
    implementation(libs.compose.multiplatform.material3)
    implementation(libs.kotlin.datetime)
    implementation(libs.androidx.activity.compose)
    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.androidx.navigation)
    implementation(libs.navigation3.multiplatform.ui)
    implementation(libs.androidx.navigation.viewmodel)
    implementation(libs.compose.multiplatform.nav.suite)
    implementation(libs.compose.multiplatform.adaptive.nav3)
    implementation(libs.compose.multiplatform.wsc)
    implementation(libs.androidx.core.splashscreen)
    implementation(compose.materialIconsExtended)
    implementation(libs.paging.compose)
    implementation(libs.moko.permissions.compose)
    implementation(libs.moko.permissions.notifications)
    implementation(libs.kotlin.serialization)
    implementation(project.dependencies.platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.appcheck.playintegrity)
    "baselineProfile"(project(":baselineprofile"))
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.performance)
    implementation(libs.google.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.compat)
    implementation(libs.google.play.app.update)
    implementation(libs.google.play.app.update.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.ads.mobile.sdk.nextgen)
    implementation(libs.yandex.admob.adapter)
    implementation(libs.meta.admob.adapter)
    implementation(libs.vungle.admob.adapter)
    implementation(libs.unity.admob.adapter)
    implementation(libs.unity.ads.sdk)
    implementation(libs.play.services.oss.licenses)
    debugImplementation(compose.uiTooling)
}
