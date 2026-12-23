import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

/**
 * Active Xcode developer directory (the `.../Contents/Developer` path), taken
 * from DEVELOPER_DIR when set and otherwise from `xcode-select -p`, so the
 * Apple linker options below follow whichever Xcode this machine actually uses.
 *
 * `xcode-select` is only asked on macOS. A `providers.exec` whose command cannot
 * start fails the whole configuration instead of falling through to `getOrElse`,
 * which is how every Gradle job on the Linux CI runners used to die; there the
 * Apple targets never link, so the default path is as good as any.
 */
val hostIsMacOs: Boolean = providers.systemProperty("os.name").getOrElse("").startsWith("Mac")
val appleDeveloperDir: String = providers.environmentVariable("DEVELOPER_DIR")
    .let { developerDir ->
        if (hostIsMacOs) {
            developerDir.orElse(
                providers.exec { commandLine("xcode-select", "-p") }
                    .standardOutput.asText.map { it.trim() }
            )
        } else {
            developerDir
        }
    }
    .map { it.removeSuffix("/") }
    .getOrElse("/Applications/Xcode.app/Contents/Developer")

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

composeCompiler {
    // Compose compiler reports (classes.txt/composables.txt) for the shared UI, opt-in like
    // androidApp's: ./gradlew :shared:compileAndroidMain -PcomposeReports
    // Output lands in shared/build/compose_compiler/.
    if (project.hasProperty("composeReports")) {
        reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
        metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
    }
}


// Lifecycle: the catalog's org.jetbrains.androidx.lifecycle 2.11 artifacts are
// thin wrappers over androidx.lifecycle 2.11, which Google publishes for every
// KMP target itself (the JetBrains klibs and AARs carry no classes of their
// own), so both coordinate families resolve to one ViewModel/Lifecycle class
// set. No dependencySubstitution is needed to keep them unified; the one that
// used to live here never matched anything (its "${'$'}artifact" was a literal).

kotlin {
    jvmToolchain(17)

    android {
        namespace = "pl.cuyer.rusthub"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        // Restore provider tests use a framework-only Robolectric application (Config.NONE).
        // Merging app resources here would require VKID's production manifest placeholders.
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
        val swiftLibDir = if (iosTarget.name == "iosArm64") "iphoneos" else "iphonesimulator"
        iosTarget.binaries.getTest(NativeBuildType.DEBUG).linkerOpts(
            "-L$appleDeveloperDir/Toolchains/XcodeDefault.xctoolchain/usr/lib/swift/$swiftLibDir/"
        )
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = false
            export(libs.moko.resources)
            // purchases-kmp bundles purchases-ios as Swift static archives whose
            // autolink hints pull the Swift back-compat shims. The klib bakes in
            // a search path for the Xcode it was built with, so point the linker
            // at the local toolchain's copy instead.
            //
            // Resolved from the active developer directory rather than a literal
            // /Applications/Xcode.app: any other install location (Xcode-beta,
            // a versioned Xcode-16.4.app, an Xcodes.app-managed path) leaves the
            // hardcoded path missing, and the only symptom is an undefined
            // __swift_FORCE_LOAD_$_swiftCompatibility56 at link time.
            linkerOpts("-L$appleDeveloperDir/Toolchains/XcodeDefault.xctoolchain/usr/lib/swift/$swiftLibDir/")

            // Ship the framework's privacy manifest inside shared.framework. The
            // link task is the last step that writes into the framework before
            // embedAndSignAppleFrameworkForXcode copies and code-signs it as-is,
            // so the file has to land here rather than in an Xcode phase (which
            // would run after signing and break the seal). What it declares and
            // why is documented in src/iosMain/PrivacyInfo.xcprivacy itself.
            val privacyManifest = layout.projectDirectory.file("src/iosMain/PrivacyInfo.xcprivacy")
            val frameworkDirName = "$baseName.framework"
            linkTaskProvider.configure {
                inputs.file(privacyManifest)
                doLast {
                    privacyManifest.asFile.copyTo(
                        destinationDirectory.get().asFile
                            .resolve("$frameworkDirName/PrivacyInfo.xcprivacy"),
                        overwrite = true,
                    )
                }
            }

            // Kotlin/Native keeps every local symbol in the release binary, and because
            // Gradle embeds and signs the framework itself, Xcode's strip phase never
            // sees it: 320k local symbols were 32 MB of __LINKEDIT in a 99 MB binary.
            // Crashlytics symbolicates from the dSYM, which the link task writes before
            // doLast runs (and which the embed task hands to Xcode), and CrashReporter
            // reports Kotlin exceptions as messages rather than frames, so the shipped
            // app has no use for the names. Debug frameworks keep them: lldb needs the
            // debug map for source-level Kotlin debugging.
            if (buildType == NativeBuildType.RELEASE) {
                val strip = "$appleDeveloperDir/Toolchains/XcodeDefault.xctoolchain/usr/bin/strip"
                val binaryName = baseName
                linkTaskProvider.configure {
                    doLast {
                        val binary = destinationDirectory.get().asFile
                            .resolve("$frameworkDirName/$binaryName")
                        val process = ProcessBuilder(strip, "-x", binary.absolutePath)
                            .redirectErrorStream(true)
                            .start()
                        val output = process.inputStream.bufferedReader().readText()
                        check(process.waitFor() == 0) { "strip -x failed for $binary:\n$output" }
                    }
                }
            }
        }
    }

    sourceSets {
        all {
            // purchases-kmp exposes cinterop bindings on iOS; the opt-in must be
            // consistent across the ios source-set tree, so it goes on all.
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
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
            implementation(libs.androidx.credentials.compat)
            implementation(libs.google.identity)
            implementation(libs.vk.id)
            implementation(libs.kotlin.coroutines.play.services)
            implementation(libs.google.play.app.update)
            implementation(libs.google.play.app.update.ktx)
            implementation(libs.google.play.review.ktx)
            implementation(libs.androidx.appcompat)
            implementation(libs.androidx.activity.compose)
            implementation(libs.moko.permissions.compose)
            implementation(libs.play.services.oss.licenses)
            implementation(libs.ads.mobile.sdk.nextgen)
            implementation(libs.user.messaging.platform)
            implementation(libs.play.integrity)
        }
        commonMain.dependencies {
            implementation(project.dependencies.platform(libs.koin.bom))
            // Full Compose Multiplatform UI stack: the entire app UI lives in
            // commonMain — Android and iOS render the same screens.
            api(compose.runtime)
            api(compose.foundation)
            api(compose.ui)
            // Not `compose.material3` — the stable line has no Expressive APIs.
            api(libs.compose.multiplatform.material3)
            api(libs.compose.multiplatform.wsc)
            api(libs.compose.multiplatform.adaptive)
            api(libs.compose.multiplatform.adaptive.nav3)
            api(libs.compose.multiplatform.nav.suite)
            api(libs.koin.compose.viewmodel)
            api(compose.materialIconsExtended)
            api(libs.compose.multiplatform.ui.backhandler)
            api(libs.koin.compose)
            api(libs.moko.resources.compose)
            api(libs.androidx.navigation)
            api(libs.navigation3.multiplatform.ui)
            api(libs.androidx.navigation.viewmodel)
            api(libs.paging.compose)
            api(libs.coil.compose)
            implementation(libs.compose.shimmer)
            implementation(libs.reveal.core)
            api(libs.coil.network.ktor3)
            implementation(libs.purchases.core)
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
            api(libs.lifecycle.viewmodel.core)
            implementation(libs.lifecycle.runtime)
            implementation(libs.paging)
            implementation(libs.immutable.list)
            api(libs.moko.resources)
            implementation(libs.moko.permissions)
            implementation(libs.moko.permissions.notifications)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ktor.client.mock)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.robolectric)
            implementation(libs.mockk)
            implementation(libs.kotlin.coroutines.test)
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

