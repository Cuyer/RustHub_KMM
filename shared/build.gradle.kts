import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinCocoapods)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kotlinSerialization)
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

    iosArm64()
    iosSimulatorArm64()

    cocoapods {
        homepage = "https://github.com/Cuyer"
        summary = "Application shared module"
        version = "1.0"
        ios.deploymentTarget = "16.0"
        podfile = project.file("../iosApp/Podfile")
        framework {
            baseName = "shared"
            isStatic = false
            export(libs.moko.resources)
        }
        xcodeConfigurationToNativeBuildType["CUSTOM_DEBUG"] = NativeBuildType.DEBUG
        xcodeConfigurationToNativeBuildType["CUSTOM_RELEASE"] = NativeBuildType.RELEASE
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
val appCheckBypassToken = providers.gradleProperty("RUSTHUB_APPCHECK_BYPASS_TOKEN")
    .orElse(providers.environmentVariable("RUSTHUB_APPCHECK_BYPASS_TOKEN"))
    .orNull ?: ""

buildkonfig {
    packageName = "pl.cuyer.rusthub"
    exposeObjectWithName = "SharedBuildConfig"
    defaultConfigs {
        buildConfigField(STRING, "VERSION_NAME", project.property("VERSION_NAME") as String)
        buildConfigField(STRING, "APP_CHECK_BYPASS_TOKEN", appCheckBypassToken)
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("room.generateKotlin", "true")
}
