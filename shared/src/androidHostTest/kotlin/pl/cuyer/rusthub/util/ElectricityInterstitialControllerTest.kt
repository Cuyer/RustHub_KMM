package pl.cuyer.rusthub.util

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityInterstitialControllerTest {

    private val dispatcher = StandardTestDispatcher()
    private val activity = Any()

    private val adManager = mockk<InterstitialAdManager>(relaxed = true) {
        every { isReady } returns MutableStateFlow(true)
    }
    private val analytics = mockk<AppAnalytics>(relaxed = true)
    private val remoteConfig = mockk<RemoteConfig> {
        every { getLong(RemoteConfigKeys.ADS_ELECTRICITY_MIN_INTERVAL_MINUTES) } returns 10L
        every { getLong(RemoteConfigKeys.ADS_ELECTRICITY_MAX_PER_DAY) } returns 3L
        every { getLong(RemoteConfigKeys.ADS_ELECTRICITY_FREE_SESSIONS) } returns 0L
    }

    /** The planner's own stored counters, in memory. */
    private var sessions = 0L
    private var shows = emptyList<Long>()
    private val storage = mockk<ElectricityInterstitialPacingStorage> {
        coEvery { getCompletedSessions() } answers { sessions }
        coEvery { addCompletedSession() } answers { ++sessions }
        coEvery { getRecentShows() } answers { shows }
        coEvery { setRecentShows(any()) } answers { shows = firstArg() }
    }
    private var farmingShows = emptyList<Long>()
    private val farmingStorage = mockk<FarmingInterstitialPacingStorage> {
        coEvery { getRecentShows() } answers { farmingShows }
    }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.controller(canShowAds: Boolean = true) =
        ElectricityInterstitialController(
            interstitialAdManager = adManager,
            pacingStorage = storage,
            farmingStorage = farmingStorage,
            remoteConfig = remoteConfig,
            analytics = analytics,
            scope = backgroundScope,
        ).also { it.updateEligibility(canShowAds) }

    private fun opportunity(outcome: String) =
        AnalyticsEvent.ElectricityInterstitialOpportunity(outcome)

    @Test
    fun `a leave after an engaged session logs the opportunity and shows`() =
        runTest(dispatcher) {
            val controller = controller()
            controller.onSessionEngaged()
            runCurrent()

            controller.onLeftEditor(activity)

            verify { adManager.startPreloading() }
            verify { analytics.log(opportunity("shown")) }
            verify { adManager.showAd(activity, any(), any()) }
        }

    @Test
    fun `a leave without engagement does nothing`() = runTest(dispatcher) {
        val controller = controller()

        controller.onLeftEditor(activity)

        verify(exactly = 0) { analytics.log(any()) }
        verify(exactly = 0) { adManager.showAd(any(), any(), any()) }
    }

    @Test
    fun `one engagement covers one leave`() = runTest(dispatcher) {
        val controller = controller()
        controller.onSessionEngaged()
        runCurrent()

        controller.onLeftEditor(activity)
        controller.onLeftEditor(activity)

        verify(exactly = 1) { analytics.log(any()) }
        verify(exactly = 1) { adManager.showAd(any(), any(), any()) }
    }

    @Test
    fun `external navigation consumes the arm without showing`() = runTest(dispatcher) {
        val controller = controller()
        controller.onSessionEngaged()
        runCurrent()

        controller.onExternalNavigation()
        controller.onLeftEditor(activity)

        verify(exactly = 0) { analytics.log(any()) }
        verify(exactly = 0) { adManager.showAd(any(), any(), any()) }
    }

    @Test
    fun `no ads eligibility logs nothing and shows nothing`() = runTest(dispatcher) {
        val controller = controller(canShowAds = false)
        controller.onSessionEngaged()
        runCurrent()

        controller.onLeftEditor(activity)

        verify(exactly = 0) { adManager.startPreloading() }
        verify(exactly = 0) { analytics.log(any()) }
        verify(exactly = 0) { adManager.showAd(any(), any(), any()) }
    }

    @Test
    fun `a Farming show inside the interval is a cooldown`() = runTest(dispatcher) {
        farmingShows = listOf(kotlin.time.Clock.System.now().toEpochMilliseconds() - 60_000L)
        val controller = controller()
        controller.onSessionEngaged()
        runCurrent()

        controller.onLeftEditor(activity)

        verify(exactly = 0) { adManager.startPreloading() }
        verify { analytics.log(opportunity("cooldown")) }
        verify(exactly = 0) { adManager.showAd(any(), any(), any()) }
    }

    @Test
    fun `zero free sessions can show on the first leave`() = runTest(dispatcher) {
        val controller = controller()
        controller.onSessionEngaged()
        runCurrent()

        controller.onLeftEditor(activity)

        kotlin.test.assertEquals(1L, sessions)
        kotlin.test.assertEquals(1, shows.size)
        verify { analytics.log(opportunity("shown")) }
    }
}
