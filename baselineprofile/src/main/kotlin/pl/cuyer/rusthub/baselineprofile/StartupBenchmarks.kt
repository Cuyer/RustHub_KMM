package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Cold + warm startup benchmarks.
 *
 * Three test methods deliberately compare:
 *   * `startupColdNone`      — `CompilationMode.None`, baseline behaviour.
 *   * `startupColdBaseline`  — `CompilationMode.Partial(BaselineProfileMode.Require)`,
 *                              proves the profile this run consumes was
 *                              actually generated.
 *   * `startupWarmBaseline`  — same as above, warm start.
 *
 * `TraceSectionMetric` rows let us attribute startup against the named
 * `Trace.beginSection` blocks we added in `MainActivity.onCreate`,
 * `RustHubApplication.onCreate`, and `KoinInitializer.initKoin`. The
 * section names must stay in sync with those code sites — change one,
 * change the other.
 *
 * Run with:
 *
 *     ./gradlew :baselineprofile:pixel6Api34ProductionBenchmarkAndroidTest
 *
 * Per Android docs, run on a physical device for trustworthy numbers — the
 * GMD configured in `:baselineprofile/build.gradle.kts` is fine for
 * regression checks but its ceilings drift with host load.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupColdNone() = startup(CompilationMode.None(), StartupMode.COLD, iterations = 10)

    @Test
    fun startupColdBaseline() = startup(
        CompilationMode.Partial(BaselineProfileMode.Require),
        StartupMode.COLD,
        iterations = 10,
    )

    @Test
    fun startupWarmBaseline() = startup(
        CompilationMode.Partial(BaselineProfileMode.Require),
        StartupMode.WARM,
        iterations = 10,
    )

    @OptIn(ExperimentalMetricApi::class)
    private fun startup(
        compilationMode: CompilationMode,
        startupMode: StartupMode,
        iterations: Int,
    ) {
        val pkg = packageNameOrThrow()
        rule.measureRepeated(
            packageName = pkg,
            metrics = listOf(
                StartupTimingMetric(),
                TraceSectionMetric("RustHubApplication.onCreate"),
                TraceSectionMetric("KoinInitializer.initKoin"),
                TraceSectionMetric("MainActivity.onCreate"),
            ),
            compilationMode = compilationMode,
            startupMode = startupMode,
            iterations = iterations,
            setupBlock = {
                applyBenchmarkBypass()
                pressHome()
                // `StartupMode.COLD` asserts the process is dead before the
                // measure phase, and `pressHome()` only backgrounds it. This app
                // schedules WorkManager sync on launch, so a worker firing after
                // the harness's own kill is enough to resurrect the process and
                // fail the run with "must not be running prior to cold start".
                // Killing as the last thing setup does closes that window.
                killProcess()
            },
            measureBlock = {
                journey("cuj_startup_guest") {
                    startActivityAndWait()
                    waitForAppReady()
                    bypassOnboardingAsGuest()
                    waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
                }
            },
        )
    }
}
