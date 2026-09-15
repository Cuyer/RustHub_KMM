-dontwarn org.slf4j.impl.StaticLoggerBinder

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes LineNumberTable
-keepattributes Signature, InnerClasses, EnclosingMethod

# If you keep the line number information, uncomment this to
# hide the original source file name.
-renamesourcefileattribute SourceFile

# Flatten every class R8 is free to rename into a single synthetic package.
# Raises the Play Console "obfuscation rate" / "optimization rate" score by
# letting R8 merge and relocate classes across their original package
# boundaries; classes matched by an explicit -keep below are unaffected.
-repackageclasses ''

# 1) Keep the core resource‐descriptor classes
-keep class dev.icerock.moko.resources.desc.** { *; }

-keep class pl.cuyer.rusthub.SharedRes$images { *; }

# Firebase App Check debug provider.
#
# `RustHubApplication.installAppCheckProvider` reaches this factory reflectively
# (`Class.forName(...).getDeclaredMethod("getInstance")`) because it must not
# hard-fail if the artifact ever leaves the classpath. R8 rewrites the class
# name in the string literal but is free to rename the static factory method,
# which turns the lookup into `NoSuchMethodException: x42.getInstance` — the app
# then falls back to Play Integrity, and since benchmark APKs are debug-signed
# that attestation can never succeed. Every macrobenchmark failed at guest
# sign-in because of exactly that.
#
# Only reachable when `Settings.System.rusthub_skip_consent == "1"`, which needs
# adb or system access; the artifact itself already ships in every variant via
# `:shared`, so keeping the entry point does not widen what is in the APK.
-keep class com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory {
    public static *** getInstance();
}

# No logcat output from release builds. Debug builds are not minified, so they
# keep every log. With proguard-android-optimize.txt, R8 deletes these calls;
# isLoggable answers false, so code that checks before logging skips that work
# too. It reaches library code in the APK as well as ours. Crashlytics' own log
# buffer is not logcat and is unaffected. Shared Kotlin code logs through
# Napier, which gets no antilog outside debug (initKoin).
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int) return false;
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}
