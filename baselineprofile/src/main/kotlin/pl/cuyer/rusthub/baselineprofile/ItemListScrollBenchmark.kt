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
import pl.cuyer.rusthub.baselineprofile.Journeys.navigateToTab
import pl.cuyer.rusthub.baselineprofile.Journeys.scrollList
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

@RunWith(AndroidJUnit4::class)
@LargeTest
class ItemListScrollBenchmark {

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
            iterations = 1,
            setupBlock = {
                applyBenchmarkBypass(token)
                pressHome()
                startActivityAndWait()
                waitForAppReady()
                bypassOnboardingAsGuest()
                navigateToTab(Tag.NAV_ITEMS)
                waitForTag(Tag.ITEM_LIST, Journeys.CONTENT_TIMEOUT)
            },
            measureBlock = {
                journey("cuj_item_scroll") {
                    scrollList(Tag.ITEM_LIST, count = 5)
                }
            },
        )
    }
}
