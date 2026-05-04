package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold-start benchmarks that quantify the speedup the generated baseline
 * profile delivers. Run all three to compare:
 *  - [startupNoCompilation]                — no profile applied
 *  - [startupBaselineProfile]              — apply the bundled profile if present
 *  - [startupBaselineProfileRequired]      — fail loudly if no profile applied
 *
 * Drive with: `./gradlew :baselineprofile:connectedProductionBenchmarkAndroidTest`
 *
 * Expected (Pixel 6, API 35, AOSP-ATD): `timeToInitialDisplayMs` should drop
 * roughly 15–30 % between [startupNoCompilation] and the profile-applied runs.
 * If the gap is < 5 % the profile is probably not landing — sanity-check that
 * the AAB ships `BUNDLE-METADATA/com.android.tools.build.profiles/baseline.prof`.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupNoCompilation() = startup(CompilationMode.None())

    @Test
    fun startupBaselineProfile() = startup(
        CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.UseIfAvailable)
    )

    @Test
    fun startupBaselineProfileRequired() = startup(
        CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require)
    )

    private fun startup(compilationMode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilationMode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() },
    ) {
        startActivityAndWait()
        // Wait for the same first-interactive frame the profile generator
        // targets, so the metric corresponds to time-to-interactive, not just
        // time-to-first-frame of the splash.
        device.wait(Until.findObject(By.res("onboarding_continue_email")), 10_000L)
    }

    private companion object {
        const val TARGET_PACKAGE = "pl.cuyer.rusthub.android"
    }
}
