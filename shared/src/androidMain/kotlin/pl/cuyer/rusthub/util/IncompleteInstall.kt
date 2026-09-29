package pl.cuyer.rusthub.util

import android.content.Context
import android.os.Build
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.util.zip.ZipFile

/**
 * Recognises an install that is missing this device's native libraries.
 *
 * Play delivers the app as a base APK plus config splits, and the native libraries
 * (`libsqliteJni.so` among them) live only in the ABI split. Android 13 and later refuse
 * a base APK without the splits it declares in `android:requiredSplitTypes`; Android 12
 * and older install it, and the app then dies the first time Room opens the database
 * with `UnsatisfiedLinkError: dlopen failed: library "libsqliteJni.so" not found` (every
 * later attempt: `NoClassDefFoundError` on the driver's native loader). Such installs
 * come from outside Play. From 1.8.31 (September 2026) one automated device, a Pixel 6
 * Pro on Android 12 geolocated to Boardman, Oregon, with no official Play Store, freshly
 * installed each release within days of it shipping, usually without that split, and
 * crashed within seconds.
 *
 * No code can make that install work, so the only question is whether its crashes
 * count; see `RustHubApplication.applyCrashlyticsCollectionPolicy`.
 */
object IncompleteInstall {

    /**
     * True when the bundled SQLite library cannot load *and* no APK of this install
     * carries native code for an ABI the device supports.
     *
     * The second half keeps real bugs visible: a library that is packaged but fails to
     * load (a broken `.so`, a renamed library, a missing symbol) is not an incomplete
     * install, and its crashes must still reach Crashlytics.
     *
     * Loads the SQLite library as a side effect, which Room does on its first query
     * anyway, so call it off the main thread.
     */
    fun isMissingNativeLibraries(context: Context): Boolean =
        !canOpenBundledSqlite() && !hasNativeCodeForThisDevice(context)

    // `open` is what loads the library (through the driver's NativeLibraryObject);
    // `threadingMode` would call into it without loading it first.
    private fun canOpenBundledSqlite(): Boolean =
        runCatching { BundledSQLiteDriver().open(":memory:").close() }.isSuccess

    // Only reached when the library failed to load, so a working install never reads
    // its APKs here. An APK that cannot be read counts as carrying native code: when
    // unsure, keep reporting.
    private fun hasNativeCodeForThisDevice(context: Context): Boolean {
        val info = context.applicationInfo
        val apks = listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()
        val abiDirs = Build.SUPPORTED_ABIS.map { abi -> "lib/$abi/" }
        return apks.any { apk ->
            runCatching {
                ZipFile(apk).use { zip ->
                    zip.entries().asSequence().any { entry ->
                        abiDirs.any { entry.name.startsWith(it) }
                    }
                }
            }.getOrDefault(true)
        }
    }
}
