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

# Homebrew's parallel bottle downloads race on Xcode Cloud ("No such file or
# directory @ rb_file_s_rename - (...bottle.tar.gz.incomplete"): brew retried,
# installed every formula and still exited 1, which ended this script under
# `set -e` (2026-12-16). So download one bottle at a time, retry a failed
# install, and let the JDK check below decide.
export HOMEBREW_DOWNLOAD_CONCURRENCY=1
echo "--- installing openjdk@17"
for attempt in 1 2 3; do
    if brew install --quiet openjdk@17; then
        break
    fi
    echo "warning: brew install openjdk@17 failed (attempt $attempt of 3)" >&2
    sleep 10
done

JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
if [ ! -x "$JAVA_HOME/bin/java" ]; then
    echo "error: expected a JDK at $JAVA_HOME/bin/java, found none" >&2
    echo "       (brew --prefix openjdk@17 = $(brew --prefix openjdk@17))" >&2
    exit 1
fi
"$JAVA_HOME/bin/java" -version

# Xcode Cloud hosts get "Connection reset" from repo.maven.apache.org partway
# through Gradle's downloads, every attempt. settings.gradle.kts reads Maven
# Central from this mirror instead when the property is set. A user-level Gradle
# property reaches the Gradle run inside xcodebuild, which a shell export would not.
GRADLE_HOME_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}"
mkdir -p "$GRADLE_HOME_DIR"
echo "RUSTHUB_MAVEN_CENTRAL_MIRROR=https://maven-central.storage-download.googleapis.com/maven2/" \
    >> "$GRADLE_HOME_DIR/gradle.properties"
echo "--- Maven Central mirror set in $GRADLE_HOME_DIR/gradle.properties"

# The resets came back through the mirror too, and from dl.google.com: they are
# bursts on the Xcode Cloud host's network, whatever the repository (build 71).
# Gradle gives a request 3 retries 1 s apart, doubling, then disables the
# repository for the rest of the run. Six retries from 5 s ride out a burst of
# about two and a half minutes.
cat >> "$GRADLE_HOME_DIR/gradle.properties" <<'EOF'
systemProp.org.gradle.internal.repository.max.retries=6
systemProp.org.gradle.internal.repository.initial.backoff=5000
EOF
echo "--- Gradle repository retries raised"

# No Android SDK is installed or needed: the build only ever asks Gradle for the
# fully-qualified `:shared` task, so :androidApp is never configured.

echo "--- ci_post_clone done"
