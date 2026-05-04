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
import pl.cuyer.rusthub.baselineprofile.Journeys.scrollList
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Frame-timing benchmark for the most-traffic surface in the app — the
 * server list. Compares baseline-profile-on vs off so the "Partial(Require)"
 * row is what production users get and "None" is the lower bound.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ServerListScrollBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrollNone() = scroll(CompilationMode.None())

    @Test
    fun scrollBaseline() = scroll(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun scroll(compilationMode: CompilationMode) {
        val token = appCheckDebugTokenFromArgs()
        rule.measureRepeated(
            packageName = packageNameOrThrow(),
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.WARM,
            iterations = 8,
            setupBlock = {
                applyBenchmarkBypass(token)
                pressHome()
                startActivityAndWait()
                waitForAppReady()
                bypassOnboardingAsGuest()
                waitForTag(Tag.SERVER_LIST, Journeys.CONTENT_TIMEOUT)
            },
            measureBlock = {
                journey("cuj_server_scroll") {
                    scrollList(Tag.SERVER_LIST, count = 5)
                }
            },
        )
    }
}
