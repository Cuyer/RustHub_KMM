package pl.cuyer.rusthub.presentation.features.console

import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionState
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import dev.icerock.moko.permissions.DeniedAlwaysException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.console_following_detected_wipe
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.SetWipeAlertPromptShownUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleConsoleFavouriteUseCase
import pl.cuyer.rusthub.error_add_favourite
import pl.cuyer.rusthub.following_alerts_off
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.unfollowed_server
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleFollowCoordinatorTest {
    private val toggle = mockk<ToggleConsoleFavouriteUseCase>()
    private val permissions = mockk<PermissionsController>()
    private val getPreferences = mockk<GetUserPreferencesUseCase>()
    private val markPromptShown = mockk<SetWipeAlertPromptShownUseCase>()
    private val strings = mockk<StringProvider>()
    private val consoleCache = mockk<ConsoleServerCacheDataSource>(relaxed = true)
    private val committed = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { consoleCache.committedFollows } returns committed
        every { toggle(any(), any()) } returns flowOf(Result.Success(Unit))
        coEvery { permissions.isPermissionGranted(Permission.REMOTE_NOTIFICATION) } returns true
        coEvery { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) } returns PermissionState.Granted
        every { getPreferences() } returns flowOf(UserPreferences())
        coEvery { markPromptShown() } returns Unit
        every { strings.get(any(), *anyVararg()) } returns "detected"
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun coordinator() = ConsoleFollowCoordinator(
        toggleConsoleFavouriteUseCase = toggle,
        permissionsController = permissions,
        snackbarController = SnackbarController,
        stringProvider = strings,
        getUserPreferencesUseCase = getPreferences,
        setWipeAlertPromptShownUseCase = markPromptShown,
        consoleServerCache = consoleCache,
    )

    private fun request(following: Boolean = false) = ConsoleFollowRequest(
        hashId = "hash",
        serverName = "Bloodforge",
        isFollowing = following,
    )

    private suspend fun TestScope.expectEvent(expected: String, action: suspend () -> Unit) {
        val event = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            assertEquals(expected, SnackbarController.events.first().message)
        }
        action()
        event.join()
    }

    @Test
    fun successfulFollowUsesNetworkAndAnnouncesDetectedWipeAlerts() = runTest {
        val coordinator = coordinator()
        expectEvent("detected") {
            val outcome = coordinator.toggleFollow(request())
            assertTrue(outcome.changed)
            assertNull(outcome.wipeAlertPrompt)
        }
        verify(exactly = 1) { toggle("hash", true) }
    }

    @Test
    fun firstFollowWithoutPermissionPromptsAfterPostAndAcceptMarksPreference() = runTest {
        coEvery { permissions.isPermissionGranted(Permission.REMOTE_NOTIFICATION) } returns false
        val coordinator = coordinator()

        val outcome = coordinator.toggleFollow(request())

        assertNotNull(outcome.wipeAlertPrompt)
        verify(exactly = 1) { toggle("hash", true) }
        coVerify(exactly = 0) { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) }
        expectEvent("detected") {
            val result = coordinator.acceptWipeAlertPrompt(outcome.wipeAlertPrompt!!)
            assertIs<WipeAlertPromptResult.Allowed>(result)
        }
        coVerify(exactly = 1) { markPromptShown() }
    }

    @Test
    fun laterFollowWithoutPermissionReturnsAlertsOffWithoutAnotherPrompt() = runTest {
        coEvery { permissions.isPermissionGranted(Permission.REMOTE_NOTIFICATION) } returns false
        every { getPreferences() } returns flowOf(UserPreferences(wipeAlertPromptShown = true))
        every { strings.get(any(), *anyVararg()) } returns "alerts off"
        val coordinator = coordinator()

        expectEvent("alerts off") {
            val outcome = coordinator.toggleFollow(request())
            assertTrue(outcome.changed)
            assertTrue(outcome.alertsOff)
            assertNull(outcome.wipeAlertPrompt)
        }
        coVerify(exactly = 0) { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) }
    }

    @Test
    fun unfollowDeletesAndShowsExistingCopyWithoutPermissionWork() = runTest {
        every { strings.get(any(), *anyVararg()) } returns "unfollowed"
        val coordinator = coordinator()

        expectEvent("unfollowed") {
            val outcome = coordinator.toggleFollow(request(following = true))
            assertTrue(outcome.changed)
        }

        verify { toggle("hash", false) }
        coVerify(exactly = 0) { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) }
    }

    @Test
    fun limitAndGenericFailureDoNotOpenPermissionPrompt() = runTest {
        every { toggle("hash", true) } returns flowOf(Result.Error(FavoriteLimitException("limit")))
        val limited = coordinator().toggleFollow(request())
        assertFalse(limited.changed)
        assertTrue(limited.limitReached)
        assertNull(limited.wipeAlertPrompt)

        every { toggle("hash", true) } returns flowOf(Result.Error(IllegalStateException("offline")))
        every { strings.get(any(), *anyVararg()) } returns "add error"
        val coordinator = coordinator()
        expectEvent("add error") {
            val failed = coordinator.toggleFollow(request())
            assertFalse(failed.changed)
            assertFalse(failed.limitReached)
        }
        coVerify(exactly = 0) { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) }
    }

    @Test
    fun guestFollowUsesTheSameNetworkPath() = runTest {
        val coordinator = coordinator()

        expectEvent("detected") { coordinator.toggleFollow(request()) }

        verify(exactly = 1) { toggle("hash", true) }
    }

    @Test
    fun unfollowOfAServerNoLongerFollowedCountsAsDone() = runTest {
        // The backend answers 404 when the follow is already gone (another screen, another
        // device, a lost response). Retrying can never succeed, so it must not read as failure.
        every { toggle("hash", false) } returns flowOf(Result.Error(NotFoundException("not followed")))
        every { strings.get(any(), *anyVararg()) } returns "unfollowed"
        val coordinator = coordinator()

        expectEvent("unfollowed") {
            assertTrue(coordinator.toggleFollow(request(following = true)).changed)
        }
        coVerify(exactly = 1) { consoleCache.onFollowChanged("hash", following = false) }
    }

    @Test
    fun onlyCommittedChangesReachTheCache() = runTest {
        val coordinator = coordinator()
        coordinator.toggleFollow(request())
        coVerify(exactly = 1) { consoleCache.onFollowChanged("hash", following = true) }

        every { toggle("hash", false) } returns flowOf(Result.Error(IllegalStateException("offline")))
        coordinator.toggleFollow(request(following = true))
        coVerify(exactly = 0) { consoleCache.onFollowChanged("hash", following = false) }

        every { toggle("hash", false) } returns flowOf(Result.Success(Unit))
        coordinator.toggleFollow(request(following = true))
        coVerify(exactly = 1) { consoleCache.onFollowChanged("hash", following = false) }
    }

    // The screens read the cache's record, which sign-out clears; a copy held here would not be.
    @Test
    fun followsAreTheCachesCommittedFollows() {
        committed.value = mapOf("hash" to true)

        assertEquals(mapOf("hash" to true), coordinator().follows.value)
    }

    @Test
    fun followStillCompletesWhenThePermissionCheckHasNoActivity() = runTest {
        // moko throws after a timeout when no Activity is bound (rotation, process death).
        coEvery { permissions.isPermissionGranted(Permission.REMOTE_NOTIFICATION) } throws IllegalStateException("no activity")
        val outcome = coordinator().toggleFollow(request())
        assertTrue(outcome.changed)
        assertNotNull(outcome.wipeAlertPrompt)
    }

    @Test
    fun acceptingThePromptWithNotificationsBlockedOffersSystemSettings() = runTest {
        coEvery { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) } returns PermissionState.DeniedAlways
        every { strings.get(any(), *anyVararg()) } returns "blocked"
        val coordinator = coordinator()
        val event = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            val sent = SnackbarController.events.first()
            assertEquals("blocked", sent.message)
            assertNotNull(sent.action)
        }

        assertEquals(WipeAlertPromptResult.Blocked, coordinator.acceptWipeAlertPrompt(ConsoleWipeAlertPrompt("hash", "Bloodforge")))
        event.join()
    }

    @Test
    fun acceptingThePromptWithoutAnActivityFallsBackToAlertsOff() = runTest {
        coEvery { permissions.getPermissionState(Permission.REMOTE_NOTIFICATION) } throws IllegalStateException("no activity")
        every { strings.get(any(), *anyVararg()) } returns "alerts off"
        val coordinator = coordinator()

        expectEvent("alerts off") {
            assertEquals(WipeAlertPromptResult.Declined, coordinator.acceptWipeAlertPrompt(ConsoleWipeAlertPrompt("hash", "Bloodforge")))
        }
    }

    @Test
    fun committedFollowUpdatesTheCache() = runTest {
        coordinator().toggleFollow(request())

        coVerify(exactly = 1) { consoleCache.onFollowChanged("hash", true) }
    }

    @Test
    fun failedFollowLeavesTheCache() = runTest {
        every { toggle("hash", true) } returns flowOf(Result.Error(IllegalStateException("offline")))
        coordinator().toggleFollow(request())
        every { toggle("hash", true) } returns flowOf(Result.Error(FavoriteLimitException("limit")))
        coordinator().toggleFollow(request())

        coVerify(exactly = 0) { consoleCache.onFollowChanged(any(), any()) }
    }

    @Test
    fun alreadyGoneUnfollowUpdatesTheCacheAsUnfollowed() = runTest {
        every { toggle("hash", false) } returns flowOf(Result.Error(NotFoundException("not followed")))

        coordinator().toggleFollow(request(following = true))

        coVerify(exactly = 1) { consoleCache.onFollowChanged("hash", false) }
    }
}
