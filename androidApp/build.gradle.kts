plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.performance)
    alias(libs.plugins.ossLicenses)
    alias(libs.plugins.compose.stability.analyzer)
    alias(libs.plugins.vkidManifestPlaceholders)
    alias(libs.plugins.baselineprofile)
}

composeCompiler {
/*    reportsDestination = layout.buildDirectory.dir("composeReports")
    metricsDestination = layout.buildDirectory.dir("composeMetrics")
    includeSourceInformation.set(true)*/
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("stability_config.conf"))
}

android {
    namespace = "pl.cuyer.rusthub.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = 0
        }
    }

    val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
    val productionAdMobAppId = "ca-app-pub-4286204280518303~8742406086"
    val testNativeAdUnitId = "ca-app-pub-3940256099942544/2247696110"
    val debugAdMobTestDeviceIds = providers.environmentVariable("ADMOB_TEST_DEVICE_IDS").orNull ?: ""
    val vkIdClientId = providers.gradleProperty("VKID_CLIENT_ID")
        .orElse(providers.environmentVariable("VKID_CLIENT_ID"))
        .orNull ?: ""
    val vkIdClientSecret = providers.gradleProperty("VKID_CLIENT_SECRET")
        .orElse(providers.environmentVariable("VKID_CLIENT_SECRET"))
        .orNull ?: ""

    // Fixed App Check debug token used during baseline-profile generation
    // and macrobenchmark runs. The UUID must be registered in the Firebase
    // Console under App Check -> Apps -> Manage debug tokens. We never ship
    // it in release builds — it's only consumed when IS_BENCHMARK == true.
    val benchmarkAppCheckDebugToken = providers.gradleProperty("RUSTHUB_APPCHECK_DEBUG_TOKEN")
        .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_DEBUG_TOKEN"))
        .orNull ?: ""

    defaultConfig {
        applicationId = "pl.cuyer.rusthub.android"
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        targetSdk {
            version = release(libs.versions.android.targetSdk.get().toInt())
        }
        versionCode = 199
        versionName = project.property("VERSION_NAME") as String
        manifestPlaceholders["adMobAppId"] = testAdMobAppId
        // Default: NOT a profileable build. The `benchmark` build type below
        // overrides this to "true" so AGP injects the <profileable> attribute.
        manifestPlaceholders["profileable"] = "false"
        buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
        buildConfigField("String", "VKID_CLIENT_ID", "\"$vkIdClientId\"")
        buildConfigField("String", "VKID_CLIENT_SECRET", "\"$vkIdClientSecret\"")
        buildConfigField("String", "SERVER_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "ITEM_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "MONUMENT_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "SERVER_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "ITEM_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "DEBUG_ADMOB_TEST_DEVICE_IDS", "\"$debugAdMobTestDeviceIds\"")
        // Default: regular (non-benchmark) build. Toggled to true only in the
        // `benchmark` build type below.
        buildConfigField("Boolean", "IS_BENCHMARK", "false")
        // Empty by default; populated only on the `benchmark` build type.
        buildConfigField("String", "APPCHECK_DEBUG_TOKEN_FALLBACK", "\"\"")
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
                "SERVER_LIST_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/4096035325\"",
            )
            buildConfigField(
                "String",
                "ITEM_LIST_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/1469871989\"",
            )
            buildConfigField(
                "String",
                "MONUMENT_LIST_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/8411157612\"",
            )
            buildConfigField(
                "String",
                "SERVER_DETAILS_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/3287007495\"",
            )
            buildConfigField(
                "String",
                "ITEM_DETAILS_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/7712265838\"",
            )
            buildConfigField(
                "String",
                "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID",
                "\"ca-app-pub-4286204280518303/4846204006\"",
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
            buildConfigField("String", "SERVER_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "ITEM_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "MONUMENT_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "SERVER_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "ITEM_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "DEBUG_ADMOB_TEST_DEVICE_IDS", "\"$debugAdMobTestDeviceIds\"")
        }

        // Build type used by :baselineprofile for both profile generation and
        // macrobenchmark runs. Derived from `release` so it matches what
        // ships, but with `debuggable=false` and `<profileable>` enabled so
        // we can capture system traces without the JVM-debug overhead skewing
        // numbers. Re-applies test AdMob ids and the App Check debug-token
        // BuildConfig field so backend calls in the journeys succeed.
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            // Use the development keystore: benchmark APKs are never
            // distributed and the production keystore secrets shouldn't be
            // required to run a perf check locally.
            signingConfig = signingConfigs.getByName("development")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "benchmark-rules.pro",
            )
            manifestPlaceholders["profileable"] = "true"
            manifestPlaceholders["adMobAppId"] = testAdMobAppId
            buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
            buildConfigField("String", "SERVER_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "ITEM_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "MONUMENT_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "SERVER_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "ITEM_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField("String", "DEBUG_ADMOB_TEST_DEVICE_IDS", "\"$debugAdMobTestDeviceIds\"")
            buildConfigField("Boolean", "IS_BENCHMARK", "true")
            buildConfigField(
                "String",
                "APPCHECK_DEBUG_TOKEN_FALLBACK",
                "\"$benchmarkAppCheckDebugToken\"",
            )
        }
    }
}


