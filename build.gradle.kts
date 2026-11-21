// Security minimums for the AGP and other plugin toolchains.
buildscript {
    configurations.classpath {
        resolutionStrategy.eachDependency {
            val patched = mapOf(
                "org.bouncycastle:bcprov-jdk18on" to "1.85",
                "org.bouncycastle:bcpkix-jdk18on" to "1.85",
                "org.bouncycastle:bcutil-jdk18on" to "1.85",
                "org.apache.commons:commons-lang3" to "3.18.0",
                "org.jdom:jdom2" to "2.0.6.1",
                "org.bitbucket.b_c:jose4j" to "0.9.6",
                "com.google.guava:guava" to "33.7.2-jre",
                "com.google.code.gson:gson" to "2.8.9"
            )["${requested.group}:${requested.name}"]
            if (patched != null) {
                fun parts(version: String) = version.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
                val current = parts(requested.version.orEmpty())
                val minimum = parts(patched)
                val order = (0 until maxOf(current.size, minimum.size))
                    .map { (current.getOrNull(it) ?: 0).compareTo(minimum.getOrNull(it) ?: 0) }
                    .firstOrNull { it != 0 } ?: 0
                if (order < 0) {
                    useVersion(patched)
                    because("Use the patched minimum for vulnerable build tooling dependencies")
                }
            }
        }
    }
}

plugins {
    //trick: for the same plugin versions in all sub-modules
    alias(libs.plugins.androidApplication).apply(false)
    alias(libs.plugins.androidKotlinMultiplatformLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.composeCompiler).apply(false)
    alias(libs.plugins.composeMultiplatform).apply(false)
    alias(libs.plugins.ossLicenses).apply(false)
    alias(libs.plugins.compose.stability.analyzer).apply(false)
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
}

// The VK ID manifest-placeholders plugin used to be applied here. Its whole job
// was setting the four placeholders the VK ID library's own manifest declares,
// so :androidApp sets them directly instead - see its defaultConfig.
//
// It had to go: `vkid.manifest.placeholders:1.1.0` is not published anywhere
// reachable (404 on the Gradle Plugin Portal, Maven Central and all three VK
// artifactory repos), so it only ever resolved from an already-warm Gradle
// cache. Being in the root plugins block, every invocation resolved it -
// including the iOS-only :shared:embedAndSignAppleFrameworkForXcode that Xcode
// runs, which is how Xcode Cloud found it.

// Each module has an independent plugin classpath and runtime/tooling dependencies.
subprojects {
    fun org.gradle.api.artifacts.Configuration.useSecurityMinimums() {
        resolutionStrategy.eachDependency {
            val patched = mapOf(
                "org.bouncycastle:bcprov-jdk18on" to "1.85",
                "org.bouncycastle:bcpkix-jdk18on" to "1.85",
                "org.bouncycastle:bcutil-jdk18on" to "1.85",
                "org.apache.commons:commons-lang3" to "3.18.0",
                "commons-io:commons-io" to "2.16.1",
                "org.apache.httpcomponents:httpclient" to "4.5.14",
                "io.opentelemetry:opentelemetry-api" to "1.67.0",
                "org.jdom:jdom2" to "2.0.6.1",
                "org.bitbucket.b_c:jose4j" to "0.9.6",
                "com.google.guava:guava" to "33.7.2-jre",
                "com.google.code.gson:gson" to "2.8.9",
                "com.google.protobuf:protobuf-javalite" to "4.36.2"
            )["${requested.group}:${requested.name}"]
            if (patched != null) {
                fun parts(version: String) = version.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
                val current = parts(requested.version.orEmpty())
                val minimum = parts(patched)
                val order = (0 until maxOf(current.size, minimum.size))
                    .map { (current.getOrNull(it) ?: 0).compareTo(minimum.getOrNull(it) ?: 0) }
                    .firstOrNull { it != 0 } ?: 0
                if (order < 0) {
                    useVersion(patched)
                    because("Use the patched minimum for vulnerable dependencies")
                }
            }
        }
    }
    buildscript.configurations.configureEach { useSecurityMinimums() }
    configurations.configureEach { useSecurityMinimums() }
}
