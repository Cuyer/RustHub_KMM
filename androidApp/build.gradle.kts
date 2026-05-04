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
        // Benchmark-only fields. Empty/false in regular builds; populated in
        // the `benchmark` build type below. These exist on every variant so
        // the shared code can read them unconditionally.
        buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"\"")
        buildConfigField("Boolean", "SKIP_UMP_FOR_BENCHMARK", "false")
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

        // Used by the macrobenchmark / baseline profile generator. Mirrors
        // release (R8 minify on, shrinkResources on) so the generated rules
        // match shipped class names, but is signed with the debug key so the
        // harness can install it on any test device. See
        // docs/baseline-profile.md for the regen runbook.
        create("benchmark") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            isProfileable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-benchmark.pro"
            )

            // Stable App Check debug token: avoids the per-install UUID churn
            // that requires manual paste into the Firebase Console after every
            // benchmark APK install. Register the value once on Firebase
            // Console → App Check → Manage debug tokens, then store it in
            // ~/.gradle/gradle.properties or shell env. See runbook.
            val staticAppCheckToken = providers.gradleProperty("FIREBASE_APP_CHECK_DEBUG_TOKEN")
                .orElse(providers.environmentVariable("FIREBASE_APP_CHECK_DEBUG_TOKEN"))
                .orNull ?: ""
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"$staticAppCheckToken\"")
            // The benchmark CUJ launches the app and immediately drives the
            // onboarding CTA; the UMP consent form would otherwise block the
            // first frame and make the journey non-deterministic. The shared
            // AdsSessionCoordinator short-circuits when this flag is true.
            buildConfigField("Boolean", "SKIP_UMP_FOR_BENCHMARK", "true")
        }
    }
}

baselineProfile {
    // Profiles are committed under
    // androidApp/src/<flavor>/generated/baselineProfiles/. We deliberately keep
    // them per-flavor (not merged into main) so we can iterate on the
    // production flavor without churning irrelevant dev-only paths.
    //
    // Notes on what we deliberately DO NOT set here:
    //  - `baselineProfileRulesRewrite` (formerly `enableR8BaselineProfileRewrite`)
    //    is marked experimental in 1.5.0-alpha05 and Google's own DSL kdoc warns
    //    it is "currently not working properly"
    //    (https://issuetracker.google.com/issue?id=271172067). We rely on R8's
    //    built-in human-readable profile rewriter instead, which works
    //    correctly because the benchmark variant uses `-dontobfuscate` so
    //    generated rules carry original class names that R8 can map.
    mergeIntoMain = false
    saveInSrc = true
    automaticGenerationDuringBuild = false
    baselineProfileOutputDir = "generated/baselineProfiles"
}


dependencies {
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
    debugImplementation(libs.firebase.appcheck.debug)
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
    // Installs the bundled baseline + startup profiles at first launch on
    // devices where the platform's profileinstaller doesn't run automatically.
    implementation(libs.androidx.profileinstaller)
    // Wires :baselineprofile as the producer for `generate…BaselineProfile`
    // tasks. The plugin handles variant matching against the `benchmark`
    // build type declared above.
    "baselineProfile"(project(":baselineprofile"))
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
