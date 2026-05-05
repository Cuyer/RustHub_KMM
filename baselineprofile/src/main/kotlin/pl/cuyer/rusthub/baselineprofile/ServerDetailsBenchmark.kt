package pl.cuyer.rusthub.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.cuyer.rusthub.baselineprofile.Journeys.Tag
import pl.cuyer.rusthub.baselineprofile.Journeys.applyBenchmarkBypass
import pl.cuyer.rusthub.baselineprofile.Journeys.appCheckDebugTokenFromArgs
import pl.cuyer.rusthub.baselineprofile.Journeys.bypassOnboardingAsGuest
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.openFirstItem
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Measures frame timing for the navigation list-item → server-details
 * transition. The pull-to-refresh + paged content makes the source list a
 * frame-budget hot spot, and the destination's hero/topbar animations are
 * the second one — measuring both together exposes regressions that show
 * up only when the two animate concurrently.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ServerDetailsBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun openDetailsBaseline() = run(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun openDetailsNone() = run(CompilationMode.None())

    private fun run(compilationMode: CompilationMode) {
        val token = appCheckDebugTokenFromArgs()
        rule.measureRepeated(
            packageName = packageNameOrThrow(),
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.WARM,
            iterations = 1,
            setupBlock = {
                applyBenchmarkBypass(token)
                pressHome()
                startActivityAndWait()
                waitForAppReady()
                bypassOnboardingAsGuest()
                waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
            },
            measureBlock = {
                journey("cuj_server_details") {
                    openFirstItem(Tag.SERVER_LIST, Tag.SERVER_LIST_ITEM)
                    waitForTag(Tag.SERVER_DETAILS_ROOT)
                    step("server.back") { device.pressBack(); device.waitForIdle() }
                    waitForTag(Tag.SERVER_LIST)
                }
            },
        )
    }
}
