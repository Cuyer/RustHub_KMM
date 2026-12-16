enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
pluginManagement {
    // Xcode Cloud hosts get "Connection reset" from repo.maven.apache.org once a
    // build has downloaded a few hundred files, so the Kotlin framework phase dies
    // (2026-11, 2026-12-16). There ci_post_clone.sh sets this property and Maven
    // Central is read from that mirror instead, ahead of the plugin portal, whose
    // redirects lead to repo.maven.apache.org. Unset everywhere else.
    val mavenCentralMirror = providers.gradleProperty("RUSTHUB_MAVEN_CENTRAL_MIRROR").orNull
    repositories {
        google()
        if (mavenCentralMirror != null) {
            maven {
                name = "MavenCentralMirror"
                url = uri(mavenCentralMirror)
            }
        }
        gradlePluginPortal()
        if (mavenCentralMirror == null) mavenCentral()
        maven {
            url = uri("https://nexus-external.vkteam.ru/repository/maven/")
        }
        maven {
            url = uri("https://central.sonatype.com/repository/maven-snapshots/")
        }
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.google.android.gms.oss-licenses-plugin") {
                useModule("com.google.android.gms:oss-licenses-plugin:${requested.version}")
            }
        }
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// The same Maven Central mirror as in pluginManagement above (Xcode Cloud only).
val mavenCentralMirror = providers.gradleProperty("RUSTHUB_MAVEN_CENTRAL_MIRROR").orNull

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        if (mavenCentralMirror != null) {
            maven {
                name = "MavenCentralMirror"
                url = uri(mavenCentralMirror)
            }
        } else {
            mavenCentral()
        }
        maven {
            url = uri("https://nexus-external.vkteam.ru/repository/maven/")
        }
        maven {
            url = uri("https://central.sonatype.com/repository/maven-snapshots/")
        }
    }
}

rootProject.name = "RustHub"
include(":androidApp")
include(":shared")
include(":baselineprofile")