// Moko's Android StringResource values refer to generated R.string fields even when a test
// supplies its own text resolver. Keep those IDs on the host runtime classpath without enabling
// Android resource/manifest merging (which requires VKID's production placeholders). AGP's
// public compileClasspath retains the R generator task dependency and avoids intermediate paths.
extensions.configure<KotlinMultiplatformAndroidComponentsExtension> {
    onVariants { variant ->
        val resourceClasses = variant.compileClasspath.filter { it.name == "R.jar" }
        variant.hostTests.values.forEach { hostTest ->
            hostTest.configureTestTask { testTask ->
                testTask.classpath += resourceClasses
            }
        }
    }
}

// iOS ships every SVG under moko-resources/images through an asset catalog, and
// actool rasterises each one at 1x/2x/3x of the SVG's intrinsic size (the viewBox
// when width/height are missing). The 640x480 flag-icons files came out as
// 1920x1440 bitmaps: 72 MB of a 210 MB App Store listing, and an 11 MB decode per
// flag in the server list. Every SVG root therefore carries a width/height a
// little above its largest on-screen size (flags 48x36 for a 28.dp slot,
// illustrations 240 wide for a 184.dp tile). Android converts the same files to
// VectorDrawables, so there the attributes only set the default dp size.
// actool also draws a few constructs wrong, e.g. a <use> with a size; SvgResourcesTest
// lists them.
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

// RevenueCat public SDK keys, one per store. Blank (the default) leaves the
// SDK unconfigured and the RevenueCat billing path inert — see
// RevenueCatBillingRepository. Supply via env/property once the RC project exists.
val revenueCatGoogleKey = providers.gradleProperty("RUSTHUB_RC_GOOGLE_KEY")
    .orElse(providers.environmentVariable("RUSTHUB_RC_GOOGLE_KEY"))
    .orNull ?: ""
val revenueCatAppleKey = providers.gradleProperty("RUSTHUB_RC_APPLE_KEY")
    .orElse(providers.environmentVariable("RUSTHUB_RC_APPLE_KEY"))
    .orNull ?: ""

buildkonfig {
    packageName = "pl.cuyer.rusthub"
    exposeObjectWithName = "SharedBuildConfig"
    defaultConfigs {
        buildConfigField(STRING, "VERSION_NAME", project.property("VERSION_NAME") as String)
        buildConfigField(STRING, "APP_CHECK_BYPASS_TOKEN", appCheckBypassToken)
        buildConfigField(STRING, "BASE_URL", baseUrl)
        buildConfigField(STRING, "REVENUECAT_API_KEY", revenueCatGoogleKey)
    }
    targetConfigs {
        create("iosArm64") {
            buildConfigField(STRING, "REVENUECAT_API_KEY", revenueCatAppleKey)
        }
        create("iosSimulatorArm64") {
            buildConfigField(STRING, "REVENUECAT_API_KEY", revenueCatAppleKey)
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("room.generateKotlin", "true")
    // Room checks this many statements (about one per column) per generated onValidateSchema
    // method. The default of 300 put all 33 tables in one, which had reached 65,283 of the JVM's
    // 65,535 bytes: every table's suspending read saves and restores the locals of all tables
    // before it, so the size grows with the square of the table count.
    arg("room.validationSplitSize", "50")
}