dependencies {
    implementation(libs.androidx.profileinstaller)
    implementation(libs.immutable.list)
    implementation(projects.shared)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.material)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.kotlin.datetime)
    implementation(libs.androidx.activity.compose)
    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.compose.viewmodel.navigation)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.androidx.navigation)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.navigation.viewmodel)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.material3.adaptive.navigation3)
    implementation(libs.androidx.compose.material3.windowsizeclass)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.compose.icons)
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
    // The benchmark variant must also expose DebugAppCheckProviderFactory so
    // RustHubApplication can install it (gated on BuildConfig.IS_BENCHMARK)
    // and pin a registered debug token instead of doing Play Integrity
    // attestation on every reinstall.
    "benchmarkImplementation"(libs.firebase.appcheck.debug)
    implementation(libs.firebase.performance)
    implementation(libs.google.auth)
    implementation(libs.play.review.ktx)
    implementation(libs.play.billing)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.compat)
    implementation(libs.google.play.app.update)
    implementation(libs.google.play.app.update.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.ads.mobile.sdk)
    // NOTE: Yandex AdMob adapter is intentionally disabled. Up to and
    // including com.yandex.ads.adapter:admob-mobileads:8.0.0.0 (Apr 2026),
    // YandexNativeAdMapper still `extends UnifiedNativeAdMapper` and overrides
    // `setMediaView(android.view.View)`. In ads-mobile-sdk:1.0.0 (the GMA
    // Next-Gen SDK we migrated to) that method is final on the bundled compat
    // copy of UnifiedNativeAdMapper, so loading the class throws
    // `LinkageError` (or, with R8 minify, a self-referential override that
    // blows the stack on first ad load). There is no workaround on our side —
    // the adapter must be re-released against the new mediation API. Re-enable
    // once Yandex publishes a build that targets either NativeAdMapper (new)
    // or no longer overrides setMediaView(View).
    // implementation(libs.yandex.admob.adapter)
    implementation(libs.inmobi.admob.adapter)
    implementation(libs.meta.admob.adapter)
    implementation(libs.vungle.admob.adapter)
    implementation(libs.mytarget.admob.adapter)
    implementation(libs.play.services.oss.licenses)
    implementation(libs.vk.onetap.compose)
    debugImplementation(libs.compose.ui.tooling)
}

configurations.configureEach {
    exclude(group = "com.google.android.gms", module = "play-services-ads")
    exclude(group = "com.google.android.gms", module = "play-services-ads-lite")
}

/*tasks.register("printComposeMetrics") {
    group = "compose"
    description = "Prints Compose compiler metrics and reports"
    dependsOn("assemble")
    doLast {
        val metricsDir = layout.buildDirectory.dir("composeMetrics").get().asFile
        val reportsDir = layout.buildDirectory.dir("composeReports").get().asFile
        println("Compose metrics location: $metricsDir")
        metricsDir.walk().filter { it.isFile }.forEach { println(it.readText()) }
        println("Compose reports location: $reportsDir")
        reportsDir.walk().filter { it.isFile }.forEach { println(it.readText()) }
    }
}*/
