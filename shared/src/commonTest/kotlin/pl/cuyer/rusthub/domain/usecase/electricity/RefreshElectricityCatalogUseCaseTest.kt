package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.andSwitch
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.waterPump
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RefreshElectricityCatalogUseCaseTest {
    private val oldStorage = StorageCatalog(
        containers = mapOf("furnace" to StorageContainer("furnace", "Furnace", null, 6, 1)),
        items = mapOf("wood" to StorageItem("wood", "Wood", null, 1000, "Resources")),
    )
    private val newStorage = StorageCatalog(
        containers = mapOf(
            "box.wooden.large" to StorageContainer("box.wooden.large", "Large", null, 48, 4),
        ),
        items = mapOf("stones" to StorageItem("stones", "Stones", null, 1000, "Resources")),
    )
    private val cache = FakeCatalogDataSource(listOf(andSwitch))
    private val storageCache = FakeStorageCatalogDataSource(oldStorage)

    private fun refresh(repository: FakeCatalogRepository) = RefreshElectricityCatalogUseCase(
        repository,
        cache,
        RefreshElectricityStorageCatalogUseCase(repository, storageCache),
    )

    @Test
    fun `a storage download failure leaves the catalog refresh successful`() = runBlocking {
        val repository = FakeCatalogRepository(
            result = Result.Success(listOf(waterPump)),
            storageResult = Result.Error(IllegalStateException("404")),
        )

        val result = refresh(repository)(Language.ENGLISH)

        assertEquals(Result.Success(Unit), result)
        assertEquals(listOf(waterPump), cache.cached)
        assertEquals(0, storageCache.replaced)
        assertEquals(oldStorage, storageCache.cached)
    }

    @Test
    fun `a storage download replaces the cached lists`() = runBlocking {
        val repository = FakeCatalogRepository(
            result = Result.Success(listOf(waterPump)),
            storageResult = Result.Success(newStorage),
        )

        refresh(repository)(Language.ENGLISH)

        assertEquals(newStorage, storageCache.cached)
    }

    @Test
    fun `an empty storage download keeps the old copy`() = runBlocking {
        val repository = FakeCatalogRepository(Result.Success(listOf(waterPump)))
        repository.storageResult = Result.Success(StorageCatalog(items = newStorage.items))

        val storage = RefreshElectricityStorageCatalogUseCase(repository, storageCache)(
            Language.ENGLISH,
        )

        assertIs<Result.Error>(storage)
        assertEquals(oldStorage, storageCache.cached)
    }

    @Test
    fun `polish asks for the english storage lists`() = runBlocking {
        val repository = FakeCatalogRepository(
            result = Result.Success(listOf(waterPump)),
            storageResult = Result.Success(newStorage),
        )

        refresh(repository)(Language.POLISH)

        assertEquals(listOf(Language.ENGLISH), repository.storageAsked)
    }

    @Test
    fun `an io failure skips the storage download`() = runBlocking {
        val failure = Result.Error(IllegalStateException("offline"))
        val repository = FakeCatalogRepository(failure, Result.Success(newStorage))

        val result = refresh(repository)(Language.ENGLISH)

        assertEquals(failure, result)
        assertTrue(repository.storageAsked.isEmpty())
        assertEquals(oldStorage, storageCache.cached)
    }
}
