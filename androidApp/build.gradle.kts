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
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("stability_config.conf"))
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
            minorApiLevel = 0
        }
    }

    val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
    val productionAdMobAppId = "ca-app-pub-4286204280518303~8742406086"
    val testNativeAdUnitId = "ca-app-pub-3940256099942544/2247696110"
    val testBannerAdUnitId = "ca-app-pub-3940256099942544/9214589741"
    val debugAdMobTestDeviceIds =
        providers.environmentVariable("ADMOB_TEST_DEVICE_IDS").orNull ?: ""
    val vkIdClientId = providers.gradleProperty("VKID_CLIENT_ID")
        .orElse(providers.environmentVariable("VKID_CLIENT_ID"))
        .orNull ?: ""
    val vkIdClientSecret = providers.gradleProperty("VKID_CLIENT_SECRET")
        .orElse(providers.environmentVariable("VKID_CLIENT_SECRET"))
        .orNull ?: ""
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
        versionCode = 242
        versionName = project.property("VERSION_NAME") as String
        manifestPlaceholders["adMobAppId"] = testAdMobAppId
        buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
        buildConfigField("String", "VKID_CLIENT_ID", "\"$vkIdClientId\"")
        buildConfigField("String", "VKID_CLIENT_SECRET", "\"$vkIdClientSecret\"")
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$googleClientId\"")
        buildConfigField("String", "SERVER_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "ITEM_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "MONUMENT_LIST_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "SERVER_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "ITEM_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
        buildConfigField("String", "SERVER_LIST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "ITEM_LIST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "MONUMENT_LIST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "SERVER_DETAILS_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "ITEM_DETAILS_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "MONUMENT_DETAILS_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
        buildConfigField("String", "DEBUG_ADMOB_TEST_DEVICE_IDS", "\"$debugAdMobTestDeviceIds\"")
        // Google test rewarded ad unit ID — replaced per-flavor in production.
        buildConfigField(
            "String",
            "REWARDED_AD_UNIT_ID",
            "\"ca-app-pub-3940256099942544/5224354917\"",
        )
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
            buildConfigField(
                "String",
                "SERVER_LIST_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/9455691951\""
            )
            buildConfigField(
                "String",
                "ITEM_LIST_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/2546063435\""
            )
            buildConfigField(
                "String",
                "MONUMENT_LIST_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/9657048103\""
            )
            buildConfigField(
                "String",
                "SERVER_DETAILS_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/5516446940\""
            )
            buildConfigField(
                "String",
                "ITEM_DETAILS_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/2877235925\""
            )
            buildConfigField(
                "String",
                "MONUMENT_DETAILS_ADMOB_BANNER_AD_ID",
                "\"ca-app-pub-4286204280518303/2873366499\""
            )
            buildConfigField(
                "String",
                "REWARDED_AD_UNIT_ID",
                "\"ca-app-pub-4286204280518303/4301537816\"",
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
            buildConfigField(
                "String",
                "MONUMENT_LIST_ADMOB_NATIVE_AD_ID",
                "\"$testNativeAdUnitId\""
            )
            buildConfigField(
                "String",
                "SERVER_DETAILS_ADMOB_NATIVE_AD_ID",
                "\"$testNativeAdUnitId\""
            )
            buildConfigField("String", "ITEM_DETAILS_ADMOB_NATIVE_AD_ID", "\"$testNativeAdUnitId\"")
            buildConfigField(
                "String",
                "MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID",
                "\"$testNativeAdUnitId\""
            )
            buildConfigField("String", "SERVER_LIST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
            buildConfigField("String", "ITEM_LIST_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
            buildConfigField(
                "String",
                "MONUMENT_LIST_ADMOB_BANNER_AD_ID",
                "\"$testBannerAdUnitId\""
            )
            buildConfigField(
                "String",
                "SERVER_DETAILS_ADMOB_BANNER_AD_ID",
                "\"$testBannerAdUnitId\""
            )
            buildConfigField("String", "ITEM_DETAILS_ADMOB_BANNER_AD_ID", "\"$testBannerAdUnitId\"")
            buildConfigField(
                "String",
                "MONUMENT_DETAILS_ADMOB_BANNER_AD_ID",
                "\"$testBannerAdUnitId\""
            )
            buildConfigField(
                "String",
                "DEBUG_ADMOB_TEST_DEVICE_IDS",
                "\"$debugAdMobTestDeviceIds\""
            )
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

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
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
    implementation(libs.firebase.performance)
    implementation(libs.google.auth)
    implementation(libs.play.review.ktx)
    implementation(libs.play.billing)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.compat)
    implementation(libs.google.play.app.update)
    implementation(libs.google.play.app.update.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.ads.mobile.sdk.nextgen)
    //implementation(libs.yandex.admob.adapter)
    implementation(libs.inmobi.admob.adapter)
    implementation(libs.meta.admob.adapter)
    implementation(libs.vungle.admob.adapter)
    implementation(libs.mytarget.admob.adapter)
    implementation(libs.unity.admob.adapter)
    implementation(libs.unity.ads.sdk)
    implementation(libs.play.services.oss.licenses)
    debugImplementation(libs.compose.ui.tooling)
}
