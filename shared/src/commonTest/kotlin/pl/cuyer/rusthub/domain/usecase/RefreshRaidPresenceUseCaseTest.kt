package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import pl.cuyer.rusthub.common.Result as DomainResult
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.model.SubscriptionState
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.config.ConfigRepository
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseRepository
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class RefreshRaidPresenceUseCaseTest {

    @Test
    fun offlineToOnlineNotificationIncludesWholeRaidSummary() {
        val result = refresh(
            raid = raid(
                steamIds = listOf(STEAM_ONE, STEAM_TWO, STEAM_THREE),
                presenceOfflineToOnlineEnabled = true,
            ),
            previousAvailability = mapOf(
                alertKey(STEAM_ONE) to OFFLINE_AVAILABILITY,
                alertKey(STEAM_TWO) to OFFLINE_AVAILABILITY,
            ),
            users = listOf(
                steamUser(STEAM_ONE, "One", personaState = 1),
                steamUser(STEAM_TWO, "Two", personaState = 0),
            ),
        )

        val notification = result.notifications.single()
        assertEquals(NotificationType.RaidPresenceOnline, notification.type)
        assertEquals(listOf("One"), notification.playerNames)
        assertEquals(
            RaidPresenceSummary(onlineCount = 1, offlineCount = 2, totalCount = 3),
            notification.presenceSummary,
        )
    }

    @Test
    fun onlineToOfflineNotificationIncludesWholeRaidSummary() {
        val result = refresh(
            raid = raid(
                steamIds = listOf(STEAM_ONE, STEAM_TWO, STEAM_THREE),
                presenceOnlineToOfflineEnabled = true,
            ),
            previousAvailability = mapOf(
                alertKey(STEAM_ONE) to ONLINE_AVAILABILITY,
                alertKey(STEAM_TWO) to OFFLINE_AVAILABILITY,
            ),
            users = listOf(
                steamUser(STEAM_ONE, "One", personaState = 0),
                steamUser(STEAM_TWO, "Two", personaState = 1),
            ),
        )

        val notification = result.notifications.single()
        assertEquals(NotificationType.RaidPresenceOffline, notification.type)
        assertEquals(listOf("One"), notification.playerNames)
        assertEquals(
            RaidPresenceSummary(onlineCount = 1, offlineCount = 2, totalCount = 3),
            notification.presenceSummary,
        )
    }

    @Test
    fun missingSteamUsersAreCountedAsOfflineInSummary() {
        val result = refresh(
            raid = raid(
                steamIds = listOf(STEAM_ONE, STEAM_TWO, STEAM_THREE),
                presenceOfflineToOnlineEnabled = true,
            ),
            previousAvailability = mapOf(
                alertKey(STEAM_ONE) to OFFLINE_AVAILABILITY,
                alertKey(STEAM_TWO) to ONLINE_AVAILABILITY,
            ),
            users = listOf(
                steamUser(STEAM_ONE, "One", personaState = 1),
                steamUser(STEAM_TWO, "Two", personaState = 1),
            ),
        )

        val notification = result.notifications.single()
        assertEquals(
            RaidPresenceSummary(onlineCount = 2, offlineCount = 1, totalCount = 3),
            notification.presenceSummary,
        )
    }

    @Test
    fun unchangedAvailabilityDoesNotCreateNotifications() {
        val result = refresh(
            raid = raid(
                steamIds = listOf(STEAM_ONE, STEAM_TWO),
                presenceOfflineToOnlineEnabled = true,
                presenceOnlineToOfflineEnabled = true,
            ),
            previousAvailability = mapOf(
                alertKey(STEAM_ONE) to ONLINE_AVAILABILITY,
                alertKey(STEAM_TWO) to OFFLINE_AVAILABILITY,
            ),
            users = listOf(
                steamUser(STEAM_ONE, "One", personaState = 1),
                steamUser(STEAM_TWO, "Two", personaState = 0),
            ),
        )

        assertTrue(result.notifications.isEmpty())
    }

    @Test
    fun duplicateSteamIdsDoNotIncreaseRaidTotal() {
        val result = refresh(
            raid = raid(
                steamIds = listOf(STEAM_ONE, STEAM_ONE, STEAM_TWO),
                presenceOfflineToOnlineEnabled = true,
            ),
            previousAvailability = mapOf(
                alertKey(STEAM_ONE) to OFFLINE_AVAILABILITY,
                alertKey(STEAM_TWO) to OFFLINE_AVAILABILITY,
            ),
            users = listOf(
                steamUser(STEAM_ONE, "One", personaState = 1),
                steamUser(STEAM_TWO, "Two", personaState = 0),
            ),
        )

        val notification = result.notifications.single()
        assertEquals(
            RaidPresenceSummary(onlineCount = 1, offlineCount = 1, totalCount = 2),
            notification.presenceSummary,
        )
    }

    @Test
    fun cancellationFromRaidObservationIsRethrown() {
        val cancellation = CancellationException("raid observation cancelled")
        val useCase = useCase(
            raidDataSource = ThrowingRaidDataSource(cancellation)
        )

        val thrown = assertFailsWith<CancellationException> {
            runBlocking { useCase(nowSeconds = NOW_SECONDS) }
        }

        assertEquals(cancellation.message, thrown.message)
    }

    @Test
    fun cancellationFromSubscriptionLookupIsRethrown() {
        val cancellation = CancellationException("subscription lookup cancelled")
        val useCase = useCase(
            raidDataSource = FakeRaidDataSource(
                listOf(
                    raid(
                        steamIds = listOf(STEAM_ONE),
                        presenceOfflineToOnlineEnabled = true,
                    )
                )
            ),
            purchaseRepository = ThrowingPurchaseRepository(cancellation),
        )

        val thrown = assertFailsWith<CancellationException> {
            runBlocking { useCase(nowSeconds = NOW_SECONDS) }
        }

        assertEquals(cancellation.message, thrown.message)
    }

    private fun refresh(
        raid: Raid,
        previousAvailability: Map<Pair<String, String>, Int>,
        users: List<SteamUser>,
    ): RefreshRaidPresenceResult {
        val steamPresenceDataSource = FakeSteamPresenceDataSource(previousAvailability)
        val useCase = useCase(
            raidDataSource = FakeRaidDataSource(listOf(raid)),
            steamPresenceDataSource = steamPresenceDataSource,
            steamRepository = FakeSteamRepository(users),
        )

        return when (val result = runBlocking { useCase(nowSeconds = NOW_SECONDS) }) {
            is DomainResult.Success -> result.data
            is DomainResult.Error -> throw AssertionError(result.exception.message)
        }
    }

    private fun useCase(
        raidDataSource: RaidDataSource,
        steamPresenceDataSource: SteamPresenceDataSource = FakeSteamPresenceDataSource(emptyMap()),
        steamRepository: SteamRepository = FakeSteamRepository(emptyList()),
        purchaseRepository: PurchaseRepository = FakePurchaseRepository(),
        authDataSource: AuthDataSource = FakeAuthDataSource(),
    ): RefreshRaidPresenceUseCase {
        return RefreshRaidPresenceUseCase(
            raidDataSource = raidDataSource,
            steamPresenceDataSource = steamPresenceDataSource,
            searchSteamUserUseCase = SearchSteamUserUseCase(
                getSteamApiKeyUseCase = GetSteamApiKeyUseCase(FakeConfigRepository()),
                steamRepository = steamRepository,
            ),
            recordSteamPresenceUseCase = RecordSteamPresenceUseCase(steamPresenceDataSource),
            pruneSteamPresenceUseCase = PruneSteamPresenceUseCase(steamPresenceDataSource),
            getActiveSubscriptionUseCase = GetActiveSubscriptionUseCase(
                repository = purchaseRepository,
                getUserUseCase = GetUserUseCase(authDataSource),
            ),
        )
    }

    private fun raid(
        steamIds: List<String>,
        presenceOfflineToOnlineEnabled: Boolean = false,
        presenceOnlineToOfflineEnabled: Boolean = false,
    ): Raid {
        return Raid(
            id = RAID_ID,
            name = "Raid",
            dateTime = LocalDateTime(2030, 1, 1, 12, 0),
            steamIds = steamIds,
            description = null,
            presenceOfflineToOnlineEnabled = presenceOfflineToOnlineEnabled,
            presenceOnlineToOfflineEnabled = presenceOnlineToOfflineEnabled,
        )
    }

    private fun steamUser(
        steamId: String,
        personaName: String,
        personaState: Int,
    ): SteamUser {
        return SteamUser(
            steamId = steamId,
            avatar = "",
            personaName = personaName,
            personaState = personaState,
            lastLogoff = null,
            gameId = null,
        )
    }

    private fun alertKey(steamId: String): Pair<String, String> = RAID_ID to steamId

    private class FakeRaidDataSource(
        private val raids: List<Raid>,
    ) : RaidDataSource {
        override fun observeRaids(): Flow<List<Raid>> = flowOf(raids)
        override suspend fun upsertRaid(raid: Raid) = Unit
        override suspend fun upsertRaids(raids: List<Raid>) = Unit
        override suspend fun deleteRaid(id: String) = Unit
    }

    private class ThrowingRaidDataSource(
        private val throwable: Throwable,
    ) : RaidDataSource {
        override fun observeRaids(): Flow<List<Raid>> = flow { throw throwable }
        override suspend fun upsertRaid(raid: Raid) = Unit
        override suspend fun upsertRaids(raids: List<Raid>) = Unit
        override suspend fun deleteRaid(id: String) = Unit
    }

    private class FakeSteamPresenceDataSource(
        previousAvailability: Map<Pair<String, String>, Int>,
    ) : SteamPresenceDataSource {
        private val alertAvailability = previousAvailability.toMutableMap()

        override fun observePresence(
            steamId: String,
            fromEpochSeconds: Long,
            toEpochSeconds: Long,
        ): Flow<List<SteamPresenceEntry>> = flowOf(emptyList())

        override suspend fun getPresence(
            steamId: String,
            fromEpochSeconds: Long,
            toEpochSeconds: Long,
        ): List<SteamPresenceEntry> = emptyList()

        override suspend fun getLatestPresence(steamId: String): SteamPresenceEntry? = null

        override suspend fun getRaidPresenceAlertAvailability(
            raidId: String,
            steamId: String,
        ): Int? = alertAvailability[raidId to steamId]

        override suspend fun upsertRaidPresenceAlertAvailability(
            raidId: String,
            steamId: String,
            availability: Int,
            recordedAtEpochSeconds: Long,
        ) {
            alertAvailability[raidId to steamId] = availability
        }

        override suspend fun recordPresence(
            steamId: String,
            personaState: Int,
            recordedAtEpochSeconds: Long,
        ) = Unit

        override suspend fun pruneOlderThan(thresholdEpochSeconds: Long) = Unit
    }

    private class FakeSteamRepository(
        private val users: List<SteamUser>,
    ) : SteamRepository {
        override fun searchUsers(
            apiKey: String,
            queries: List<String>,
        ): Flow<DomainResult<List<SteamUser>>> = flowOf(DomainResult.Success(users))
    }

    private class FakeConfigRepository : ConfigRepository {
        override fun getGoogleClientId(): Flow<DomainResult<String>> =
            flowOf(DomainResult.Success("google-client-id"))

        override fun getSteamApiKey(): Flow<DomainResult<String>> =
            flowOf(DomainResult.Success("steam-api-key"))
    }

    private class FakePurchaseRepository : PurchaseRepository {
        override fun confirmPurchase(
            token: String,
            productId: String?,
        ): Flow<DomainResult<Unit>> = flowOf(DomainResult.Success(Unit))

        override fun getActiveSubscription(
            obfuscatedId: String,
        ): Flow<DomainResult<ActiveSubscription?>> {
            return flowOf(
                DomainResult.Success(
                    ActiveSubscription(
                        plan = SubscriptionPlan.MONTHLY,
                        expiration = null,
                        state = SubscriptionState.ACTIVE,
                    )
                )
            )
        }
    }

    private class ThrowingPurchaseRepository(
        private val throwable: Throwable,
    ) : PurchaseRepository {
        override fun confirmPurchase(
            token: String,
            productId: String?,
        ): Flow<DomainResult<Unit>> = flowOf(DomainResult.Success(Unit))

        override fun getActiveSubscription(
            obfuscatedId: String,
        ): Flow<DomainResult<ActiveSubscription?>> = flow { throw throwable }
    }

    private class FakeAuthDataSource : AuthDataSource {
        override suspend fun insertUser(
            email: String?,
            username: String,
            accessToken: String,
            refreshToken: String?,
            obfuscatedId: String?,
            provider: AuthProvider,
            subscribed: Boolean,
            emailConfirmed: Boolean,
        ) = Unit

        override suspend fun deleteUser() = Unit

        override fun getUser(): Flow<User?> = flowOf(
            User(
                email = "user@example.com",
                username = "user",
                accessToken = "access-token",
                refreshToken = null,
                obfuscatedId = "obfuscated-id",
                provider = AuthProvider.LOCAL,
                subscribed = true,
                emailConfirmed = true,
            )
        )

        override suspend fun updateEmailConfirmed(confirmed: Boolean) = Unit

        override suspend fun updateSubscribed(subscribed: Boolean) = Unit

        override suspend fun getUserOnce(): User? = null
    }

    private companion object {
        const val RAID_ID = "raid-id"
        const val STEAM_ONE = "76561198000000001"
        const val STEAM_TWO = "76561198000000002"
        const val STEAM_THREE = "76561198000000003"
        const val NOW_SECONDS = 1_700_000_000L
        const val OFFLINE_AVAILABILITY = 0
        const val ONLINE_AVAILABILITY = 1
    }
}
