package pl.cuyer.rusthub.util

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import kotlin.test.Test

class FarmingInterstitialControllerTest {

    private val adManager = mockk<InterstitialAdManager>(relaxed = true) {
        every { isReady } returns MutableStateFlow(true)
    }
    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val remoteConfig = mockk<RemoteConfig> {
        every { getLong(RemoteConfigKeys.ADS_FARMING_MIN_INTERVAL_MINUTES) } returns 10L
        every { getLong(RemoteConfigKeys.ADS_FARMING_MAX_PER_DAY) } returns 3L
        every { getLong(RemoteConfigKeys.ADS_FARMING_FREE_SOLVES) } returns 0L
    }
    private val storage = mockk<FarmingInterstitialPacingStorage> {
        coEvery { addCompletedSolve() } returns 1L
        coEvery { getCompletedSolves() } returns 1L
        coEvery { getRecentShows() } returns emptyList()
    }

    @Test
    fun `a planner show inside the interval is a cooldown for Farming`() = runTest {
        val plannerShow = kotlin.time.Clock.System.now().toEpochMilliseconds() - 60_000L
        val electricityStorage = mockk<ElectricityInterstitialPacingStorage> {
            coEvery { getRecentShows() } returns listOf(plannerShow)
        }
        val controller = FarmingInterstitialController(
            interstitialAdManager = adManager,
            pacingStorage = storage,
            electricityStorage = electricityStorage,
            remoteConfig = remoteConfig,
            analytics = analytics,
        )
        controller.updateEligibility(true)
        controller.onSolveCompleted()

        controller.onLeftFarming(Any(), towardsTab = true)

        verify { analytics.log(AnalyticsEvent.FarmingInterstitialOpportunity("cooldown")) }
        verify(exactly = 0) { adManager.showAd(any(), any(), any()) }
    }
}
