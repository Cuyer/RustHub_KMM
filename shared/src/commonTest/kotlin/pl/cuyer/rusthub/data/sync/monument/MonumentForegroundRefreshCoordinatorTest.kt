package pl.cuyer.rusthub.data.sync.monument

import androidx.paging.PagingSource
import database.MonumentEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class MonumentForegroundRefreshCoordinatorTest {
    private val old = Monument(slug = "airfield", name = "Old airfield")
    private val updated = old.copy(name = "Updated airfield")

    @Test
    fun successfulRefreshIsSharedForAnHourAndPolishUsesEnglish() = runBlocking {
        var milliseconds = 0L
        val cache = StoredMonuments(old)
        val remote = Remote { Result.Success(listOf(updated)) }
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, flowOf(true), StoredSyncState()) {
            Instant.fromEpochMilliseconds(milliseconds)
        }

        assertTrue(coordinator.refreshIfStale(Language.POLISH))
        milliseconds = 3_599_999L
        assertFalse(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(listOf(Language.ENGLISH), remote.languages)
        assertEquals(listOf(updated), cache.items)
        milliseconds = 3_600_000L
        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        assertTrue(coordinator.refreshIfStale(Language.GERMAN))
        assertEquals(listOf(Language.ENGLISH, Language.ENGLISH, Language.GERMAN), remote.languages)
    }

    @Test
    fun failedAndOfflineVisitsKeepOldRowsAndAllowTheNextVisitToRetry() = runBlocking {
        var response: Result<List<Monument>> = Result.Error(NetworkUnavailableException("offline"))
        val connected = MutableStateFlow(false)
        val remote = Remote { response }
        val cache = StoredMonuments(old)
        val sync = StoredSyncState()
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, connected, sync)

        assertFalse(coordinator.refreshIfStale(Language.ENGLISH))
        assertTrue(remote.languages.isEmpty())
        connected.value = true
        assertFalse(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(listOf(old), cache.items)
        assertEquals(0, cache.writes)
        assertEquals(MonumentSyncState.PENDING, sync.state.value)
        response = Result.Success(listOf(updated))
        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(2, remote.languages.size)
        assertEquals(listOf(updated), cache.items)
        assertEquals(MonumentSyncState.DONE, sync.state.value)
    }

    @Test
    fun listAndDetailShareOneRequestWhileOldRowsRemainVisible() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val remote = Remote {
            started.complete(Unit)
            release.await()
            Result.Success(listOf(updated))
        }
        val cache = StoredMonuments(old)
        val sync = StoredSyncState()
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, flowOf(true), sync)
        val list = async { coordinator.refreshIfStale(Language.ENGLISH) }
        started.await()
        val detail = async { coordinator.refreshIfStale(Language.POLISH) }
        yield()
        assertEquals(1, remote.languages.size)
        assertEquals(listOf(old), cache.items)
        assertEquals(0, cache.writes)
        assertEquals(MonumentSyncState.PENDING, sync.state.value)

        release.complete(Unit)
        assertTrue(list.await())
        detail.await()
        assertEquals(1, remote.languages.size)
        assertEquals(1, cache.writes)
        assertEquals(listOf(updated), cache.items)
        assertEquals(MonumentSyncState.DONE, sync.state.value)
    }

    @Test
    fun cancellationDoesNotMarkTheCacheFreshOrDiscardOldRows() = runBlocking {
        var cancel = true
        val remote = Remote {
            if (cancel) throw CancellationException("view left")
            Result.Success(listOf(updated))
        }
        val cache = StoredMonuments(old)
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, flowOf(true), StoredSyncState())
        assertFailsWith<CancellationException> {
            coordinator.refreshIfStale(Language.ENGLISH)
        }
        assertEquals(listOf(old), cache.items)
        cancel = false
        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(2, remote.languages.size)
    }

    @Test
    fun switchingBackToAnEvictedTranslationRefreshesEvenWithinTheHour() = runBlocking {
        var language = Language.ENGLISH
        val cache = StoredMonuments(old)
        val remote = Remote { Result.Success(listOf(updated.copy(language = language))) }
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, flowOf(true), StoredSyncState())

        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        language = Language.GERMAN
        assertTrue(coordinator.refreshIfStale(Language.GERMAN))
        assertTrue(cache.isEmpty(Language.ENGLISH), "slug primary key replaces the English row")
        language = Language.ENGLISH
        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(listOf(Language.ENGLISH, Language.GERMAN, Language.ENGLISH), remote.languages)
        assertFalse(cache.isEmpty(Language.ENGLISH))
    }

    @Test
    fun failedDatabaseCommitNeitherSettlesSyncNorThrottlesTheNextAttempt() = runBlocking {
        val cache = StoredMonuments(old).apply { writesSucceed = false }
        val remote = Remote { Result.Success(listOf(updated)) }
        val sync = StoredSyncState()
        val coordinator = MonumentForegroundRefreshCoordinator(remote, cache, flowOf(true), sync)

        assertFalse(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(listOf(old), cache.items)
        assertEquals(MonumentSyncState.PENDING, sync.state.value)
        cache.writesSucceed = true
        assertTrue(coordinator.refreshIfStale(Language.ENGLISH))
        assertEquals(2, remote.languages.size)
        assertEquals(listOf(updated), cache.items)
        assertEquals(MonumentSyncState.DONE, sync.state.value)
    }

    private class Remote(
        val response: suspend () -> Result<List<Monument>>,
    ) : MonumentRepository {
        val languages = mutableListOf<Language>()
        override fun getMonuments(language: Language): Flow<Result<List<Monument>>> = flow {
            languages += language
            emit(response())
        }
    }

    private class StoredMonuments(initial: Monument) : MonumentDataSource {
        var items = listOf(initial)
        var writes = 0
        var writesSucceed = true
        override suspend fun upsertMonuments(monuments: List<Monument>): Boolean {
            if (!writesSucceed) return false
            items = monuments
            writes++
            return true
        }
        override suspend fun isEmpty(language: Language) = items.none { it.language == language }
        override fun getMonumentBySlug(slug: String, language: Language): Flow<Monument?> =
            flowOf(items.firstOrNull { it.slug == slug })
        override fun getMonumentsPagingSource(
            name: String?, type: MonumentType?, language: Language,
        ): PagingSource<Int, MonumentEntity> = error("not used")
    }

    private class StoredSyncState : MonumentSyncDataSource {
        val state = MutableStateFlow<MonumentSyncState?>(MonumentSyncState.PENDING)
        override suspend fun setState(state: MonumentSyncState) {
            this.state.value = state
        }
        override fun observeState(): Flow<MonumentSyncState?> = state
        override suspend fun clearState() {
            state.value = null
        }
    }
}
