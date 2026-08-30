import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.mokoMultiplatformResources)
    alias(libs.plugins.buildKonfig)
}

kotlin {
    jvmToolchain(17)

    android {
        namespace = "pl.cuyer.rusthub"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = 0
            }
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        withHostTest {}
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    // Direct Xcode integration. The iOS app builds and embeds this framework
    // through the embedAndSignAppleFrameworkForXcode build phase rather than
    // receiving it as a pod — the Kotlin CocoaPods plugin is on its way out and
    // CocoaPods trunk goes read-only at the end of 2026.
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = false
            export(libs.moko.resources)
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.androidx.datastore)
            implementation(libs.androidx.security.crypto)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.compose)
            implementation(libs.androidx.navigation)
            implementation(libs.androidx.work.runtime)
            implementation(libs.ktor.client.okhttp)
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.messaging)
            implementation(libs.firebase.installations)
            implementation(libs.firebase.crashlytics)
            implementation(libs.firebase.appcheck.playintegrity)
            implementation(libs.firebase.appcheck.debug)
            implementation(libs.firebase.config)
            implementation(libs.google.auth)
            implementation(libs.androidx.credentials)
            implementation(libs.google.identity)
            implementation(libs.vk.id)
            implementation(libs.kotlin.coroutines.play.services)
            implementation(libs.google.play.app.update)
            implementation(libs.google.play.app.update.ktx)
            implementation(libs.play.billing)
            implementation(libs.androidx.appcompat)
            implementation(libs.ads.mobile.sdk.nextgen)
            implementation(libs.user.messaging.platform)
            implementation(libs.play.integrity)
        }
        commonMain.dependencies {
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.compose.runtime)
            implementation(libs.koin.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.serialization)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.logging)
            implementation(libs.ktor.auth)
            implementation(libs.ktor.client.encoding)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.androidx.datastore)
            implementation(libs.kotlin.serialization.protobuf)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.room.paging)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlin.coroutines.core)
            implementation(libs.kotlin.datetime)
            implementation(libs.napier)
            implementation(libs.lifecycle.viewmodel)
            implementation(libs.lifecycle.runtime)
            implementation(libs.paging)
            implementation(libs.immutable.list)
            api(libs.moko.resources)
            implementation(libs.moko.permissions)
            implementation(libs.moko.permissions.notifications)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        getByName("androidHostTest").dependencies {
            // `sqlite-bundled` resolves to the AAR, whose native library is
            // built for Android ABIs only. Host tests run on a plain JVM, so
            // the migration tests need the JVM-native variant to open a
            // BundledSQLiteDriver connection.
            implementation(libs.androidx.sqlite.bundled.jvm)
        }
        iosMain.dependencies {
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.ktor.client.darwin)

            // Compose Multiplatform UI lives here rather than commonMain for now:
            // this keeps androidApp on its own androidx Compose stack until the
            // port is ready to switch it, while :shared stays the single
            // framework — which it must be, because moko-resources packages
            // RustHub:shared.bundle inside it. See ios-cmp-migration/findings.md.
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            // Not `compose.material3` — the stable line has no Expressive APIs.
            implementation(libs.compose.multiplatform.material3)
            implementation(compose.materialIconsExtended)
            implementation(libs.lifecycle.runtime)
            implementation(libs.moko.resources.compose)
            implementation(libs.androidx.navigation)
            implementation(libs.navigation3.multiplatform.ui)
            implementation(libs.paging.compose)
            implementation(libs.coil.compose)
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

multiplatformResources {
    resourcesPackage.set("pl.cuyer.rusthub")
    resourcesClassName.set("SharedRes")
}

// Optional shared-secret value forwarded to the backend's
// `X-AppCheck-Bypass` header. Populated only for benchmark / baseline-profile
// builds via the `RUSTHUB_APPCHECK_BYPASS_TOKEN` Gradle property or env var;
// when unset (the default), the field is empty and the client sends a real
// Firebase App Check token instead. Treated as a credential — keep it out of
// VCS and out of regular release builds.
// Base URL for the iOS build. Android picks its own per product flavor, so this
// only affects iOS. Defaults to production; override with
// `-PRUSTHUB_BASE_URL=https://api.dev.rusthub.me/` or the matching env var.
val baseUrl = providers.gradleProperty("RUSTHUB_BASE_URL")
    .orElse(providers.environmentVariable("RUSTHUB_BASE_URL"))
    .orNull ?: "https://api.rusthub.me/"

val appCheckBypassToken = providers.gradleProperty("RUSTHUB_APPCHECK_BYPASS_TOKEN")
    .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_BYPASS_TOKEN"))
    .orNull ?: ""

buildkonfig {
    packageName = "pl.cuyer.rusthub"
    exposeObjectWithName = "SharedBuildConfig"
    defaultConfigs {
        buildConfigField(STRING, "VERSION_NAME", project.property("VERSION_NAME") as String)
        buildConfigField(STRING, "APP_CHECK_BYPASS_TOKEN", appCheckBypassToken)
        buildConfigField(STRING, "BASE_URL", baseUrl)
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("room.generateKotlin", "true")
}
