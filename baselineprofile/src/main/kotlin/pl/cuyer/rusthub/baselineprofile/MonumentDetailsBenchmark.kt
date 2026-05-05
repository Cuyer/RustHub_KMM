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
import pl.cuyer.rusthub.baselineprofile.Journeys.clickTag
import pl.cuyer.rusthub.baselineprofile.Journeys.hasTag
import pl.cuyer.rusthub.baselineprofile.Journeys.journey
import pl.cuyer.rusthub.baselineprofile.Journeys.navigateToTab
import pl.cuyer.rusthub.baselineprofile.Journeys.openFirstItem
import pl.cuyer.rusthub.baselineprofile.Journeys.step
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForAppReady
import pl.cuyer.rusthub.baselineprofile.Journeys.waitForTag

/**
 * Monument details exercises a HorizontalPager with up to 7 sub-pages plus
 * a top tab row. Switching to the Map tab is the heaviest sub-page (image
 * loading + zoomable map dialog wiring), so we include the swap in the
 * measure block to surface frame-pacing regressions there specifically.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class MonumentDetailsBenchmark {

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
                navigateToTab(Tag.NAV_MONUMENTS)
                waitForTag(Tag.MONUMENT_LIST, Journeys.CONTENT_TIMEOUT)
            },
            measureBlock = {
                journey("cuj_monument_details") {
                    openFirstItem(Tag.MONUMENT_LIST, Tag.MONUMENT_LIST_ITEM)
                    waitForTag(Tag.MONUMENT_DETAILS_ROOT)
                    if (hasTag(Tag.MONUMENT_TAB_MAP)) {
                        step("monument.switch_to_map") { clickTag(Tag.MONUMENT_TAB_MAP) }
                        android.os.SystemClock.sleep(400)
                    }
                    step("monument.back") { device.pressBack(); device.waitForIdle() }
                    waitForTag(Tag.MONUMENT_LIST)
                }
            },
        )
    }
}
