#!/bin/sh
set -e

if [ -z "${RUSTHUB_RC_APPLE_KEY:-}" ]; then
    echo "error: RUSTHUB_RC_APPLE_KEY must be set in the Xcode Cloud workflow" >&2
    exit 1
fi

# Xcode Cloud images ship no Java runtime, but the app target's "Compile Kotlin
# Framework" phase runs `./gradlew :shared:embedAndSignAppleFrameworkForXcode`.
# Without a JDK the archive dies with:
#
#   The operation couldn't be completed. Unable to locate a Java Runtime.
#   Command PhaseScriptExecution failed with a nonzero exit code
#
# 17 to match the Kotlin JVM toolchain in shared/build.gradle.kts.
#
# Installing it is all this script can do. Every Xcode Cloud step runs in its own
# shell, so an `export JAVA_HOME` here would not reach xcodebuild - the build
# phase locates the JDK itself, at the Homebrew prefix this installs to.

echo "--- installing openjdk@17"
brew install --quiet openjdk@17

JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
if [ ! -x "$JAVA_HOME/bin/java" ]; then
    echo "error: expected a JDK at $JAVA_HOME/bin/java, found none" >&2
    echo "       (brew --prefix openjdk@17 = $(brew --prefix openjdk@17))" >&2
    exit 1
fi
"$JAVA_HOME/bin/java" -version

# No Android SDK is installed or needed: the build only ever asks Gradle for the
# fully-qualified `:shared` task, so :androidApp is never configured.

echo "--- ci_post_clone done"
